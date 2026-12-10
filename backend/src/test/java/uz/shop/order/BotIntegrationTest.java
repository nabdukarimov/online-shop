package uz.shop.order;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import uz.shop.support.IntegrationTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bot endpointlari: X-Bot-Token, hodisalar (outbox) va Telegram bog'lash (US-4.6, US-4.7). */
class BotIntegrationTest extends IntegrationTest {

    @Test
    void botEndpointsRequireBotTokenAndRejectJwt() throws Exception {
        String admin = adminToken();

        mvc.perform(get("/api/bot/events")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/bot/events").header("X-Bot-Token", "noto'g'ri")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/bot/events").header("X-Bot-Token", BOT_TOKEN + "x"))
                .andExpect(status().isUnauthorized());
        // Admin JWT ham bot yo'llarida ishlamaydi.
        mvc.perform(get("/api/bot/events").header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/bot/telegram-link").header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(toJson(Map.of("code", "AAAAAA", "chatId", 1))))
                .andExpect(status().isUnauthorized());
        // Bot tokeni boshqa yo'llarda hech narsa bermaydi.
        mvc.perform(get("/api/me").header("X-Bot-Token", BOT_TOKEN)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/orders").header("X-Bot-Token", BOT_TOKEN)).andExpect(status().isUnauthorized());

        bot(get("/api/bot/events")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        bot(get("/api/bot/events").param("limit", "0")).andExpect(status().isBadRequest());
        bot(get("/api/bot/events").param("limit", "101")).andExpect(status().isBadRequest());
    }

    @Test
    void eventsAreReturnedInOrderAndDisappearAfterAck() throws Exception {
        String token = customerToken();
        long phone = createProduct("iPhone 15", 12_500_000L, 10);
        long first = orderProduct(token, phone, 2);
        long second = orderProduct(token, phone, 1);

        JsonNode events = read(bot(get("/api/bot/events")).andExpect(status().isOk()));
        assertThat(events).hasSize(2);
        assertThat(events.get(0).get("id").asLong()).isLessThan(events.get(1).get("id").asLong());
        JsonNode e = events.get(0);
        assertThat(e.get("type").asText()).isEqualTo("NEW_ORDER");
        assertThat(e.get("createdAt").asText()).isNotBlank();
        assertThat(e.get("payload").get("orderId").asLong()).isEqualTo(first);
        assertThat(e.get("payload").get("customerName").asText()).isEqualTo("Ali Valiyev");
        assertThat(e.get("payload").get("phone").asText()).isEqualTo(ORDER_FORM.get("phone"));
        assertThat(e.get("payload").get("totalAmount").asLong()).isEqualTo(25_000_000L);
        assertThat(e.get("payload").get("items").get(0).get("unitPrice").asLong()).isEqualTo(12_500_000L);

        bot(get("/api/bot/events").param("limit", "1"))
                .andExpect(jsonPath("$.length()").value(1));

        long firstEventId = e.get("id").asLong();
        bot(post("/api/bot/events/" + firstEventId + "/ack")).andExpect(status().isNoContent());
        // Takroriy ack xato emas.
        bot(post("/api/bot/events/" + firstEventId + "/ack")).andExpect(status().isNoContent());
        bot(post("/api/bot/events/999999/ack")).andExpect(status().isNotFound());

        JsonNode left = read(bot(get("/api/bot/events")));
        assertThat(left).hasSize(1);
        assertThat(left.get(0).get("payload").get("orderId").asLong()).isEqualTo(second);
    }

    @Test
    void telegramLinkFlow() throws Exception {
        String admin = adminToken();
        String token = customerToken();

        JsonNode link = read(mvc.perform(post("/api/me/telegram-link").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk()));
        String code = link.get("code").asText();
        assertThat(code).matches("^[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{6}$");
        assertThat(link.get("deepLink").asText()).isEqualTo("https://t.me/onlineshop_test_bot?start=" + code);
        assertThat(link.get("expiresAt").asText()).isNotBlank();

        // Yangi kod so'ralsa, eskisi bekor bo'ladi.
        String newCode = read(mvc.perform(post("/api/me/telegram-link").header(HttpHeaders.AUTHORIZATION, bearer(token))))
                .get("code").asText();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM telegram_link_codes", Long.class)).isEqualTo(1);
        if (!newCode.equals(code)) {
            botLink(code, 555L).andExpect(status().isNotFound());
        }

        botLink(newCode.toLowerCase(), 555L).andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Ali Valiyev"));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.telegramLinked").value(true));
        // Kod bir martalik.
        botLink(newCode, 555L).andExpect(status().isNotFound());

        // Bog'langandan keyin holat o'zgarsa — xaridorga hodisa yoziladi.
        long phone = createProduct("iPhone", 1L, 5);
        long orderId = orderProduct(token, phone, 1);
        changeStatus(admin, orderId, "CONFIRMED").andExpect(status().isOk());
        assertThat(countEvents("ORDER_STATUS_CHANGED")).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT (payload->>'telegramChatId')::bigint FROM notification_events WHERE type = 'ORDER_STATUS_CHANGED'",
                Long.class)).isEqualTo(555L);
    }

    @Test
    void expiredOrUnknownCodeIsNotFound() throws Exception {
        customerToken();
        long userId = userIdByPhone(CUSTOMER_PHONE);
        jdbc.update("INSERT INTO telegram_link_codes (code, user_id, expires_at) VALUES ('OLDKOD', ?, now() - interval '1 second')",
                userId);

        botLink("OLDKOD", 1L).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        botLink("YOQKOD", 1L).andExpect(status().isNotFound());
        botLink("", 1L).andExpect(status().isBadRequest());
        assertThat(userRepository.findById(userId).orElseThrow().getTelegramChatId()).isNull();
    }

    @Test
    void sameChatMovesToTheLatestAccount() throws Exception {
        String ali = customerToken("+998901111111");
        String vali = customerToken("+998902222222");
        botLink(code(ali), 999L).andExpect(status().isOk());
        botLink(code(vali), 999L).andExpect(status().isOk());

        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(ali)))
                .andExpect(jsonPath("$.telegramLinked").value(false));
        mvc.perform(get("/api/me").header(HttpHeaders.AUTHORIZATION, bearer(vali)))
                .andExpect(jsonPath("$.telegramLinked").value(true));
    }

    @Test
    void fiveWrongCodesLockTheChatEvenForTheCorrectCode() throws Exception {
        String token = customerToken();
        String code = code(token);
        for (int i = 0; i < 5; i++) {
            botLink("XATO0" + i, 777L).andExpect(status().isNotFound());
        }
        botLink(code, 777L)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
        assertThat(userRepository.findById(userIdByPhone(CUSTOMER_PHONE)).orElseThrow().getTelegramChatId()).isNull();

        // Boshqa chat ta'sirlanmaydi — o'sha kod u yerda ishlaydi.
        botLink(code, 888L).andExpect(status().isOk());
        assertThat(userRepository.findById(userIdByPhone(CUSTOMER_PHONE)).orElseThrow().getTelegramChatId())
                .isEqualTo(888L);
    }

    @Test
    void successfulLinkResetsTheCounter() throws Exception {
        String token = customerToken();
        for (int i = 0; i < 4; i++) {
            botLink("XATO0" + i, 777L).andExpect(status().isNotFound());
        }
        botLink(code(token), 777L).andExpect(status().isOk());
        // Hisob nollangan: yana 4 ta xato ham, keyingi to'g'ri kod ham o'tadi (nollanmasa 6-urinish 429 bo'lardi).
        for (int i = 0; i < 4; i++) {
            botLink("XATO1" + i, 777L).andExpect(status().isNotFound());
        }
        botLink(code(token), 777L).andExpect(status().isOk());
    }

    private String code(String token) throws Exception {
        return read(mvc.perform(post("/api/me/telegram-link").header(HttpHeaders.AUTHORIZATION, bearer(token))))
                .get("code").asText();
    }

    private ResultActions botLink(String code, long chatId) throws Exception {
        return bot(post("/api/bot/telegram-link").contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("code", code, "chatId", chatId))));
    }

    private ResultActions bot(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mvc.perform(request.header("X-Bot-Token", BOT_TOKEN));
    }
}
