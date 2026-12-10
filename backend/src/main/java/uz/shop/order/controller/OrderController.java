package uz.shop.order.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.common.dto.PageParams;
import uz.shop.common.dto.PageResponse;
import uz.shop.common.security.CurrentUser;
import uz.shop.order.dto.OrderResponse;
import uz.shop.order.dto.OrderSummaryResponse;
import uz.shop.order.dto.PlaceOrderRequest;
import uz.shop.order.service.OrderService;

/** Xaridor buyurtmalari. userId har doim tokendan — so'rovdan emas. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@Valid @RequestBody PlaceOrderRequest request) {
        return orderService.place(CurrentUser.id(), request);
    }

    @GetMapping("/my")
    public PageResponse<OrderSummaryResponse> myOrders(@RequestParam(defaultValue = "0") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return orderService.myOrders(CurrentUser.id(), PageParams.of(page, size));
    }

    @GetMapping("/my/{id}")
    public OrderResponse myOrder(@PathVariable Long id) {
        return orderService.myOrder(CurrentUser.id(), id);
    }
}
