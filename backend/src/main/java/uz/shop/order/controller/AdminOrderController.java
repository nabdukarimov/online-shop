package uz.shop.order.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.common.dto.PageParams;
import uz.shop.common.dto.PageResponse;
import uz.shop.order.dto.OrderResponse;
import uz.shop.order.dto.OrderSummaryResponse;
import uz.shop.order.dto.StatusChangeRequest;
import uz.shop.order.entity.OrderStatus;
import uz.shop.order.service.AdminOrderService;

/** Faqat ADMIN (SecurityConfig: /api/admin/** -> hasRole ADMIN). */
@RestController
@RequestMapping("/api/admin/orders")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    public AdminOrderController(AdminOrderService adminOrderService) {
        this.adminOrderService = adminOrderService;
    }

    @GetMapping
    public PageResponse<OrderSummaryResponse> list(@RequestParam(required = false) OrderStatus status,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return adminOrderService.list(status, PageParams.of(page, size));
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) {
        return adminOrderService.get(id);
    }

    @PatchMapping("/{id}/status")
    public OrderResponse changeStatus(@PathVariable Long id, @Valid @RequestBody StatusChangeRequest request) {
        return adminOrderService.changeStatus(id, request.status());
    }
}
