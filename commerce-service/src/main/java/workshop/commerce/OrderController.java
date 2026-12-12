package workshop.commerce;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final JdbcTemplate db;
    private final CatalogController catalog;

    OrderController(JdbcTemplate db, CatalogController catalog) {
        this.db = db;
        this.catalog = catalog;
    }

    public enum Status { CONFIRMED, SHIPPED, CANCELLED }
    public record ItemInput(@NotNull @Positive Long productId, @NotNull @Positive @Max(999) Integer quantity) {}
    public record OrderInput(@NotEmpty @Size(max = 100) List<@NotNull @Valid ItemInput> items) {}
    public record StatusInput(@NotNull Status status) {}
    public record Item(long productId, String name, BigDecimal unitPrice, int quantity) {}
    public record Order(long id, Status status, BigDecimal total, OffsetDateTime createdAt, List<Item> items) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Order create(@Valid @RequestBody OrderInput input) {
        Set<Long> seen = new HashSet<>();
        List<Item> items = input.items().stream().map(line -> {
            if (!seen.add(line.productId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El pedido contiene productos repetidos");
            }
            var product = catalog.product(line.productId());
            return new Item(product.id(), product.name(), product.price(), line.quantity());
        }).toList();
        BigDecimal total = items.stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Long id = db.queryForObject("SELECT NEXT VALUE FOR order_ids", Long.class);
        var createdAt = OffsetDateTime.now(ZoneOffset.UTC);
        db.update("INSERT INTO orders VALUES (?, ?, ?, ?)", id, Status.CONFIRMED.name(), total, createdAt);
        for (Item item : items) {
            db.update("INSERT INTO order_items VALUES (?, ?, ?, ?, ?)",
                    id, item.productId(), item.name(), item.unitPrice(), item.quantity());
        }
        return new Order(id, Status.CONFIRMED, total, createdAt, items);
    }

    @GetMapping
    public List<Order> orders() {
        return findOrders("SELECT * FROM orders ORDER BY id DESC");
    }

    @PatchMapping("/{id}/status")
    @Transactional
    public Order updateStatus(@PathVariable long id, @Valid @RequestBody StatusInput input) {
        CatalogController.requireChanged(db.update("UPDATE orders SET status = ? WHERE id = ?", input.status().name(), id),
                "Pedido");
        return findOrders("SELECT * FROM orders WHERE id = ?", id).get(0);
    }

    private List<Order> findOrders(String sql, Object... args) {
        var headers = db.query(sql, (rs, row) -> new OrderHeader(rs.getLong("id"),
                Status.valueOf(rs.getString("status")), rs.getBigDecimal("total"),
                rs.getObject("created_at", OffsetDateTime.class)), args);
        return headers.stream().map(header -> new Order(header.id(), header.status(), header.total(),
                header.createdAt(), orderItems(header.id()))).toList();
    }

    private List<Item> orderItems(long orderId) {
        return db.query("SELECT * FROM order_items WHERE order_id = ? ORDER BY product_id",
                (rs, row) -> new Item(rs.getLong("product_id"), rs.getString("name"),
                        rs.getBigDecimal("unit_price"), rs.getInt("quantity")), orderId);
    }

    private record OrderHeader(long id, Status status, BigDecimal total, OffsetDateTime createdAt) {}
}
