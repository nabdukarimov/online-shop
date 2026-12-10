package uz.shop.bot.telegram;

/**
 * Telegram update'idan bizga keraklisi. Xabar bo'lmagan update'larda {@code chatId} va {@code text} null.
 * {@code chatType}: "private" — bot bilan shaxsiy suhbat; guruhlar ham bo'lishi mumkin.
 */
public record TelegramUpdate(long updateId, Long chatId, String chatType, String text) {
}
