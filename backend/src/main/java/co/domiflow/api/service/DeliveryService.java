package co.domiflow.api.service;

import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.common.Roles;
import co.domiflow.api.error.ApiException;
import co.domiflow.api.security.UserPrincipal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Delivery lifecycle for couriers and the CRM dispatch board. */
@Service
public class DeliveryService {
  private static final Map<String, List<String>> FLOW = Map.of(
    "ASIGNADA", List.of("RECOGIDA", "CANCELADA"),
    "RECOGIDA", List.of("EN_CAMINO", "CANCELADA"),
    "EN_CAMINO", List.of("ENTREGADA", "CANCELADA"));
  private static final int MAX_LIST_SIZE = 200;

  private final JdbcTemplate db;
  private final OrderService orders;
  private final NotificationService notifications;

  public DeliveryService(JdbcTemplate db, OrderService orders, NotificationService notifications) {
    this.db = db;
    this.orders = orders;
    this.notifications = notifications;
  }

  public Map<String, Object> courierBoard(UserPrincipal courier) {
    requireRole(courier, Roles.REPARTIDOR);
    boolean available = isAvailable(courier.id());
    List<UUID> mine = db.queryForList("""
      select d.id from deliveries d
      join delivery_assignments da on da.delivery_id=d.id and da.unassigned_at is null
      where da.courier_id=? order by d.created_at desc limit ?""", UUID.class, courier.id(), MAX_LIST_SIZE);
    List<UUID> open = available ? db.queryForList("""
      select d.id from deliveries d
      where d.status='PENDIENTE'
        and not exists(select 1 from delivery_assignments da where da.delivery_id=d.id and da.unassigned_at is null)
      order by d.created_at limit ?""", UUID.class, MAX_LIST_SIZE) : List.of();
    return JsonMaps.of("mine", mine.stream().map(this::delivery).toList(), "available", open.stream().map(this::delivery).toList());
  }

  public Map<String, Object> setAvailability(UserPrincipal courier, boolean available) {
    requireRole(courier, Roles.REPARTIDOR);
    db.update("update app_users set available=? where id=?", available, courier.id());
    return db.queryForMap("select id, name, email, phone, role, available, active, created_at as \"createdAt\" from app_users where id=?", courier.id());
  }

  @Transactional
  public Map<String, Object> take(UserPrincipal courier, UUID deliveryId) {
    requireRole(courier, Roles.REPARTIDOR);
    if (!isAvailable(courier.id())) throw new ApiException(HttpStatus.CONFLICT, "Activa tu disponibilidad para tomar entregas");
    List<UUID> eligible = db.queryForList("""
      select d.id from deliveries d
      where d.id=? and d.status='PENDIENTE'
        and not exists(select 1 from delivery_assignments da where da.delivery_id=d.id and da.unassigned_at is null)
      for update of d""", UUID.class, deliveryId);
    if (eligible.isEmpty()) throw new ApiException(HttpStatus.CONFLICT, "Otra persona ya tomó esta entrega");
    db.update("insert into delivery_assignments(delivery_id,courier_id) values(?,?)", deliveryId, courier.id());
    db.update("update deliveries set status='ASIGNADA' where id=?", deliveryId);
    db.update("insert into delivery_events(delivery_id,status,changed_by) values(?,'ASIGNADA',?)", deliveryId, courier.id());
    UUID customer = db.queryForObject("select o.customer_id from orders o join deliveries d on d.order_id=o.id where d.id=?", UUID.class, deliveryId);
    notifications.notify(customer, "Un repartidor tomó tu pedido");
    return delivery(deliveryId);
  }

  @Transactional
  public Map<String, Object> updateStatus(UserPrincipal actor, UUID deliveryId, String next) {
    if (!Roles.REPARTIDOR.equals(actor.role()) && !Roles.ADMINISTRADOR.equals(actor.role())) throw ApiException.forbidden();
    Map<String, Object> current;
    try {
      current = db.queryForMap("""
        select d.order_id, da.courier_id, d.status from deliveries d
        left join delivery_assignments da on da.delivery_id=d.id and da.unassigned_at is null
        where d.id=? for update of d""", deliveryId);
    } catch (EmptyResultDataAccessException e) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Entrega no encontrada");
    }
    if (Roles.REPARTIDOR.equals(actor.role()) && !actor.id().equals(current.get("courier_id"))) {
      throw new ApiException(HttpStatus.FORBIDDEN, "Esta entrega no es tuya");
    }
    String before = (String) current.get("status");
    if (!FLOW.getOrDefault(before, List.of()).contains(next)) throw new ApiException(HttpStatus.CONFLICT, "Transición de entrega inválida");

    UUID orderId = (UUID) current.get("order_id");
    String orderStatus = db.queryForObject("select status from orders where id=? for update", String.class, orderId);
    if ("RECOGIDA".equals(next) && !"LISTO_PARA_RECOGER".equals(orderStatus)) {
      throw new ApiException(HttpStatus.CONFLICT, "El comercio aún no marca el pedido como listo para recoger");
    }

    db.update("update deliveries set status=? where id=?", next, deliveryId);
    db.update("insert into delivery_events(delivery_id,status,changed_by) values(?,?,?)", deliveryId, next, actor.id());
    String nextOrderStatus = switch (next) {
      case "EN_CAMINO" -> "EN_CAMINO";
      case "ENTREGADA" -> "ENTREGADO";
      case "CANCELADA" -> "CANCELADO";
      default -> null;
    };
    if (nextOrderStatus != null) {
      db.update("update orders set status=? where id=?", nextOrderStatus, orderId);
      db.update("insert into order_events(order_id,status,changed_by) values(?,?,?)", orderId, nextOrderStatus, actor.id());
      if ("CANCELADO".equals(nextOrderStatus)) orders.restock(orderId, actor.id(), "Reintegro por cancelación de entrega");
      UUID customer = db.queryForObject("select customer_id from orders where id=?", UUID.class, orderId);
      notifications.notify(customer, "Tu pedido ahora está: " + OrderService.humanStatus(nextOrderStatus));
    }
    return delivery(deliveryId);
  }

  public List<Map<String, Object>> all(UserPrincipal admin) {
    AdminService.requireAdmin(admin);
    return db.queryForList("select id from deliveries order by created_at desc limit ?", UUID.class, MAX_LIST_SIZE)
      .stream().map(this::delivery).toList();
  }

  @Transactional
  public Map<String, Object> assign(UserPrincipal admin, UUID deliveryId, UUID courierId) {
    AdminService.requireAdmin(admin);
    Integer couriers = db.queryForObject("select count(*) from app_users where id=? and role=? and active=true",
      Integer.class, courierId, Roles.REPARTIDOR);
    if (couriers == null || couriers != 1) throw new ApiException(HttpStatus.NOT_FOUND, "Repartidor no encontrado");
    List<String> current = db.queryForList("select status from deliveries where id=? for update", String.class, deliveryId);
    if (current.isEmpty() || !List.of("PENDIENTE", "ASIGNADA").contains(current.get(0))) {
      throw new ApiException(HttpStatus.CONFLICT, "Ya no se puede asignar esta entrega");
    }
    db.update("update delivery_assignments set unassigned_at=now() where delivery_id=? and unassigned_at is null", deliveryId);
    db.update("insert into delivery_assignments(delivery_id,courier_id,assigned_by) values(?,?,?)", deliveryId, courierId, admin.id());
    db.update("update deliveries set status='ASIGNADA' where id=?", deliveryId);
    db.update("insert into delivery_events(delivery_id,status,changed_by) values(?,'ASIGNADA',?)", deliveryId, admin.id());
    return delivery(deliveryId);
  }

  private Map<String, Object> delivery(UUID id) {
    Map<String, Object> delivery = db.queryForMap("""
      select d.id, d.order_id as "orderId", da.courier_id as "courierId", d.status
      from deliveries d
      left join delivery_assignments da on da.delivery_id=d.id and da.unassigned_at is null
      where d.id=?""", id);
    delivery.put("history", db.queryForList("select status, created_at as at from delivery_events where delivery_id=? order by created_at", id));
    Map<String, Object> order = orders.getForOperations((UUID) delivery.get("orderId"));
    delivery.put("courierName", order.get("courierName"));
    delivery.put("order", order);
    return delivery;
  }

  private boolean isAvailable(UUID courierId) {
    return Boolean.TRUE.equals(db.queryForObject("select available from app_users where id=?", Boolean.class, courierId));
  }

  private static void requireRole(UserPrincipal user, String role) {
    if (!role.equals(user.role())) throw ApiException.forbidden();
  }
}
