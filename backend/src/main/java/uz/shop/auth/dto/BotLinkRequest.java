package uz.shop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Bot yuboradi: foydalanuvchi /start KOD bosganda kod va uning Telegram chat id'si. */
public record BotLinkRequest(
        @NotBlank(message = "Kod majburiy")
        @Size(max = 16, message = "Kod 16 belgidan oshmasligi kerak")
        String code,

        @NotNull(message = "chatId majburiy")
        Long chatId
) {
}
