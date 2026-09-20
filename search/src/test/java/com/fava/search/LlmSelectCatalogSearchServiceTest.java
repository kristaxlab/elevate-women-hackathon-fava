package com.fava.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.fava.catalog.SavedItem;
import com.fava.catalog.SavedItemFilters;
import com.fava.catalog.SavedItemStore;
import com.fava.catalog.SourceType;
import com.fava.classify.ChatModelPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class LlmSelectCatalogSearchServiceTest {

	private static final long CHAT_ID = -100777L;

	private FakeSavedItemStore savedItems;
	private ScriptedChatModel chat;
	private LlmSelectCatalogSearchService search;

	@BeforeEach
	void setUp() {
		savedItems = new FakeSavedItemStore();
		chat = new ScriptedChatModel();
		search = new LlmSelectCatalogSearchService(savedItems, chat, new ObjectMapper());
	}

	@Test
	void emptyCatalog_returnsDistinctEmptyCatalogMessage_withoutCallingLlm() {
		CatalogSearchResult result = search.answer(CHAT_ID, "Any pilates tips?");

		assertThat(result).isInstanceOf(CatalogSearchResult.NothingFound.class);
		assertThat(((CatalogSearchResult.NothingFound) result).message())
				.isEqualTo(LlmSelectCatalogSearchService.EMPTY_CATALOG_MESSAGE);
		assertThat(chat.calls.get()).isZero();
	}

	@Test
	void selectsItemsWithIntroAndComments_preservesLlmOrder_dropsUnknownAndDuplicateIds() {
		SavedItem pilates = savedItems.save(item(
				CHAT_ID,
				"Pilates reformer tip for beginners",
				"AI",
				Optional.of(SourceType.ARTICLE),
				Optional.of("Pilates reformer tip"),
				Optional.of("https://example.com/pilates"),
				List.of("fitness"),
				Optional.of("Pilates reformer tip for beginners")));
		SavedItem soup = savedItems.save(item(
				CHAT_ID,
				"Tomato soup recipe",
				"Food",
				Optional.of(SourceType.RECIPE),
				Optional.of("Tomato soup"),
				Optional.empty(),
				List.of("cooking"),
				Optional.empty()));
		savedItems.save(item(
				CHAT_ID,
				"Unrelated note",
				"AI",
				Optional.empty(),
				Optional.of("Noise"),
				Optional.empty(),
				List.of(),
				Optional.empty()));

		chat.enqueue("""
				{"intro":"Two saves that match.","items":[
				  {"id":%d,"comment":"Direct pilates tip"},
				  {"id":99999,"comment":"hallucinated"},
				  {"id":%d,"comment":"first soup comment"},
				  {"id":%d,"comment":"duplicate soup"}
				]}
				""".formatted(pilates.id(), soup.id(), soup.id()));

		CatalogSearchResult result = search.answer(CHAT_ID, "pilates and soup?");

		assertThat(result).isInstanceOf(CatalogSearchResult.Answer.class);
		CatalogSearchResult.Answer answer = (CatalogSearchResult.Answer) result;
		assertThat(answer.intro()).isEqualTo("Two saves that match.");
		assertThat(answer.items()).hasSize(2);
		assertThat(answer.items().get(0).title()).isEqualTo("Pilates reformer tip");
		assertThat(answer.items().get(0).comment()).contains("Direct pilates tip");
		assertThat(answer.items().get(1).title()).isEqualTo("Tomato soup");
		assertThat(answer.items().get(1).comment()).contains("first soup comment");
		assertThat(chat.calls.get()).isEqualTo(1);
	}

	@Test
	void emptyLlmSelection_returnsDistinctNothingMatchedMessage() {
		savedItems.save(item(
				CHAT_ID,
				"Only a cooking note",
				"Food",
				Optional.empty(),
				Optional.of("Cooking"),
				Optional.empty(),
				List.of(),
				Optional.empty()));
		chat.enqueue("""
				{"intro":"Nothing relevant.","items":[]}
				""");

		CatalogSearchResult result = search.answer(CHAT_ID, "Any pilates tips?");

		assertThat(result).isInstanceOf(CatalogSearchResult.NothingFound.class);
		assertThat(((CatalogSearchResult.NothingFound) result).message())
				.isEqualTo(LlmSelectCatalogSearchService.NOTHING_MATCHED_MESSAGE);
	}

	@Test
	void malformedJson_retriesOnce_thenUnavailable() {
		savedItems.save(item(
				CHAT_ID,
				"Body",
				"AI",
				Optional.empty(),
				Optional.of("Title"),
				Optional.empty(),
				List.of(),
				Optional.empty()));
		chat.enqueue("not json");
		chat.enqueue("still not json");

		CatalogSearchResult result = search.answer(CHAT_ID, "search please");

		assertThat(result).isInstanceOf(CatalogSearchResult.Unavailable.class);
		assertThat(chat.calls.get()).isEqualTo(2);
	}

	private static SavedItem item(
			long chatId,
			String body,
			String theme,
			Optional<SourceType> sourceType,
			Optional<String> title,
			Optional<String> url,
			List<String> tags,
			Optional<String> searchText) {
		return new SavedItem(
				null,
				chatId,
				url,
				body,
				theme,
				1L,
				Optional.of(SavedItem.USER_LIB_TYPE_TELEGRAM),
				Optional.of("9001"),
				sourceType,
				title,
				Optional.empty(),
				tags,
				searchText,
				Optional.empty());
	}

	private static final class ScriptedChatModel implements ChatModelPort {
		private final List<String> responses = new ArrayList<>();
		private final AtomicInteger calls = new AtomicInteger();

		void enqueue(String response) {
			responses.add(response);
		}

		@Override
		public String complete(String systemPrompt, String userMessage) {
			int i = calls.getAndIncrement();
			if (i >= responses.size()) {
				throw new IllegalStateException("unexpected chat call " + i);
			}
			return responses.get(i);
		}
	}

	private static final class FakeSavedItemStore implements SavedItemStore {
		private final AtomicLong ids = new AtomicLong(1);
		private final Map<Long, SavedItem> byId = new HashMap<>();
		private final Map<Long, Instant> createdAt = new HashMap<>();

		@Override
		public SavedItem save(SavedItem item) {
			long id = ids.getAndIncrement();
			SavedItem saved = new SavedItem(
					id,
					item.chatId(),
					item.url(),
					item.bodyText(),
					item.themeName(),
					item.sourceMessageId(),
					item.userLibType(),
					item.userLibItemId(),
					item.sourceType(),
					item.title(),
					item.recommendedBy(),
					item.tags(),
					item.searchText(),
					item.thumbnailLink());
			byId.put(id, saved);
			createdAt.put(id, Instant.ofEpochMilli(id));
			return saved;
		}

		@Override
		public SavedItem updateUserLib(long id, String userLibType, String userLibItemId) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Optional<SavedItem> findByCatalogAndUrl(long chatId, String url) {
			throw new UnsupportedOperationException();
		}

		@Override
		public Optional<SavedItem> findById(long id) {
			return Optional.ofNullable(byId.get(id));
		}

		@Override
		public void updateCreatedAt(long id, Instant createdAt) {
			this.createdAt.put(id, createdAt);
		}

		@Override
		public List<SavedItem> findByCatalogFilters(long chatId, SavedItemFilters filters) {
			throw new UnsupportedOperationException();
		}

		@Override
		public List<SavedItem> findNewestByCatalog(long chatId, int limit) {
			return byId.values().stream()
					.filter(item -> item.chatId() == chatId)
					.sorted(Comparator.comparing((SavedItem item) -> createdAt.get(item.id())).reversed()
							.thenComparing(SavedItem::id, Comparator.reverseOrder()))
					.limit(limit)
					.toList();
		}
	}
}
