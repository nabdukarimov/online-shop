package uz.shop.order.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.shop.auth.entity.User;
import uz.shop.auth.repository.UserRepository;
import uz.shop.cart.entity.CartItem;
import uz.shop.cart.repository.CartItemRepository;
import uz.shop.catalog.entity.Product;
import uz.shop.catalog.repository.ProductRepository;
import uz.shop.catalog.service.StockService;
import uz.shop.catalog.service.StockService.StockLine;
import uz.shop.common.dto.PageResponse;
import uz.shop.common.error.ApiException;
import uz.shop.order.dto.OrderResponse;
import uz.shop.order.dto.OrderSummaryResponse;
import uz.shop.order.dto.PlaceOrderRequest;
import uz.shop.order.entity.Order;
import uz.shop.order.entity.OrderItem;
import uz.shop.order.repository.OrderRepository;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Xaridor buyurtmalari: berish (US-4.4, US-4.10) va tarix (US-4.5). */
@Service
public class OrderService {

    static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final OrderRepository orders;
    private final CartItemRepository cartItems;
    private final ProductRepository products;
    private final UserRepository users;
    private final StockService stock;
    private final NotificationService notifications;
    private final Clock clock;

    public OrderService(OrderRepository orders, CartItemRepository cartItems, ProductRepository products,
                        UserRepository users, StockService stock, NotificationService notifications, Clock clock) {
        this.orders = orders;
        this.cartItems = cartItems;
        this.products = products;
        this.users = users;
        this.stock = stock;
        this.notifications = notifications;
        this.clock = clock;
    }

    /**
     * Hammasi BITTA tranzaksiyada:
     * 1) savat qatorlari qulflanadi (bo'sh bo'lsa 400 CART_EMPTY);
     * 2) har mahsulot qoldig'i id tartibida atomik kamayadi (yetmasa 409 — hammasi rollback, savat saqlanadi);
     * 3) buyurtma va qatorlar (nom va narx nusxasi) saqlanadi;
     * 4) buyurtmaga kirgan savat qatorlari o'chadi;
     * 5) NEW_ORDER hodisasi outbox'ga yoziladi.
     */
    @Transactional
    public OrderResponse place(Long userId, PlaceOrderRequest request) {
        List<CartItem> cart = cartItems.lockByUserId(userId);
        if (cart.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Savat bo'sh");
        }
        List<StockLine> lines = cart.stream()
                .map(ci -> new StockLine(ci.getProductId(), ci.getQuantity()))
                .toList();

        stock.decrease(lines);

        // Qoldiq kamaygandan keyin o'qiladi: nom va narx shu paytdagi holatdan nusxalanadi.
        Map<Long, Product> byId = products.findAllById(lines.stream().map(StockLine::productId).toList()).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));
        User user = users.getReferenceById(userId);
        Order order = new Order(user, request.customerName().trim(), request.phone(), request.address().trim(),
                clock.instant().truncatedTo(ChronoUnit.MICROS));
        for (StockLine line : lines) {
            Product p = byId.get(line.productId());
            order.addItem(new OrderItem(p.getId(), p.getName(), p.getPrice(), line.quantity()));
        }
        orders.saveAndFlush(order);

        cartItems.deleteItems(userId, lines.stream().map(StockLine::productId).toList());
        notifications.recordNewOrder(order);
        return OrderResponse.forCustomer(order);
    }

    /** Tarix: faqat o'ziniki, yangisi birinchi. */
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> myOrders(Long userId, Pageable pageable) {
        return PageResponse.of(orders.findByUserId(userId, withNewestFirst(pageable)), OrderSummaryResponse::from);
    }

    /** IDOR: boshqa xaridorning buyurtmasi "yo'q" bilan bir xil — 404 (borligi ham oshkor qilinmaydi). */
    @Transactional(readOnly = true)
    public OrderResponse myOrder(Long userId, Long orderId) {
        return orders.findOwned(orderId, userId)
                .map(OrderResponse::forCustomer)
                .orElseThrow(() -> ApiException.notFound("Buyurtma topilmadi"));
    }

    static Pageable withNewestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), NEWEST_FIRST);
    }
}
