package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.junit.jupiter.api.Test;

class TelegramWebhookLifecycleTest {

	@Test
	void start_whenWebhookConfigMissing_failsLoudly() {
		TelegramProperties props = new TelegramProperties("tok", null, "", null);
		TelegramWebhookLifecycle lifecycle = new TelegramWebhookLifecycle(
				props,
				mock(TelegramBotClient.class),
				new BotUsernameHolder(),
				new BotUserIdHolder());

		assertThatThrownBy(lifecycle::start)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("webhook-url");
	}

	@Test
	void start_registersWebhookAndResolvesIdentity() throws Exception {
		TelegramProperties props = new TelegramProperties(
				"tok", "configured_bot", "https://example.com/telegram/webhook", "sec");
		TelegramBotClient client = mock(TelegramBotClient.class);
		when(client.getMe()).thenReturn(new TelegramBotClient.BotIdentity(99L, "configured_bot"));
		BotUsernameHolder username = new BotUsernameHolder();
		BotUserIdHolder userId = new BotUserIdHolder();
		TelegramWebhookLifecycle lifecycle = new TelegramWebhookLifecycle(props, client, username, userId);

		lifecycle.start();

		verify(client).setWebhook("https://example.com/telegram/webhook", "sec");
		verify(client).getMe();
		assertThat(username.get()).isEqualTo("configured_bot");
		assertThat(userId.get()).isEqualTo(99L);
		assertThat(lifecycle.isRunning()).isTrue();
	}

	@Test
	void stop_deletesWebhook() throws Exception {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "https://example.com/telegram/webhook", null);
		TelegramBotClient client = mock(TelegramBotClient.class);
		when(client.getMe()).thenReturn(new TelegramBotClient.BotIdentity(1L, "bot"));
		TelegramWebhookLifecycle lifecycle =
				new TelegramWebhookLifecycle(props, client, new BotUsernameHolder(), new BotUserIdHolder());
		lifecycle.start();

		lifecycle.stop();

		verify(client).deleteWebhook();
		assertThat(lifecycle.isRunning()).isFalse();
	}

	@Test
	void start_whenSetWebhookFails_failsLoudly() throws Exception {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "https://example.com/telegram/webhook", null);
		TelegramBotClient client = mock(TelegramBotClient.class);
		when(client.getMe()).thenReturn(new TelegramBotClient.BotIdentity(1L, "bot"));
		org.mockito.Mockito.doThrow(new IOException("nope"))
				.when(client)
				.setWebhook(anyString(), eq(""));
		TelegramWebhookLifecycle lifecycle =
				new TelegramWebhookLifecycle(props, client, new BotUsernameHolder(), new BotUserIdHolder());

		assertThatThrownBy(lifecycle::start)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("setWebhook");
	}

	@Test
	void start_whenGetMeFails_failsLoudly() throws Exception {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "https://example.com/telegram/webhook", null);
		TelegramBotClient client = mock(TelegramBotClient.class);
		when(client.getMe()).thenThrow(new IOException("down"));
		TelegramWebhookLifecycle lifecycle =
				new TelegramWebhookLifecycle(props, client, new BotUsernameHolder(), new BotUserIdHolder());

		assertThatThrownBy(lifecycle::start)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("getMe");
	}
}
