package com.fava.ingest;

import java.util.Optional;

/**
 * Enrichment Strategy {@code no-op}: leaves Saved Item enrichment fields empty.
 */
public final class NoOpSavedItemEnricher implements SavedItemEnricher {

	@Override
	public SavedItemEnrichment enrich(Optional<String> url, String bodyText) {
		return SavedItemEnrichment.empty();
	}
}
