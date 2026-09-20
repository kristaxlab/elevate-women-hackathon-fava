package com.fava.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchPropertiesTest {

	@Test
	void defaultsToLlmSelectWhenUnset() {
		assertThat(new SearchProperties(null).strategy()).isEqualTo(SearchProperties.STRATEGY_LLM_SELECT);
		assertThat(new SearchProperties("").useLlmSelect()).isTrue();
		assertThat(new SearchProperties("  ").useLlmSelect()).isTrue();
	}

	@Test
	void recognizesRagStrategy() {
		SearchProperties properties = new SearchProperties("rag");
		assertThat(properties.useRag()).isTrue();
		assertThat(properties.useLlmSelect()).isFalse();
	}
}
