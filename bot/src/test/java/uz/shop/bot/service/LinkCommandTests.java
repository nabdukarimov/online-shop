package uz.shop.bot.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.support.FakeServer;
import uz.shop.bot.support.FakeServer.Resp;
import uz.shop.bot.telegram.TelegramClient;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class LinkCommandTests {

    FakeServer backendSrv;
    FakeServer tgSrv;
    AtomicReference<Resp> linkResp = new AtomicReference<>();
    LinkCommandHandler handler;

    @BeforeEach
    void setUp() {
        backendSrv = new FakeServer().handler(r -> linkResp.get());
        tgSrv = new FakeServer().handler(r -> Resp.ok("{\"ok\":true,\"result\":{}}"));
        handler = new LinkCommandHandler(
                new BackendClient(RestClient.builder().baseUrl(backendSrv.url()).build()),
                new TelegramClient(RestClient.builder().baseUrl(tgSrv.url()).build(), "1:abc"));
    }

    @AfterEach
    void tearDown() {
        backendSrv.close();
        tgSrv.close();
    }

    String lastReply() {
        return tgSrv.requests.get(tgSrv.requests.size() - 1).body();
    }

    @Test
    void startWithValidCodeLinks() {
        linkResp.set(Resp.ok("{\"fullName\":\"Ali Valiyev\"}"));
        handler.onMessage(42, "/start K7P2QX");
        assertThat(backendSrv.requests.get(0).path()).isEqualTo("/api/bot/telegram-link");
        assertThat(backendSrv.requests.get(0).body()).contains("\"code\":\"K7P2QX\"").contains("\"chatId\":42");
        assertThat(lastReply()).contains("\"chat_id\":\"42\"")
                .contains("Akkaunt bog'landi, Ali Valiyev. Endi buyurtma holati shu yerga keladi.");
    }

    @Test
    void linkCommandAndBotSuffixWork() {
        linkResp.set(Resp.ok("{\"fullName\":\"Vali\"}"));
        handler.onMessage(1, "/link ABC123");
        handler.onMessage(1, "/start@shop_bot ABC123");
        assertThat(backendSrv.requests).hasSize(2);
    }

    @Test
    void unknownCodeGives404Message() {
        linkResp.set(Resp.status(404, "{\"code\":\"NOT_FOUND\"}"));
        handler.onMessage(42, "/start BADBAD");
        assertThat(lastReply()).contains("Kod noto'g'ri yoki muddati o'tgan. Ilovadan yangi kod oling.");
    }

    @Test
    void tooManyAttemptsShowsMinutesFromRetryAfter() {
        linkResp.set(Resp.status(429, "{\"code\":\"TOO_MANY_REQUESTS\"}", Map.of("Retry-After", "840")));
        handler.onMessage(42, "/start BADBAD");
        assertThat(lastReply()).contains("Juda ko'p urinish. 14 daqiqadan keyin qayta urinib ko'ring.");
    }

    @Test
    void startWithoutCodeAndOtherTextGiveInstructionsWithoutBackendCall() {
        handler.onMessage(42, "/start");
        handler.onMessage(42, "salom");
        assertThat(backendSrv.requests).isEmpty();
        assertThat(tgSrv.requests).hasSize(2);
        assertThat(lastReply()).contains("Telegram'ni bog'lash");
    }

    @Test
    void garbageCodeIsNotSentToBackend() {
        handler.onMessage(42, "/start ../../etc");
        assertThat(backendSrv.requests).isEmpty();
        assertThat(lastReply()).contains("Kod noto'g'ri");
    }

    @Test
    void backendDownGivesFriendlyMessageAndDoesNotThrow() {
        backendSrv.close();
        handler.onMessage(42, "/start K7P2QX");
        assertThat(lastReply()).contains("vaqtincha ishlamayapti");
    }

    @Test
    void telegramSendFailureDoesNotThrow() {
        tgSrv.close();
        linkResp.set(Resp.ok("{\"fullName\":\"A\"}"));
        handler.onMessage(42, "/start K7P2QX");
    }
}
