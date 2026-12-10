package uz.shop.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Mahsulot. Narx — so'mda butun son (bigint), yaxlitlash xatosi bo'lmasligi uchun.
 * O'chirish = active=false: eski buyurtmalar unga bog'langan bo'lishi mumkin.
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false)
    private long price;

    @Column(nullable = false)
    private int stock;

    /** Faqat fayl nomi (masalan 7-a1b2c3.jpg); URL — /images/{fayl nomi}. */
    @Column(name = "image_path")
    private String imagePath;

    @Column(nullable = false)
    private boolean active = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Optimistik qulf: Hibernate UPDATE'ga "WHERE version = ?" qo'shadi. Buyurtma/bekor qilish (native UPDATE)
     * ham version'ni oshiradi — admin eski qoldiqni ustidan yozib yubora olmaydi (409 PRODUCT_MODIFIED).
     */
    @Version
    @Column(nullable = false)
    private long version;

    protected Product() {
    }

    public Product(Category category, String name, long price, int stock, boolean active) {
        this.category = category;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.active = active;
    }

    public void update(Category category, String name, long price, int stock, boolean active) {
        this.category = category;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.active = active;
    }

    public boolean isAvailable() {
        return stock > 0;
    }

    public Long getId() {
        return id;
    }

    public Category getCategory() {
        return category;
    }

    public String getName() {
        return name;
    }

    public long getPrice() {
        return price;
    }

    public int getStock() {
        return stock;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public long getVersion() {
        return version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
