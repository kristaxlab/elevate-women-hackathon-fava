package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;

/**
 * Shared dispatcher path used by long polling and webhook — DM /start must keep working.
 */
class TelegramUpdateDispatcherDmStartTest {

	private static final String WELCOME = "Welcome to Fava — your personal Catalog bot.";
	private static final String BOT_USERNAME = "fava_test_bot";

	@Test
	void dispatch_privateStart_sendsWelcomeViaDmHandler() {
		RecordingOutbound outbound = new RecordingOutbound();
		StaticMessageSource messages = new StaticMessageSource();
		messages.addMessage("fava.dm.start", Locale.ENGLISH, WELCOME);
		messages.addMessage("fava.dm.fallback", Locale.ENGLISH, "fallback");
		DmUpdateHandler dm = new DmUpdateHandler(messages, outbound, () -> BOT_USERNAME);
		TelegramUpdateDispatcher dispatcher = new TelegramUpdateDispatcher(dm, mock(GroupUpdateHandler.class));

		dispatcher.dispatch(new TelegramUpdate(
				1L,
				new TelegramMessage(
						10L,
						new TelegramChat(42L, "private"),
						"/start",
						List.of(new TelegramMessageEntity("bot_command", 0, 6)))));

		assertThat(outbound.keyboardSent).hasSize(1);
		assertThat(outbound.keyboardSent.getFirst().text()).isEqualTo(WELCOME);
	}

	private static final class RecordingOutbound implements TelegramOutbound {
		final List<KeyboardSent> keyboardSent = new ArrayList<>();

		@Override
		public void sendText(long chatId, String text) {
		}

		@Override
		public void sendTextWithInlineKeyboard(long chatId, String text, List<InlineUrlButton> buttons) {
			keyboardSent.add(new KeyboardSent(chatId, text, List.copyOf(buttons)));
		}

		@Override
		public void replyText(long chatId, long replyToMessageId, String text) {
		}

		@Override
		public void replyTextWithCallbackButtons(
				long chatId, long replyToMessageId, String text, List<InlineCallbackButton> buttons) {
		}

		@Override
		public void answerCallbackQuery(String callbackQueryId) {
		}

		@Override
		public void copyMessage(long chatId, long fromMessageId, long toMessageThreadId) {
		}

		@Override
		public boolean forwardMessage(long chatId, long fromMessageId, long toMessageThreadId) {
			return true;
		}

		@Override
		public void sendTextToThread(long chatId, long messageThreadId, String text) {
		}

		record KeyboardSent(long chatId, String text, List<InlineUrlButton> buttons) {
		}
	}
}
