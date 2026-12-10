package uz.shop.bot;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import uz.shop.bot.link.UpdateListener;
import uz.shop.bot.notify.EventDispatcher;

/**
 * Spring konteksti to'liq yig'iladi (bean'lar, konstruktorlar, sozlamalar) — unit testlar buni tekshirmaydi.
 * Tashqi manzillar ataylab ishlamaydigan port: test internetga chiqmaydi.
 */
@SpringBootTest(properties = {
        "app.backend-url=http://127.0.0.1:9",
        "app.service-token=ssssssssssssssssssssssssssssssssssssssss",
        "app.telegram.token=123:test",
        "app.telegram.api-url=http://127.0.0.1:9",
        "app.admin-chat-id=111",
        "app.poll-interval=PT1H"
})
class BotApplicationContextTest {

    @Autowired
    EventDispatcher dispatcher;

    @Autowired
    UpdateListener listener;

    @Test
    void contextStarts() {
        assertThat(dispatcher).isNotNull();
        assertThat(listener.isRunning()).isTrue();
    }
}
