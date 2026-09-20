package com.fava.search;

/**
 * Smart Search reply payload: body text plus Telegram {@code parse_mode}.
 */
public record FormattedCatalogAnswer(String text, String parseMode) {

	public static final String PARSE_MODE_HTML = "HTML";

	public FormattedCatalogAnswer {
		if (text == null) {
			throw new IllegalArgumentException("text must not be null");
		}
		if (parseMode == null || parseMode.isBlank()) {
			throw new IllegalArgumentException("parseMode must not be blank");
		}
	}
}
