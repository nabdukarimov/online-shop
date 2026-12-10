package uz.shop.cart.dto;

import java.util.List;

/** Savat va jami summa server tomonidan hisoblanadi (US-4.3: miqdor o'zgarsa summa darhol yangilanadi). */
public record CartResponse(List<CartItemResponse> items, long totalAmount) {

    public static CartResponse of(List<CartItemResponse> items) {
        long total = 0;
        for (CartItemResponse item : items) {
            total = Math.addExact(total, item.lineTotal());
        }
        return new CartResponse(items, total);
    }
}
