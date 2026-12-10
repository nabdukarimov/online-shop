package uz.shop.bot.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import uz.shop.bot.TestProps;

class TelegramClientTest {

    private static final String BASE = "https://api.telegram.org/bot" + TestProps.TELEGRAM_TOKEN;
    private MockRestServiceServer server;
    private TelegramClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TelegramClient(builder, TestProps.props());
    }

    @Test
    void sendMessageUsesPlainText() {
        server.expect(requestTo(BASE + "/sendMessage"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"chat_id\": 42, \"text\": \"<b>salom</b>\"}", true))
                .andRespond(withSuccess("{\"ok\": true}", MediaType.APPLICATION_JSON));

        client.sendMessage(42, "<b>salom</b>");
        server.verify();
    }

    @Test
    void blockedByUserIsPermanentAndMessageHasNoToken() {
        server.expect(requestTo(BASE + "/sendMessage")).andRespond(withStatus(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"ok\": false, \"error_code\": 403, \"description\": \"Forbidden: bot was blocked by the user\"}"));

        TelegramException e = catchThrowableOfType(TelegramException.class, () -> client.sendMessage(42, "x"));

        assertThat(e.isPermanent()).isTrue();
        assertThat(e.getMessage()).contains("403").contains("blocked").doesNotContain("SECRET");
        assertThat(e.getCause()).isNull();
    }

    @Test
    void rateLimitAndNetworkErrorsAreTemporaryAndHaveNoToken() {
        server.expect(requestTo(BASE + "/sendMessage")).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        server.expect(requestTo(BASE + "/sendMessage")).andRespond(request -> {
            throw new IOException("Connection refused: " + request.getURI());
        });

        TelegramException limited = catchThrowableOfType(TelegramException.class, () -> client.sendMessage(42, "x"));
        TelegramException network = catchThrowableOfType(TelegramException.class, () -> client.sendMessage(42, "x"));

        assertThat(limited.isPermanent()).isFalse();
        assertThat(network.isPermanent()).isFalse();
        assertThat(network.getMessage()).doesNotContain("SECRET");
        assertThat(network.getCause()).isNull();
    }

    @Test
    void getUpdatesParsesMessages() {
        server.expect(requestTo(BASE + "/getUpdates?offset=10&timeout=25&allowed_updates=%5B%22message%22%5D"))
                .andRespond(withSuccess("""
                        {"ok": true, "result": [
                          {"update_id": 10, "message": {"chat": {"id": 42, "type": "private"}, "text": "/start K7P2QX"}},
                          {"update_id": 11, "edited_message": {}}
                        ]}""", MediaType.APPLICATION_JSON));

        var updates = client.getUpdates(10, 25);

        assertThat(updates).containsExactly(
                new TelegramUpdate(10, 42L, "private", "/start K7P2QX"),
                new TelegramUpdate(11, null, null, null));
    }
}
