package com.fava.ingest;

import com.fava.catalog.SavedItem;

/**
 * Outcome of Filing an Accepted draft into a Catalog.
 */
public sealed interface FilingResult {

	record Filed(String themeName, SavedItem item) implements FilingResult {
	}

	record AlreadyFiled(String themeName) implements FilingResult {
	}

	/** Low-confidence Classifier Decision: asked Participant to pick a Theme Topic; not persisted yet. */
	record AwaitingThemePick() implements FilingResult {
	}

	/** Enrichment or Filing failed loudly; Participant was notified; nothing persisted for this attempt. */
	record Failed(String message) implements FilingResult {
	}
}
