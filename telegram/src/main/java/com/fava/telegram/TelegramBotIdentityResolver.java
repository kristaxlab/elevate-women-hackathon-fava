package com.fava.telegram;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Resolves bot username / user id from config and {@code getMe} for both long-poll and webhook ingress.
 */
final class TelegramBotIdentityResolver {

	private static final Logger log = LoggerFactory.getLogger(TelegramBotIdentityResolver.class);

	private TelegramBotIdentityResolver() {
	}

	/** Long-poll style: log and continue if {@code getMe} fails. */
	static void resolve(
			TelegramProperties properties,
			TelegramBotClient client,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		resolve(properties, client, botUsernameHolder, botUserIdHolder, false);
	}

	/** Webhook style: fail startup if {@code getMe} fails. */
	static void resolveOrFail(
			TelegramProperties properties,
			TelegramBotClient client,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		resolve(properties, client, botUsernameHolder, botUserIdHolder, true);
	}

	private static void resolve(
			TelegramProperties properties,
			TelegramBotClient client,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder,
			boolean failLoud) {
		if (properties.hasConfiguredUsername()) {
			botUsernameHolder.set(properties.botUsername());
			log.info("Using configured Telegram bot username @{}", botUsernameHolder.get());
		}
		try {
			TelegramBotClient.BotIdentity me = client.getMe();
			botUserIdHolder.set(me.id());
			if (!properties.hasConfiguredUsername()) {
				botUsernameHolder.set(me.username());
				if (me.username() != null) {
					log.info("Resolved Telegram bot username via getMe: @{}", me.username());
				}
				else {
					log.warn("getMe returned no username; DM Catalog deep links will be omitted");
				}
			}
			log.info("Resolved Telegram bot user id via getMe: {}", me.id());
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			if (failLoud) {
				throw new IllegalStateException("getMe interrupted during webhook startup", e);
			}
			log.warn("getMe interrupted; bot identity incomplete");
		}
		catch (IOException e) {
			if (failLoud) {
				throw new IllegalStateException("getMe failed during webhook startup: " + e, e);
			}
			log.warn("getMe failed; bot identity incomplete: {}", e.toString());
		}
	}
}
