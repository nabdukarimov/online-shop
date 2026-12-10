package uz.shop.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "Kategoriya nomi majburiy")
        @Size(max = 100, message = "Kategoriya nomi 100 belgidan oshmasligi kerak")
        String name
) {
}
