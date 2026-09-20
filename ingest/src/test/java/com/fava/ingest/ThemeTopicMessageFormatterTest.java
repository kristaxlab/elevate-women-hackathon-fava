package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ThemeTopicMessageFormatterTest {

	@Test
	void format_escapesBodyAndUsesHtmlParseMode() {
		FormattedThemeTopicMessage formatted =
				ThemeTopicMessageFormatter.format("A & B <script> hi");

		assertThat(formatted.parseMode()).isEqualTo(FormattedThemeTopicMessage.PARSE_MODE_HTML);
		assertThat(formatted.text()).isEqualTo("A &amp; B &lt;script&gt; hi");
	}

	@Test
	void format_preservesBoldTagsAndEscapesOtherMarkup() {
		FormattedThemeTopicMessage formatted =
				ThemeTopicMessageFormatter.format("<b>Title</b>\nAuthor: A & B <script>");

		assertThat(formatted.text()).isEqualTo("<b>Title</b>\nAuthor: A &amp; B &lt;script&gt;");
	}

	@Test
	void format_withThumbnail_prependsInvisibleHttpLink() {
		FormattedThemeTopicMessage formatted = ThemeTopicMessageFormatter.format(
				"Body text", Optional.of("https://cdn.example.com/cover.jpg"));

		assertThat(formatted.text())
				.isEqualTo("<a href=\"https://cdn.example.com/cover.jpg\">&#8203;</a>Body text");
		assertThat(formatted.parseMode()).isEqualTo(FormattedThemeTopicMessage.PARSE_MODE_HTML);
	}

	@Test
	void format_withInvalidThumbnail_omitsPrefix() {
		FormattedThemeTopicMessage formatted =
				ThemeTopicMessageFormatter.format("Plain", Optional.of("ftp://nope.example/x"));

		assertThat(formatted.text()).isEqualTo("Plain");
	}

	@Test
	void format_escapesHrefQuotesInThumbnail() {
		FormattedThemeTopicMessage formatted = ThemeTopicMessageFormatter.format(
				"X", Optional.of("https://example.com/a\"b.jpg"));

		assertThat(formatted.text())
				.isEqualTo("<a href=\"https://example.com/a&quot;b.jpg\">&#8203;</a>X");
	}
}
