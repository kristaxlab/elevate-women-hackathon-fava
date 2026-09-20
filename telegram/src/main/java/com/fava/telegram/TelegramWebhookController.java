package com.fava.telegram;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receives Telegram webhook POSTs when the {@code webhook} Spring profile is active.
 */
@RestController
@Profile("webhook")
public class TelegramWebhookController {

	static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";
	static final String PATH = "/telegram/webhook";

	private final TelegramProperties properties;
	private final TelegramUpdateDispatcher updateDispatcher;

	public TelegramWebhookController(TelegramProperties properties, TelegramUpdateDispatcher updateDispatcher) {
		this.properties = properties;
		this.updateDispatcher = updateDispatcher;
	}

	@PostMapping(PATH)
	public ResponseEntity<Void> receive(
			@RequestBody TelegramUpdate update,
			@RequestHeader(value = SECRET_HEADER, required = false) String secretToken) {
		if (properties.hasWebhookSecretToken()
				&& !properties.webhookSecretToken().equals(secretToken)) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		updateDispatcher.dispatch(update);
		return ResponseEntity.ok().build();
	}
}
