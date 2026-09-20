package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import com.fava.catalog.Catalog;
import com.fava.catalog.CatalogSchema;
import com.fava.catalog.CatalogStore;
import com.fava.catalog.JdbcCatalogStore;
import com.fava.catalog.JdbcSavedItemStore;
import com.fava.catalog.SavedItem;
import com.fava.catalog.SavedItemStore;
import com.fava.catalog.SourceType;
import com.fava.catalog.ThemeTopic;
import com.fava.classify.ClassifierDecision;
import com.fava.classify.TopicClassifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
class InboxFilingServiceTest {

	@Container
	static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
			DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"))
			.withDatabaseName("fava")
			.withUsername("fava")
			.withPassword("fava");

	private static final long CHAT_ID = -100555L;
	private static final long GENERAL_THREAD = 1L;

	private Catalog catalog;
	private SavedItemStore savedItemStore;
	private RecordingFilingPort telegram;
	private ScriptedClassifier classifier;
	private InboxFilingService filing;

	@BeforeEach
	void setUp() {
		DataSource dataSource = dataSource();
		CatalogSchema.ensure(dataSource);
		new JdbcTemplate(dataSource).execute("TRUNCATE saved_items, theme_topics, catalogs CASCADE");
		CatalogStore catalogStore = new JdbcCatalogStore(dataSource);
		savedItemStore = new JdbcSavedItemStore(dataSource);
		catalog = new Catalog(CHAT_ID,
				List.of(new ThemeTopic("AI", 31L), new ThemeTopic("Fitness", 32L)));
		catalogStore.create(catalog);
		telegram = new RecordingFilingPort();
		classifier = new ScriptedClassifier(new ClassifierDecision.Confident("AI"));
		filing = new InboxFilingService(
				savedItemStore, telegram, classifier, item -> {}, passthroughEnricher());
	}

	@Test
	void confidentDecision_filesChosenTheme_persists_postsEnrichedBodyAndReplies() {
		classifier.next = new ClassifierDecision.Confident("Fitness");
		telegram.nextThemeMessageId = Optional.of(9001L);
		SavedItemEnricher enricher = (url, body) -> new EnrichmentResult.Ok(new SavedItemEnrichment(
				Optional.of(SourceType.ARTICLE),
				Optional.of("Instagram find"),
				Optional.empty(),
				List.of(),
				Optional.of("Instagram find for search"),
				"Instagram find\n\nCheck this post.",
				Optional.empty()));
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, enricher);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				7L,
				GENERAL_THREAD,
				Optional.of("https://www.instagram.com/p/NEW/"),
				"Check this https://www.instagram.com/p/NEW/");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Filed.class);
		assertThat(((FilingResult.Filed) result).themeName()).isEqualTo("Fitness");
		SavedItem stored = savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://www.instagram.com/p/NEW/")
				.orElseThrow();
		assertThat(stored.themeName()).isEqualTo("Fitness");
		assertThat(stored.bodyText()).isEqualTo("Instagram find\n\nCheck this post.");
		assertThat(stored.sourceMessageId()).isEqualTo(7L);
		assertThat(stored.userLibType()).contains("telegram");
		assertThat(stored.userLibItemId()).contains("9001");
		assertThat(((FilingResult.Filed) result).item()).isEqualTo(stored);
		assertThat(telegram.themePosts).containsExactly(
				new RecordingFilingPort.ThemePost(
						CHAT_ID,
						32L,
						"Instagram find\n\nCheck this post.",
						FormattedThemeTopicMessage.PARSE_MODE_HTML));
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 7L, "Saved to Fitness."));
		assertThat(telegram.buttonReplies).isEmpty();
	}

	@Test
	void confidentDecision_whenThemeMessageIdMissing_stillFilesWithoutUserLibPointer() {
		classifier.next = new ClassifierDecision.Confident("AI");
		telegram.nextThemeMessageId = Optional.empty();
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				11L,
				GENERAL_THREAD,
				Optional.of("https://example.com/no-copy-id"),
				"https://example.com/no-copy-id");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Filed.class);
		SavedItem stored = savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/no-copy-id")
				.orElseThrow();
		assertThat(stored.sourceMessageId()).isEqualTo(11L);
		assertThat(stored.userLibType()).isEmpty();
		assertThat(stored.userLibItemId()).isEmpty();
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 11L, "Saved to AI."));
	}

	@Test
	void confidentDecision_whenEnricherSucceeds_persistsEnrichmentFields() {
		classifier.next = new ClassifierDecision.Confident("AI");
		SavedItemEnricher enricher = (url, body) -> new EnrichmentResult.Ok(new SavedItemEnrichment(
				Optional.of(SourceType.RECIPE),
				Optional.of("Soup"),
				Optional.of("Mia"),
				List.of("comfort"),
				Optional.of("Comfort soup recipe from Mia"),
				"Soup\n\nIngredients:\n- stock\n\nSteps:\n1. Simmer\n\nNote: Recommended by Mia. Comfort food.",
				Optional.empty()));
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, enricher);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				21L,
				GENERAL_THREAD,
				Optional.of("https://example.com/soup"),
				"try this soup");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Filed.class);
		SavedItem stored = savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/soup").orElseThrow();
		assertThat(stored.sourceType()).contains(SourceType.RECIPE);
		assertThat(stored.title()).contains("Soup");
		assertThat(stored.recommendedBy()).contains("Mia");
		assertThat(stored.tags()).containsExactly("comfort");
		assertThat(stored.searchText()).contains("Comfort soup recipe from Mia");
		assertThat(stored.bodyText()).contains("Ingredients:");
		assertThat(stored.bodyText()).contains("Note: Recommended by Mia");
		assertThat(stored.thumbnailLink()).isEmpty();
	}

	@Test
	void confidentDecision_escapesBodyAndPostsHtmlParseMode() {
		classifier.next = new ClassifierDecision.Confident("AI");
		SavedItemEnricher enricher = (url, body) -> new EnrichmentResult.Ok(new SavedItemEnrichment(
				Optional.empty(),
				Optional.of("Ampersand"),
				Optional.empty(),
				List.of(),
				Optional.empty(),
				"A & B <tag>",
				Optional.empty()));
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, enricher);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID, 22L, GENERAL_THREAD, Optional.of("https://example.com/amp"), "amp");

		filing.file(draft, catalog);

		assertThat(telegram.themePosts).containsExactly(new RecordingFilingPort.ThemePost(
				CHAT_ID, 31L, "A &amp; B &lt;tag&gt;", FormattedThemeTopicMessage.PARSE_MODE_HTML));
		SavedItem stored = savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/amp").orElseThrow();
		assertThat(stored.bodyText()).isEqualTo("A & B <tag>");
	}

	@Test
	void confidentDecision_withThumbnail_persistsAndPrependsInvisibleLink() {
		classifier.next = new ClassifierDecision.Confident("Fitness");
		SavedItemEnricher enricher = (url, body) -> new EnrichmentResult.Ok(new SavedItemEnrichment(
				Optional.of(SourceType.ARTICLE),
				Optional.of("Covered"),
				Optional.empty(),
				List.of(),
				Optional.of("Covered article"),
				"Covered\n\nNice read.",
				Optional.of("https://cdn.example.com/thumb.jpg")));
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, enricher);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				23L,
				GENERAL_THREAD,
				Optional.of("https://example.com/covered"),
				"save https://example.com/covered");

		filing.file(draft, catalog);

		SavedItem stored =
				savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/covered").orElseThrow();
		assertThat(stored.thumbnailLink()).contains("https://cdn.example.com/thumb.jpg");
		assertThat(telegram.themePosts).containsExactly(new RecordingFilingPort.ThemePost(
				CHAT_ID,
				32L,
				"<a href=\"https://cdn.example.com/thumb.jpg\">&#8203;</a>Covered\n\nNice read.",
				FormattedThemeTopicMessage.PARSE_MODE_HTML));
	}

	@Test
	void confidentDecision_whenEnricherRejects_failsWithoutPersisting() {
		classifier.next = new ClassifierDecision.Confident("Fitness");
		SavedItemEnricher enricher = (url, body) ->
				new EnrichmentResult.Rejected("Tell me which recipe to save.");
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, enricher);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				23L,
				GENERAL_THREAD,
				Optional.empty(),
				"save a good pasta recipe");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Failed.class);
		assertThat(((FilingResult.Failed) result).message()).isEqualTo("Tell me which recipe to save.");
		assertThat(telegram.themePosts).isEmpty();
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 23L, "Tell me which recipe to save."));
	}

	@Test
	void confidentDecision_whenEnricherThrows_failsLoudlyWithoutPersisting() {
		classifier.next = new ClassifierDecision.Confident("Fitness");
		SavedItemEnricher boom = (url, body) -> {
			throw new IllegalStateException("enricher down");
		};
		filing = new InboxFilingService(savedItemStore, telegram, classifier, item -> {}, boom);
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				22L,
				GENERAL_THREAD,
				Optional.of("https://example.com/still"),
				"still save me");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Failed.class);
		assertThat(savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/still")).isEmpty();
		assertThat(telegram.themePosts).isEmpty();
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 22L, InboxFilingService.ENRICH_FAILED));
		assertThat(telegram.replies.getFirst().text().toLowerCase()).contains("try again");
	}

	@Test
	void confidentDecision_whenNoOpEnricher_failsWithTryLater() {
		classifier.next = new ClassifierDecision.Confident("AI");
		filing = new InboxFilingService(
				savedItemStore, telegram, classifier, item -> {}, new NoOpSavedItemEnricher());
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				24L,
				GENERAL_THREAD,
				Optional.of("https://example.com/noop"),
				"https://example.com/noop");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Failed.class);
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 24L, InboxFilingService.ENRICH_FAILED));
	}

	@Test
	void duplicateUrlInSameCatalog_skipsClassifyCopyAndReportsExistingTheme() {
		savedItemStore.save(SavedItem.of(
				null,
				CHAT_ID,
				Optional.of("https://dup.example/x"),
				"already there",
				"Fitness",
				1L));
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				99L,
				GENERAL_THREAD,
				Optional.of("https://dup.example/x"),
				"again https://dup.example/x");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.AlreadyFiled.class);
		assertThat(((FilingResult.AlreadyFiled) result).themeName()).isEqualTo("Fitness");
		assertThat(classifier.calls.get()).isZero();
		assertThat(telegram.themePosts).isEmpty();
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 99L, "Already saved to Fitness."));
	}

	@Test
	void needsUserPick_doesNotPersist_asksThemeButtonsOnly() {
		classifier.next = new ClassifierDecision.NeedsUserPick();
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				8L,
				GENERAL_THREAD,
				Optional.of("https://example.com/ambig"),
				"https://example.com/ambig");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.AwaitingThemePick.class);
		assertThat(savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/ambig")).isEmpty();
		assertThat(telegram.themePosts).isEmpty();
		assertThat(telegram.replies).isEmpty();
		assertThat(telegram.buttonReplies).hasSize(1);
		RecordingFilingPort.ButtonReply ask = telegram.buttonReplies.getFirst();
		assertThat(ask.replyToMessageId()).isEqualTo(8L);
		assertThat(ask.text()).isEqualTo(InboxFilingService.PICK_PROMPT);
		assertThat(ask.buttons()).extracting(FilingCallbackButton::label).containsExactly("AI", "Fitness");
		assertThat(ask.buttons()).extracting(FilingCallbackButton::callbackData)
				.containsExactly("f6:8:0", "f6:8:1");
		assertThat(ask.buttons()).noneMatch(b -> b.label().equals("Inbox") || b.label().equals("Smart Search"));
	}

	@Test
	void themePickCallback_completesFilingLikeAutomaticPath() {
		classifier.next = new ClassifierDecision.NeedsUserPick();
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				8L,
				GENERAL_THREAD,
				Optional.of("https://example.com/pick"),
				"https://example.com/pick");
		filing.file(draft, catalog);
		telegram.buttonReplies.clear();

		FilingResult result = filing.completeThemePick("cb-1", CHAT_ID, 8L, 1, catalog);

		assertThat(result).isInstanceOf(FilingResult.Filed.class);
		assertThat(((FilingResult.Filed) result).themeName()).isEqualTo("Fitness");
		assertThat(savedItemStore.findByCatalogAndUrl(CHAT_ID, "https://example.com/pick"))
				.isPresent()
				.get()
				.extracting(SavedItem::themeName)
				.isEqualTo("Fitness");
		assertThat(telegram.themePosts).containsExactly(
				new RecordingFilingPort.ThemePost(
						CHAT_ID, 32L, "https://example.com/pick", FormattedThemeTopicMessage.PARSE_MODE_HTML));
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 8L, "Saved to Fitness."));
		assertThat(telegram.answeredCallbacks).containsExactly("cb-1");
	}

	@Test
	void freeTextWithoutUrl_confident_filesChosenTheme() {
		classifier.next = new ClassifierDecision.Confident("AI");
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				8L,
				GENERAL_THREAD,
				Optional.empty(),
				"save Atomic Habits by James Clear");

		FilingResult result = filing.file(draft, catalog);

		assertThat(result).isInstanceOf(FilingResult.Filed.class);
		assertThat(((FilingResult.Filed) result).themeName()).isEqualTo("AI");
		assertThat(telegram.themePosts).containsExactly(
				new RecordingFilingPort.ThemePost(
						CHAT_ID,
						31L,
						"save Atomic Habits by James Clear",
						FormattedThemeTopicMessage.PARSE_MODE_HTML));
		assertThat(telegram.replies).containsExactly(
				new RecordingFilingPort.Reply(CHAT_ID, 8L, "Saved to AI."));
	}

	@Test
	void classifier_neverOfferedInboxOrSmartSearchAsThemes() {
		AtomicReference<List<String>> seenThemes = new AtomicReference<>();
		TopicClassifier capturing = (text, themes) -> {
			seenThemes.set(List.copyOf(themes));
			return new ClassifierDecision.Confident(themes.getFirst());
		};
		filing = new InboxFilingService(
				savedItemStore, telegram, capturing, item -> {}, passthroughEnricher());
		AcceptedDraft draft = new AcceptedDraft(
				CHAT_ID,
				3L,
				GENERAL_THREAD,
				Optional.of("https://example.com/y"),
				"https://example.com/y");

		FilingResult result = filing.file(draft, catalog);

		assertThat(seenThemes.get()).containsExactly("AI", "Fitness");
		assertThat(seenThemes.get()).doesNotContain("Inbox", "Smart Search");
		assertThat(((FilingResult.Filed) result).themeName()).isIn("AI", "Fitness");
	}

	private static SavedItemEnricher passthroughEnricher() {
		return (url, body) -> new EnrichmentResult.Ok(new SavedItemEnrichment(
				Optional.empty(),
				Optional.empty(),
				Optional.empty(),
				List.of(),
				Optional.empty(),
				body,
				Optional.empty()));
	}

	private static DataSource dataSource() {
		DriverManagerDataSource ds = new DriverManagerDataSource();
		ds.setUrl(POSTGRES.getJdbcUrl());
		ds.setUsername(POSTGRES.getUsername());
		ds.setPassword(POSTGRES.getPassword());
		ds.setDriverClassName("org.postgresql.Driver");
		return ds;
	}

	private static final class ScriptedClassifier implements TopicClassifier {
		volatile ClassifierDecision next;
		final AtomicInteger calls = new AtomicInteger();

		ScriptedClassifier(ClassifierDecision next) {
			this.next = next;
		}

		@Override
		public ClassifierDecision classify(String draftText, List<String> themeNames) {
			calls.incrementAndGet();
			return next;
		}
	}

	private static final class RecordingFilingPort implements FilingPort {
		final List<ThemePost> themePosts = new ArrayList<>();
		final List<Reply> replies = new ArrayList<>();
		final List<ButtonReply> buttonReplies = new ArrayList<>();
		final List<String> answeredCallbacks = new ArrayList<>();
		Optional<Long> nextThemeMessageId = Optional.of(555L);

		@Override
		public Optional<Long> sendTextToThread(long chatId, long messageThreadId, String text, String parseMode) {
			themePosts.add(new ThemePost(chatId, messageThreadId, text, parseMode));
			return nextThemeMessageId;
		}

		@Override
		public Optional<Long> replyTextToThread(
				long chatId, long messageThreadId, long replyToMessageId, String text, String parseMode) {
			themePosts.add(new ThemePost(chatId, messageThreadId, text, parseMode));
			return nextThemeMessageId;
		}

		@Override
		public void replyToMessage(long chatId, long replyToMessageId, String text) {
			replies.add(new Reply(chatId, replyToMessageId, text));
		}

		@Override
		public void replyWithCallbackButtons(
				long chatId, long replyToMessageId, String text, List<FilingCallbackButton> buttons) {
			buttonReplies.add(new ButtonReply(chatId, replyToMessageId, text, List.copyOf(buttons)));
		}

		@Override
		public void answerCallbackQuery(String callbackQueryId) {
			answeredCallbacks.add(callbackQueryId);
		}

		record ThemePost(long chatId, long messageThreadId, String text, String parseMode) {
		}

		record Reply(long chatId, long replyToMessageId, String text) {
		}

		record ButtonReply(long chatId, long replyToMessageId, String text, List<FilingCallbackButton> buttons) {
		}
	}
}
