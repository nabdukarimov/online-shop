package uz.shop.auth.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.auth.dto.UserResponse;
import uz.shop.auth.service.AuthService;
import uz.shop.common.security.CurrentUser;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final AuthService authService;

    public MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public UserResponse me() {
        return authService.me(CurrentUser.id());
    }
}
