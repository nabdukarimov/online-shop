package uz.shop.cart.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.cart.dto.CartQuantityRequest;
import uz.shop.cart.dto.CartResponse;
import uz.shop.cart.service.CartService;
import uz.shop.common.security.CurrentUser;

/** Tizimga kirgan foydalanuvchi; har kim faqat o'z savatini ko'radi (userId tokendan olinadi). */
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse cart() {
        return cartService.get(CurrentUser.id());
    }

    @PutMapping("/items/{productId}")
    public CartResponse setQuantity(@PathVariable Long productId, @Valid @RequestBody CartQuantityRequest request) {
        return cartService.setQuantity(CurrentUser.id(), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    public CartResponse remove(@PathVariable Long productId) {
        return cartService.remove(CurrentUser.id(), productId);
    }
}
