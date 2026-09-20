package com.fava.search;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Smart Search strategy selection ({@code fava.search.strategy}).
 */
@ConfigurationProperties(prefix = "fava.search")
public record SearchProperties(String strategy) {

	public static final String STRATEGY_LLM_SELECT = "llm-select";
	public static final String STRATEGY_RAG = "rag";

	public SearchProperties {
		strategy = (strategy == null || strategy.isBlank()) ? STRATEGY_LLM_SELECT : strategy.trim();
	}

	public boolean useLlmSelect() {
		return STRATEGY_LLM_SELECT.equalsIgnoreCase(strategy);
	}

	public boolean useRag() {
		return STRATEGY_RAG.equalsIgnoreCase(strategy);
	}
}
