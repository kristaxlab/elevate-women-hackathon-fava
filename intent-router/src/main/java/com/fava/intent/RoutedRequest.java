package com.fava.intent;

import com.fava.ingest.ExtractedUrl;
import com.fava.ingest.InboxMessageFacts;
import java.util.List;
import java.util.Optional;

/**
 * Telegram-free summary of a Catalog message for the Intent Router.
 *
 * @param themeName Theme Topic name when {@code locus} is {@link MessageLocus#THEME}; empty otherwise
 */
public record RoutedRequest(
		long chatId,
		long messageId,
		Long threadId,
		MessageLocus locus,
		Optional<String> themeName,
		Long userId,
		String text,
		List<ExtractedUrl> urls,
		boolean forwarded,
		String forwardOriginText) {

	public RoutedRequest {
		themeName = themeName == null ? Optional.empty() : themeName;
		urls = urls == null ? List.of() : List.copyOf(urls);
		if (locus == MessageLocus.THEME && themeName.isEmpty()) {
			throw new IllegalArgumentException("themeName required for THEME locus");
		}
	}

	public InboxMessageFacts toInboxFacts() {
		return new InboxMessageFacts(
				chatId, messageId, threadId, text, urls, forwarded, forwardOriginText);
	}
}
