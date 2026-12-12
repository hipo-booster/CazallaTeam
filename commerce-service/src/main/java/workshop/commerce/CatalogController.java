package workshop.commerce;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private static final RowMapper<Category> CATEGORY = (rs, row) ->
            new Category(rs.getLong("id"), rs.getString("name"), rs.getString("description"));
    private static final RowMapper<Product> PRODUCT = (rs, row) ->
            new Product(rs.getLong("id"), rs.getLong("category_id"), rs.getString("name"),
                    rs.getString("description"), rs.getBigDecimal("price"), rs.getString("icon"), rs.getString("color"));
    private final JdbcTemplate db;

    CatalogController(JdbcTemplate db) {
        this.db = db;
    }

    public record Category(long id, String name, String description) {}
    public record CategoryInput(@NotBlank @Size(max = 100) String name,
                                @NotBlank @Size(max = 500) String description) {}
    public record Product(long id, long categoryId, String name, String description, BigDecimal price,
                          String icon, String color) {}
    public record ProductInput(
            @NotNull @Positive Long categoryId,
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 500) String description,
            @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal price,
            @NotNull @Pattern(regexp = "[a-z][a-z-]{0,31}") String icon,
            @NotNull @Pattern(regexp = "#[0-9a-fA-F]{6}") String color) {}

    @GetMapping("/categories")
    public List<Category> categories() {
        return db.query("SELECT * FROM categories ORDER BY id", CATEGORY);
    }

    @GetMapping("/categories/{id}")
    public Category category(@PathVariable long id) {
        return one(db.query("SELECT * FROM categories WHERE id = ?", CATEGORY, id), "Categoría");
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public Category createCategory(@Valid @RequestBody CategoryInput input) {
        Long id = db.queryForObject("SELECT NEXT VALUE FOR category_ids", Long.class);
        db.update("INSERT INTO categories VALUES (?, ?, ?)", id, input.name(), input.description());
        return category(id);
    }

    @PutMapping("/categories/{id}")
    public Category updateCategory(@PathVariable long id, @Valid @RequestBody CategoryInput input) {
        requireChanged(db.update("UPDATE categories SET name = ?, description = ? WHERE id = ?",
                input.name(), input.description(), id), "Categoría");
        return category(id);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable long id) {
        try {
            requireChanged(db.update("DELETE FROM categories WHERE id = ?", id), "Categoría");
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La categoría todavía tiene productos", e);
        }
    }

    @GetMapping("/products")
    public List<Product> products(@RequestParam(required = false) Long categoryId) {
        return categoryId == null
                ? db.query("SELECT * FROM products ORDER BY id", PRODUCT)
                : db.query("SELECT * FROM products WHERE category_id = ? ORDER BY id", PRODUCT, categoryId);
    }

    @GetMapping("/products/{id}")
    public Product product(@PathVariable long id) {
        return one(db.query("SELECT * FROM products WHERE id = ?", PRODUCT, id), "Producto");
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public Product createProduct(@Valid @RequestBody ProductInput input) {
        Long id = db.queryForObject("SELECT NEXT VALUE FOR product_ids", Long.class);
        writeProduct("INSERT INTO products (category_id, name, description, price, icon, color, id) VALUES (?, ?, ?, ?, ?, ?, ?)",
                id, input);
        return product(id);
    }

    @PutMapping("/products/{id}")
    public Product updateProduct(@PathVariable long id, @Valid @RequestBody ProductInput input) {
        writeProduct("UPDATE products SET category_id = ?, name = ?, description = ?, price = ?, icon = ?, color = ? WHERE id = ?",
                id, input);
        return product(id);
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable long id) {
        requireChanged(db.update("DELETE FROM products WHERE id = ?", id), "Producto");
    }

    private void writeProduct(String sql, long id, ProductInput input) {
        try {
            requireChanged(db.update(sql, input.categoryId(), input.name(), input.description(), input.price(),
                    input.icon(), input.color(), id), "Producto");
        } catch (DataIntegrityViolationException e) {
            if (db.queryForObject("SELECT COUNT(*) FROM categories WHERE id = ?", Integer.class, input.categoryId()) == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La categoría no existe", e);
            }
            throw e;
        }
    }

    static void requireChanged(int rows, String resource) {
        if (rows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, resource + " no encontrado");
        }
    }

    private static <T> T one(List<T> rows, String resource) {
        requireChanged(rows.size(), resource);
        return rows.get(0);
    }
}
