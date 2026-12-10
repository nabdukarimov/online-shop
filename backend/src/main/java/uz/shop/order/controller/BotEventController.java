package uz.shop.order.controller;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.order.dto.BotEventResponse;
import uz.shop.order.service.NotificationService;

import java.util.List;

/** Faqat bot (X-Bot-Token, BotTokenFilter). Bot bazaga ulanmaydi — hodisalarni shu yerdan oladi. */
@RestController
@RequestMapping("/api/bot/events")
public class BotEventController {

    private final NotificationService notificationService;

    public BotEventController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<BotEventResponse> pending(
            @RequestParam(defaultValue = "50")
            @Min(value = 1, message = "limit kamida 1")
            @Max(value = NotificationService.MAX_LIMIT, message = "limit ko'pi bilan 100")
            int limit) {
        return notificationService.pending(limit);
    }

    @PostMapping("/{id}/ack")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ack(@PathVariable Long id) {
        notificationService.ack(id);
    }
}
