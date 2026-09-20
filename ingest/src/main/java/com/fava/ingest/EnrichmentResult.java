package com.fava.ingest;

/**
 * Outcome of Saved Item enrichment at Filing time.
 */
public sealed interface EnrichmentResult {

	/** Enrichment succeeded; English body and metadata are ready to persist. */
	record Ok(SavedItemEnrichment enrichment) implements EnrichmentResult {
		public Ok {
			if (enrichment == null) {
				throw new IllegalArgumentException("enrichment is required");
			}
			if (enrichment.bodyText() == null || enrichment.bodyText().isBlank()) {
				throw new IllegalArgumentException("enriched bodyText is required");
			}
		}
	}

	/** Invalid save request; Participant-facing message explains what was missing. */
	record Rejected(String message) implements EnrichmentResult {
		public Rejected {
			if (message == null || message.isBlank()) {
				throw new IllegalArgumentException("rejection message is required");
			}
			message = message.trim();
		}
	}
}
