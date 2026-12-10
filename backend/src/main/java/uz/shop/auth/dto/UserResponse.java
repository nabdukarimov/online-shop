package uz.shop.auth.dto;

import uz.shop.auth.entity.Role;
import uz.shop.auth.entity.User;

public record UserResponse(Long id, String fullName, String phone, Role role, boolean telegramLinked) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getPhone(), user.getRole(),
                user.getTelegramChatId() != null);
    }
}
