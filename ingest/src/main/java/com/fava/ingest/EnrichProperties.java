package com.fava.ingest;

import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Filing Enrichment Strategy selection ({@code fava.enrich.strategy}).
 */
@ConfigurationProperties(prefix = "fava.enrich")
public record EnrichProperties(String strategy) {

	public static final String STRATEGY_SINGLE_LLM_QUERY = "single-llm-query";
	public static final String STRATEGY_NO_OP = "no-op";

	public EnrichProperties {
		strategy = (strategy == null || strategy.isBlank()) ? STRATEGY_SINGLE_LLM_QUERY : strategy.trim();
		if (!STRATEGY_SINGLE_LLM_QUERY.equalsIgnoreCase(strategy)
				&& !STRATEGY_NO_OP.equalsIgnoreCase(strategy)) {
			throw new IllegalArgumentException(
					"Unknown fava.enrich.strategy '" + strategy
							+ "' (expected single-llm-query or no-op)");
		}
		strategy = strategy.toLowerCase(Locale.ROOT);
	}

	public boolean useSingleLlmQuery() {
		return STRATEGY_SINGLE_LLM_QUERY.equalsIgnoreCase(strategy);
	}

	public boolean useNoOp() {
		return STRATEGY_NO_OP.equalsIgnoreCase(strategy);
	}
}
