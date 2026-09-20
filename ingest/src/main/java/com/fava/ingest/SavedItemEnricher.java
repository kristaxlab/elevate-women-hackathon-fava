package com.fava.ingest;

import java.util.Optional;
import java.util.List;

/**
 * Enrichment seam for Saved Items at Filing time.
 * Returns ok or rejected; implementations may throw when the LLM is unavailable (Filing fails loudly).
 */
public interface SavedItemEnricher {

	EnrichmentResult enrich(Optional<String> url, String bodyText);

	/**
	 * Enrich with optional downloaded screenshot bytes for vision. Default rejects images loudly.
	 */
	default EnrichmentResult enrich(
			Optional<String> url, String bodyText, List<DownloadedImage> images) {
		if (images != null && !images.isEmpty()) {
			throw new IllegalStateException("Saved Item enrichment unavailable for images");
		}
		return enrich(url, bodyText);
	}
}
