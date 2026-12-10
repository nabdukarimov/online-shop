package uz.shop.order.dto;

import jakarta.validation.constraints.NotNull;
import uz.shop.order.entity.OrderStatus;

public record StatusChangeRequest(@NotNull(message = "Holat majburiy") OrderStatus status) {
}
