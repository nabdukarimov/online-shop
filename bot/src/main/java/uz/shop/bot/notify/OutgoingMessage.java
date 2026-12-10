package uz.shop.bot.notify;

/** Kimga ({@code toAdmin} — admin chatiga) va qanday matn yuboriladi. */
public record OutgoingMessage(long chatId, String text, boolean toAdmin) {
}
