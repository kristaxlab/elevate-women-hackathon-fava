package com.fava.ingest;

import com.fava.catalog.HttpUrls;
import com.fava.catalog.SourceType;
import java.util.List;
import java.util.Optional;

/**
 * Structured metadata and English body extracted for a Saved Item at Filing time (Enrichment Strategy).
 */
public record SavedItemEnrichment(
		Optional<SourceType> sourceType,
		Optional<String> title,
		Optional<String> recommendedBy,
		List<String> tags,
		Optional<String> searchText,
		String bodyText,
		Optional<String> thumbnailLink) {

	public SavedItemEnrichment {
		sourceType = sourceType == null ? Optional.empty() : sourceType;
		title = title == null ? Optional.empty() : title;
		recommendedBy = recommendedBy == null ? Optional.empty() : recommendedBy;
		searchText = searchText == null ? Optional.empty() : searchText;
		thumbnailLink = HttpUrls.normalizeOptional(thumbnailLink);
		tags = tags == null ? List.of() : List.copyOf(tags);
		if (bodyText == null || bodyText.isBlank()) {
			throw new IllegalArgumentException("bodyText must not be blank");
		}
		bodyText = bodyText.trim();
	}
}
