package uz.shop.common.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import uz.shop.common.error.ApiException;

/** Joriy so'rovdagi foydalanuvchi id'si (JWT'dagi subject). Service'larga parametr sifatida uzatiladi. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Long userId) {
            return userId;
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Avtorizatsiya talab qilinadi");
    }
}
