package com.fava.ingest;

import java.util.Optional;

/**
 * Enrichment Strategy {@code no-op}: Filing requires an LLM; this strategy always fails loudly.
 */
public final class NoOpSavedItemEnricher implements SavedItemEnricher {

	@Override
	public EnrichmentResult enrich(Optional<String> url, String bodyText) {
		throw new IllegalStateException("Saved Item enrichment unavailable");
	}
}
