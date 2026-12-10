package uz.shop.bot.config;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class BotPropertiesTest {

    private static final String TOKEN = "s".repeat(40);
    private static final BotProperties.Telegram TG = new BotProperties.Telegram("123:abc", "https://api.telegram.org");

    @Test
    void missingSecretsStopStartupWithClearMessage() {
        assertThatThrownBy(() -> new BotProperties("http://b", TOKEN, new BotProperties.Telegram("", "u"), "1", null))
                .hasMessageContaining("TELEGRAM_BOT_TOKEN");
        assertThatThrownBy(() -> new BotProperties("http://b", TOKEN, TG, "", null))
                .hasMessageContaining("ADMIN_CHAT_ID");
        assertThatThrownBy(() -> new BotProperties("http://b", "short", TG, "1", null))
                .hasMessageContaining("32");
    }

    @Test
    void adminChatIdMustBeNumber() {
        assertThatThrownBy(() -> new BotProperties("http://b", TOKEN, TG, "@admin", Duration.ofSeconds(2)))
                .hasMessageContaining("son");
    }
}
