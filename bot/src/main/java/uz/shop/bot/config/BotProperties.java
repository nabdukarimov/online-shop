package uz.shop.bot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bot sozlamalari. Maxfiy qiymatlar faqat env'dan keladi (standart qiymati yo'q). */
@ConfigurationProperties("bot")
public record BotProperties(
        String backendUrl,
        String serviceToken,
        String telegramToken,
        String telegramApiUrl,
        String telegramUsername,
        String adminChatId) {

    public static final int MIN_SERVICE_TOKEN_LENGTH = 32;

    public BotProperties {
        // Backend bilan bir xil qoida: qisqa token bilan ishga tushmaydi (qiymat xatoga yozilmaydi)
        if (serviceToken == null || serviceToken.length() < MIN_SERVICE_TOKEN_LENGTH) {
            throw new IllegalStateException(
                    "BOT_SERVICE_TOKEN kamida " + MIN_SERVICE_TOKEN_LENGTH + " belgi bo'lishi kerak");
        }
        if (backendUrl == null || backendUrl.isBlank()) {
            throw new IllegalStateException("BACKEND_URL berilmagan");
        }
        if (telegramApiUrl == null || telegramApiUrl.isBlank()) {
            telegramApiUrl = "https://api.telegram.org";
        }
        // Telegram yoqilgan bo'lsa admin chat majburiy: aks holda NEW_ORDER hech qachon yetmaydi
        // (guruh chat ID manfiy bo'lishi mumkin)
        if (telegramToken != null && !telegramToken.isBlank()
                && (adminChatId == null || !adminChatId.matches("-?\\d+"))) {
            throw new IllegalStateException("TELEGRAM_BOT_TOKEN berilgan, lekin ADMIN_CHAT_ID bo'sh yoki raqam emas "
                    + "(admin chat ID ni @userinfobot orqali bilib oling va .env ga yozing)");
        }
    }

    public boolean telegramEnabled() {
        return telegramToken != null && !telegramToken.isBlank();
    }

    public boolean hasAdminChat() {
        return adminChatId != null && !adminChatId.isBlank();
    }
}
