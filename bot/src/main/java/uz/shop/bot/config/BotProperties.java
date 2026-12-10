package uz.shop.bot.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Bot sozlamalari (env o'zgaruvchilardan). Majburiy qiymat yo'q yoki noto'g'ri bo'lsa — bot ishga tushmaydi,
 * shunda xato darhol log'da ko'rinadi, «jim ishlamay turish» bo'lmaydi.
 */
@ConfigurationProperties(prefix = "app")
public record BotProperties(
        String backendUrl,
        String serviceToken,
        Telegram telegram,
        String adminChatId,
        Duration pollInterval
) {

    public record Telegram(String token, String apiUrl) {
    }

    public BotProperties {
        require(backendUrl, "BACKEND_URL");
        require(serviceToken, "BOT_SERVICE_TOKEN");
        if (serviceToken.length() < 32) {
            throw new IllegalStateException("BOT_SERVICE_TOKEN kamida 32 belgi bo'lishi kerak");
        }
        if (telegram == null) {
            throw new IllegalStateException("TELEGRAM_BOT_TOKEN berilmagan — .env faylini tekshiring");
        }
        require(telegram.token(), "TELEGRAM_BOT_TOKEN");
        require(adminChatId, "ADMIN_CHAT_ID");
        try {
            Long.parseLong(adminChatId.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException("ADMIN_CHAT_ID son bo'lishi kerak (masalan 123456789 yoki -100...)");
        }
        if (pollInterval == null) {
            pollInterval = Duration.ofSeconds(2);
        }
    }

    public long adminChatIdValue() {
        return Long.parseLong(adminChatId.trim());
    }

    private static void require(String value, String envName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(envName + " berilmagan — .env faylini tekshiring");
        }
    }
}
