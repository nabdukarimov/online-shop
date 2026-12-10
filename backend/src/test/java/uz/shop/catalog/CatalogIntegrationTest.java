package uz.shop.catalog;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uz.shop.support.IntegrationTest;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Public katalog: US-4.1 (kategoriya, «mavjud emas») va US-4.2 (qidiruv). */
class CatalogIntegrationTest extends IntegrationTest {

    private long phones;
    private long laptops;

    @BeforeEach
    void seed() {
        phones = insertCategory("Telefonlar");
        laptops = insertCategory("Noutbuklar");
        insertProduct(phones, "iPhone 15", 12_500_000, 0, true);       // qoldiq tugagan
        insertProduct(phones, "Samsung Galaxy S24", 11_000_000, 3, true);
        insertProduct(phones, "iPhone 12 (eski)", 5_000_000, 7, false); // o'chirilgan
        insertProduct(laptops, "MacBook Air", 15_000_000, 2, true);
        insertProduct(laptops, "100% paxta_g'ilof", 50_000, 9, true);    // LIKE maxsus belgilari bilan
    }

    @Test
    void categoriesWithActiveProductCount() throws Exception {
        mvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", contains("Noutbuklar", "Telefonlar")))
                .andExpect(jsonPath("$[?(@.name == 'Telefonlar')].productCount", contains(2)))
                .andExpect(jsonPath("$[?(@.name == 'Noutbuklar')].productCount", contains(2)));
    }

    @Test
    void filterByCategoryHidesInactiveAndPutsAvailableFirst() throws Exception {
        mvc.perform(get("/api/products").param("categoryId", String.valueOf(phones)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.items[*].name", contains("Samsung Galaxy S24", "iPhone 15")))
                .andExpect(jsonPath("$.items[0].available").value(true))
                .andExpect(jsonPath("$.items[1].available").value(false))
                .andExpect(jsonPath("$.items[1].stock").value(0))
                .andExpect(jsonPath("$.items[1].categoryId").value(phones));
    }

    @Test
    void searchIsCaseInsensitiveAndMatchesPartOfName() throws Exception {
        mvc.perform(get("/api/products").param("q", "IPHO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].name", contains("iPhone 15")));
        mvc.perform(get("/api/products").param("q", "galax"))
                .andExpect(jsonPath("$.items[*].name", contains("Samsung Galaxy S24")));
        mvc.perform(get("/api/products").param("q", "a").param("categoryId", String.valueOf(laptops)))
                .andExpect(jsonPath("$.items[*].name", containsInAnyOrder("MacBook Air", "100% paxta_g'ilof")));
    }

    @Test
    void searchTreatsLikeWildcardsLiterally() throws Exception {
        mvc.perform(get("/api/products").param("q", "%"))
                .andExpect(jsonPath("$.items[*].name", contains("100% paxta_g'ilof")));
        mvc.perform(get("/api/products").param("q", "_"))
                .andExpect(jsonPath("$.items[*].name", contains("100% paxta_g'ilof")));
    }

    @Test
    void emptySearchResult() throws Exception {
        mvc.perform(get("/api/products").param("q", "yo'q-narsa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void inactiveProductIsNotVisibleById() throws Exception {
        long inactiveId = jdbc.queryForObject("SELECT id FROM products WHERE NOT active", Long.class);
        mvc.perform(get("/api/products/" + inactiveId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));

        long activeId = jdbc.queryForObject("SELECT id FROM products WHERE name = 'iPhone 15'", Long.class);
        mvc.perform(get("/api/products/" + activeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
    }

    @Test
    void paginationLimits() throws Exception {
        mvc.perform(get("/api/products").param("size", "2").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/products").param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    private long insertCategory(String name) {
        return jdbc.queryForObject("INSERT INTO categories(name) VALUES (?) RETURNING id", Long.class, name);
    }

    private void insertProduct(long categoryId, String name, long price, int stock, boolean active) {
        jdbc.update("INSERT INTO products(category_id, name, price, stock, active) VALUES (?, ?, ?, ?, ?)",
                categoryId, name, price, stock, active);
    }
}
