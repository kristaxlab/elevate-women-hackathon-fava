package com.fava.intent;

/**
 * Outbound seam for Intent Router participant-facing replies, General posts, and message forwards.
 */
public interface ParticipantNotifyPort {

	/**
	 * @param parseMode Telegram {@code parse_mode} (e.g. {@code HTML}), or {@code null} for plain text
	 */
	void replyToMessage(long chatId, long messageId, String text, String parseMode);

	default void replyToMessage(long chatId, long messageId, String text) {
		replyToMessage(chatId, messageId, text, null);
	}

	/** Posts plain text into a forum thread (e.g. General). */
	void sendToThread(long chatId, long messageThreadId, String text);

	/**
	 * Telegram-forwards a message into another thread in the same chat.
	 *
	 * @return {@code true} when the forward succeeded
	 */
	boolean forwardMessageToThread(long chatId, long fromMessageId, long toMessageThreadId);
}
