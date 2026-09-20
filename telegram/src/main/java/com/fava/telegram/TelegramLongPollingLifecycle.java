package com.fava.telegram;

import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;

/**
 * Long-polls {@code getUpdates} on a background thread when a bot token is configured.
 * Without a token the app still starts; polling is skipped with a warning.
 * Resolves the bot identity (config username and/or {@code getMe}) once before polling.
 */
final class TelegramLongPollingLifecycle implements SmartLifecycle {

	private static final Logger log = LoggerFactory.getLogger(TelegramLongPollingLifecycle.class);
	private static final int LONG_POLL_TIMEOUT_SECONDS = 25;

	private final TelegramProperties properties;
	private final TelegramBotClient client;
	private final TelegramUpdateDispatcher updateDispatcher;
	private final BotUsernameHolder botUsernameHolder;
	private final BotUserIdHolder botUserIdHolder;

	private final Object lifecycleMonitor = new Object();
	private volatile boolean running;
	private Thread pollThread;

	TelegramLongPollingLifecycle(
			TelegramProperties properties,
			TelegramBotClient client,
			TelegramUpdateDispatcher updateDispatcher,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		this.properties = properties;
		this.client = client;
		this.updateDispatcher = updateDispatcher;
		this.botUsernameHolder = botUsernameHolder;
		this.botUserIdHolder = botUserIdHolder;
	}

	@Override
	public void start() {
		synchronized (lifecycleMonitor) {
			if (running) {
				return;
			}
			if (!properties.hasToken()) {
				log.warn("fava.telegram.bot-token is empty; skipping Telegram long polling");
				return;
			}
			clearWebhookBeforePolling();
			TelegramBotIdentityResolver.resolve(properties, client, botUsernameHolder, botUserIdHolder);
			running = true;
			pollThread = Thread.ofVirtual().name("telegram-long-poll").start(this::pollLoop);
			log.info("Telegram long polling started");
		}
	}

	@Override
	public void stop() {
		synchronized (lifecycleMonitor) {
			running = false;
			if (pollThread != null) {
				pollThread.interrupt();
				pollThread = null;
			}
		}
	}

	@Override
	public boolean isRunning() {
		return running;
	}

	/**
	 * Telegram rejects {@code getUpdates} while a webhook is set; fail loud so a leftover
	 * webhook from a prior deploy cannot silently break DM /start.
	 */
	private void clearWebhookBeforePolling() {
		try {
			client.deleteWebhook();
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("deleteWebhook interrupted before long polling", e);
		}
		catch (IOException e) {
			throw new IllegalStateException(
					"deleteWebhook failed before long polling; cannot use getUpdates while a webhook may remain: "
							+ e,
					e);
		}
	}

	private void pollLoop() {
		long offset = 0L;
		while (running) {
			try {
				List<TelegramUpdate> updates = client.getUpdates(offset, LONG_POLL_TIMEOUT_SECONDS);
				for (TelegramUpdate update : updates) {
					// Always advance offset past this update_id, even if handlers throw —
					// otherwise Telegram redelivers forever and pollLoop spins on one poison update.
					try {
						updateDispatcher.dispatch(update);
					}
					finally {
						Long updateId = update.updateId();
						if (updateId != null) {
							offset = Math.max(offset, updateId + 1L);
						}
						else {
							log.warn("Telegram update missing update_id; cannot acknowledge: {}", update);
						}
					}
				}
			}
			catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				break;
			}
			catch (IOException e) {
				if (!running) {
					break;
				}
				log.warn("Telegram getUpdates failed: {}", e.toString());
				sleepQuietly(2_000L);
			}
			catch (RuntimeException e) {
				if (!running) {
					break;
				}
				log.warn("Telegram poll loop error: {}", e.toString());
				sleepQuietly(2_000L);
			}
		}
		running = false;
		log.info("Telegram long polling stopped");
	}

	private static void sleepQuietly(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}
}
