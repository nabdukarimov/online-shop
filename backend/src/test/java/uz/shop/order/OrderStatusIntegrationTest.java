package uz.shop.order;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import uz.shop.support.IntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-4.8 (holat o'tishlari), US-4.10 (bekor qilinganda qoldiq qaytadi), admin CRM. */
class OrderStatusIntegrationTest extends IntegrationTest {

    @Test
    void fullHappyPath() throws Exception {
        String admin = adminToken();
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 5);
        long orderId = orderProduct(token, phone, 2);

        for (String next : List.of("CONFIRMED", "DELIVERING", "DELIVERED")) {
            changeStatus(admin, orderId, next).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value(next))
                    .andExpect(jsonPath("$.customer.phone").value(CUSTOMER_PHONE));
        }
        // Xaridor ham yangi holatni ko'radi (US-4.5); yetkazilganda qoldiq qaytmaydi.
        mvc.perform(get("/api/orders/my/" + orderId).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.status").value("DELIVERED"));
        assertThat(stockOf(phone)).isEqualTo(3);
    }

    @Test
    void invalidTransitionsAreRejected() throws Exception {
        String admin = adminToken();
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 10);

        long fresh = orderProduct(token, phone, 1);
        // Qadam o'tkazib bo'lmaydi.
        changeStatus(admin, fresh, "DELIVERED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.details.from").value("NEW"))
                .andExpect(jsonPath("$.details.to").value("DELIVERED"))
                .andExpect(jsonPath("$.details.allowed[0]").value("CONFIRMED"))
                .andExpect(jsonPath("$.details.allowed[1]").value("CANCELLED"));
        changeStatus(admin, fresh, "DELIVERING").andExpect(status().isConflict());
        changeStatus(admin, fresh, "NEW").andExpect(status().isConflict());

        // Yetkazilganni bekor qilib bo'lmaydi (US-4.8).
        long delivered = orderProduct(token, phone, 1);
        changeStatus(admin, delivered, "CONFIRMED").andExpect(status().isOk());
        changeStatus(admin, delivered, "DELIVERING").andExpect(status().isOk());
        changeStatus(admin, delivered, "DELIVERED").andExpect(status().isOk());
        changeStatus(admin, delivered, "CANCELLED").andExpect(status().isConflict())
                .andExpect(jsonPath("$.details.allowed.length()").value(0));
        changeStatus(admin, delivered, "DELIVERING").andExpect(status().isConflict());

        // Bekor qilingan — oxirgi holat.
        long cancelled = orderProduct(token, phone, 1);
        changeStatus(admin, cancelled, "CANCELLED").andExpect(status().isOk());
        changeStatus(admin, cancelled, "NEW").andExpect(status().isConflict());
        changeStatus(admin, cancelled, "CONFIRMED").andExpect(status().isConflict());
        changeStatus(admin, cancelled, "CANCELLED").andExpect(status().isConflict());

        changeStatus(admin, fresh, "LOST").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        changeStatus(admin, 999_999L, "CONFIRMED").andExpect(status().isNotFound());
        // Holatni faqat admin o'zgartiradi.
        changeStatus(token, fresh, "CONFIRMED").andExpect(status().isForbidden());
    }

    @Test
    void cancellingReturnsStockFromEveryCancellableState() throws Exception {
        String admin = adminToken();
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 10);
        long cover = createProduct("G'ilof", 10L, 10);

        putCart(token, phone, 2).andExpect(status().isOk());
        putCart(token, cover, 4).andExpect(status().isOk());
        long fromNew = read(placeOrder(token, ORDER_FORM)).get("id").asLong();
        assertThat(stockOf(phone)).isEqualTo(8);
        assertThat(stockOf(cover)).isEqualTo(6);
        changeStatus(admin, fromNew, "CANCELLED").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertThat(stockOf(phone)).isEqualTo(10);
        assertThat(stockOf(cover)).isEqualTo(10);

        long fromDelivering = orderProduct(token, phone, 3);
        changeStatus(admin, fromDelivering, "CONFIRMED").andExpect(status().isOk());
        changeStatus(admin, fromDelivering, "DELIVERING").andExpect(status().isOk());
        assertThat(stockOf(phone)).isEqualTo(7);
        changeStatus(admin, fromDelivering, "CANCELLED").andExpect(status().isOk());
        assertThat(stockOf(phone)).isEqualTo(10);

        // O'chirilgan (active=false) mahsulotga ham qoldiq qaytadi.
        long hiddenLater = orderProduct(token, phone, 1);
        jdbc.update("UPDATE products SET active = false WHERE id = ?", phone);
        changeStatus(admin, hiddenLater, "CANCELLED").andExpect(status().isOk());
        assertThat(stockOf(phone)).isEqualTo(10);
    }

    @Test
    void statusEventOnlyForTelegramLinkedCustomer() throws Exception {
        String admin = adminToken();
        String linked = customerToken("+998901111111");
        String notLinked = customerToken("+998902222222");
        jdbc.update("UPDATE users SET telegram_chat_id = 777 WHERE phone = '+998901111111'");
        long phone = createProduct("iPhone 15", 100L, 10);

        long linkedOrder = orderProduct(linked, phone, 1);
        long otherOrder = orderProduct(notLinked, phone, 1);
        changeStatus(admin, linkedOrder, "CONFIRMED").andExpect(status().isOk());
        changeStatus(admin, otherOrder, "CONFIRMED").andExpect(status().isOk());
        changeStatus(admin, otherOrder, "CANCELLED").andExpect(status().isOk());
        // Noto'g'ri o'tish hodisa yozmaydi.
        changeStatus(admin, linkedOrder, "DELIVERED").andExpect(status().isConflict());

        assertThat(countEvents("NEW_ORDER")).isEqualTo(2);
        assertThat(countEvents("ORDER_STATUS_CHANGED")).isEqualTo(1);
        var payload = json.readTree(jdbc.queryForObject(
                "SELECT payload::text FROM notification_events WHERE type = 'ORDER_STATUS_CHANGED'", String.class));
        assertThat(payload.get("orderId").asLong()).isEqualTo(linkedOrder);
        assertThat(payload.get("status").asText()).isEqualTo("CONFIRMED");
        assertThat(payload.get("telegramChatId").asLong()).isEqualTo(777L);
    }

    @Test
    void adminCrmListFilterAndDetails() throws Exception {
        String admin = adminToken();
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 10);
        long a = orderProduct(token, phone, 1);
        long b = orderProduct(token, phone, 2);
        changeStatus(admin, a, "CONFIRMED").andExpect(status().isOk());

        mvc.perform(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].id").value(b));
        mvc.perform(get("/api/admin/orders").param("status", "NEW").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(b))
                .andExpect(jsonPath("$.items[0].itemCount").value(2));
        mvc.perform(get("/api/admin/orders").param("status", "CONFIRMED")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(a));
        mvc.perform(get("/api/admin/orders").param("status", "XATO").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/admin/orders/" + a).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.id").value(userIdByPhone(CUSTOMER_PHONE)))
                .andExpect(jsonPath("$.customer.fullName").value("Ali Valiyev"))
                .andExpect(jsonPath("$.items[0].productName").value("iPhone 15"));
        mvc.perform(get("/api/admin/orders/999999").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isNotFound());

        // Faqat ADMIN.
        mvc.perform(get("/api/admin/orders").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/orders/" + a).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/orders")).andExpect(status().isUnauthorized());
    }
}
