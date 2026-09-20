package com.fava.search;

import java.util.Locale;
import java.util.Optional;

/**
 * Formats a {@link CatalogSearchResult} for a Smart Search Telegram reply (HTML).
 */
public final class CatalogAnswerFormatter {

	private CatalogAnswerFormatter() {
	}

	public static FormattedCatalogAnswer format(CatalogSearchResult result) {
		String text = switch (result) {
			case CatalogSearchResult.NothingFound nothing -> escapeHtml(nothing.message());
			case CatalogSearchResult.Unavailable unavailable -> escapeHtml(unavailable.message());
			case CatalogSearchResult.Answer answer -> formatAnswer(answer);
		};
		return new FormattedCatalogAnswer(text, FormattedCatalogAnswer.PARSE_MODE_HTML);
	}

	private static String formatAnswer(CatalogSearchResult.Answer answer) {
		StringBuilder sb = new StringBuilder();
		String intro = answer.intro().trim();
		if (!intro.isEmpty()) {
			sb.append(escapeHtml(intro));
		}
		if (!answer.items().isEmpty()) {
			if (!sb.isEmpty()) {
				sb.append("\n\n");
			}
			int n = 1;
			for (CatalogSearchResult.Citation item : answer.items()) {
				if (n > 1) {
					sb.append('\n');
				}
				sb.append(n).append(". ");
				Optional<String> href = linkHref(item);
				if (href.isPresent()) {
					sb.append("<a href=\"")
							.append(escapeHref(href.get()))
							.append("\">")
							.append(escapeHtml(item.title()))
							.append("</a>");
				}
				else {
					sb.append(escapeHtml(item.title()));
				}
				item.sourceType().ifPresent(type -> sb.append(" (").append(escapeHtml(type)).append(')'));
				item.comment().ifPresent(comment -> sb.append('\n').append("   ").append(escapeHtml(comment)));
				n++;
			}
		}
		return sb.toString();
	}

	/** Theme Topic deep link wins; else http(s) web URL; else none. */
	private static Optional<String> linkHref(CatalogSearchResult.Citation item) {
		Optional<String> theme = item.themeTopicLink().filter(CatalogAnswerFormatter::isHttpOrHttps);
		if (theme.isPresent()) {
			return theme;
		}
		return item.url().filter(CatalogAnswerFormatter::isHttpOrHttps);
	}

	private static boolean isHttpOrHttps(String url) {
		String trimmed = url.trim();
		String lower = trimmed.toLowerCase(Locale.ROOT);
		return lower.startsWith("https://") || lower.startsWith("http://");
	}

	static String escapeHtml(String raw) {
		return raw.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static String escapeHref(String url) {
		return escapeHtml(url.trim()).replace("\"", "&quot;");
	}
}
