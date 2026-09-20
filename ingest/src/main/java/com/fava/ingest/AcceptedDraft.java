package com.fava.ingest;

import java.util.List;
import java.util.Optional;

/**
 * Accepted Inbox draft ready for Filing (text/URL and/or image refs; bytes fetched at enrich time).
 */
public record AcceptedDraft(
		long chatId,
		long sourceMessageId,
		Long threadId,
		Optional<String> url,
		String bodyText,
		List<InboxImageRef> images) {

	public AcceptedDraft {
		url = url == null ? Optional.empty() : url;
		images = images == null ? List.of() : List.copyOf(images);
		if (bodyText == null) {
			throw new IllegalArgumentException("bodyText must not be null");
		}
	}

	/** Text/URL-only draft (no images). */
	public AcceptedDraft(
			long chatId,
			long sourceMessageId,
			Long threadId,
			Optional<String> url,
			String bodyText) {
		this(chatId, sourceMessageId, threadId, url, bodyText, List.of());
	}
}
