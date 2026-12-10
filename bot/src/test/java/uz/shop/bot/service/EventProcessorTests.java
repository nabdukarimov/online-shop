package uz.shop.bot.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.support.FakeServer;
import uz.shop.bot.support.FakeServer.Resp;
import uz.shop.bot.telegram.TelegramClient;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class EventProcessorTests {

    private static final String TOKEN = "123456:SECRET-token_abc";
    private static final String NEW_ORDER = """
            {"id":501,"type":"NEW_ORDER","createdAt":"2026-12-10T09:30:00Z","payload":{
              "orderId":1024,"customerName":"Ali Valiyev","phone":"+998901234567",
              "address":"Toshkent","totalAmount":25000000,
              "items":[{"name":"iPhone 15","quantity":2,"unitPrice":12500000}]}}""";
    private static final String STATUS = """
            {"id":502,"type":"ORDER_STATUS_CHANGED","createdAt":"2026-12-10T10:05:00Z",
             "payload":{"orderId":1024,"status":"CONFIRMED","telegramChatId":123456789}}""";

    FakeServer backendSrv;
    FakeServer tgSrv;
    AtomicReference<String> events = new AtomicReference<>("[]");
    AtomicReference<Resp> tgResponse = new AtomicReference<>(Resp.ok("{\"ok\":true,\"result\":{}}"));

    @BeforeEach
    void setUp() {
        backendSrv = new FakeServer().handler(r -> {
            if (r.path().equals("/api/bot/events")) {
                return Resp.ok(events.get());
            }
            return Resp.status(204, "");
        });
        tgSrv = new FakeServer().handler(r -> tgResponse.get());
    }

    @AfterEach
    void tearDown() {
        backendSrv.close();
        tgSrv.close();
    }

    EventProcessor processor(String adminChat) {
        BackendClient backend = new BackendClient(RestClient.builder().baseUrl(backendSrv.url())
                .defaultHeader("X-Bot-Token", "svc").build());
        TelegramClient tg = new TelegramClient(RestClient.builder().baseUrl(tgSrv.url()).build(), TOKEN);
        return new EventProcessor(backend, tg, adminChat, Clock.systemUTC());
    }

    List<String> acks() {
        return backendSrv.pathRequests("/api/bot/events/").stream().map(FakeServer.Req::path).toList();
    }

    @Test
    void newOrderGoesToAdminAndStatusToCustomer_thenAcked_inIdOrder() {
        events.set("[" + STATUS + "," + NEW_ORDER + "]"); // ataylab tartibsiz
        processor("999").processBatch();

        List<FakeServer.Req> sends = tgSrv.pathRequests("/bot" + TOKEN + "/sendMessage");
        assertThat(sends).hasSize(2);
        assertThat(sends.get(0).body()).contains("\"chat_id\":\"999\"").contains("Yangi buyurtma #1024")
                .contains("25 000 000 so'm").contains("+998901234567");
        assertThat(sends.get(1).body()).contains("\"chat_id\":\"123456789\"").contains("Tasdiqlandi");
        assertThat(acks()).containsExactly("/api/bot/events/501/ack", "/api/bot/events/502/ack");
        assertThat(backendSrv.requests.get(0).headers()).containsEntry("x-bot-token", "svc");
    }

    @Test
    void noAckWhenTelegramTemporarilyFails_andRetriedNextCycle() {
        events.set("[" + NEW_ORDER + "]");
        EventProcessor p = processor("999");

        tgResponse.set(Resp.status(500, "{\"ok\":false}"));
        p.processBatch();
        assertThat(acks()).isEmpty();

        tgResponse.set(Resp.ok("{\"ok\":true,\"result\":{}}"));
        p.processBatch();
        assertThat(tgSrv.pathRequests("/bot")).hasSize(2); // 1-urinish xato, 2-urinish muvaffaqiyat
        assertThat(acks()).containsExactly("/api/bot/events/501/ack");
    }

    @Test
    void temporaryFailureStopsCycleToPreserveOrder() {
        events.set("[" + NEW_ORDER + "," + STATUS + "]");
        tgResponse.set(Resp.status(502, ""));
        processor("999").processBatch();
        assertThat(tgSrv.requests).hasSize(1);
        assertThat(acks()).isEmpty();
    }

    @Test
    void permanentTelegramErrorIsAckedAndDoesNotBlockQueue() {
        events.set("[" + STATUS + ",{\"id\":503,\"type\":\"ORDER_STATUS_CHANGED\",\"payload\":"
                + "{\"orderId\":9,\"status\":\"NEW\",\"telegramChatId\":5}}]");
        List<Resp> script = new ArrayList<>(List.of(
                Resp.status(403, "{\"ok\":false,\"description\":\"Forbidden: bot was blocked by the user\"}"),
                Resp.ok("{\"ok\":true,\"result\":{}}")));
        tgSrv.handler(r -> script.remove(0));
        processor("999").processBatch();

        assertThat(tgSrv.requests).hasSize(2);
        assertThat(acks()).containsExactly("/api/bot/events/502/ack", "/api/bot/events/503/ack");
    }

    @Test
    void adminChat403IsNotAckedAndRetriedNextCycle_andDeliveredOnceChatIsFixed() {
        events.set("[" + NEW_ORDER + "," + STATUS + "]");
        tgResponse.set(Resp.status(403, "{\"ok\":false,\"description\":\"Forbidden: bot can't initiate conversation\"}"));
        EventProcessor p = processor("999");

        p.processBatch();
        assertThat(acks()).isEmpty();
        assertThat(tgSrv.requests).hasSize(1); // sikl to'xtadi, STATUS ham urinilmadi

        p.processBatch(); // keyingi siklda qayta urinish
        assertThat(tgSrv.requests).hasSize(2);
        assertThat(acks()).isEmpty();

        tgResponse.set(Resp.ok("{\"ok\":true,\"result\":{}}")); // admin /start bosdi
        p.processBatch();
        assertThat(acks()).containsExactly("/api/bot/events/501/ack", "/api/bot/events/502/ack");
    }

    @Test
    void adminChat400IsAlsoNotAcked() {
        events.set("[" + NEW_ORDER + "]");
        tgResponse.set(Resp.status(400, "{\"ok\":false,\"description\":\"Bad Request: chat not found\"}"));
        processor("999").processBatch();
        assertThat(acks()).isEmpty();
    }

    @Test
    void customerChat403IsAcked() {
        events.set("[" + STATUS + "]");
        tgResponse.set(Resp.status(403, "{\"ok\":false,\"description\":\"Forbidden: bot was blocked by the user\"}"));
        processor("999").processBatch();
        assertThat(acks()).containsExactly("/api/bot/events/502/ack");
    }

    @Test
    void anyRuntimeExceptionWhileFormattingIsAckedAndDoesNotBlockQueue() {
        // items — massiv emas, "name" yo'q, summa matn: formatlashda IllegalArgument bo'lmagan xato chiqishi mumkin
        events.set("[{\"id\":1,\"type\":\"NEW_ORDER\",\"payload\":\"bu-obyekt-emas\"},"
                + "{\"id\":2,\"type\":\"ORDER_STATUS_CHANGED\",\"payload\":{\"telegramChatId\":{\"x\":1},\"status\":[1]}},"
                + STATUS + "]");
        processor("999").processBatch();
        assertThat(acks()).containsExactly("/api/bot/events/1/ack", "/api/bot/events/2/ack",
                "/api/bot/events/502/ack");
    }

    @Test
    void unknownTypeAndMalformedPayloadAreAcked() {
        events.set("[{\"id\":1,\"type\":\"SOMETHING\",\"payload\":{}},"
                + "{\"id\":2,\"type\":\"ORDER_STATUS_CHANGED\",\"payload\":{\"orderId\":3}}]");
        processor("999").processBatch();
        assertThat(tgSrv.requests).isEmpty();
        assertThat(acks()).containsExactly("/api/bot/events/1/ack", "/api/bot/events/2/ack");
    }

    @Test
    void backendDownDoesNotThrow() {
        backendSrv.close();
        processor("999").processBatch();
        processor("999").poll();
        assertThat(tgSrv.requests).isEmpty();
    }

    @Test
    void backend500DoesNotThrow() {
        backendSrv.handler(r -> Resp.status(500, "{}"));
        processor("999").processBatch();
        assertThat(tgSrv.requests).isEmpty();
    }

    @Test
    void ackFailureStopsCycleAndEventIsResentLater() {
        events.set("[" + NEW_ORDER + "]");
        backendSrv.handler(r -> r.path().equals("/api/bot/events") ? Resp.ok(events.get()) : Resp.status(503, ""));
        EventProcessor p = processor("999");
        p.processBatch();
        p.processBatch();
        assertThat(tgSrv.requests).hasSize(2); // kamida bir marta
    }

    @Test
    void tooManyRequestsPausesFurtherCycles() {
        events.set("[" + NEW_ORDER + "]");
        tgResponse.set(Resp.status(429, "{\"ok\":false,\"parameters\":{\"retry_after\":30}}"));
        EventProcessor p = processor("999");
        p.processBatch();
        p.processBatch(); // pauza: Telegram'ga qayta urilmaydi
        assertThat(tgSrv.requests).hasSize(1);
    }

    @Test
    void tokenNeverLeaksIntoExceptionMessages() {
        TelegramClient tg = new TelegramClient(RestClient.builder().baseUrl("http://127.0.0.1:1").build(), TOKEN);
        try {
            tg.sendMessage("1", "x");
        } catch (RuntimeException e) {
            assertThat(e.getMessage()).doesNotContain("SECRET");
            assertThat(e.getCause()).isNull();
        }
    }
}
