package uz.shop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Login'da format tekshirilmaydi — noto'g'ri bo'lsa shunchaki 401 INVALID_CREDENTIALS.
 * Parolning faqat yuqori chegarasi (64, docs/api.md 0-bo'lim) tekshiriladi: BCrypt'ga juda uzun
 * qator yuborilmasin. Minimal uzunlik ataylab tekshirilmaydi — parol siyosatini oshkor qilmaslik uchun.
 */
public record LoginRequest(
        @NotBlank(message = "Telefon majburiy") String phone,
        @NotBlank(message = "Parol majburiy")
        @Size(max = 64, message = "Parol 64 belgidan oshmasligi kerak")
        String password
) {
}
