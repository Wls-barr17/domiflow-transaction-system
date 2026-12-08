package co.domiflow.api.service;

import co.domiflow.api.common.Inputs;
import co.domiflow.api.common.Roles;
import co.domiflow.api.dto.AdminRequests;
import co.domiflow.api.error.ApiException;
import co.domiflow.api.security.UserPrincipal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** CRM operations. Every public method re-checks the ADMINISTRADOR role (defense in depth). */
@Service
public class AdminService {
  private static final String USER_COLUMNS = "id, name, email, phone, role, available, active, created_at as \"createdAt\"";
  private static final String EMPLOYEE_COLUMNS = "id, name, type, position, document, active, created_at as \"createdAt\"";
  private static final String MERCHANT_SELECT = """
    select m.id, m.owner_id as "ownerId", m.name, m.category, m.emoji, m.image_url as "imageUrl", m.description,
           m.open, m.active, m.delivery_fee as "deliveryFee", vr.rating, m.area,
           u.name as "ownerName", u.email as "ownerEmail"
    from merchants m join app_users u on u.id=m.owner_id
    left join v_merchant_ratings vr on vr.merchant_id=m.id""";

  private final JdbcTemplate db;
  private final PasswordEncoder passwords;

  public AdminService(JdbcTemplate db, PasswordEncoder passwords) {
    this.db = db;
    this.passwords = passwords;
  }

  public Map<String, Object> stats(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForMap("""
      select (select count(*) from app_users) as users,
             (select count(*) from merchants where active) as merchants,
             (select count(*) from orders) as orders,
             (select coalesce(sum(total),0) from orders where status='ENTREGADO') as revenue,
             (select count(*) from deliveries where status in ('ASIGNADA','RECOGIDA','EN_CAMINO')) as "activeDeliveries",
             (select count(*) from deliveries where status='PENDIENTE') as "pendingDeliveries"
      """);
  }

  public List<Map<String, Object>> payments(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForList("""
      select pa.id, pa.order_id as "orderId", o.code as "orderCode", u.name as "customerName", m.name as "merchantName",
             pa.method, pa.amount, pa.status, pa.transaction_reference as "transactionReference",
             pa.provider_response->>'transactionId' as "providerTransactionId",
             pa.provider_response->>'paymentMethodType' as "paymentMethodType",
             case when pa.provider_response->>'provider'='WOMPI' then 'WOMPI' else 'SIMULADO' end as provider,
             pa.created_at as "createdAt", pa.attempt_number as "attemptNumber"
      from payment_attempts pa
      join orders o on o.id=pa.order_id
      join app_users u on u.id=o.customer_id
      join merchants m on m.id=o.merchant_id
      order by pa.created_at desc limit 100""");
  }

  public List<Map<String, Object>> users(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForList("select " + USER_COLUMNS + " from app_users order by created_at desc limit 500");
  }

  public List<Map<String, Object>> couriers(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForList("select " + USER_COLUMNS + " from app_users where role=? order by name", Roles.REPARTIDOR);
  }

  @Transactional
  public Map<String, Object> createUser(UserPrincipal admin, AdminRequests.CreateUser request) {
    requireAdmin(admin);
    String email = Inputs.email(request.email());
    ensureEmailAvailable(email, "Ese correo ya está registrado");
    UUID id = UUID.randomUUID();
    String name = request.name().trim();
    db.update("insert into app_users(id,name,email,phone,password_hash,role) values(?,?,?,?,?,?)",
      id, name, email, Inputs.text(request.phone()), passwords.encode(request.password()), request.role());
    if (Roles.REPARTIDOR.equals(request.role())) {
      db.update("insert into employees(user_id,name,type,position,document) values(?,?,'INDIRECTO','Repartidor',?) on conflict(user_id) do nothing",
        id, name, "USR-" + id);
    }
    return user(id);
  }

  @Transactional
  public Map<String, Object> changeRole(UserPrincipal admin, UUID userId, String role) {
    requireAdmin(admin);
    if (admin.id().equals(userId)) throw new ApiException(HttpStatus.CONFLICT, "No puedes cambiar tu propio rol");
    if (!Roles.ALL.contains(role)) throw new ApiException(HttpStatus.BAD_REQUEST, "Rol no válido");
    int updated = db.update("update app_users set role=? where id=?", role, userId);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
    if (Roles.REPARTIDOR.equals(role)) {
      db.update("""
        insert into employees(user_id,name,type,position,document)
        select id, name, 'INDIRECTO', 'Repartidor', 'USR-'||id from app_users where id=?
        on conflict(user_id) do update set active=true""", userId);
    } else {
      db.update("update employees set active=false where user_id=?", userId);
    }
    return user(userId);
  }

  public Map<String, Object> setUserActive(UserPrincipal admin, UUID userId, boolean active) {
    requireAdmin(admin);
    if (!active && admin.id().equals(userId)) throw new ApiException(HttpStatus.CONFLICT, "No puedes desactivar tu propia cuenta");
    int updated = db.update("update app_users set active=? where id=?", active, userId);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
    return user(userId);
  }

  public List<Map<String, Object>> employees(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForList("select " + EMPLOYEE_COLUMNS + " from employees order by created_at desc");
  }

  public Map<String, Object> createEmployee(UserPrincipal admin, AdminRequests.Employee request) {
    requireAdmin(admin);
    UUID id = UUID.randomUUID();
    db.update("insert into employees(id,name,type,position,document) values(?,?,?,?,?)",
      id, request.name().trim(), request.type(), request.position().trim(), request.document().trim());
    return employee(id);
  }

  public Map<String, Object> updateEmployee(UserPrincipal admin, UUID id, AdminRequests.Employee request) {
    requireAdmin(admin);
    int updated = db.update("update employees set name=?,type=?,position=?,document=? where id=?",
      request.name().trim(), request.type(), request.position().trim(), request.document().trim(), id);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Empleado no encontrado");
    return employee(id);
  }

  public Map<String, Object> setEmployeeActive(UserPrincipal admin, UUID id, boolean active) {
    requireAdmin(admin);
    int updated = db.update("update employees set active=? where id=?", active, id);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Empleado no encontrado");
    return employee(id);
  }

  public void deleteEmployee(UserPrincipal admin, UUID id) {
    requireAdmin(admin);
    db.update("delete from employees where id=?", id);
  }

  public List<Map<String, Object>> merchants(UserPrincipal admin) {
    requireAdmin(admin);
    return db.queryForList(MERCHANT_SELECT + " order by m.created_at desc");
  }

  @Transactional
  public Map<String, Object> createMerchant(UserPrincipal admin, AdminRequests.CreateMerchant request) {
    requireAdmin(admin);
    String email = Inputs.email(request.ownerEmail());
    ensureEmailAvailable(email, "El correo del propietario ya está registrado");
    String category = request.category().trim();
    db.update("insert into business_categories(code,name) values(?,?) on conflict(code) do nothing", category, category);
    UUID owner = UUID.randomUUID();
    UUID merchant = UUID.randomUUID();
    db.update("insert into app_users(id,name,email,password_hash,role) values(?,?,?,?,?)",
      owner, request.ownerName().trim(), email, passwords.encode(request.ownerPassword()), Roles.COMERCIO);
    db.update("insert into merchants(id,owner_id,name,category,emoji,image_url,description,delivery_fee,open) values(?,?,?,?,?,?,?,?,false)",
      merchant, owner, request.name().trim(), category, Inputs.textOr(request.emoji(), "🍽️"), Inputs.httpsImageUrl(request.imageUrl()),
      Inputs.text(request.description()), request.deliveryFee() == null ? 3000 : request.deliveryFee());
    return db.queryForMap(MERCHANT_SELECT + " where m.id=?", merchant);
  }

  public Map<String, Object> setMerchantActive(UserPrincipal admin, UUID id, boolean active) {
    requireAdmin(admin);
    int updated = db.update("update merchants set active=? where id=?", active, id);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Comercio no encontrado");
    return db.queryForMap("select id, name, category, active, open, delivery_fee as \"deliveryFee\" from merchants where id=?", id);
  }

  private void ensureEmailAvailable(String email, String message) {
    Integer count = db.queryForObject("select count(*) from app_users where lower(email)=?", Integer.class, email);
    if (count != null && count > 0) throw new ApiException(HttpStatus.CONFLICT, message);
  }

  private Map<String, Object> user(UUID id) {
    return db.queryForMap("select " + USER_COLUMNS + " from app_users where id=?", id);
  }

  private Map<String, Object> employee(UUID id) {
    return db.queryForMap("select " + EMPLOYEE_COLUMNS + " from employees where id=?", id);
  }

  static void requireAdmin(UserPrincipal user) {
    if (user == null || !Roles.ADMINISTRADOR.equals(user.role())) throw ApiException.forbidden();
  }
}
