package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fava.classify.OpenRouterProperties;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class EnrichConfigurationTest {

	private final EnrichConfiguration config = new EnrichConfiguration();
	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void noOpStrategy_wiresNoOpWithoutApiKey() {
		SavedItemEnricher enricher = config.savedItemEnricher(
				new EnrichProperties("no-op"),
				emptyKeyProps(),
				objectMapper);

		assertThat(enricher).isInstanceOf(NoOpSavedItemEnricher.class);
	}

	@Test
	void singleLlmQueryWithoutApiKey_failsStartup() {
		assertThatThrownBy(() -> config.savedItemEnricher(
						new EnrichProperties("single-llm-query"),
						emptyKeyProps(),
						objectMapper))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("api-key");
	}

	@Test
	void singleLlmQueryWithApiKey_wiresChatEnricher() {
		SavedItemEnricher enricher = config.savedItemEnricher(
				new EnrichProperties("single-llm-query"),
				new OpenRouterProperties("sk-test", "https://openrouter.ai/api/v1", "model", "embed", 1536),
				objectMapper);

		assertThat(enricher).isInstanceOf(ChatSavedItemEnricher.class);
	}

	private static OpenRouterProperties emptyKeyProps() {
		return new OpenRouterProperties("", "https://openrouter.ai/api/v1", "model", "embed", 1536);
	}
}
