package uz.shop.order.dto;

import uz.shop.auth.entity.User;

/** Admin uchun: buyurtmani bergan akkaunt (buyurtmadagi ism/telefondan farq qilishi mumkin). */
public record CustomerInfo(Long id, String fullName, String phone) {

    public static CustomerInfo from(User user) {
        return new CustomerInfo(user.getId(), user.getFullName(), user.getPhone());
    }
}
