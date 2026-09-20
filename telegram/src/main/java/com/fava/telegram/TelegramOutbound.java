package com.fava.telegram;

import java.util.List;

/**
 * Outbound seam for Telegram Bot API sends. Fake this in tests.
 */
public interface TelegramOutbound {

	void sendText(long chatId, String text);

	void sendTextWithInlineKeyboard(long chatId, String text, List<InlineUrlButton> buttons);

	void replyText(long chatId, long replyToMessageId, String text);

	void replyTextWithCallbackButtons(
			long chatId, long replyToMessageId, String text, List<InlineCallbackButton> buttons);

	void answerCallbackQuery(String callbackQueryId);

	void copyMessage(long chatId, long fromMessageId, long toMessageThreadId);

	/**
	 * Telegram-forwards a message into another thread in the same chat.
	 *
	 * @return {@code true} when the forward succeeded
	 */
	boolean forwardMessage(long chatId, long fromMessageId, long toMessageThreadId);

	/** Posts plain text into a forum thread. */
	void sendTextToThread(long chatId, long messageThreadId, String text);
}
