package uz.shop.common.error;

import org.springframework.http.HttpStatus;

/**
 * Biznes xatosi: service qatlami tashlaydi, GlobalExceptionHandler yagona formatga aylantiradi.
 * Shu sabab controller'larda try/catch yo'q.
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final transient Object details;
    /** Faqat 429 uchun: GlobalExceptionHandler uni Retry-After sarlavhasiga yozadi. */
    private final Long retryAfterSeconds;

    public ApiException(HttpStatus status, String code, String message, Object details) {
        this(status, code, message, details, null);
    }

    private ApiException(HttpStatus status, String code, String message, Object details, Long retryAfterSeconds) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static ApiException validation(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "So'rov ma'lumotlari noto'g'ri",
                java.util.List.of(new FieldErrorDetail(field, message)));
    }

    /** 429 TOO_MANY_REQUESTS + Retry-After (login IP limiti bilan bir xil kod). */
    public static ApiException tooManyRequests(String message, long retryAfterSeconds) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS", message, null, retryAfterSeconds);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Object getDetails() {
        return details;
    }

    public Long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
