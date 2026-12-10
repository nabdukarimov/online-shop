package uz.shop.bot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import uz.shop.bot.config.BotConfig;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;
import uz.shop.bot.telegram.Update;

import java.util.List;

/** Telegram `getUpdates` long polling (alohida oqimda). Xato bo'lsa log va kutib qayta urinish. */
public class UpdatePoller implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(UpdatePoller.class);
    private static final long ERROR_PAUSE_MS = 5_000;

    private final TelegramClient telegram;
    private final LinkCommandHandler handler;
    private volatile boolean running;
    private Thread thread;
    private long offset = 0;
    private static final long MAX_PAUSE_MS = 300_000;

    public UpdatePoller(TelegramClient telegram, LinkCommandHandler handler) {
        this.telegram = telegram;
        this.handler = handler;
    }

    /** Bitta getUpdates so'rovi; testlar to'g'ridan-to'g'ri chaqiradi. */
    void pollOnce(int timeoutSeconds) {
        List<Update> updates = telegram.getUpdates(offset, timeoutSeconds);
        for (Update u : updates) {
            // Keyingi so'rovda offset oshadi => Telegram bu update'ni qayta bermaydi
            offset = Math.max(offset, u.updateId() + 1);
            // Faqat shaxsiy chat: guruhga akkaunt bog'lanib qolmasin
            if (u.chatId() != null && "private".equals(u.chatType())) {
                try {
                    handler.onMessage(u.chatId(), u.text());
                } catch (RuntimeException e) {
                    log.error("Xabarni qayta ishlashda xato: {}", e.toString());
                }
            }
        }
    }

    private void loop() {
        while (running) {
            try {
                pollOnce(BotConfig.LONG_POLL_SECONDS);
            } catch (TelegramException e) {
                long pause = pauseMillis(e);
                log.warn("getUpdates xato, {} s dan keyin qayta uriniladi: {}", pause / 1000, e.getMessage());
                sleep(pause);
            } catch (RuntimeException e) {
                log.error("getUpdates siklida kutilmagan xato: {}", e.toString());
                sleep(ERROR_PAUSE_MS);
            }
        }
    }

    /** 429 da Telegram'ning `retry_after` qiymati (chegaralangan), aks holda standart pauza. */
    static long pauseMillis(TelegramException e) {
        long s = e.retryAfterSeconds();
        return s > 0 ? Math.min(s * 1000, MAX_PAUSE_MS) : ERROR_PAUSE_MS;
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }

    @Override
    public void start() {
        running = true;
        thread = new Thread(this::loop, "telegram-updates");
        thread.setDaemon(true);
        thread.start();
        log.info("Telegram long polling ishga tushdi");
    }

    @Override
    public void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
