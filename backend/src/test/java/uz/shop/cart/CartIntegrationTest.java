package uz.shop.cart;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import uz.shop.support.IntegrationTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** US-4.3: savatga qo'shish, miqdorni o'zgartirish, jami summa. */
class CartIntegrationTest extends IntegrationTest {

    @Test
    void addSetQuantityRemoveAndTotal() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 12_500_000L, 5);
        long cover = createProduct("G'ilof", 50_000L, 10);

        mvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalAmount").value(0));

        putCart(token, phone, 2).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].productId").value(phone))
                .andExpect(jsonPath("$.items[0].name").value("iPhone 15"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].stock").value(5))
                .andExpect(jsonPath("$.items[0].available").value(true))
                .andExpect(jsonPath("$.items[0].lineTotal").value(25_000_000))
                .andExpect(jsonPath("$.totalAmount").value(25_000_000));

        putCart(token, cover, 3).andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totalAmount").value(25_150_000));

        // Miqdor qo'shilmaydi, o'rnatiladi (− tugmasi).
        putCart(token, phone, 1).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(1))
                .andExpect(jsonPath("$.totalAmount").value(12_650_000));

        mvc.perform(delete("/api/cart/items/" + cover).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.totalAmount").value(12_500_000));
        // Takroriy o'chirish xato emas.
        mvc.perform(delete("/api/cart/items/" + cover).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());

        // Savatga qo'shish qoldiqni band qilmaydi.
        org.assertj.core.api.Assertions.assertThat(stockOf(phone)).isEqualTo(5);
    }

    @Test
    void quantityAboveStockIsRejected() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 2);

        putCart(token, phone, 3).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.details[0].productId").value(phone))
                .andExpect(jsonPath("$.details[0].requested").value(3))
                .andExpect(jsonPath("$.details[0].available").value(2));
        putCart(token, phone, 0).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details[0].field").value("quantity"));
    }

    @Test
    void inactiveOrMissingProductIsNotFound() throws Exception {
        String token = customerToken();
        long hidden = createProduct("Eski model", 100L, 5);
        jdbc.update("UPDATE products SET active = false WHERE id = ?", hidden);

        putCart(token, hidden, 1).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        putCart(token, 999_999L, 1).andExpect(status().isNotFound());
    }

    @Test
    void cartIsPerUserAndRequiresToken() throws Exception {
        String ali = customerToken("+998901111111");
        String vali = customerToken("+998902222222");
        long phone = createProduct("iPhone 15", 100L, 5);
        putCart(ali, phone, 2).andExpect(status().isOk());

        mvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(vali)))
                .andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/cart")).andExpect(status().isUnauthorized());
    }

    @Test
    void deactivatedProductStaysInCartAsUnavailable() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 100L, 5);
        putCart(token, phone, 2).andExpect(status().isOk());
        jdbc.update("UPDATE products SET active = false WHERE id = ?", phone);

        mvc.perform(get("/api/cart").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.items[0].available").value(false));
    }
}
