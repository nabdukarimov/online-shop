package uz.shop.bot.backend;

/** Backend ishlamayapti yoki kutilmagan javob berdi — keyinroq qayta urinib ko'riladi. */
public class BackendException extends RuntimeException {

    public BackendException(String message) {
        super(message);
    }
}
