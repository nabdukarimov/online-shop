package uz.shop.bot.backend;

/** {@code POST /api/bot/telegram-link} natijasi — har bir holat alohida tur, switch'da biror holat unutilmaydi. */
public sealed interface LinkResult {

    /** 200 — akkaunt bog'landi. */
    record Linked(String fullName) implements LinkResult {
    }

    /** 404 yoki 400 — kod yo'q, noto'g'ri yoki muddati o'tgan. */
    record InvalidCode() implements LinkResult {
    }

    /** 429 — shu chatdan juda ko'p noto'g'ri urinish; {@code retryAfterSeconds} soniyadan keyin. */
    record TooManyAttempts(long retryAfterSeconds) implements LinkResult {
    }
}
