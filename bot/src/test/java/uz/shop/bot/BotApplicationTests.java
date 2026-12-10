package uz.shop.bot;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import uz.shop.bot.service.EventProcessor;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "bot.service-token=0123456789abcdef0123456789abcdef",
        "bot.telegram-token="
})
class BotApplicationTests {

    @Autowired
    ApplicationContext ctx;

    @Test
    void contextLoadsAndTelegramPartIsOffWithoutToken() {
        assertThat(ctx.getBeanNamesForType(EventProcessor.class)).isEmpty();
    }

    @Test
    void contextFailsWhenTelegramTokenSetButAdminChatMissing() {
        var app = new org.springframework.boot.builder.SpringApplicationBuilder(BotApplication.class)
                .web(org.springframework.boot.WebApplicationType.NONE);
        org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> app.run(
                "--bot.service-token=0123456789abcdef0123456789abcdef",
                "--bot.telegram-token=123:abc",
                "--bot.admin-chat-id=",
                "--spring.main.register-shutdown-hook=false"));
    }
}
