package uz.shop.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * US-4.4: ism, telefon va manzil majburiy. To'lov turi so'ralmaydi — har doim yetkazishda to'lov.
 * Mahsulotlar va miqdorlar so'rovdan emas, serverdagi savatdan olinadi.
 */
public record PlaceOrderRequest(
        @NotBlank(message = "Ism majburiy")
        @Size(min = 2, max = 100, message = "Ism 2-100 belgi bo'lishi kerak")
        String customerName,

        @NotNull(message = "Telefon majburiy")
        @Pattern(regexp = "^\\+998\\d{9}$", message = "Telefon +998XXXXXXXXX formatida bo'lishi kerak")
        String phone,

        @NotBlank(message = "Manzil majburiy")
        @Size(min = 5, max = 255, message = "Manzil 5-255 belgi bo'lishi kerak")
        String address
) {
}
