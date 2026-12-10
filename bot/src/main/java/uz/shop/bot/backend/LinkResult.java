package uz.shop.bot.backend;

/** `POST /api/bot/telegram-link` natijasi. */
public sealed interface LinkResult {
    record Linked(String fullName) implements LinkResult { }
    record InvalidCode() implements LinkResult { }
    record TooManyAttempts(long retryAfterSeconds) implements LinkResult { }
}
