package uz.shop.order.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderStatus;
import uz.shop.order.entity.PaymentMethod;

import java.time.Instant;
import java.util.List;

/** To'liq buyurtma. customer — faqat admin javoblarida (xaridorga null, JSON'ga chiqmaydi). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record OrderResponse(Long id, OrderStatus status, String customerName, String phone, String address,
                            PaymentMethod paymentMethod, List<OrderItemResponse> items, long totalAmount,
                            Instant createdAt, Instant updatedAt, CustomerInfo customer) {

    public static OrderResponse forCustomer(Order o) {
        return of(o, null);
    }

    public static OrderResponse forAdmin(Order o) {
        return of(o, CustomerInfo.from(o.getUser()));
    }

    private static OrderResponse of(Order o, CustomerInfo customer) {
        return new OrderResponse(o.getId(), o.getStatus(), o.getCustomerName(), o.getPhone(), o.getAddress(),
                o.getPaymentMethod(), o.getItems().stream().map(OrderItemResponse::from).toList(),
                o.getTotalAmount(), o.getCreatedAt(), o.getUpdatedAt(), customer);
    }
}
