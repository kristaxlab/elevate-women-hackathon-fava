package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fava.catalog.SourceType;
import com.fava.classify.ChatCompletionOptions;
import com.fava.classify.ChatModelPort;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ChatSavedItemEnricherTest {

	@Test
	void llmSuccess_returnsParsedEnrichment() {
		FakeChat chat = new FakeChat("""
				{"source_type":"recipe","title":"Pasta night","recommended_by":"Anna",\
				"tags":["italian","dinner"],"search_text":"A pasta recipe recommended by Anna"}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		SavedItemEnrichment enrichment = enricher.enrich(Optional.empty(), "pasta tip");

		assertThat(enrichment.sourceType()).contains(SourceType.RECIPE);
		assertThat(enrichment.title()).contains("Pasta night");
		assertThat(enrichment.recommendedBy()).contains("Anna");
		assertThat(enrichment.tags()).containsExactly("italian", "dinner");
		assertThat(enrichment.searchText()).contains("A pasta recipe recommended by Anna");
		assertThat(chat.lastOptions.get()).isEqualTo(ChatCompletionOptions.withWebSearch());
	}

	@Test
	void llmFailure_throws() {
		FakeChat chat = new FakeChat(new RuntimeException("boom"));
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		assertThatThrownBy(() -> enricher.enrich(
						Optional.of("https://www.instagram.com/p/ABC/"), "caption"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("enrich");
	}

	@Test
	void invalidJson_throws() {
		FakeChat chat = new FakeChat("not-json");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		assertThatThrownBy(() -> enricher.enrich(Optional.of("https://youtu.be/xyz"), "watch later"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("JSON");
	}

	@Test
	void unknownSourceTypeFromLlm_keptWithoutUrlHeuristic() {
		FakeChat chat = new FakeChat("""
				{"source_type":"unknown","title":"Post","recommended_by":null,"tags":[],\
				"search_text":"An Instagram post"}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		SavedItemEnrichment enrichment = enricher.enrich(
				Optional.of("https://instagram.com/p/1"), "hi");

		assertThat(enrichment.sourceType()).contains(SourceType.UNKNOWN);
		assertThat(enrichment.title()).contains("Post");
		assertThat(enrichment.searchText()).contains("An Instagram post");
	}

	private static final class FakeChat implements ChatModelPort {
		private final String response;
		private final RuntimeException error;
		final AtomicReference<String> lastUser = new AtomicReference<>();
		final AtomicReference<ChatCompletionOptions> lastOptions = new AtomicReference<>();

		FakeChat(String response) {
			this.response = response;
			this.error = null;
		}

		FakeChat(RuntimeException error) {
			this.response = null;
			this.error = error;
		}

		@Override
		public String complete(String systemPrompt, String userMessage) {
			return complete(systemPrompt, userMessage, ChatCompletionOptions.defaults());
		}

		@Override
		public String complete(String systemPrompt, String userMessage, ChatCompletionOptions options) {
			lastUser.set(userMessage);
			lastOptions.set(options);
			if (error != null) {
				throw error;
			}
			return response;
		}
	}
}
