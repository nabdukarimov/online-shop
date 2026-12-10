package uz.shop.cart.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.cart.dto.CartItemResponse;
import uz.shop.cart.dto.CartResponse;
import uz.shop.cart.repository.CartItemRepository;
import uz.shop.catalog.entity.Product;
import uz.shop.catalog.repository.ProductRepository;
import uz.shop.catalog.service.StockService;
import uz.shop.common.error.ApiException;

import java.util.List;

/**
 * Savat serverda (cart_items). Savatga qo'shish qoldiqni BAND QILMAYDI — qoldiq faqat buyurtma berilganda
 * atomik kamayadi. Bu yerdagi tekshiruv faqat xaridorga erta ogohlantirish (US-4.3).
 */
@Service
public class CartService {

    private final CartItemRepository cartItems;
    private final ProductRepository products;

    public CartService(CartItemRepository cartItems, ProductRepository products) {
        this.cartItems = cartItems;
        this.products = products;
    }

    @Transactional(readOnly = true)
    public CartResponse get(Long userId) {
        List<CartItemResponse> items = cartItems.findWithProducts(userId).stream()
                .map(CartItemResponse::from)
                .toList();
        return CartResponse.of(items);
    }

    /** Qo'shish yoki miqdorni o'rnatish. Mahsulot yo'q / o'chirilgan — 404; qoldiqdan ko'p — 409. */
    @Transactional
    public CartResponse setQuantity(Long userId, Long productId, int quantity) {
        Product product = products.findByIdAndActiveTrue(productId)
                .orElseThrow(() -> ApiException.notFound("Mahsulot topilmadi"));
        if (quantity > product.getStock()) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Omborda yetarli mahsulot yo'q",
                    List.of(new StockService.StockShortage(productId, quantity, product.getStock())));
        }
        cartItems.upsert(userId, productId, quantity);
        return get(userId);
    }

    /** Savatda bo'lmasa ham 200 (idempotent): natija baribir — mahsulot savatda yo'q. */
    @Transactional
    public CartResponse remove(Long userId, Long productId) {
        cartItems.deleteItem(userId, productId);
        return get(userId);
    }
}
