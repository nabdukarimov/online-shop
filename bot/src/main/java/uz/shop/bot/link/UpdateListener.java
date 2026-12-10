package uz.shop.bot.link;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;
import uz.shop.bot.telegram.TelegramUpdate;

/**
 * Telegram'dan foydalanuvchi xabarlarini long polling bilan oladi ({@code getUpdates}, 25 s kutish).
 * Alohida oqimda ishlaydi — hodisalarni tarqatish ({@code EventDispatcher}) bunga kutib qolmaydi.
 * Webhook emas: bot tashqaridan kiriladigan port ochmaydi, lokal kompyuterda ham ishlaydi.
 */
@Component
public class UpdateListener implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(UpdateListener.class);
    private static final int LONG_POLL_SECONDS = 25;

    private final TelegramClient telegram;
    private final StartCommandHandler handler;
    private volatile boolean running;
    private Thread thread;
    private long offset;

    public UpdateListener(TelegramClient telegram, StartCommandHandler handler) {
        this.telegram = telegram;
        this.handler = handler;
    }

    @Override
    public void start() {
        running = true;
        thread = Thread.ofPlatform().name("telegram-updates").start(this::loop);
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

    private void loop() {
        String lastError = null;
        while (running) {
            try {
                List<TelegramUpdate> updates = telegram.getUpdates(offset, LONG_POLL_SECONDS);
                if (lastError != null) {
                    log.info("Telegram bilan aloqa tiklandi");
                    lastError = null;
                }
                for (TelegramUpdate update : updates) {
                    // offset avval suriladi: bitta xabardagi xato butun navbatni to'xtatib qo'ymasin.
                    offset = update.updateId() + 1;
                    process(update);
                }
            } catch (TelegramException e) {
                if (!e.getMessage().equals(lastError)) {
                    log.warn("Telegram xabarlarini olib bo'lmadi — {}", e.getMessage());
                    lastError = e.getMessage();
                }
                sleep(5_000);
            } catch (RuntimeException e) {
                log.error("Kutilmagan xato: {}", e.getClass().getSimpleName());
                sleep(5_000);
            }
        }
    }

    void process(TelegramUpdate update) {
        if (update.chatId() == null) {
            return;
        }
        String reply = handler.handle(update.chatId(), update.chatType(), update.text());
        if (reply == null) {
            return;
        }
        try {
            telegram.sendMessage(update.chatId(), reply);
        } catch (TelegramException e) {
            log.warn("Javob yuborilmadi — {}", e.getMessage());
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
    }
}
