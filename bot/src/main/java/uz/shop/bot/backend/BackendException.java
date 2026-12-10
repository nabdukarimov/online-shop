package uz.shop.bot.backend;

/** Backend vaqtincha javob bermadi yoki kutilmagan javob qaytardi (token/URL xabarga yozilmaydi). */
public class BackendException extends RuntimeException {
    public BackendException(String message) {
        super(message);
    }
}
