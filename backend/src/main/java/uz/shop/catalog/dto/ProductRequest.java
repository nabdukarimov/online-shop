package uz.shop.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * US-4.9: narx va qoldiq manfiy bo'lmaydi (bazada ham CHECK bor). active berilmasa — true.
 * version — faqat PUT uchun majburiy (ProductService.update tekshiradi), POST da e'tiborga olinmaydi.
 */
public record ProductRequest(
        @NotNull(message = "Kategoriya majburiy")
        Long categoryId,

        @NotBlank(message = "Mahsulot nomi majburiy")
        @Size(max = 200, message = "Mahsulot nomi 200 belgidan oshmasligi kerak")
        String name,

        @NotNull(message = "Narx majburiy")
        @PositiveOrZero(message = "Narx manfiy bo'lishi mumkin emas")
        Long price,

        @NotNull(message = "Qoldiq majburiy")
        @PositiveOrZero(message = "Qoldiq manfiy bo'lishi mumkin emas")
        Integer stock,

        Boolean active,

        Long version
) {
}
