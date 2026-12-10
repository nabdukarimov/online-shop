package uz.shop.bot.link;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import uz.shop.bot.backend.BackendClient;
import uz.shop.bot.backend.BackendException;
import uz.shop.bot.backend.LinkResult;

class StartCommandHandlerTest {

    private final BackendClient backend = mock(BackendClient.class);
    private final StartCommandHandler handler = new StartCommandHandler(backend);

    @Test
    void validCodeLinksAccount() {
        when(backend.linkTelegram("K7P2QX", 42)).thenReturn(new LinkResult.Linked("Ali Valiyev"));

        assertThat(handler.handle(42, "private", "/start K7P2QX"))
                .contains("Akkaunt bog'landi, Ali Valiyev");
    }

    @Test
    void invalidOrExpiredCode() {
        when(backend.linkTelegram("BAD", 42)).thenReturn(new LinkResult.InvalidCode());

        assertThat(handler.handle(42, "private", "/start BAD")).isEqualTo(StartCommandHandler.INVALID_CODE);
    }

    @Test
    void tooManyAttemptsShowsMinutes() {
        when(backend.linkTelegram("X", 42)).thenReturn(new LinkResult.TooManyAttempts(840));

        assertThat(handler.handle(42, "private", "/start X")).contains("14 daqiqadan");
    }

    @Test
    void backendDownGivesFriendlyMessage() {
        when(backend.linkTelegram(anyString(), anyLong())).thenThrow(new BackendException("down"));

        assertThat(handler.handle(42, "private", "/start K7P2QX")).isEqualTo(StartCommandHandler.UNAVAILABLE);
    }

    @Test
    void startWithoutCodeOrOtherTextShowsHelp() {
        assertThat(handler.handle(42, "private", "/start")).isEqualTo(StartCommandHandler.HELP);
        assertThat(handler.handle(42, "private", "salom")).isEqualTo(StartCommandHandler.HELP);
        verify(backend, never()).linkTelegram(anyString(), anyLong());
    }

    @Test
    void groupChatsCannotBeLinkedAndOrdinaryGroupMessagesAreIgnored() {
        assertThat(handler.handle(-100, "group", "/start K7P2QX")).isEqualTo(StartCommandHandler.PRIVATE_ONLY);
        assertThat(handler.handle(-100, "group", "salom")).isNull();
        verify(backend, never()).linkTelegram(anyString(), anyLong());
    }
}
