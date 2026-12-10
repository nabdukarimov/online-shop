package uz.shop.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import uz.shop.support.IntegrationTest;

import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Admin CRUD: US-4.9 (faqat admin, narx/qoldiq manfiy emas). */
class AdminCatalogIntegrationTest extends IntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'};

    @Test
    void adminEndpointsRequireAdminRole() throws Exception {
        String customer = customerToken();
        Map<String, Object> body = Map.of("name", "Telefonlar");

        mvc.perform(post("/api/admin/categories").contentType(MediaType.APPLICATION_JSON).content(toJson(body)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(post("/api/admin/categories").header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(body)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/admin/products").header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/products/1").header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isForbidden());
    }

    @Test
    void productCrudAndSoftDelete() throws Exception {
        String admin = adminToken();
        long categoryId = createCategory(admin, "Telefonlar");

        long productId = read(adminSend(post("/api/admin/products"), admin,
                product(categoryId, "iPhone 15", 12_500_000L, 5))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.version").value(0)))
                .get("id").asLong();

        adminSend(put("/api/admin/products/" + productId), admin,
                withVersion(product(categoryId, "iPhone 15 Pro", 14_000_000L, 0), 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("iPhone 15 Pro"))
                .andExpect(jsonPath("$.price").value(14_000_000))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.version").value(1));

        adminSend(put("/api/admin/products/999999"), admin, withVersion(product(categoryId, "Yo'q", 1L, 1), 0))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/admin/products/" + productId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());

        // Bazada qoldi, lekin active = false: public katalogdan yo'qoldi, admin ro'yxatida includeInactive bilan ko'rinadi.
        mvc.perform(get("/api/products/" + productId)).andExpect(status().isNotFound());
        mvc.perform(get("/api/products")).andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/admin/products").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(get("/api/admin/products").param("includeInactive", "true")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].active").value(false));
    }

    @Test
    void negativePriceOrStockIsRejected() throws Exception {
        String admin = adminToken();
        long categoryId = createCategory(admin, "Telefonlar");

        adminSend(post("/api/admin/products"), admin, product(categoryId, "iPhone", -1L, 5))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("price")));
        adminSend(post("/api/admin/products"), admin, product(categoryId, "iPhone", 100L, -3))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItem("stock")));
        adminSend(post("/api/admin/products"), admin, product(999_999L, "iPhone", 100L, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("categoryId"));
    }

    /** Admin eski versiya bilan yuborsa (shu orada mahsulot o'zgargan) — qoldiq ustidan yozilmaydi. */
    @Test
    void staleVersionIsRejectedWithProductModified() throws Exception {
        String admin = adminToken();
        long categoryId = createCategory(admin, "Telefonlar");
        long productId = read(adminSend(post("/api/admin/products"), admin, product(categoryId, "iPhone", 100L, 5)))
                .get("id").asLong();

        // Admin A va admin B ikkalasi version=0 ni ko'rgan; A birinchi saqlaydi.
        adminSend(put("/api/admin/products/" + productId), admin, withVersion(product(categoryId, "iPhone", 100L, 7), 0))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        adminSend(put("/api/admin/products/" + productId), admin, withVersion(product(categoryId, "iPhone", 100L, 2), 0))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_MODIFIED"));
        mvc.perform(get("/api/products/" + productId)).andExpect(jsonPath("$.stock").value(7));

        // version berilmasa — 400.
        adminSend(put("/api/admin/products/" + productId), admin, product(categoryId, "iPhone", 100L, 2))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("version"));
    }

    @Test
    void categoryCrudAndNotEmptyRule() throws Exception {
        String admin = adminToken();
        long phones = createCategory(admin, "Telefonlar");

        adminSend(post("/api/admin/categories"), admin, Map.of("name", "Telefonlar"))
                .andExpect(status().isConflict());
        adminSend(put("/api/admin/categories/" + phones), admin, Map.of("name", "Smartfonlar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Smartfonlar"));
        adminSend(put("/api/admin/categories/999999"), admin, Map.of("name", "X"))
                .andExpect(status().isNotFound());

        long productId = read(adminSend(post("/api/admin/products"), admin, product(phones, "iPhone", 1L, 1)))
                .get("id").asLong();
        mvc.perform(delete("/api/admin/products/" + productId).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());

        // O'chirilgan (active=false) mahsulot ham hisoblanadi.
        mvc.perform(delete("/api/admin/categories/" + phones).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_EMPTY"));

        long empty = createCategory(admin, "Bo'sh");
        mvc.perform(delete("/api/admin/categories/" + empty).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/categories")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void imageUploadAndServe() throws Exception {
        String admin = adminToken();
        long categoryId = createCategory(admin, "Telefonlar");
        long productId = read(adminSend(post("/api/admin/products"), admin, product(categoryId, "iPhone", 1L, 1)))
                .get("id").asLong();

        String imageUrl = read(mvc.perform(multipart("/api/admin/products/" + productId + "/image")
                        .file(new MockMultipartFile("file", "rasm.png", "image/png", PNG))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl", startsWith("/images/" + productId + "-"))))
                .get("imageUrl").asText();

        mvc.perform(get(imageUrl))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/api/products/" + productId)).andExpect(jsonPath("$.imageUrl").value(imageUrl));
        mvc.perform(get("/images/yoq-fayl.png")).andExpect(status().isNotFound());
    }

    @Test
    void imageUploadRejectsNonImage() throws Exception {
        String admin = adminToken();
        long categoryId = createCategory(admin, "Telefonlar");
        long productId = read(adminSend(post("/api/admin/products"), admin, product(categoryId, "iPhone", 1L, 1)))
                .get("id").asLong();

        // Nomi va Content-Type rasmga o'xshaydi, lekin ichi matn — magic bytes tekshiruvi rad etadi.
        mvc.perform(multipart("/api/admin/products/" + productId + "/image")
                        .file(new MockMultipartFile("file", "rasm.jpg", "image/jpeg", "<?php echo 1; ?>".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("file"));

        String customer = customerToken();
        mvc.perform(multipart("/api/admin/products/" + productId + "/image")
                        .file(new MockMultipartFile("file", "rasm.png", "image/png", PNG))
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isForbidden());
    }

    private long createCategory(String admin, String name) throws Exception {
        return read(adminSend(post("/api/admin/categories"), admin, Map.of("name", name))
                .andExpect(status().isCreated()))
                .get("id").asLong();
    }

    private ResultActions adminSend(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
                                    String token, Object body) throws Exception {
        return mvc.perform(req.header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(toJson(body)));
    }

    private static Map<String, Object> withVersion(Map<String, Object> body, long version) {
        body.put("version", version);
        return body;
    }

    private static Map<String, Object> product(long categoryId, String name, long price, int stock) {
        Map<String, Object> body = new HashMap<>();
        body.put("categoryId", categoryId);
        body.put("name", name);
        body.put("price", price);
        body.put("stock", stock);
        return body;
    }
}
