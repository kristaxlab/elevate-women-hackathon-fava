package com.fava.telegram;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/**
 * Registers the HTTPS webhook with Telegram when the {@code webhook} profile is active.
 * Missing token/URL or Bot API failure fails startup loudly.
 */
final class TelegramWebhookLifecycle implements SmartLifecycle {

	private static final Logger log = LoggerFactory.getLogger(TelegramWebhookLifecycle.class);

	private final TelegramProperties properties;
	private final TelegramBotClient client;
	private final BotUsernameHolder botUsernameHolder;
	private final BotUserIdHolder botUserIdHolder;

	private final Object lifecycleMonitor = new Object();
	private volatile boolean running;

	TelegramWebhookLifecycle(
			TelegramProperties properties,
			TelegramBotClient client,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		this.properties = properties;
		this.client = client;
		this.botUsernameHolder = botUsernameHolder;
		this.botUserIdHolder = botUserIdHolder;
	}

	@Override
	public void start() {
		synchronized (lifecycleMonitor) {
			if (running) {
				return;
			}
			properties.requireWebhookConfig();
			TelegramBotIdentityResolver.resolveOrFail(
					properties, client, botUsernameHolder, botUserIdHolder);
			try {
				client.setWebhook(properties.webhookUrl(), properties.webhookSecretToken());
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("setWebhook interrupted", e);
			}
			catch (IOException e) {
				throw new IllegalStateException("setWebhook failed: " + e, e);
			}
			running = true;
			log.info("Telegram webhook registered at {}", properties.webhookUrl());
		}
	}

	@Override
	public void stop() {
		synchronized (lifecycleMonitor) {
			if (!running) {
				return;
			}
			running = false;
			try {
				client.deleteWebhook();
				log.info("Telegram webhook deleted");
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				log.warn("deleteWebhook interrupted on shutdown");
			}
			catch (IOException e) {
				log.warn("deleteWebhook failed on shutdown: {}", e.toString());
			}
		}
	}

	@Override
	public boolean isRunning() {
		return running;
	}
}
