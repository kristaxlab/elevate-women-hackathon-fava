package com.fava.ingest;

import java.util.List;

/**
 * Telegram-agnostic facts about an Inbox candidate message.
 */
public record InboxMessageFacts(
		long chatId,
		long messageId,
		Long threadId,
		String text,
		List<ExtractedUrl> urls,
		boolean forwarded,
		String forwardOriginText,
		List<InboxImageRef> images) {

	public InboxMessageFacts {
		urls = urls == null ? List.of() : List.copyOf(urls);
		images = images == null ? List.of() : List.copyOf(images);
	}

	/** Convenience for text-only facts (no images). */
	public InboxMessageFacts(
			long chatId,
			long messageId,
			Long threadId,
			String text,
			List<ExtractedUrl> urls,
			boolean forwarded,
			String forwardOriginText) {
		this(chatId, messageId, threadId, text, urls, forwarded, forwardOriginText, List.of());
	}
}
