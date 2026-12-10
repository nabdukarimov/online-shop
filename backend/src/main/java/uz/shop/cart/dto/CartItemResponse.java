package uz.shop.cart.dto;

import uz.shop.cart.entity.CartItem;
import uz.shop.catalog.dto.ProductResponse;
import uz.shop.catalog.entity.Product;

/**
 * available — shu qator hozir buyurtma qilinsa o'tadimi: mahsulot sotuvda va qoldiq miqdorga yetadi.
 * (Admin mahsulotni o'chirsa yoki qoldiq kamaysa, savatda qator qoladi, lekin ilova ogohlantira oladi.)
 */
public record CartItemResponse(Long productId, String name, String imageUrl, long price, int quantity,
                               int stock, boolean available, long lineTotal) {

    public static CartItemResponse from(CartItem item) {
        Product p = item.getProduct();
        return new CartItemResponse(p.getId(), p.getName(), ProductResponse.imageUrl(p), p.getPrice(),
                item.getQuantity(), p.getStock(), p.isActive() && p.getStock() >= item.getQuantity(),
                Math.multiplyExact(p.getPrice(), item.getQuantity()));
    }
}
