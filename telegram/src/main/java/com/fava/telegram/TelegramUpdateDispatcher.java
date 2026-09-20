package com.fava.telegram;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fans each Bot API update out to DM and group handlers. Handler failures are logged
 * and swallowed so ingress (long poll or webhook) can acknowledge the update.
 */
final class TelegramUpdateDispatcher {

	private static final Logger log = LoggerFactory.getLogger(TelegramUpdateDispatcher.class);

	private final DmUpdateHandler dmUpdateHandler;
	private final GroupUpdateHandler groupUpdateHandler;

	TelegramUpdateDispatcher(DmUpdateHandler dmUpdateHandler, GroupUpdateHandler groupUpdateHandler) {
		this.dmUpdateHandler = dmUpdateHandler;
		this.groupUpdateHandler = groupUpdateHandler;
	}

	void dispatch(TelegramUpdate update) {
		try {
			dmUpdateHandler.handle(update);
			groupUpdateHandler.handle(update);
		}
		catch (RuntimeException e) {
			log.warn("Failed handling Telegram update_id={}: {}", update.updateId(), e.toString());
		}
	}
}
