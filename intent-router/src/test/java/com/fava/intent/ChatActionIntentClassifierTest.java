package com.fava.intent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fava.classify.ChatModelPort;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class ChatActionIntentClassifierTest {

	@Test
	void russianSearchPhrase_inGeneral_classifiesAsSearch() {
		RecordingChat chat = new RecordingChat("{\"intent\":\"search\"}");
		ChatActionIntentClassifier classifier = new ChatActionIntentClassifier(chat, new ObjectMapper());

		ActionIntent intent = classifier.classify(new RoutedRequest(
				-1001L,
				50L,
				1L,
				MessageLocus.GENERAL,
				Optional.empty(),
				1L,
				"Найди все рецепты",
				List.of(),
				false,
				null));

		assertThat(intent).isEqualTo(ActionIntent.SEARCH);
		assertThat(chat.calls.get()).isEqualTo(1);
		assertThat(chat.lastUserMessage).contains("Найди все рецепты");
		assertThat(chat.lastUserMessage).contains("locus: general");
	}

	@Test
	void chatFailure_throwsClassificationException() {
		ChatModelPort chat = (system, user) -> {
			throw new IllegalStateException("chat/completions HTTP 401: unauthorized");
		};
		ChatActionIntentClassifier classifier = new ChatActionIntentClassifier(chat, new ObjectMapper());

		assertThatThrownBy(() -> classifier.classify(new RoutedRequest(
						-1001L,
						50L,
						1L,
						MessageLocus.GENERAL,
						Optional.empty(),
						1L,
						"Найди все рецепты",
						List.of(),
						false,
						null)))
				.isInstanceOf(ActionIntentClassificationException.class)
				.hasMessageContaining("Action Intent classification failed");
	}

	@Test
	void invalidJson_throwsClassificationException() {
		ChatActionIntentClassifier classifier =
				new ChatActionIntentClassifier((system, user) -> "not-json", new ObjectMapper());

		assertThatThrownBy(() -> classifier.classify(new RoutedRequest(
						-1001L,
						50L,
						1L,
						MessageLocus.GENERAL,
						Optional.empty(),
						1L,
						"Найди все рецепты",
						List.of(),
						false,
						null)))
				.isInstanceOf(ActionIntentClassificationException.class);
	}

	private static final class RecordingChat implements ChatModelPort {
		private final String response;
		private final AtomicInteger calls = new AtomicInteger();
		private String lastUserMessage;

		RecordingChat(String response) {
			this.response = response;
		}

		@Override
		public String complete(String systemPrompt, String userMessage) {
			calls.incrementAndGet();
			lastUserMessage = userMessage;
			return response;
		}
	}
}
