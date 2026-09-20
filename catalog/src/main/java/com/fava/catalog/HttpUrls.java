package com.fava.catalog;

import java.util.Locale;
import java.util.Optional;

/**
 * Light http(s) URL checks shared by Saved Item fields that store web links.
 */
public final class HttpUrls {

	private HttpUrls() {
	}

	public static boolean isHttpOrHttps(String url) {
		if (url == null || url.isBlank()) {
			return false;
		}
		String lower = url.trim().toLowerCase(Locale.ROOT);
		return lower.startsWith("https://") || lower.startsWith("http://");
	}

	/** Blank or non-http(s) → empty; otherwise trimmed URL. */
	public static Optional<String> normalizeOptional(Optional<String> raw) {
		if (raw == null || raw.isEmpty()) {
			return Optional.empty();
		}
		String trimmed = raw.get().trim();
		if (!isHttpOrHttps(trimmed)) {
			return Optional.empty();
		}
		return Optional.of(trimmed);
	}
}
