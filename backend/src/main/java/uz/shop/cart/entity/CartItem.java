package uz.shop.cart.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import uz.shop.catalog.entity.Product;

/**
 * Savat qatori (har foydalanuvchida bitta savat — alohida carts jadvali yo'q).
 * Faqat o'qish uchun map qilingan: yozish CartItemRepository'dagi atomik upsert/delete orqali.
 */
@Entity
@Table(name = "cart_items")
public class CartItem {

    @Id
    private Long id;

    @Column(name = "user_id", nullable = false, insertable = false, updatable = false)
    private Long userId;

    @Column(name = "product_id", nullable = false, insertable = false, updatable = false)
    private Long productId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", insertable = false, updatable = false)
    private Product product;

    @Column(nullable = false, insertable = false, updatable = false)
    private int quantity;

    protected CartItem() {
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getProductId() {
        return productId;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }
}
