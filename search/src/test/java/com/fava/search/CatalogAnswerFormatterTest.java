package com.fava.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CatalogAnswerFormatterTest {

	@Test
	void formatsRankedListWithThemeTopicDeepLinks() {
		FormattedCatalogAnswer formatted = CatalogAnswerFormatter.format(new CatalogSearchResult.Answer(
				"Here are 1 matching saves.",
				List.of(new CatalogSearchResult.Citation(
						"Pilates reformer tip",
						Optional.of("article"),
						Optional.of("https://example.com/pilates"),
						Optional.of("https://t.me/c/777/9001")))));

		assertThat(formatted.text()).isEqualTo("""
				Here are 1 matching saves.

				1. <a href="https://t.me/c/777/9001">Pilates reformer tip</a> (article)""".stripIndent().trim());
		assertThat(formatted.parseMode()).isEqualTo(FormattedCatalogAnswer.PARSE_MODE_HTML);
	}

	@Test
	void formatsPerItemCommentOnNextLine() {
		FormattedCatalogAnswer formatted = CatalogAnswerFormatter.format(new CatalogSearchResult.Answer(
				"Two saves that match.",
				List.of(new CatalogSearchResult.Citation(
						"Pilates reformer tip",
						Optional.of("article"),
						Optional.of("https://example.com/pilates"),
						Optional.of("https://t.me/c/777/9001"),
						Optional.of("Direct pilates tip")))));

		assertThat(formatted.text()).isEqualTo("""
				Two saves that match.

				1. <a href="https://t.me/c/777/9001">Pilates reformer tip</a> (article)
				   Direct pilates tip""".stripIndent().trim());
	}

	@Test
	void prefersThemeTopicLinkOverUrl() {
		FormattedCatalogAnswer formatted = CatalogAnswerFormatter.format(new CatalogSearchResult.Answer(
				"Found it.",
				List.of(new CatalogSearchResult.Citation(
						"Tip",
						Optional.empty(),
						Optional.of("https://example.com/x"),
						Optional.of("https://t.me/c/1/2")))));

		assertThat(formatted.text()).contains("https://t.me/c/1/2");
		assertThat(formatted.text()).doesNotContain("https://example.com/x");
	}

	@Test
	void formatsNothingFoundAsPlainMessage() {
		assertThat(CatalogAnswerFormatter.format(
						new CatalogSearchResult.NothingFound(CatalogSearchService.NOTHING_FOUND_MESSAGE))
				.text())
				.isEqualTo(CatalogSearchService.NOTHING_FOUND_MESSAGE);
	}

	@Test
	void formatsUnavailableAsPlainMessage() {
		assertThat(CatalogAnswerFormatter.format(
						new CatalogSearchResult.Unavailable(UnavailableCatalogSearchService.AI_UNAVAILABLE_MESSAGE))
				.text())
				.isEqualTo(UnavailableCatalogSearchService.AI_UNAVAILABLE_MESSAGE);
	}
}
