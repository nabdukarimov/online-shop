package uz.shop.bot.telegram;

/** getUpdates elementi. Matnli xabar bo'lmasa {@code chatId} va {@code text} null. */
public record Update(long updateId, Long chatId, String chatType, String text) {
}
