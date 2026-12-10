package uz.shop.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Ism majburiy")
        @Size(min = 2, max = 100, message = "Ism 2-100 belgi bo'lishi kerak")
        String fullName,

        @NotNull(message = "Telefon majburiy")
        @Pattern(regexp = "^\\+998\\d{9}$", message = "Telefon +998XXXXXXXXX formatida bo'lishi kerak")
        String phone,

        @NotNull(message = "Parol majburiy")
        @Size(min = 8, max = 64, message = "Parol 8-64 belgi bo'lishi kerak")
        String password
) {
}
