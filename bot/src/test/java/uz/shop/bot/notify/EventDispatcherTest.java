package uz.shop.bot.notify;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import uz.shop.bot.TestEvents;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.telegram.TelegramClient;
import uz.shop.bot.telegram.TelegramException;

class EventDispatcherTest {

    private static final long ADMIN = 111;
    private final BackendClient backend = mock(BackendClient.class);
    private final TelegramClient telegram = mock(TelegramClient.class);
    private final EventDispatcher dispatcher = new EventDispatcher(backend, telegram, new MessageFormatter(ADMIN));

    @Test
    void sendsThenAcksEachEventInOrder() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE))
                .thenReturn(List.of(TestEvents.newOrder(1), TestEvents.statusChanged(2, "CONFIRMED")));

        dispatcher.poll();

        InOrder order = inOrder(telegram, backend);
        order.verify(telegram).sendMessage(eq(ADMIN), contains("Yangi buyurtma #1024"));
        order.verify(backend).ack(1);
        order.verify(telegram).sendMessage(eq(555L), contains("Tasdiqlandi"));
        order.verify(backend).ack(2);
    }

    @Test
    void temporaryTelegramErrorStopsWithoutAckSoEventIsRetried() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE))
                .thenReturn(List.of(TestEvents.newOrder(1), TestEvents.statusChanged(2, "CONFIRMED")));
        doThrow(new TelegramException("Telegram 502", false)).when(telegram).sendMessage(eq(ADMIN), anyString());

        dispatcher.poll();

        verify(backend, never()).ack(anyLong());
        // tartib saqlanadi: birinchisi o'tmaguncha ikkinchisi yuborilmaydi
        verify(telegram, never()).sendMessage(eq(555L), anyString());
    }

    @Test
    void customerWhoBlockedBotIsSkippedSoQueueDoesNotStall() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE))
                .thenReturn(List.of(TestEvents.statusChanged(2, "CONFIRMED"), TestEvents.newOrder(3)));
        doThrow(new TelegramException("Telegram 403 Forbidden: bot was blocked by the user", true))
                .when(telegram).sendMessage(eq(555L), anyString());

        dispatcher.poll();

        verify(backend).ack(2);
        verify(telegram).sendMessage(eq(ADMIN), anyString());
        verify(backend).ack(3);
    }

    @Test
    void wrongAdminChatIsNotAckedSoOrdersAreNotLost() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE)).thenReturn(List.of(TestEvents.newOrder(1)));
        doThrow(new TelegramException("Telegram 400 Bad Request: chat not found", true))
                .when(telegram).sendMessage(eq(ADMIN), anyString());

        dispatcher.poll();

        verify(backend, never()).ack(anyLong());
    }

    @Test
    void unknownEventIsAckedWithoutSending() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE))
                .thenReturn(List.of(TestEvents.event(9, "FUTURE_TYPE", "{\"orderId\": 1}")));

        dispatcher.poll();

        verify(telegram, never()).sendMessage(anyLong(), anyString());
        verify(backend).ack(9);
    }

    @Test
    void backendDownDoesNotThrow() {
        when(backend.fetchEvents(EventDispatcher.BATCH_SIZE)).thenThrow(new BackendException("ulanib bo'lmadi"));

        dispatcher.poll();

        verify(telegram, never()).sendMessage(anyLong(), anyString());
    }
}
