package uz.shop.bot.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import uz.shop.bot.TestProps;

class BackendClientTest {

    private MockRestServiceServer server;
    private BackendClient client;

    @BeforeEach
    void setUp() {
        ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule());
        RestClient.Builder builder = RestClient.builder()
                .messageConverters(c -> c.addFirst(new MappingJackson2HttpMessageConverter(json)));
        server = MockRestServiceServer.bindTo(builder).build();
        client = new BackendClient(builder, TestProps.props());
    }

    @Test
    void fetchEventsSendsBotTokenAndParsesContract() {
        server.expect(requestTo("http://backend:8080/api/bot/events?limit=50"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("X-Bot-Token", TestProps.SERVICE_TOKEN))
                .andRespond(withSuccess("""
                        [{"id": 501, "type": "NEW_ORDER", "createdAt": "2026-12-10T09:30:00Z",
                          "payload": {"orderId": 1024, "totalAmount": 25000000}}]""", MediaType.APPLICATION_JSON));

        List<BotEvent> events = client.fetchEvents(50);

        assertThat(events).hasSize(1);
        assertThat(events.get(0).id()).isEqualTo(501);
        assertThat(events.get(0).type()).isEqualTo("NEW_ORDER");
        assertThat(events.get(0).payload().get("orderId").asLong()).isEqualTo(1024);
        server.verify();
    }

    @Test
    void wrongBotTokenGivesClearMessage() {
        server.expect(requestTo("http://backend:8080/api/bot/events?limit=50"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.fetchEvents(50))
                .isInstanceOf(BackendException.class)
                .hasMessageContaining("BOT_SERVICE_TOKEN");
    }

    @Test
    void ackPostsAndTreats404AsAlreadyDone() {
        server.expect(requestTo("http://backend:8080/api/bot/events/7/ack"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));
        server.expect(requestTo("http://backend:8080/api/bot/events/8/ack"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        client.ack(7);
        client.ack(8);
        server.verify();
    }

    @Test
    void linkTelegramMapsResponses() {
        server.expect(requestTo("http://backend:8080/api/bot/telegram-link"))
                .andExpect(content().json("{\"code\": \"K7P2QX\", \"chatId\": 42}"))
                .andRespond(withSuccess("{\"fullName\": \"Ali Valiyev\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("http://backend:8080/api/bot/telegram-link"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        HttpHeaders retry = new HttpHeaders();
        retry.set(HttpHeaders.RETRY_AFTER, "600");
        server.expect(requestTo("http://backend:8080/api/bot/telegram-link"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).headers(retry));

        assertThat(client.linkTelegram("K7P2QX", 42)).isEqualTo(new LinkResult.Linked("Ali Valiyev"));
        assertThat(client.linkTelegram("BAD", 42)).isInstanceOf(LinkResult.InvalidCode.class);
        assertThat(client.linkTelegram("BAD", 42)).isEqualTo(new LinkResult.TooManyAttempts(600));
    }
}
