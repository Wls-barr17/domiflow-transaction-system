package co.domiflow.api.service;

import co.domiflow.api.common.Inputs;
import co.domiflow.api.common.JsonMaps;
import co.domiflow.api.common.Roles;
import co.domiflow.api.error.ApiException;
import co.domiflow.api.security.UserPrincipal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
  public static final Set<String> STATUSES = Set.of(
    "PENDIENTE", "CONFIRMADO", "EN_PREPARACION", "LISTO_PARA_RECOGER", "EN_CAMINO", "ENTREGADO", "CANCELADO", "RECHAZADO");
  private static final Set<String> PAYMENT_METHODS = Set.of("TARJETA", "PSE", "EFECTIVO");
  private static final Map<String, List<String>> TRANSITIONS = Map.of(
    "PENDIENTE", List.of("CONFIRMADO", "RECHAZADO", "CANCELADO"),
    "CONFIRMADO", List.of("EN_PREPARACION", "CANCELADO"),
    "EN_PREPARACION", List.of("LISTO_PARA_RECOGER", "CANCELADO"),
    "LISTO_PARA_RECOGER", List.of("EN_CAMINO", "CANCELADO"),
    "EN_CAMINO", List.of("ENTREGADO", "CANCELADO"));
  private static final List<String> MERCHANT_TARGETS = List.of("CONFIRMADO", "RECHAZADO", "EN_PREPARACION", "LISTO_PARA_RECOGER", "CANCELADO");
  private static final int MAX_LIST_SIZE = 200;
  private static final int MAX_LINES = 100;

  private final JdbcTemplate db;
  private final CatalogService catalog;
  private final NotificationService notifications;

  public OrderService(JdbcTemplate db, CatalogService catalog, NotificationService notifications) {
    this.db = db;
    this.catalog = catalog;
    this.notifications = notifications;
  }

  @Transactional
  public Map<String, Object> create(UserPrincipal customer, Map<String, Object> body) {
    requireRole(customer, Roles.CLIENTE);
    UUID merchantId = Inputs.uuid(body.get("merchantId"), "Comercio");
    UUID addressId = Inputs.uuid(body.get("addressId"), "Dirección");
    String method = Objects.toString(body.get("paymentMethod"), "TARJETA");
    if (!PAYMENT_METHODS.contains(method)) throw fail(HttpStatus.BAD_REQUEST, "Método de pago no válido");

    Map<String, Object> merchant;
    try {
      merchant = db.queryForMap("select id,name,open,delivery_fee as fee from merchants where id=? and active=true", merchantId);
    } catch (EmptyResultDataAccessException e) {
      throw fail(HttpStatus.NOT_FOUND, "Comercio no encontrado");
    }
    if (!Boolean.TRUE.equals(merchant.get("open"))) throw fail(HttpStatus.CONFLICT, "Este comercio no está recibiendo pedidos ahora");

    Map<String, Object> address;
    try {
      address = db.queryForMap("select label,street,neighborhood,city from addresses where id=? and user_id=?", addressId, customer.id());
    } catch (EmptyResultDataAccessException e) {
      throw fail(HttpStatus.BAD_REQUEST, "Selecciona una dirección de entrega");
    }

    Map<UUID, Integer> quantities = requestedQuantities(body.get("items"));
    List<Map<String, Object>> items = new ArrayList<>();
    List<Map<String, Object>> unavailable = new ArrayList<>();
    long subtotalLong = 0;
    for (var entry : quantities.entrySet()) {
      UUID productId = entry.getKey();
      int qty = entry.getValue();
      List<Map<String, Object>> matches = db.queryForList("""
        select p.id, p.merchant_id as "merchantId", p.name, p.price, i.available_quantity as stock, p.emoji, p.active
        from products p join product_inventory i on i.product_id=p.id
        where p.id=? for update of p, i""", productId);
      Map<String, Object> product = matches.isEmpty() ? null : matches.get(0);
      int stock = product == null ? 0 : ((Number) product.get("stock")).intValue();
      boolean sellable = product != null && merchantId.equals(product.get("merchantId"))
        && Boolean.TRUE.equals(product.get("active")) && stock >= qty;
      if (!sellable) {
        unavailable.add(JsonMaps.of("productId", productId, "name", product == null ? "Producto" : product.get("name"), "available", stock));
        continue;
      }
      int price = ((Number) product.get("price")).intValue();
      subtotalLong += (long) price * qty;
      items.add(JsonMaps.of("productId", productId, "name", product.get("name"), "price", price, "qty", qty, "emoji", product.get("emoji")));
    }
    if (!unavailable.isEmpty()) {
      throw new ApiException(HttpStatus.CONFLICT, "Algunos productos se agotaron mientras comprabas", Map.of("outOfStock", unavailable));
    }
    if (subtotalLong > Integer.MAX_VALUE) throw fail(HttpStatus.BAD_REQUEST, "El valor del pedido supera el límite permitido");

    int subtotal = (int) subtotalLong;
    String couponCode = Objects.toString(body.get("coupon"), "");
    Map<String, Object> coupon = couponCode.isBlank() ? Map.of("valid", false) : catalog.coupon(couponCode, subtotal, merchantId);
    int discount = discountFor(coupon, subtotal);
    int fee = ((Number) merchant.get("fee")).intValue();
    long totalLong = (long) subtotal - discount + fee;
    if (totalLong > Integer.MAX_VALUE) throw fail(HttpStatus.BAD_REQUEST, "El valor del pedido supera el límite permitido");
    int total = (int) totalLong;

    UUID orderId = UUID.randomUUID();
    String neighborhood = Objects.toString(address.get("neighborhood"), "").trim();
    String addressSnapshot = address.get("label") + ": " + address.get("street")
      + (neighborhood.isBlank() ? "" : ", " + neighborhood) + ", " + address.get("city");
    db.update("""
      insert into orders(id,customer_id,merchant_id,address_id,address_snapshot,subtotal,discount,delivery_fee,total,coupon,payment_method)
      values(?,?,?,?,?,?,?,?,?,?,?)""",
      orderId, customer.id(), merchantId, addressId, addressSnapshot, subtotal, discount, fee, total,
      discount > 0 ? couponCode.trim().toUpperCase(Locale.ROOT) : null, method);
    if (discount > 0) catalog.redeemCoupon(couponCode, subtotal, merchantId, orderId, customer.id(), discount);
    for (Map<String, Object> item : items) {
      db.update("insert into order_items(order_id,product_id,name_snapshot,price_snapshot,quantity,emoji_snapshot) values(?,?,?,?,?,?)",
        orderId, item.get("productId"), item.get("name"), item.get("price"), item.get("qty"), item.get("emoji"));
      db.update("update product_inventory set available_quantity=available_quantity-? where product_id=?", item.get("qty"), item.get("productId"));
      db.update("insert into stock_movements(product_id,order_id,changed_by,movement_type,quantity_delta,note) values(?,?,?,'VENTA',?,'Descuento por pedido')",
        item.get("productId"), orderId, customer.id(), -((Number) item.get("qty")).intValue());
    }
    db.update("insert into order_events(order_id,status,changed_by) values(?,'PENDIENTE',?)", orderId, customer.id());
    return find(orderId);
  }

  public List<Map<String, Object>> list(UserPrincipal user, String status) {
    StringBuilder sql = new StringBuilder("select o.id from orders o join merchants m on m.id=o.merchant_id where ");
    List<Object> args = new ArrayList<>();
    switch (user.role()) {
      case Roles.CLIENTE -> { sql.append("o.customer_id=?"); args.add(user.id()); }
      case Roles.COMERCIO -> { sql.append("m.owner_id=?"); args.add(user.id()); }
      case Roles.ADMINISTRADOR -> sql.append("true");
      default -> { return List.of(); }
    }
    if (status != null && !status.isBlank()) {
      if (!STATUSES.contains(status)) throw fail(HttpStatus.BAD_REQUEST, "Estado de pedido no válido");
      sql.append(" and o.status=?");
      args.add(status);
    }
    sql.append(" order by o.created_at desc limit ").append(MAX_LIST_SIZE);
    return db.queryForList(sql.toString(), UUID.class, args.toArray()).stream().map(this::find).toList();
  }

  public Map<String, Object> get(UserPrincipal user, UUID orderId) {
    if (!Roles.ALL.contains(user.role())) throw fail(HttpStatus.FORBIDDEN, "No tienes permisos para consultar pedidos");
    Map<String, Object> order;
    try {
      order = find(orderId);
    } catch (EmptyResultDataAccessException e) {
      throw fail(HttpStatus.NOT_FOUND, "Pedido no encontrado");
    }
    switch (user.role()) {
      case Roles.CLIENTE -> {
        if (!user.id().equals(order.get("customerId"))) throw fail(HttpStatus.FORBIDDEN, "Este pedido no es tuyo");
      }
      case Roles.COMERCIO -> {
        Integer owned = db.queryForObject("select count(*) from orders o join merchants m on m.id=o.merchant_id where o.id=? and m.owner_id=?",
          Integer.class, orderId, user.id());
        if (owned == null || owned != 1) throw fail(HttpStatus.FORBIDDEN, "Este pedido no pertenece a tu comercio");
      }
      case Roles.REPARTIDOR -> {
        Integer assigned = db.queryForObject("""
          select count(*) from deliveries d
          join delivery_assignments da on da.delivery_id=d.id and da.unassigned_at is null
          where d.order_id=? and da.courier_id=?""", Integer.class, orderId, user.id());
        if (assigned == null || assigned != 1) throw fail(HttpStatus.FORBIDDEN, "Este pedido no está asignado a tu cuenta");
      }
      default -> { }
    }
    return order;
  }

  /** Internal read model used by delivery and CRM endpoints after their own access checks. */
  public Map<String, Object> getForOperations(UUID orderId) {
    return find(orderId);
  }

  @Transactional
  public Map<String, Object> changeStatus(UserPrincipal actor, UUID orderId, String next) {
    Map<String, Object> record;
    try {
      record = db.queryForMap("""
        select o.status, o.payment_status, o.customer_id, o.merchant_id, m.owner_id
        from orders o join merchants m on m.id=o.merchant_id where o.id=? for update of o""", orderId);
    } catch (EmptyResultDataAccessException e) {
      throw fail(HttpStatus.NOT_FOUND, "Pedido no encontrado");
    }
    String current = (String) record.get("status");
    switch (actor.role()) {
      case Roles.CLIENTE -> {
        if (!actor.id().equals(record.get("customer_id")) || !"CANCELADO".equals(next) || !"PENDIENTE".equals(current)) {
          throw fail(HttpStatus.FORBIDDEN, "Solo puedes cancelar pedidos pendientes");
        }
        if ("APROBADO".equals(record.get("payment_status"))) {
          throw fail(HttpStatus.CONFLICT, "El pago ya fue aprobado; contacta soporte para gestionar la cancelación");
        }
      }
      case Roles.COMERCIO -> {
        if (!actor.id().equals(record.get("owner_id")) || !MERCHANT_TARGETS.contains(next)) {
          throw fail(HttpStatus.FORBIDDEN, "No puedes actualizar este pedido");
        }
      }
      case Roles.ADMINISTRADOR -> { }
      default -> throw ApiException.forbidden();
    }
    if (!TRANSITIONS.getOrDefault(current, List.of()).contains(next)) throw fail(HttpStatus.CONFLICT, "Transición de pedido inválida");
    if ("CONFIRMADO".equals(next) && !"APROBADO".equals(record.get("payment_status"))) throw fail(HttpStatus.CONFLICT, "El pago aún no está aprobado");

    db.update("update orders set status=? where id=?", next, orderId);
    db.update("insert into order_events(order_id,status,changed_by) values(?,?,?)", orderId, next, actor.id());
    notifications.notify((UUID) record.get("customer_id"), "Tu pedido ahora está: " + humanStatus(next));
    if ("CONFIRMADO".equals(next)) {
      UUID deliveryId = UUID.randomUUID();
      int created = db.update("insert into deliveries(id,order_id) values(?,?) on conflict(order_id) do nothing", deliveryId, orderId);
      if (created > 0) db.update("insert into delivery_events(delivery_id,status) values(?,'PENDIENTE') on conflict do nothing", deliveryId);
    }
    if ("CANCELADO".equals(next) || "RECHAZADO".equals(next)) restock(orderId, actor.id(), "Reintegro por cancelación o rechazo");
    return find(orderId);
  }

  /** Returns the order's items to inventory once (idempotent through the stock_movements unique key). */
  public void restock(UUID orderId, UUID actorId, String note) {
    int movements = db.update("""
      insert into stock_movements(product_id,order_id,changed_by,movement_type,quantity_delta,note)
      select product_id, order_id, ?, 'DEVOLUCION', quantity, ? from order_items where order_id=?
      on conflict(order_id,product_id,movement_type) do nothing""", actorId, note, orderId);
    if (movements > 0) {
      db.update("""
        update product_inventory inventory set available_quantity=inventory.available_quantity+items.quantity
        from order_items items where items.order_id=? and items.product_id=inventory.product_id""", orderId);
    }
  }

  @Transactional
  public Map<String, Object> rate(UserPrincipal customer, UUID orderId, int merchantScore, int courierScore, String comment) {
    requireRole(customer, Roles.CLIENTE);
    Map<String, Object> target;
    try {
      target = db.queryForMap("select customer_id,merchant_id,status from orders where id=?", orderId);
    } catch (EmptyResultDataAccessException e) {
      throw fail(HttpStatus.NOT_FOUND, "Pedido no encontrado");
    }
    if (!customer.id().equals(target.get("customer_id"))) throw fail(HttpStatus.NOT_FOUND, "Pedido no encontrado");
    if (!"ENTREGADO".equals(target.get("status"))) throw fail(HttpStatus.CONFLICT, "Solo puedes calificar pedidos entregados");
    db.update("insert into ratings(order_id,customer_id,merchant_score,courier_score,comment) values(?,?,?,?,?)",
      orderId, customer.id(), merchantScore, courierScore, Inputs.text(comment));
    return find(orderId);
  }

  public static String humanStatus(String status) {
    return status.toLowerCase(Locale.ROOT).replace('_', ' ');
  }

  private Map<UUID, Integer> requestedQuantities(Object rawItems) {
    if (!(rawItems instanceof List<?> requested) || requested.isEmpty()) {
      throw fail(HttpStatus.BAD_REQUEST, "Agrega productos antes de confirmar el pedido");
    }
    if (requested.size() > MAX_LINES) throw fail(HttpStatus.BAD_REQUEST, "El pedido tiene demasiados productos");
    Map<UUID, Integer> quantities = new LinkedHashMap<>();
    for (Object raw : requested) {
      if (!(raw instanceof Map<?, ?> line) || !(line.get("qty") instanceof Number quantity)) {
        throw fail(HttpStatus.BAD_REQUEST, "Cada producto debe incluir una cantidad válida");
      }
      UUID productId = Inputs.uuid(line.get("productId"), "Producto");
      int qty = quantity.intValue();
      if (qty < 1 || qty > 100 || quantity.doubleValue() != qty) {
        throw fail(HttpStatus.BAD_REQUEST, "La cantidad por producto debe estar entre 1 y 100");
      }
      int merged = quantities.merge(productId, qty, Integer::sum);
      if (merged > 100) throw fail(HttpStatus.BAD_REQUEST, "La cantidad por producto debe estar entre 1 y 100");
    }
    return quantities;
  }

  private static int discountFor(Map<String, Object> coupon, int subtotal) {
    if (!Boolean.TRUE.equals(coupon.get("valid"))) return 0;
    int value = ((Number) coupon.get("value")).intValue();
    return "pct".equals(coupon.get("type")) ? Math.round(subtotal * value / 100f) : Math.min(value, subtotal);
  }

  private Map<String, Object> find(UUID id) {
    Map<String, Object> order = db.queryForMap("""
      select o.id, o.code, o.customer_id as "customerId", o.merchant_id as "merchantId", o.address_snapshot as address,
             o.subtotal, o.discount, o.delivery_fee as "deliveryFee", o.total, o.coupon, o.payment_method as "paymentMethod",
             o.payment_status as "paymentStatus", o.status, o.created_at as "createdAt",
             m.name as "merchantName", m.emoji as "merchantEmoji", u.name as "customerName"
      from orders o join merchants m on m.id=o.merchant_id join app_users u on u.id=o.customer_id
      where o.id=?""", id);
    order.put("code", String.valueOf(order.get("code")));
    order.put("items", db.queryForList("""
      select product_id as "productId", name_snapshot as name, price_snapshot as price, quantity as qty, emoji_snapshot as emoji
      from order_items where order_id=?""", id));
    order.put("history", db.queryForList("select status, created_at as at from order_events where order_id=? order by created_at", id));
    order.put("paymentAttempts", db.queryForList("""
      select attempt_number as "attemptNumber", method, amount, status, transaction_reference as "transactionReference",
             provider_response->>'transactionId' as "providerTransactionId",
             provider_response->>'paymentMethodType' as "paymentMethodType", created_at as "createdAt"
      from payment_attempts where order_id=? order by attempt_number desc""", id));
    var deliveries = db.query("""
      select d.id, d.status, da.courier_id as "courierId", u.name as "courierName"
      from deliveries d
      left join delivery_assignments da on da.delivery_id=d.id and da.unassigned_at is null
      left join app_users u on u.id=da.courier_id
      where d.order_id=?""",
      (rs, row) -> JsonMaps.of("id", rs.getObject("id", UUID.class), "status", rs.getString("status"),
        "courierId", rs.getObject("courierId"), "courierName", rs.getString("courierName")), id);
    Map<String, Object> delivery = deliveries.isEmpty() ? null : deliveries.get(0);
    order.put("delivery", delivery);
    order.put("courierName", delivery == null ? null : delivery.get("courierName"));
    var rating = db.query("select merchant_score, courier_score, comment from ratings where order_id=?",
      (rs, row) -> JsonMaps.of("merchant", rs.getInt("merchant_score"), "courier", rs.getInt("courier_score"), "comment", rs.getString("comment")), id);
    order.put("rating", rating.isEmpty() ? null : rating.get(0));
    return order;
  }

  private static void requireRole(UserPrincipal user, String role) {
    if (!role.equals(user.role())) throw ApiException.forbidden();
  }

  private static ApiException fail(HttpStatus status, String message) {
    return new ApiException(status, message);
  }
}
