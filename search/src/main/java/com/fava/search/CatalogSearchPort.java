package com.fava.search;

import java.util.Optional;

/**
 * Public seam for answering Catalog Questions over a Catalog's Saved Items.
 */
public interface CatalogSearchPort {

	CatalogSearchResult answer(long chatId, String question);

	/**
	 * Answers a Catalog Question, optionally forcing a Theme Topic filter (Theme Topic intake).
	 */
	default CatalogSearchResult answer(long chatId, String question, Optional<String> forcedThemeName) {
		return answer(chatId, question);
	}
}
