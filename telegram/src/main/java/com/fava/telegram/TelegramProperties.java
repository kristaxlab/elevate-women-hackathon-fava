package com.fava.telegram;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fava.telegram")
public record TelegramProperties(
		String botToken, String botUsername, String webhookUrl, String webhookSecretToken) {

	public TelegramProperties {
		botToken = botToken == null ? "" : botToken;
		botUsername = botUsername == null ? "" : botUsername;
		webhookUrl = webhookUrl == null ? "" : webhookUrl.trim();
		webhookSecretToken = webhookSecretToken == null ? "" : webhookSecretToken;
	}

	boolean hasToken() {
		return !botToken.isBlank();
	}

	boolean hasConfiguredUsername() {
		return !botUsername.isBlank();
	}

	boolean hasWebhookSecretToken() {
		return !webhookSecretToken.isBlank();
	}

	/**
	 * Webhook profile startup gate: token + public HTTPS URL required.
	 */
	void requireWebhookConfig() {
		if (!hasToken()) {
			throw new IllegalStateException(
					"webhook profile requires fava.telegram.bot-token (FAVA_TELEGRAM_BOT_TOKEN)");
		}
		if (webhookUrl.isBlank()) {
			throw new IllegalStateException(
					"webhook profile requires fava.telegram.webhook-url (FAVA_TELEGRAM_WEBHOOK_URL), "
							+ "an HTTPS URL Telegram can POST to (e.g. https://host/telegram/webhook)");
		}
		if (!webhookUrl.startsWith("https://")) {
			throw new IllegalStateException(
					"fava.telegram.webhook-url must be https:// (Telegram rejects non-HTTPS webhooks): "
							+ webhookUrl);
		}
		if (!webhookUrl.contains(TelegramWebhookController.PATH)) {
			throw new IllegalStateException(
					"fava.telegram.webhook-url must include path "
							+ TelegramWebhookController.PATH
							+ " (got "
							+ webhookUrl
							+ ")");
		}
	}
}
