package com.fava.ingest;

import java.util.List;
import java.util.Optional;

/**
 * Outbound seam for Filing: post enriched text into a Theme Topic thread, reply on Inbox,
 * ask for a Theme Topic pick via callback buttons, and answer callback queries.
 * Fake this in tests; no live Telegram HTTP.
 */
public interface FilingPort {

	/**
	 * Posts text into a Theme Topic thread (enriched Saved Item body).
	 *
	 * @param parseMode Telegram {@code parse_mode} (e.g. {@code HTML}), or {@code null} for plain text
	 * @return the Theme Topic message id when known; empty if send failed or id could not be read
	 */
	Optional<Long> sendTextToThread(long chatId, long messageThreadId, String text, String parseMode);

	void replyToMessage(long chatId, long replyToMessageId, String text);

	void replyWithCallbackButtons(
			long chatId, long replyToMessageId, String text, List<FilingCallbackButton> buttons);

	void answerCallbackQuery(String callbackQueryId);
}
