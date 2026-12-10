package uz.shop.order.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.catalog.service.StockService;
import uz.shop.catalog.service.StockService.StockLine;
import uz.shop.common.dto.PageResponse;
import uz.shop.common.error.ApiException;
import uz.shop.order.dto.OrderResponse;
import uz.shop.order.dto.OrderSummaryResponse;
import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderStatus;
import uz.shop.order.repository.OrderRepository;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/** Admin CRM: buyurtmalar ro'yxati va holatni o'zgartirish (US-4.8). */
@Service
public class AdminOrderService {

    private final OrderRepository orders;
    private final StockService stock;
    private final NotificationService notifications;
    private final Clock clock;

    public AdminOrderService(OrderRepository orders, StockService stock, NotificationService notifications,
                             Clock clock) {
        this.orders = orders;
        this.stock = stock;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> list(OrderStatus status, Pageable pageable) {
        Pageable sorted = OrderService.withNewestFirst(pageable);
        Page<Order> page = status == null ? orders.findAll(sorted) : orders.findByStatus(status, sorted);
        return PageResponse.of(page, OrderSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        return OrderResponse.forAdmin(findWithDetails(id));
    }

    /**
     * Bitta tranzaksiyada:
     * 1) OrderStatus jadvali bo'yicha tekshiruv (ruxsat yo'q -> 409);
     * 2) atomik UPDATE ... WHERE status = :from (0 qator — boshqa so'rov allaqachon o'zgartirgan -> 409);
     * 3) CANCELLED bo'lsa qoldiq qaytadi — faqat UPDATE o'tgan so'rovda, shuning uchun bir marta;
     * 4) xaridor Telegram'ni bog'lagan bo'lsa ORDER_STATUS_CHANGED hodisasi.
     */
    @Transactional
    public OrderResponse changeStatus(Long id, OrderStatus to) {
        Order order = findWithDetails(id);
        OrderStatus from = order.getStatus();
        if (!from.canTransitionTo(to)) {
            throw invalidTransition(from, to);
        }
        if (orders.changeStatus(id, from, to, clock.instant().truncatedTo(ChronoUnit.MICROS)) == 0) {
            OrderStatus current = orders.findStatus(id).orElse(from);
            throw invalidTransition(current, to);
        }
        if (to == OrderStatus.CANCELLED) {
            stock.increase(order.getItems().stream()
                    .map(item -> new StockLine(item.getProductId(), item.getQuantity()))
                    .toList());
        }
        Order updated = findWithDetails(id);
        Long chatId = updated.getUser().getTelegramChatId();
        if (chatId != null) {
            notifications.recordStatusChanged(id, to, chatId);
        }
        return OrderResponse.forAdmin(updated);
    }

    private Order findWithDetails(Long id) {
        return orders.findWithDetails(id).orElseThrow(() -> ApiException.notFound("Buyurtma topilmadi"));
    }

    private static ApiException invalidTransition(OrderStatus from, OrderStatus to) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", from);
        details.put("to", to);
        details.put("allowed", from.allowedNext());
        return new ApiException(HttpStatus.CONFLICT, "INVALID_STATUS_TRANSITION",
                "Buyurtma holatini " + from + " dan " + to + " ga o'zgartirib bo'lmaydi", details);
    }
}
