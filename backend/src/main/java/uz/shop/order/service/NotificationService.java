package uz.shop.order.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.common.error.ApiException;
import uz.shop.order.dto.BotEventResponse;
import uz.shop.order.entity.NotificationEvent;
import uz.shop.order.entity.NotificationType;
import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderItem;
import uz.shop.order.entity.OrderStatus;
import uz.shop.order.repository.NotificationEventRepository;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Outbox: hodisalar buyurtma bilan bir tranzaksiyada yoziladi (record* — MANDATORY), bot ularni API orqali
 * so'rab oladi va ack qiladi. Backend bot manzilini bilmaydi; bot o'chib qolsa, hodisalar navbatda kutadi.
 */
@Service
public class NotificationService {

    public static final int MAX_LIMIT = 100;

    private final NotificationEventRepository events;
    private final Clock clock;

    public NotificationService(NotificationEventRepository events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    /** US-4.7: adminga — mahsulotlar, summa, ism, telefon, manzil. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordNewOrder(Order order) {
        List<Map<String, Object>> items = order.getItems().stream()
                .map(NotificationService::itemPayload)
                .toList();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.getId());
        payload.put("customerName", order.getCustomerName());
        payload.put("phone", order.getPhone());
        payload.put("address", order.getAddress());
        payload.put("totalAmount", order.getTotalAmount());
        payload.put("items", items);
        events.save(new NotificationEvent(NotificationType.NEW_ORDER, order.getId(), payload, now()));
    }

    /** US-4.6: xaridorga — raqam va yangi holat. Faqat Telegram bog'langan bo'lsa chaqiriladi. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordStatusChanged(Long orderId, OrderStatus status, long telegramChatId) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", orderId);
        payload.put("status", status.name());
        payload.put("telegramChatId", telegramChatId);
        events.save(new NotificationEvent(NotificationType.ORDER_STATUS_CHANGED, orderId, payload, now()));
    }

    @Transactional(readOnly = true)
    public List<BotEventResponse> pending(int limit) {
        return events.findPending(limit).stream().map(BotEventResponse::from).toList();
    }

    @Transactional
    public void ack(Long id) {
        if (events.markDelivered(id, now()) == 0) {
            throw ApiException.notFound("Hodisa topilmadi");
        }
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static Map<String, Object> itemPayload(OrderItem item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", item.getProductName());
        map.put("quantity", item.getQuantity());
        map.put("unitPrice", item.getUnitPrice());
        return map;
    }
}
