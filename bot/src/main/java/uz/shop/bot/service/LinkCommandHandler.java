package uz.shop.bot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.backend.LinkResult;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;

import java.util.Locale;
import java.util.regex.Pattern;

/** `/start KOD` va `/link KOD` — Telegram akkauntini bog'lash. Boshqa hamma narsaga yo'riqnoma. */
public class LinkCommandHandler {

    private static final Logger log = LoggerFactory.getLogger(LinkCommandHandler.class);
    private static final Pattern CODE = Pattern.compile("[A-Za-z0-9]{1,32}");

    static final String HELP = "Salom! Buyurtma holati xabarlarini shu yerda olish uchun ilovada "
            + "«Telegram'ni bog'lash» bo'limiga kiring, kod oling va menga yuboring: /start KOD";
    static final String INVALID = "Kod noto'g'ri yoki muddati o'tgan. Ilovadan yangi kod oling.";
    static final String UNAVAILABLE = "Xizmat vaqtincha ishlamayapti. Birozdan keyin qayta urinib ko'ring.";

    private final BackendClient backend;
    private final TelegramClient telegram;

    public LinkCommandHandler(BackendClient backend, TelegramClient telegram) {
        this.backend = backend;
        this.telegram = telegram;
    }

    public void onMessage(long chatId, String text) {
        String reply = reply(chatId, text == null ? "" : text.trim());
        try {
            telegram.sendMessage(String.valueOf(chatId), reply);
        } catch (TelegramException e) {
            log.warn("Javob yuborilmadi: {}", e.getMessage());
        }
    }

    String reply(long chatId, String text) {
        String[] parts = text.split("\\s+");
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        int at = cmd.indexOf('@');
        if (at > 0) {
            cmd = cmd.substring(0, at); // /start@my_bot
        }
        if (!(cmd.equals("/start") || cmd.equals("/link")) || parts.length < 2) {
            return HELP;
        }
        String code = parts[1];
        if (!CODE.matcher(code).matches()) {
            return INVALID;
        }
        try {
            LinkResult r = backend.link(code, chatId);
            if (r instanceof LinkResult.Linked l) {
                log.info("Telegram akkaunt bog'landi");
                return "Akkaunt bog'landi, " + l.fullName() + ". Endi buyurtma holati shu yerga keladi.";
            }
            if (r instanceof LinkResult.TooManyAttempts t) {
                long minutes = Math.max(1, (t.retryAfterSeconds() + 59) / 60);
                return "Juda ko'p urinish. " + minutes + " daqiqadan keyin qayta urinib ko'ring.";
            }
            return INVALID;
        } catch (BackendException e) {
            log.warn("Bog'lash amalga oshmadi: {}", e.getMessage());
            return UNAVAILABLE;
        }
    }
}
