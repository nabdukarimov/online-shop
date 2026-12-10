package uz.shop.order.entity;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Buyurtma holatlari va ruxsat etilgan o'tishlar jadvali (docs/architecture.md, 3-bo'lim; US-4.8).
 * Holat faqat shu jadval bo'yicha o'zgaradi: qadam o'tkazib bo'lmaydi, DELIVERED va CANCELLED — oxirgi holatlar.
 */
public enum OrderStatus {
    NEW,
    CONFIRMED,
    DELIVERING,
    DELIVERED,
    CANCELLED;

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = new EnumMap<>(OrderStatus.class);

    static {
        ALLOWED.put(NEW, EnumSet.of(CONFIRMED, CANCELLED));
        ALLOWED.put(CONFIRMED, EnumSet.of(DELIVERING, CANCELLED));
        ALLOWED.put(DELIVERING, EnumSet.of(DELIVERED, CANCELLED));
        ALLOWED.put(DELIVERED, EnumSet.noneOf(OrderStatus.class)); // yetkazilganni bekor qilib bo'lmaydi
        ALLOWED.put(CANCELLED, EnumSet.noneOf(OrderStatus.class));
    }

    /** Shu holatdan keyingi ruxsat etilgan holatlar (e'lon tartibida). */
    public Set<OrderStatus> allowedNext() {
        return EnumSet.copyOf(ALLOWED.get(this));
    }

    public boolean canTransitionTo(OrderStatus target) {
        return ALLOWED.get(this).contains(target);
    }
}
