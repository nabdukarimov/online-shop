package uz.shop.order;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import uz.shop.support.IntegrationTest;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-4.4 (buyurtma berish), US-4.10 (qoldiq kamayadi), US-4.5 (tarix), IDOR. */
class OrderIntegrationTest extends IntegrationTest {

    @Test
    void placeOrderDecreasesStockClearsCartAndWritesEvent() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 12_500_000L, 5);
        long cover = createProduct("G'ilof", 50_000L, 10);
        putCart(token, phone, 2).andExpect(status().isOk());
        putCart(token, cover, 3).andExpect(status().isOk());

        placeOrder(token, ORDER_FORM)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.paymentMethod").value("CASH_ON_DELIVERY"))
                .andExpect(jsonPath("$.customerName").value("Ali Valiyev"))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].productId").value(phone))
                .andExpect(jsonPath("$.items[0].productName").value("iPhone 15"))
                .andExpect(jsonPath("$.items[0].unitPrice").value(12_500_000))
                .andExpect(jsonPath("$.items[0].lineTotal").value(25_000_000))
                .andExpect(jsonPath("$.totalAmount").value(25_150_000))
                .andExpect(jsonPath("$.createdAt").isString())
                .andExpect(jsonPath("$.customer").doesNotExist());

        assertThat(stockOf(phone)).isEqualTo(3);
        assertThat(stockOf(cover)).isEqualTo(7);
        mvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.items.length()").value(0));

        Map<String, Object> event = jdbc.queryForMap(
                "SELECT type, payload::text AS payload, delivered_at FROM notification_events");
        assertThat(event.get("type")).isEqualTo("NEW_ORDER");
        assertThat(event.get("delivered_at")).isNull();
        var payload = json.readTree((String) event.get("payload"));
        assertThat(payload.get("totalAmount").asLong()).isEqualTo(25_150_000L);
        assertThat(payload.get("address").asText()).isEqualTo(ORDER_FORM.get("address"));
        assertThat(payload.get("items").get(0).get("name").asText()).isEqualTo("iPhone 15");
        assertThat(payload.get("items").get(0).get("quantity").asInt()).isEqualTo(2);
    }

    /** Qoldiqdan ortiq: 409 va HECH NARSA o'zgarmaydi (birinchi mahsulot qoldig'i ham rollback bo'ladi). */
    @Test
    void orderAboveStockIsRejectedAndNothingChanges() throws Exception {
        String token = customerToken();
        long cover = createProduct("G'ilof", 50_000L, 10);
        long phone = createProduct("iPhone 15", 12_500_000L, 5);
        putCart(token, cover, 3).andExpect(status().isOk());
        putCart(token, phone, 4).andExpect(status().isOk());
        // Savatga qo'shilgandan keyin qoldiq kamaydi (boshqa xaridor sotib oldi).
        jdbc.update("UPDATE products SET stock = 2 WHERE id = ?", phone);

        placeOrder(token, ORDER_FORM)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.details[0].productId").value(phone))
                .andExpect(jsonPath("$.details[0].requested").value(4))
                .andExpect(jsonPath("$.details[0].available").value(2));

        assertThat(stockOf(cover)).isEqualTo(10);
        assertThat(stockOf(phone)).isEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM order_items", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification_events", Long.class)).isZero();
        mvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void inactiveProductInCartGivesProductUnavailable() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 5);
        putCart(token, phone, 1).andExpect(status().isOk());
        jdbc.update("UPDATE products SET active = false WHERE id = ?", phone);

        placeOrder(token, ORDER_FORM)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_UNAVAILABLE"))
                .andExpect(jsonPath("$.details[0].productId").value(phone));
        assertThat(stockOf(phone)).isEqualTo(5);
    }

    @Test
    void emptyCartIsRejected() throws Exception {
        String token = customerToken();
        placeOrder(token, ORDER_FORM)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("CART_EMPTY"));
    }

    @Test
    void namePhoneAndAddressAreRequired() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 5);
        putCart(token, phone, 1).andExpect(status().isOk());

        Map<String, Object> empty = new HashMap<>();
        placeOrder(token, empty)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[*].field", hasItems("customerName", "phone", "address")));

        Map<String, Object> bad = new HashMap<>(ORDER_FORM);
        bad.put("phone", "901234567");
        bad.put("address", "  ");
        bad.put("customerName", "A");
        placeOrder(token, bad)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[*].field", hasItems("customerName", "phone", "address")));

        assertThat(stockOf(phone)).isEqualTo(5);
        placeOrder("yaroqsiz-token", ORDER_FORM).andExpect(status().isUnauthorized());
    }

    /** Buyurtma version'ni oshiradi: admin buyurtmadan oldingi ma'lumot bilan qoldiqni ustidan yoza olmaydi. */
    @Test
    void orderBumpsProductVersionSoStaleAdminEditFails() throws Exception {
        String admin = adminToken();
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 5);
        orderProduct(token, phone, 2);

        Map<String, Object> edit = new HashMap<>();
        Long categoryId = jdbc.queryForObject("SELECT category_id FROM products WHERE id = ?", Long.class, phone);
        edit.put("categoryId", categoryId);
        edit.put("name", "iPhone 15");
        edit.put("price", 100);
        edit.put("stock", 5);
        edit.put("version", 0);
        mvc.perform(put("/api/admin/products/" + phone).header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(edit)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_MODIFIED"));
        assertThat(stockOf(phone)).isEqualTo(3);
    }

    @Test
    void historyIsNewestFirstAndOnlyOwnOrders() throws Exception {
        String ali = customerToken("+998901111111");
        String vali = customerToken("+998902222222");
        long phone = createProduct("iPhone 15", 100L, 10);

        long first = orderProduct(ali, phone, 1);
        long second = orderProduct(ali, phone, 3);
        long valis = orderProduct(vali, phone, 1);
        // Sana bo'yicha tartibni aniq tekshirish uchun birinchisini eskiroq qilamiz.
        jdbc.update("UPDATE orders SET created_at = created_at - interval '1 hour' WHERE id = ?", first);

        mvc.perform(get("/api/orders/my").header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].id").value(second))
                .andExpect(jsonPath("$.items[0].itemCount").value(3))
                .andExpect(jsonPath("$.items[0].status").value("NEW"))
                .andExpect(jsonPath("$.items[0].items").doesNotExist())
                .andExpect(jsonPath("$.items[1].id").value(first));

        mvc.perform(get("/api/orders/my/" + first).header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(1));

        // IDOR: Valining buyurtmasi Ali uchun "yo'q" bilan bir xil.
        mvc.perform(get("/api/orders/my/" + valis).header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/orders/my/999999").header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/my")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/orders/my").param("size", "51").header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(status().isBadRequest());
    }
}
