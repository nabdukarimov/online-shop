package uz.shop.order.dto;

import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderStatus;
import uz.shop.order.entity.PaymentMethod;

import java.time.Instant;

/** Ro'yxatlar uchun: Order, mahsulotlar ro'yxatisiz; itemCount — miqdorlar yig'indisi. */
public record OrderSummaryResponse(Long id, OrderStatus status, String customerName, String phone, String address,
                                   PaymentMethod paymentMethod, int itemCount, long totalAmount,
                                   Instant createdAt, Instant updatedAt) {

    public static OrderSummaryResponse from(Order o) {
        return new OrderSummaryResponse(o.getId(), o.getStatus(), o.getCustomerName(), o.getPhone(), o.getAddress(),
                o.getPaymentMethod(), o.getItemCount(), o.getTotalAmount(), o.getCreatedAt(), o.getUpdatedAt());
    }
}
