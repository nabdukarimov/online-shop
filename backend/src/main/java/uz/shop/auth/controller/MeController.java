package uz.shop.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.auth.dto.TelegramLinkResponse;
import uz.shop.auth.dto.UserResponse;
import uz.shop.auth.service.AuthService;
import uz.shop.auth.service.TelegramLinkService;
import uz.shop.common.security.CurrentUser;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final AuthService authService;
    private final TelegramLinkService telegramLinkService;

    public MeController(AuthService authService, TelegramLinkService telegramLinkService) {
        this.authService = authService;
        this.telegramLinkService = telegramLinkService;
    }

    @GetMapping
    public UserResponse me() {
        return authService.me(CurrentUser.id());
    }

    /** Telegram'ni bog'lash uchun bir martalik kod (10 daqiqa). */
    @PostMapping("/telegram-link")
    public TelegramLinkResponse telegramLink() {
        return telegramLinkService.createCode(CurrentUser.id());
    }
}
