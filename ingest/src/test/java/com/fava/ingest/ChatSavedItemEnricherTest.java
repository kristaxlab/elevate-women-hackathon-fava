package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fava.catalog.SourceType;
import com.fava.classify.ChatCompletionOptions;
import com.fava.classify.ChatImage;
import com.fava.classify.ChatModelPort;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ChatSavedItemEnricherTest {

	@Test
	void withImages_passesVisionBytesToChatModel() {
		FakeChat chat = new FakeChat("""
				{"status":"ok","source_type":"note","title":"Flyer","recommended_by":null,"tags":[],\
				"search_text":"A market flyer","body_text":"<b>Flyer</b>\\n\\nMarket hours."}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		EnrichmentResult result = enricher.enrich(
				Optional.empty(),
				"from the market",
				List.of(new DownloadedImage(new byte[] {9, 9, 9}, "image/jpeg")));

		assertThat(result).isInstanceOf(EnrichmentResult.Ok.class);
		assertThat(chat.lastImages.get()).hasSize(1);
		assertThat(chat.lastUser.get()).contains("screenshot");
		assertThat(chat.lastUser.get()).contains("from the market");
		assertThat(chat.lastSystem.get()).contains("screenshot");
	}

	@Test
	void llmOk_returnsParsedEnrichmentWithBodyText() {
		FakeChat chat = new FakeChat("""
				{"status":"ok","source_type":"recipe","title":"Pasta night","recommended_by":"Anna",\
				"tags":["italian","dinner"],"search_text":"A pasta recipe recommended by Anna",\
				"body_text":"Pasta night\\n\\nIngredients:\\n- pasta\\n\\nSteps:\\n1. Boil\\n\\n\
				Note: Recommended by Anna. Shared a weeknight favorite."}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		EnrichmentResult result = enricher.enrich(Optional.empty(), "pasta tip from Anna");

		assertThat(result).isInstanceOf(EnrichmentResult.Ok.class);
		SavedItemEnrichment enrichment = ((EnrichmentResult.Ok) result).enrichment();
		assertThat(enrichment.sourceType()).contains(SourceType.RECIPE);
		assertThat(enrichment.title()).contains("Pasta night");
		assertThat(enrichment.recommendedBy()).contains("Anna");
		assertThat(enrichment.tags()).containsExactly("italian", "dinner");
		assertThat(enrichment.searchText()).contains("A pasta recipe recommended by Anna");
		assertThat(enrichment.bodyText()).contains("Ingredients:");
		assertThat(enrichment.bodyText()).contains("Note: Recommended by Anna");
		assertThat(enrichment.thumbnailLink()).isEmpty();
		assertThat(chat.lastOptions.get()).isEqualTo(ChatCompletionOptions.withWebSearch());
		assertThat(chat.lastSystem.get()).contains("recipe");
		assertThat(chat.lastSystem.get()).contains("body_text");
		assertThat(chat.lastSystem.get()).doesNotContain("thumbnail_link");
		assertThat(chat.lastSystem.get()).contains("<b>");
		assertThat(chat.lastSystem.get()).contains("<b>Note:</b>");
	}

	@Test
	void llmOk_withThumbnailLink_ignoresAndLeavesEmpty() {
		FakeChat chat = new FakeChat("""
				{"status":"ok","source_type":"article","title":"Post","recommended_by":null,"tags":[],\
				"search_text":"An article","body_text":"Post\\n\\nAn article.",\
				"thumbnail_link":"https://cdn.example.com/og.jpg"}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		EnrichmentResult result = enricher.enrich(Optional.of("https://example.com/a"), "save this");

		assertThat(result).isInstanceOf(EnrichmentResult.Ok.class);
		assertThat(((EnrichmentResult.Ok) result).enrichment().thumbnailLink()).isEmpty();
	}

	@Test
	void llmRejected_returnsParticipantMessage() {
		FakeChat chat = new FakeChat("""
				{"status":"rejected","message":"Tell me which recipe to save — a title or more detail."}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		EnrichmentResult result = enricher.enrich(Optional.empty(), "save a good pasta recipe");

		assertThat(result).isInstanceOf(EnrichmentResult.Rejected.class);
		assertThat(((EnrichmentResult.Rejected) result).message())
				.isEqualTo("Tell me which recipe to save — a title or more detail.");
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
	void okWithoutBodyText_throws() {
		FakeChat chat = new FakeChat("""
				{"status":"ok","source_type":"note","title":"Post","recommended_by":null,"tags":[],\
				"search_text":"A note"}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		assertThatThrownBy(() -> enricher.enrich(Optional.empty(), "hi"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("body");
	}

	@Test
	void unknownSourceTypeFromLlm_keptWithoutUrlHeuristic() {
		FakeChat chat = new FakeChat("""
				{"status":"ok","source_type":"unknown","title":"Post","recommended_by":null,"tags":[],\
				"search_text":"An Instagram post","body_text":"Post\\n\\nAn Instagram post."}
				""");
		SavedItemEnricher enricher = new ChatSavedItemEnricher(chat);

		EnrichmentResult result = enricher.enrich(
				Optional.of("https://instagram.com/p/1"), "hi");

		assertThat(result).isInstanceOf(EnrichmentResult.Ok.class);
		SavedItemEnrichment enrichment = ((EnrichmentResult.Ok) result).enrichment();
		assertThat(enrichment.sourceType()).contains(SourceType.UNKNOWN);
		assertThat(enrichment.title()).contains("Post");
		assertThat(enrichment.searchText()).contains("An Instagram post");
		assertThat(enrichment.bodyText()).contains("Post");
	}

	private static final class FakeChat implements ChatModelPort {
		private final String response;
		private final RuntimeException error;
		final AtomicReference<String> lastUser = new AtomicReference<>();
		final AtomicReference<String> lastSystem = new AtomicReference<>();
		final AtomicReference<ChatCompletionOptions> lastOptions = new AtomicReference<>();
		final AtomicReference<List<ChatImage>> lastImages = new AtomicReference<>(List.of());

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
			return complete(systemPrompt, userMessage, List.of(), ChatCompletionOptions.defaults());
		}

		@Override
		public String complete(String systemPrompt, String userMessage, ChatCompletionOptions options) {
			return complete(systemPrompt, userMessage, List.of(), options);
		}

		@Override
		public String complete(
				String systemPrompt,
				String userMessage,
				List<ChatImage> images,
				ChatCompletionOptions options) {
			lastSystem.set(systemPrompt);
			lastUser.set(userMessage);
			lastOptions.set(options);
			lastImages.set(images == null ? List.of() : List.copyOf(images));
			if (error != null) {
				throw error;
			}
			return response;
		}
	}
}
