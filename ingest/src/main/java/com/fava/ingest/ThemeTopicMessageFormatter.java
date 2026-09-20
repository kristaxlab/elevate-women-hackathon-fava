package com.fava.ingest;

import java.util.Locale;
import java.util.Optional;

/**
 * Formats the Theme Topic Filing body for Telegram HTML: escapes visible text and optionally
 * prepends an invisible zero-width link so Telegram can show a link-preview thumbnail.
 */
public final class ThemeTopicMessageFormatter {

	private ThemeTopicMessageFormatter() {
	}

	public static FormattedThemeTopicMessage format(String bodyText) {
		return format(bodyText, Optional.empty());
	}

	public static FormattedThemeTopicMessage format(String bodyText, Optional<String> thumbnailLink) {
		if (bodyText == null || bodyText.isBlank()) {
			throw new IllegalArgumentException("bodyText must not be blank");
		}
		String escapedBody = escapeHtml(bodyText);
		Optional<String> thumb = thumbnailLink == null
				? Optional.empty()
				: thumbnailLink.filter(ThemeTopicMessageFormatter::isHttpOrHttps);
		String text = thumb
				.map(url -> "<a href=\"" + escapeHref(url) + "\">&#8203;</a>" + escapedBody)
				.orElse(escapedBody);
		return new FormattedThemeTopicMessage(text, FormattedThemeTopicMessage.PARSE_MODE_HTML);
	}

	static boolean isHttpOrHttps(String url) {
		if (url == null || url.isBlank()) {
			return false;
		}
		String lower = url.trim().toLowerCase(Locale.ROOT);
		return lower.startsWith("https://") || lower.startsWith("http://");
	}

	static String escapeHtml(String raw) {
		return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static String escapeHref(String url) {
		return escapeHtml(url.trim()).replace("\"", "&quot;");
	}
}
