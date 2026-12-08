package co.domiflow.api.service;

import co.domiflow.api.common.Inputs;
import co.domiflow.api.common.Roles;
import co.domiflow.api.dto.MerchantRequests;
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

/** Self-service for merchant owners. Every query is scoped to the caller's own merchant. */
@Service
public class MerchantPortalService {
  private static final String PRODUCT_SELECT = """
    select p.id, p.merchant_id as "merchantId", p.name, p.description, p.price, p.emoji, p.image_url as "imageUrl",
           coalesce(i.available_quantity,0) as stock, p.active, c.name as category
    from products p join categories c on c.id=p.category_id
    left join product_inventory i on i.product_id=p.id
    where p.merchant_id=?""";

  private final JdbcTemplate db;

  public MerchantPortalService(JdbcTemplate db) {
    this.db = db;
  }

  public Map<String, Object> merchant(UserPrincipal owner) {
    return merchantById(ownMerchant(owner));
  }

  public Map<String, Object> setOpen(UserPrincipal owner, boolean open) {
    UUID id = ownMerchant(owner);
    db.update("update merchants set open=? where id=?", open, id);
    return merchantById(id);
  }

  public List<Map<String, Object>> products(UserPrincipal owner) {
    return db.queryForList(PRODUCT_SELECT + " order by p.name", ownMerchant(owner));
  }

  @Transactional
  public Map<String, Object> createProduct(UserPrincipal owner, MerchantRequests.Product request) {
    UUID merchant = ownMerchant(owner);
    UUID categoryId = category(merchant, Inputs.textOr(request.category(), "General"));
    UUID id = UUID.randomUUID();
    int stock = request.stock() == null ? 0 : request.stock();
    db.update("insert into products(id,merchant_id,category_id,name,description,price,emoji,image_url,active) values(?,?,?,?,?,?,?,?,?)",
      id, merchant, categoryId, request.name().trim(), Inputs.text(request.description()), request.price(),
      Inputs.textOr(request.emoji(), "🍽️"), Inputs.httpsImageUrl(request.imageUrl()), !Boolean.FALSE.equals(request.active()));
    db.update("update product_inventory set available_quantity=? where product_id=?", stock, id);
    if (stock > 0) {
      db.update("insert into stock_movements(product_id,changed_by,movement_type,quantity_delta,note) values(?,?,'AJUSTE',?,'Existencia inicial del producto')",
        id, owner.id(), stock);
    }
    return product(merchant, id);
  }

  @Transactional
  public Map<String, Object> updateProduct(UserPrincipal owner, UUID productId, MerchantRequests.Product request) {
    UUID merchant = ownMerchant(owner);
    UUID categoryId = category(merchant, Inputs.textOr(request.category(), "General"));
    int updated = db.update("update products set name=?,description=?,price=?,category_id=?,emoji=?,image_url=?,active=? where id=? and merchant_id=?",
      request.name().trim(), Inputs.text(request.description()), request.price(), categoryId, Inputs.textOr(request.emoji(), "🍽️"),
      Inputs.httpsImageUrl(request.imageUrl()), !Boolean.FALSE.equals(request.active()), productId, merchant);
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Producto no encontrado");
    adjustInventory(owner, merchant, productId, request.stock() == null ? 0 : request.stock(), "Ajuste desde edición de producto");
    return product(merchant, productId);
  }

  public void deactivateProduct(UserPrincipal owner, UUID productId) {
    int updated = db.update("update products set active=false where id=? and merchant_id=?", productId, ownMerchant(owner));
    if (updated == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Producto no encontrado");
  }

  @Transactional
  public Map<String, Object> setStock(UserPrincipal owner, UUID productId, int stock) {
    UUID merchant = ownMerchant(owner);
    adjustInventory(owner, merchant, productId, stock, "Ajuste manual de inventario");
    return product(merchant, productId);
  }

  public Map<String, Object> addCategory(UserPrincipal owner, String rawName) {
    UUID merchant = ownMerchant(owner);
    String name = Inputs.text(rawName);
    if (name.isBlank()) throw new ApiException(HttpStatus.BAD_REQUEST, "Escribe el nombre de la categoría");
    Integer existing = db.queryForObject("select count(*) from categories where merchant_id=? and lower(name)=lower(?) and active",
      Integer.class, merchant, name);
    if (existing != null && existing > 0) throw new ApiException(HttpStatus.CONFLICT, "Esa categoría ya existe");
    category(merchant, name);
    return merchantById(merchant);
  }

  public Map<String, Object> removeCategory(UserPrincipal owner, String name) {
    UUID merchant = ownMerchant(owner);
    List<UUID> ids = db.queryForList("select id from categories where merchant_id=? and name=? and active", UUID.class, merchant, name);
    if (ids.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Categoría no encontrada");
    UUID id = ids.get(0);
    Integer products = db.queryForObject("select count(*) from products where category_id=? and active", Integer.class, id);
    if (products != null && products > 0) throw new ApiException(HttpStatus.CONFLICT, "No puedes borrar una categoría con productos activos");
    db.update("update categories set active=false where id=?", id);
    return merchantById(merchant);
  }

  private UUID ownMerchant(UserPrincipal owner) {
    if (!Roles.COMERCIO.equals(owner.role())) throw ApiException.forbidden();
    try {
      return db.queryForObject("select id from merchants where owner_id=?", UUID.class, owner.id());
    } catch (EmptyResultDataAccessException e) {
      throw new ApiException(HttpStatus.NOT_FOUND, "Tu cuenta aún no tiene un comercio asociado");
    }
  }

  private Map<String, Object> merchantById(UUID id) {
    Map<String, Object> merchant = db.queryForMap("""
      select m.id, m.owner_id as "ownerId", m.name, m.category, m.emoji, m.image_url as "imageUrl", m.description,
             m.open, m.delivery_fee as "deliveryFee", coalesce(r.rating,0) as rating, m.area
      from merchants m left join v_merchant_ratings r on r.merchant_id=m.id where m.id=?""", id);
    merchant.put("categories", db.queryForList("select name from categories where merchant_id=? and active=true order by name", String.class, id));
    return merchant;
  }

  private UUID category(UUID merchant, String name) {
    return db.queryForObject("insert into categories(merchant_id,name) values(?,?) on conflict(merchant_id,name) do update set active=true returning id",
      UUID.class, merchant, name);
  }

  private void adjustInventory(UserPrincipal actor, UUID merchantId, UUID productId, int newStock, String note) {
    List<Integer> current = db.queryForList("""
      select i.available_quantity from product_inventory i join products p on p.id=i.product_id
      where p.merchant_id=? and p.id=? for update of i""", Integer.class, merchantId, productId);
    if (current.isEmpty()) throw new ApiException(HttpStatus.NOT_FOUND, "Producto no encontrado");
    int delta = newStock - current.get(0);
    if (delta == 0) return;
    db.update("update product_inventory set available_quantity=? where product_id=?", newStock, productId);
    db.update("insert into stock_movements(product_id,changed_by,movement_type,quantity_delta,note) values(?,?,'AJUSTE',?,?)",
      productId, actor.id(), delta, note);
  }

  private Map<String, Object> product(UUID merchant, UUID id) {
    return db.queryForMap(PRODUCT_SELECT + " and p.id=?", merchant, id);
  }
}
