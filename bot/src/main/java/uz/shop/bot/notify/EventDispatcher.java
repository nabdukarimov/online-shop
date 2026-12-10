package uz.shop.bot.notify;

import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.backend.BotEvent;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;

/**
 * Har ~2 soniyada backend'dan yetkazilmagan hodisalarni oladi va Telegram'ga yuboradi (outbox usuli).
 *
 * <p>Qoidalar:
 * <ul>
 *   <li>Xabar yuborilgandan KEYIN ack qilinadi. Bot oradan o'chib qolsa, xabar takrorlanadi, lekin yo'qolmaydi
 *       («kamida bir marta», docs/architecture.md).</li>
 *   <li>Vaqtinchalik xato (tarmoq, 429, 5xx) — to'xtaymiz, keyingi aylanishda shu hodisadan davom etamiz.
 *       Tartib saqlanadi: «Tasdiqlandi» xabari «Yetkazildi» dan keyin kelib qolmaydi.</li>
 *   <li>Xaridor chati bo'yicha doimiy xato (botni bloklagan, 400/403) — qayta urinish befoyda; log yoziladi va
 *       ack qilinadi, aks holda navbat abadiy tiqilib qoladi.</li>
 *   <li>Admin chati bo'yicha doimiy xato — bu sozlama xatosi (ADMIN_CHAT_ID noto'g'ri yoki admin botga
 *       /start bosmagan). Ack QILINMAYDI: .env tuzatilgach yangi buyurtma xabarlari yo'qolmay keladi.</li>
 * </ul>
 */
@Component
public class EventDispatcher {

    private static final Logger log = LoggerFactory.getLogger(EventDispatcher.class);
    static final int BATCH_SIZE = 50;

    private final BackendClient backend;
    private final TelegramClient telegram;
    private final MessageFormatter formatter;
    private String lastProblem;
    private String cycleProblem;

    public EventDispatcher(BackendClient backend, TelegramClient telegram, MessageFormatter formatter) {
        this.backend = backend;
        this.telegram = telegram;
        this.formatter = formatter;
    }

    @Scheduled(fixedDelayString = "${app.poll-interval:PT2S}")
    public void poll() {
        cycleProblem = null;
        try {
            List<BotEvent> events = backend.fetchEvents(BATCH_SIZE);
            for (BotEvent event : events) {
                if (!deliver(event)) {
                    break;
                }
            }
        } catch (BackendException e) {
            problem(e.getMessage());
        }
        report(cycleProblem);
    }

    /** @return true — keyingi hodisaga o'tish mumkin; false — to'xtab, keyinroq qayta urinish. */
    boolean deliver(BotEvent event) {
        Optional<OutgoingMessage> message = formatter.format(event);
        if (message.isEmpty()) {
            log.warn("Hodisa #{} ({}) tushunarsiz — o'tkazib yuborildi", event.id(), event.type());
            return ack(event);
        }
        OutgoingMessage m = message.get();
        try {
            telegram.sendMessage(m.chatId(), m.text());
            log.info("Hodisa #{} ({}) yuborildi: {}", event.id(), event.type(), m.toAdmin() ? "admin" : "xaridor");
        } catch (TelegramException e) {
            if (e.isPermanent() && !m.toAdmin()) {
                log.warn("Hodisa #{}: xaridorga yuborib bo'lmadi, o'tkazib yuborildi — {}", event.id(), e.getMessage());
                return ack(event);
            }
            if (e.isPermanent()) {
                problem("Adminga yuborib bo'lmadi — ADMIN_CHAT_ID to'g'rimi, admin botga /start bosganmi? " + e.getMessage());
            } else {
                problem("Telegram vaqtincha ishlamayapti — " + e.getMessage());
            }
            return false;
        }
        return ack(event);
    }

    private boolean ack(BotEvent event) {
        try {
            backend.ack(event.id());
            return true;
        } catch (BackendException e) {
            problem(e.getMessage());
            return false;
        }
    }

    private void problem(String text) {
        cycleProblem = text;
    }

    /** Bir xil muammo har 2 soniyada log'ni to'ldirmasin — faqat holat o'zgarganda yoziladi. */
    private void report(String text) {
        if (text == null) {
            if (lastProblem != null) {
                log.info("Aloqa tiklandi");
            }
        } else if (!text.equals(lastProblem)) {
            log.warn(text);
        }
        lastProblem = text;
    }
}
