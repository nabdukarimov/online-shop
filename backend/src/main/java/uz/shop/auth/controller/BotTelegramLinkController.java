package uz.shop.auth.controller;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.auth.dto.BotLinkRequest;
import uz.shop.auth.dto.BotLinkResponse;
import uz.shop.auth.service.TelegramLinkService;

/** Faqat bot (X-Bot-Token). */
@RestController
public class BotTelegramLinkController {

    private final TelegramLinkService telegramLinkService;

    public BotTelegramLinkController(TelegramLinkService telegramLinkService) {
        this.telegramLinkService = telegramLinkService;
    }

    @PostMapping("/api/bot/telegram-link")
    public BotLinkResponse link(@Valid @RequestBody BotLinkRequest request) {
        return telegramLinkService.link(request.code(), request.chatId());
    }
}
