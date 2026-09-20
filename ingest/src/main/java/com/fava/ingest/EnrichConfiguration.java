package com.fava.ingest;

import com.fava.classify.ChatModelPort;
import com.fava.classify.OpenAiCompatibleChatModel;
import com.fava.classify.OpenRouterProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties({EnrichProperties.class, OpenRouterProperties.class})
public class EnrichConfiguration {

	@Bean
	SavedItemEnricher savedItemEnricher(
			EnrichProperties enrichProperties,
			OpenRouterProperties openRouterProperties,
			ObjectMapper objectMapper) {
		if (enrichProperties.useNoOp()) {
			return new NoOpSavedItemEnricher();
		}
		if (!enrichProperties.useSingleLlmQuery()) {
			throw new IllegalStateException(
					"Unknown fava.enrich.strategy '" + enrichProperties.strategy()
							+ "' (expected single-llm-query or no-op)");
		}
		if (!openRouterProperties.hasApiKey()) {
			throw new IllegalStateException(
					"fava.enrich.strategy=single-llm-query requires fava.openrouter.api-key "
							+ "(set FAVA_OPENROUTER_API_KEY or use fava.enrich.strategy=no-op)");
		}
		ChatModelPort chat = new OpenAiCompatibleChatModel(
				openRouterProperties.apiKey(),
				openRouterProperties.baseUrl(),
				openRouterProperties.chatModel(),
				objectMapper);
		return new ChatSavedItemEnricher(chat);
	}
}
