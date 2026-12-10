package uz.shop.common.error;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Yagona xato formati (docs/api.md, 0-bo'lim): { "code", "message", "details"? }.
 * details — ixtiyoriy: ro'yxat (VALIDATION_ERROR) yoki obyekt (ACCOUNT_LOCKED).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, Object details) {

    public ErrorResponse(String code, String message) {
        this(code, message, null);
    }
}
