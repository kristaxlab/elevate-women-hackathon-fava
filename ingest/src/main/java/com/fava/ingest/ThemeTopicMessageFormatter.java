package com.fava.ingest;

import com.fava.catalog.HttpUrls;
import java.util.Optional;

/**
 * Formats the Theme Topic Filing body for Telegram HTML: escapes visible text, restores allowed
 * {@code <b>} tags from enrichment, and optionally prepends an invisible zero-width link so
 * Telegram can show a link-preview thumbnail.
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
		String escapedBody = allowBoldTags(escapeHtml(bodyText));
		Optional<String> thumb = HttpUrls.normalizeOptional(thumbnailLink);
		String text = thumb
				.map(url -> "<a href=\"" + escapeHref(url) + "\">&#8203;</a>" + escapedBody)
				.orElse(escapedBody);
		return new FormattedThemeTopicMessage(text, FormattedThemeTopicMessage.PARSE_MODE_HTML);
	}

	/** After full escape, re-enable only exact {@code <b>}/{@code </b>} from enrichment. */
	static String allowBoldTags(String escaped) {
		return escaped.replace("&lt;b&gt;", "<b>").replace("&lt;/b&gt;", "</b>");
	}

	static String escapeHtml(String raw) {
		return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static String escapeHref(String url) {
		return escapeHtml(url.trim()).replace("\"", "&quot;");
	}
}
