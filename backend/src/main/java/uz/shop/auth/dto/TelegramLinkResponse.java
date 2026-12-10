package uz.shop.auth.dto;

import java.time.Instant;

/** deepLink — TELEGRAM_BOT_USERNAME berilmagan bo'lsa null (kod baribir qaytadi, qo'lda /start KOD yuborish mumkin). */
public record TelegramLinkResponse(String code, String deepLink, Instant expiresAt) {
}
