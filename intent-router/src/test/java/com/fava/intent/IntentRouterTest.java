package com.fava.intent;

import static org.assertj.core.api.Assertions.assertThat;

import com.fava.catalog.Catalog;
import com.fava.catalog.SavedItem;
import com.fava.catalog.SavedItemFilters;
import com.fava.catalog.SavedItemStore;
import com.fava.catalog.ThemeTopic;
import com.fava.classify.ClassifierDecision;
import com.fava.ingest.EnrichmentResult;
import com.fava.ingest.ExtractedUrl;
import com.fava.ingest.FilingCallbackButton;
import com.fava.ingest.FilingPort;
import com.fava.ingest.InboxFilingService;
import com.fava.ingest.InboxImageRef;
import com.fava.ingest.InboxMessageNormalizer;
import com.fava.ingest.SavedItemEnricher;
import com.fava.ingest.SavedItemEnrichment;
import com.fava.search.CatalogSearchPort;
import com.fava.search.CatalogSearchResult;
import com.fava.search.CatalogSearchService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IntentRouterTest {

	private static final long CHAT_ID = -1001L;
	private static final long MESSAGE_ID = 50L;
	private static final long GENERAL_THREAD = IntentRouter.GENERAL_THREAD_ID;
	private static final long AI_THREAD = 31L;

	private ScriptedClassifier classifier;
	private RecordingNotify notify;
	private RecordingFiling filingPort;
	private RecordingSearch search;
	private IntentRouter router;
	private Catalog catalog;

	@BeforeEach
	void setUp() {
		classifier = new ScriptedClassifier();
		notify = new RecordingNotify();
		filingPort = new RecordingFiling();
		search = new RecordingSearch();
		InboxFilingService filing = new InboxFilingService(
				new FakeSavedItemStore(),
				filingPort,
				(draftText, themes) -> new ClassifierDecision.Confident(themes.getFirst()),
				item -> {},
				passthroughEnricher(),
				images -> images.stream()
						.map(ref -> new com.fava.ingest.DownloadedImage(new byte[] {1, 2, 3}, ref.mimeType()))
						.toList());
		router = new IntentRouter(
				classifier,
				new InboxMessageNormalizer(),
				filing,
				search,
				notify);
		catalog = new Catalog(CHAT_ID, List.of(new ThemeTopic("AI", AI_THREAD)));
	}

	@Test
	void generalSave_dispatchesFiling() {
		classifier.next = ActionIntent.SAVE;
		RoutedRequest request = request(
				MessageLocus.GENERAL,
				Optional.empty(),
				"https://example.com/a",
				List.of(new ExtractedUrl("https://example.com/a", 0, 19)),
				false);

		router.route(request, catalog);

		assertThat(notify.replies).hasSize(1);
		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.ACK_SAVE);
		assertThat(filingPort.filed).isTrue();
		assertThat(search.calls).isEmpty();
	}

	@Test
	void generalSearch_dispatchesSearch() {
		classifier.next = ActionIntent.SEARCH;
		RoutedRequest request = request(MessageLocus.GENERAL, Optional.empty(), "any pilates tips?", List.of(), false);

		router.route(request, catalog);

		assertThat(notify.replies).hasSize(2);
		assertThat(notify.replies.get(0).text()).isEqualTo(IntentRouter.ACK_SEARCH);
		assertThat(notify.replies.get(1).text()).isEqualTo(CatalogSearchService.NOTHING_FOUND_MESSAGE);
		assertThat(notify.replies.get(1).parseMode()).isEqualTo("HTML");
		assertThat(search.calls).containsExactly(
				new RecordingSearch.Call(CHAT_ID, "any pilates tips?", Optional.empty()));
		assertThat(filingPort.filed).isFalse();
	}

	@Test
	void themeSave_pinsAndMirrorsToGeneral() {
		classifier.next = ActionIntent.SAVE;
		RoutedRequest request = request(
				MessageLocus.THEME,
				Optional.of("AI"),
				"https://example.com/theme",
				List.of(new ExtractedUrl("https://example.com/theme", 0, 24)),
				false);

		router.route(request, catalog);

		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.ACK_SAVE);
		assertThat(filingPort.themeReplies).hasSize(1);
		assertThat(filingPort.themeReplies.getFirst().messageThreadId()).isEqualTo(AI_THREAD);
		assertThat(filingPort.themeReplies.getFirst().replyToMessageId()).isEqualTo(MESSAGE_ID);
		assertThat(notify.forwards).containsExactly(
				new RecordingNotify.Forward(CHAT_ID, 1L, GENERAL_THREAD));
		assertThat(notify.threadPosts).containsExactly(
				new RecordingNotify.ThreadPost(CHAT_ID, GENERAL_THREAD, IntentRouter.SAVED_PREFIX + "AI."));
		assertThat(search.calls).isEmpty();
	}

	@Test
	void themeSearch_passesForcedTheme() {
		classifier.next = ActionIntent.SEARCH;
		RoutedRequest request =
				request(MessageLocus.THEME, Optional.of("AI"), "any pilates tips?", List.of(), false);

		router.route(request, catalog);

		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.ACK_SEARCH);
		assertThat(search.calls).containsExactly(
				new RecordingSearch.Call(CHAT_ID, "any pilates tips?", Optional.of("AI")));
		assertThat(filingPort.filed).isFalse();
	}

	@Test
	void unclear_clarifies() {
		classifier.next = ActionIntent.UNCLEAR;
		RoutedRequest request = request(MessageLocus.GENERAL, Optional.empty(), "thanks!", List.of(), false);

		router.route(request, catalog);

		assertThat(filingPort.filed).isFalse();
		assertThat(search.calls).isEmpty();
		assertThat(notify.replies).hasSize(1);
		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.CLARIFY);
		assertThat(notify.replies.getFirst().text().toLowerCase(Locale.ROOT)).contains("save");
		assertThat(notify.replies.getFirst().text().toLowerCase(Locale.ROOT)).contains("search");
	}

	@Test
	void photo_hardRoutesSaveWithoutClassifier() {
		classifier.next = ActionIntent.SEARCH;
		RoutedRequest request = new RoutedRequest(
				CHAT_ID,
				MESSAGE_ID,
				GENERAL_THREAD,
				MessageLocus.GENERAL,
				Optional.empty(),
				7L,
				null,
				List.of(),
				false,
				null,
				List.of(new InboxImageRef("file_1", 1000, "image/jpeg")));

		router.route(request, catalog);

		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.ACK_SAVE);
		assertThat(filingPort.filed).isTrue();
		assertThat(search.calls).isEmpty();
	}

	@Test
	void classifierError_failClosed() {
		classifier.fail = true;
		RoutedRequest request = request(
				MessageLocus.GENERAL,
				Optional.empty(),
				"https://example.com/d",
				List.of(),
				false);

		router.route(request, catalog);

		assertThat(filingPort.filed).isFalse();
		assertThat(search.calls).isEmpty();
		assertThat(notify.replies).hasSize(1);
		assertThat(notify.replies.getFirst().text().toLowerCase(Locale.ROOT)).contains("try again");
	}

	@Test
	void urlBearingSearch_stillDispatchesSearch() {
		classifier.next = ActionIntent.SEARCH;
		String question = "do I have similar recipes https://example.com/recipe?";
		RoutedRequest request = request(
				MessageLocus.GENERAL,
				Optional.empty(),
				question,
				List.of(new ExtractedUrl("https://example.com/recipe", 28, 28)),
				false);

		router.route(request, catalog);

		assertThat(notify.replies.getFirst().text()).isEqualTo(IntentRouter.ACK_SEARCH);
		assertThat(search.calls).containsExactly(
				new RecordingSearch.Call(CHAT_ID, question, Optional.empty()));
		assertThat(filingPort.filed).isFalse();
	}

	private static SavedItemEnricher passthroughEnricher() {
		return new SavedItemEnricher() {
			@Override
			public EnrichmentResult enrich(Optional<String> url, String bodyText) {
				return enrich(url, bodyText, List.of());
			}

			@Override
			public EnrichmentResult enrich(
					Optional<String> url, String bodyText, List<com.fava.ingest.DownloadedImage> images) {
				String body = bodyText == null || bodyText.isBlank() ? "from screenshot" : bodyText;
				return new EnrichmentResult.Ok(new SavedItemEnrichment(
						Optional.empty(),
						Optional.empty(),
						Optional.empty(),
						List.of(),
						Optional.empty(),
						body,
						Optional.empty()));
			}
		};
	}

	private static RoutedRequest request(
			MessageLocus locus,
			Optional<String> themeName,
			String text,
			List<ExtractedUrl> urls,
			boolean forwarded) {
		long threadId = locus == MessageLocus.THEME ? AI_THREAD : GENERAL_THREAD;
		return new RoutedRequest(
				CHAT_ID, MESSAGE_ID, threadId, locus, themeName, 7L, text, urls, forwarded, null);
	}

	private static final class ScriptedClassifier implements ActionIntentClassifier {
		ActionIntent next = ActionIntent.UNCLEAR;
		boolean fail;

		@Override
		public ActionIntent classify(RoutedRequest request) {
			if (fail) {
				throw new ActionIntentClassificationException("model down");
			}
			return next;
		}
	}

	private static final class RecordingNotify implements ParticipantNotifyPort {
		final List<Reply> replies = new ArrayList<>();
		final List<ThreadPost> threadPosts = new ArrayList<>();
		final List<Forward> forwards = new ArrayList<>();

		@Override
		public void replyToMessage(long chatId, long messageId, String text, String parseMode) {
			replies.add(new Reply(chatId, messageId, text, parseMode));
		}

		@Override
		public void sendToThread(long chatId, long messageThreadId, String text) {
			threadPosts.add(new ThreadPost(chatId, messageThreadId, text));
		}

		@Override
		public boolean forwardMessageToThread(long chatId, long fromMessageId, long toMessageThreadId) {
			forwards.add(new Forward(chatId, fromMessageId, toMessageThreadId));
			return true;
		}

		record Reply(long chatId, long messageId, String text, String parseMode) {
		}

		record ThreadPost(long chatId, long messageThreadId, String text) {
		}

		record Forward(long chatId, long fromMessageId, long toMessageThreadId) {
		}
	}

	private static final class RecordingFiling implements FilingPort {
		boolean filed;
		final List<ThemeReply> themeReplies = new ArrayList<>();

		@Override
		public Optional<Long> sendTextToThread(long chatId, long messageThreadId, String text, String parseMode) {
			filed = true;
			return Optional.of(1L);
		}

		@Override
		public Optional<Long> replyTextToThread(
				long chatId, long messageThreadId, long replyToMessageId, String text, String parseMode) {
			filed = true;
			themeReplies.add(new ThemeReply(chatId, messageThreadId, replyToMessageId, text, parseMode));
			return Optional.of(1L);
		}

		@Override
		public void replyToMessage(long chatId, long messageId, String text) {
			filed = true;
		}

		@Override
		public void replyWithCallbackButtons(
				long chatId, long messageId, String text, List<FilingCallbackButton> buttons) {
			filed = true;
		}

		@Override
		public void answerCallbackQuery(String callbackQueryId) {
		}

		record ThemeReply(
				long chatId, long messageThreadId, long replyToMessageId, String text, String parseMode) {
		}
	}

	private static final class RecordingSearch implements CatalogSearchPort {
		final List<Call> calls = new ArrayList<>();

		@Override
		public CatalogSearchResult answer(long chatId, String question) {
			return answer(chatId, question, Optional.empty());
		}

		@Override
		public CatalogSearchResult answer(long chatId, String question, Optional<String> forcedThemeName) {
			calls.add(new Call(chatId, question, forcedThemeName));
			return new CatalogSearchResult.NothingFound(CatalogSearchService.NOTHING_FOUND_MESSAGE);
		}

		record Call(long chatId, String question, Optional<String> forcedTheme) {
		}
	}

	private static final class FakeSavedItemStore implements SavedItemStore {
		private final Map<Long, SavedItem> byId = new LinkedHashMap<>();
		private final AtomicLong nextId = new AtomicLong(1);

		@Override
		public SavedItem save(SavedItem item) {
			SavedItem stored = new SavedItem(
					nextId.getAndIncrement(),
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
			byId.put(stored.id(), stored);
			return stored;
		}

		@Override
		public SavedItem updateUserLib(long id, String userLibType, String userLibItemId) {
			SavedItem existing = byId.get(id);
			if (existing == null) {
				throw new IllegalStateException("missing saved item " + id);
			}
			SavedItem updated = new SavedItem(
					existing.id(),
					existing.chatId(),
					existing.url(),
					existing.bodyText(),
					existing.themeName(),
					existing.sourceMessageId(),
					Optional.of(userLibType),
					Optional.of(userLibItemId),
					existing.sourceType(),
					existing.title(),
					existing.recommendedBy(),
					existing.tags(),
					existing.searchText(),
					existing.thumbnailLink());
			byId.put(id, updated);
			return updated;
		}

		@Override
		public Optional<SavedItem> findByCatalogAndUrl(long chatId, String url) {
			return Optional.empty();
		}

		@Override
		public Optional<SavedItem> findById(long id) {
			return Optional.ofNullable(byId.get(id));
		}

		@Override
		public void updateCreatedAt(long id, java.time.Instant createdAt) {
			// seed/test only; in-memory fake ignores timestamps
		}

		@Override
		public List<SavedItem> findByCatalogFilters(long chatId, SavedItemFilters filters) {
			return List.of();
		}

		@Override
		public List<SavedItem> findNewestByCatalog(long chatId, int limit) {
			return List.of();
		}
	}
}
