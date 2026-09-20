package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class NoOpSavedItemEnricherTest {

	@Test
	void enrich_throwsBecauseLlmIsRequired() {
		SavedItemEnricher enricher = new NoOpSavedItemEnricher();

		assertThatThrownBy(() -> enricher.enrich(
						Optional.of("https://example.com"), "caption"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("unavailable");
	}
}
