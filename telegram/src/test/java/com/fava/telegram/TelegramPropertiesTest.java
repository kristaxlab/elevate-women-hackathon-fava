package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TelegramPropertiesTest {

	@Test
	void requireWebhookConfig_whenHttpsUrlAndToken_passes() {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "https://example.com/telegram/webhook", "secret");

		assertThatCode(props::requireWebhookConfig).doesNotThrowAnyException();
		assertThat(props.hasWebhookSecretToken()).isTrue();
	}

	@Test
	void requireWebhookConfig_whenTokenMissing_failsLoudly() {
		TelegramProperties props = new TelegramProperties(
				"", null, "https://example.com/telegram/webhook", null);

		assertThatThrownBy(props::requireWebhookConfig)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("bot-token");
	}

	@Test
	void requireWebhookConfig_whenUrlNotHttps_failsLoudly() {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "http://example.com/telegram/webhook", null);

		assertThatThrownBy(props::requireWebhookConfig)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("https");
	}

	@Test
	void requireWebhookConfig_whenUrlBlank_failsLoudly() {
		TelegramProperties props = new TelegramProperties("tok", null, "  ", null);

		assertThatThrownBy(props::requireWebhookConfig)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("webhook-url");
	}

	@Test
	void requireWebhookConfig_whenUrlMissingControllerPath_failsLoudly() {
		TelegramProperties props = new TelegramProperties(
				"tok", null, "https://example.com/hooks/telegram", null);

		assertThatThrownBy(props::requireWebhookConfig)
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("/telegram/webhook");
	}
}
