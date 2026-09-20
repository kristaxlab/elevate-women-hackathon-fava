package com.fava.ingest;

/**
 * Theme Topic Filing payload: body text plus Telegram {@code parse_mode}.
 */
public record FormattedThemeTopicMessage(String text, String parseMode) {

	public static final String PARSE_MODE_HTML = "HTML";

	public FormattedThemeTopicMessage {
		if (text == null || text.isBlank()) {
			throw new IllegalArgumentException("text must not be blank");
		}
		if (parseMode == null || parseMode.isBlank()) {
			throw new IllegalArgumentException("parseMode must not be blank");
		}
	}
}
