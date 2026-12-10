package uz.shop.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** PUT /api/cart/items/{productId}: yangi miqdor (+/− tugmalari shu qiymatni yuboradi). */
public record CartQuantityRequest(
        @NotNull(message = "Miqdor majburiy")
        @Min(value = 1, message = "Miqdor kamida 1 bo'lishi kerak")
        Integer quantity
) {
}
