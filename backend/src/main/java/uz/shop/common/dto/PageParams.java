package uz.shop.common.dto;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import uz.shop.common.error.ApiException;

/** ?page=0&size=20 qoidasi: page >= 0, 1 <= size <= 50; aks holda 400 VALIDATION_ERROR. */
public final class PageParams {

    public static final int MAX_SIZE = 50;

    private PageParams() {
    }

    public static Pageable of(int page, int size) {
        if (page < 0) {
            throw ApiException.validation("page", "0 yoki undan katta bo'lishi kerak");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw ApiException.validation("size", "1 dan " + MAX_SIZE + " gacha bo'lishi kerak");
        }
        return PageRequest.of(page, size);
    }
}
