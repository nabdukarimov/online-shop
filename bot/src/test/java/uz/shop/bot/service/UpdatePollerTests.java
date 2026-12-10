package uz.shop.bot.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.support.FakeServer;
import uz.shop.bot.support.FakeServer.Resp;
import uz.shop.bot.telegram.TelegramClient;

import static org.assertj.core.api.Assertions.assertThat;

class UpdatePollerTests {

    @Test
    void handlesPrivateMessagesAdvancesOffsetAndIgnoresGroups() {
        try (FakeServer backend = new FakeServer().handler(r -> Resp.ok("{\"fullName\":\"Ali\"}"));
             FakeServer tg = new FakeServer().handler(r -> r.path().endsWith("/getUpdates")
                     ? Resp.ok("""
                     {"ok":true,"result":[
                       {"update_id":10,"message":{"chat":{"id":42,"type":"private"},"text":"/start K7P2QX"}},
                       {"update_id":11,"message":{"chat":{"id":-5,"type":"group"},"text":"/start K7P2QX"}},
                       {"update_id":12,"edited_message":{}}]}""")
                     : Resp.ok("{\"ok\":true,\"result\":{}}"))) {
            TelegramClient client = new TelegramClient(RestClient.builder().baseUrl(tg.url()).build(), "1:abc");
            BackendClient bc = new BackendClient(RestClient.builder().baseUrl(backend.url()).build());
            UpdatePoller poller = new UpdatePoller(client, new LinkCommandHandler(bc, client));

            poller.pollOnce(0);
            assertThat(backend.requests).hasSize(1); // guruhdagi xabar e'tiborsiz
            poller.pollOnce(0);
            assertThat(tg.pathRequests("/bot1:abc/getUpdates").get(1).body()).contains("\"offset\":13");
        }
    }

    @Test
    void rateLimitedGetUpdatesUsesRetryAfterForPause() {
        try (FakeServer tg = new FakeServer().handler(r ->
                Resp.status(429, "{\"ok\":false,\"parameters\":{\"retry_after\":17}}"))) {
            TelegramClient client = new TelegramClient(RestClient.builder().baseUrl(tg.url()).build(), "1:abc");
            UpdatePoller poller = new UpdatePoller(client, null);

            var ex = org.junit.jupiter.api.Assertions.assertThrows(
                    uz.shop.bot.telegram.TelegramException.class, () -> poller.pollOnce(0));
            assertThat(UpdatePoller.pauseMillis(ex)).isEqualTo(17_000);
            assertThat(UpdatePoller.pauseMillis(new uz.shop.bot.telegram.TelegramException("x", false, 0)))
                    .isEqualTo(5_000);
            assertThat(UpdatePoller.pauseMillis(new uz.shop.bot.telegram.TelegramException("x", false, 99999)))
                    .isEqualTo(300_000);
        }
    }
}
