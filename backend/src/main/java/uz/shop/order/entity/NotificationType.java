package uz.shop.order.entity;

public enum NotificationType {
    /** Yangi buyurtma — bot adminga yuboradi (US-4.7). */
    NEW_ORDER,
    /** Holat o'zgardi — bot xaridorga yuboradi (US-4.6). */
    ORDER_STATUS_CHANGED
}
