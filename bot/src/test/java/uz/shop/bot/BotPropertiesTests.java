package uz.shop.bot;

import org.junit.jupiter.api.Test;
import uz.shop.bot.config.BotProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BotPropertiesTests {

    @Test
    void shortServiceTokenIsRejected() {
        assertThatThrownBy(() -> new BotProperties("http://b", "short", "t", null, "u", "1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageNotContaining("short");
    }

    @Test
    void defaultsTelegramApiUrl() {
        var p = new BotProperties("http://b", "x".repeat(32), "", null, "", "");
        assertThat(p.telegramApiUrl()).isEqualTo("https://api.telegram.org");
        assertThat(p.telegramEnabled()).isFalse();
        assertThat(p.hasAdminChat()).isFalse();
    }

    @Test
    void telegramTokenWithoutNumericAdminChatIsRejected() {
        String svc = "x".repeat(32);
        for (String bad : new String[]{null, "", " ", "abc"}) {
            assertThatThrownBy(() -> new BotProperties("http://b", svc, "tok", null, "u", bad))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ADMIN_CHAT_ID")
                    .hasMessageNotContaining("tok:");
        }
        assertThat(new BotProperties("http://b", svc, "tok", null, "u", "-100123").adminChatId()).isEqualTo("-100123");
    }
}
