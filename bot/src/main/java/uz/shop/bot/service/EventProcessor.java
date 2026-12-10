package uz.shop.bot.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.backend.BotEvent;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Backend outbox'idan hodisalarni olib Telegram'ga yuboradi. Kafolat: "kamida bir marta" —
 * ack faqat Telegram muvaffaqiyatidan keyin (yoki xaridor chatidagi doimiy xatoda / buzuq hodisada, quyida).
 */
public class EventProcessor {

    private static final Logger log = LoggerFactory.getLogger(EventProcessor.class);
    static final int BATCH = 50;
    private static final Duration ADMIN_WARN_EVERY = Duration.ofMinutes(5);

    private enum Outcome { ACK, STOP }

    private final BackendClient backend;
    private final TelegramClient telegram;
    private final String adminChatId;
    private final Clock clock;

    private Instant pausedUntil = Instant.MIN;
    private Instant lastAdminWarn = Instant.MIN;

    public EventProcessor(BackendClient backend, TelegramClient telegram, String adminChatId, Clock clock) {
        this.backend = backend;
        this.telegram = telegram;
        this.adminChatId = adminChatId;
        this.clock = clock;
    }

    /** fixedDelay: oldingi sikl tugamaguncha keyingisi boshlanmaydi (parallel takror yuborish yo'q). */
    @Scheduled(fixedDelayString = "${bot.poll-interval-ms:2000}")
    public void poll() {
        try {
            processBatch();
        } catch (RuntimeException e) {
            log.error("Hodisalar siklida kutilmagan xato: {}", e.toString());
        }
    }

    void processBatch() {
        if (clock.instant().isBefore(pausedUntil)) {
            return;
        }
        List<BotEvent> events;
        try {
            events = backend.fetchEvents(BATCH);
        } catch (BackendException e) {
            log.warn("Backend'dan hodisalarni olib bo'lmadi, keyingi siklda qayta uriniladi: {}", e.getMessage());
            return;
        }
        for (BotEvent event : events.stream().sorted(Comparator.comparingLong(BotEvent::id)).toList()) {
            Outcome outcome = deliver(event);
            if (outcome == Outcome.STOP) {
                return;
            }
            if (outcome == Outcome.ACK) {
                try {
                    backend.ack(event.id());
                } catch (BackendException ex) {
                    // Xabar yuborilgan, ack ketmadi: keyingi siklda takror yuboriladi (kamida bir marta)
                    log.warn("Hodisa {} ack qilinmadi: {}", event.id(), ex.getMessage());
                    return;
                }
            }
        }
    }

    private Outcome deliver(BotEvent event) {
        String type = event.type() == null ? "" : event.type();
        String chatId;
        String text;
        try {
            switch (type) {
                case "NEW_ORDER" -> {
                    chatId = adminChatId;
                    text = MessageFormatter.newOrder(event.payload());
                }
                case "ORDER_STATUS_CHANGED" -> {
                    JsonNode chat = event.payload() == null ? null : event.payload().get("telegramChatId");
                    if (chat == null || chat.isNull()) {
                        throw new IllegalArgumentException("payload'da 'telegramChatId' yo'q");
                    }
                    chatId = chat.asText();
                    text = MessageFormatter.statusChanged(event.payload());
                }
                default -> {
                    log.warn("Hodisa {}: noma'lum tur '{}', o'tkazib yuborildi (ack)", event.id(), type);
                    return Outcome.ACK;
                }
            }
        } catch (RuntimeException e) {
            // Buzuq hodisa (har qanday formatlash xatosi) hech qachon to'g'rilanmaydi — navbatni to'xtatmaslik uchun ack
            log.error("Hodisa {} ({}) buzuq: {} — ack qilinadi", event.id(), type, e.toString());
            return Outcome.ACK;
        }

        try {
            telegram.sendMessage(chatId, text);
            log.info("Hodisa {} ({}) yuborildi", event.id(), type);
            return Outcome.ACK;
        } catch (TelegramException e) {
            if (e.isPermanent() && "NEW_ORDER".equals(type)) {
                // Admin chatga yetmadi (admin /start yubormagan yoki ADMIN_CHAT_ID xato): buyurtmani yo'qotmaslik
                // uchun ack YO'Q; sozlama tuzalgach shu hodisa qayta yuboriladi.
                warnAdminUnreachable(event, e);
                return Outcome.STOP;
            }
            if (e.isPermanent()) {
                // Xaridor chati (bot bloklangan): qayta urinish foydasiz, navbatni to'smasin
                log.error("Hodisa {} ({}) yetkazib bo'lmaydi (doimiy xato): {} — ack qilinadi",
                        event.id(), type, e.getMessage());
                return Outcome.ACK;
            }
            if (e.retryAfterSeconds() > 0) {
                pausedUntil = clock.instant().plusSeconds(e.retryAfterSeconds());
            }
            log.warn("Hodisa {} ({}) yuborilmadi, keyingi siklda qayta uriniladi: {}",
                    event.id(), type, e.getMessage());
            return Outcome.STOP; // tartib saqlansin: Telegram ishlamasa keyingilarini ham urinmaymiz
        }
    }

    private void warnAdminUnreachable(BotEvent event, TelegramException e) {
        Instant now = clock.instant();
        if (now.isAfter(lastAdminWarn.plus(ADMIN_WARN_EVERY))) {
            lastAdminWarn = now;
            log.error("Admin chatga xabar yetmadi: admin botga /start yuborganini va ADMIN_CHAT_ID to'g'riligini "
                    + "tekshiring (hodisa {} ack qilinmadi, qayta uriniladi): {}", event.id(), e.getMessage());
        }
    }
}
