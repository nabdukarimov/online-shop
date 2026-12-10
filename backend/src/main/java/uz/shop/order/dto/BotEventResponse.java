package uz.shop.order.dto;

import uz.shop.order.entity.NotificationEvent;
import uz.shop.order.entity.NotificationType;

import java.time.Instant;
import java.util.Map;

public record BotEventResponse(Long id, NotificationType type, Instant createdAt, Map<String, Object> payload) {

    public static BotEventResponse from(NotificationEvent e) {
        return new BotEventResponse(e.getId(), e.getType(), e.getCreatedAt(), e.getPayload());
    }
}
