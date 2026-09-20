package com.fava.ingest;

import java.util.Optional;

/**
 * Enrichment seam for Saved Items at Filing time. Implementations may throw; Filing fails loudly.
 */
public interface SavedItemEnricher {

	SavedItemEnrichment enrich(Optional<String> url, String bodyText);
}
