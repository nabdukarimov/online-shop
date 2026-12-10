package uz.shop.bot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Bot sozlamalari. Maxfiy qiymatlar faqat env'dan keladi (standart qiymati yo'q). */
@ConfigurationProperties("bot")
public record BotProperties(
        String backendUrl,
        String serviceToken,
        String telegramToken,
        String telegramUsername,
        String adminChatId) {
}
