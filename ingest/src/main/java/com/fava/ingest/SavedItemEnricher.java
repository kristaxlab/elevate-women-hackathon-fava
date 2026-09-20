package com.fava.ingest;

import java.util.Optional;

/**
 * Enrichment seam for Saved Items at Filing time.
 * Returns ok or rejected; implementations may throw when the LLM is unavailable (Filing fails loudly).
 */
public interface SavedItemEnricher {

	EnrichmentResult enrich(Optional<String> url, String bodyText);
}
