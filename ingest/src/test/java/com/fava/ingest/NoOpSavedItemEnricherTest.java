package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class NoOpSavedItemEnricherTest {

	@Test
	void enrich_alwaysReturnsEmpty() {
		SavedItemEnricher enricher = new NoOpSavedItemEnricher();

		SavedItemEnrichment enrichment = enricher.enrich(
				Optional.of("https://www.instagram.com/p/ABC/"), "caption");

		assertThat(enrichment).isEqualTo(SavedItemEnrichment.empty());
	}
}
