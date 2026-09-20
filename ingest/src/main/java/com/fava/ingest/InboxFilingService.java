package com.fava.ingest;

import com.fava.catalog.Catalog;
import com.fava.catalog.SavedItem;
import com.fava.catalog.SavedItemIndexer;
import com.fava.catalog.SavedItemStore;
import com.fava.catalog.ThemeTopic;
import com.fava.classify.ClassifierDecision;
import com.fava.classify.TopicClassifier;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Files an Accepted Inbox draft: URL dedupe, Classifier Decision, enrich, persist, post to theme,
 * confirm; or ask for a Theme Topic pick when confidence is low, then complete Filing on callback.
 * Newly filed Saved Items are indexed for Smart Search (index-on-save; no backfill of older rows).
 */
public final class InboxFilingService {

	private static final Logger log = LoggerFactory.getLogger(InboxFilingService.class);

	static final String FILED_PREFIX = "Filed → ";
	static final String ALREADY_PREFIX = "Already saved → ";
	static final String PICK_PROMPT = "Which Theme Topic should I file this under?";
	/** Same fail-closed tone as Intent Router classification failures. */
	static final String ENRICH_FAILED =
			"I couldn't save this right now. Please try again in a moment.";

	private final SavedItemStore savedItems;
	private final FilingPort filingPort;
	private final TopicClassifier topicClassifier;
	private final SavedItemIndexer savedItemIndexer;
	private final SavedItemEnricher savedItemEnricher;

	/** Pending drafts awaiting Theme Topic pick: key = chatId + ':' + sourceMessageId. */
	private final Map<String, AcceptedDraft> pendingBySource = new ConcurrentHashMap<>();

	public InboxFilingService(
			SavedItemStore savedItems, FilingPort filingPort, TopicClassifier topicClassifier) {
		this(savedItems, filingPort, topicClassifier, item -> {}, new NoOpSavedItemEnricher());
	}

	public InboxFilingService(
			SavedItemStore savedItems,
			FilingPort filingPort,
			TopicClassifier topicClassifier,
			SavedItemIndexer savedItemIndexer) {
		this(savedItems, filingPort, topicClassifier, savedItemIndexer, new NoOpSavedItemEnricher());
	}

	public InboxFilingService(
			SavedItemStore savedItems,
			FilingPort filingPort,
			TopicClassifier topicClassifier,
			SavedItemIndexer savedItemIndexer,
			SavedItemEnricher savedItemEnricher) {
		this.savedItems = savedItems;
		this.filingPort = filingPort;
		this.topicClassifier = topicClassifier;
		this.savedItemIndexer = savedItemIndexer;
		this.savedItemEnricher = savedItemEnricher;
	}

	public FilingResult file(AcceptedDraft draft, Catalog catalog) {
		if (draft.url().isPresent()) {
			Optional<SavedItem> existing = savedItems.findByCatalogAndUrl(catalog.chatId(), draft.url().get());
			if (existing.isPresent()) {
				String themeName = existing.get().themeName();
				filingPort.replyToMessage(draft.chatId(), draft.sourceMessageId(), ALREADY_PREFIX + themeName);
				return new FilingResult.AlreadyFiled(themeName);
			}
		}

		List<ThemeTopic> themes = catalog.themes();
		if (themes.isEmpty()) {
			throw new IllegalStateException("Catalog has no Theme Topics to file into");
		}

		List<String> themeNames = themes.stream().map(ThemeTopic::name).toList();
		ClassifierDecision decision = topicClassifier.classify(draftText(draft), themeNames);

		return switch (decision) {
			case ClassifierDecision.Confident confident -> fileToTheme(draft, catalog, confident.themeName());
			case ClassifierDecision.NeedsUserPick ignored -> askThemePick(draft, themes);
		};
	}

	/**
	 * Completes Filing after a Theme Topic inline-button pick. Answers the callback query.
	 */
	public FilingResult completeThemePick(
			String callbackQueryId, long chatId, long sourceMessageId, int themeIndex, Catalog catalog) {
		try {
			AcceptedDraft draft = pendingBySource.remove(pendingKey(chatId, sourceMessageId));
			if (draft == null) {
				return new FilingResult.AwaitingThemePick();
			}
			List<ThemeTopic> themes = catalog.themes();
			if (themeIndex < 0 || themeIndex >= themes.size()) {
				pendingBySource.put(pendingKey(chatId, sourceMessageId), draft);
				return new FilingResult.AwaitingThemePick();
			}
			return fileToTheme(draft, catalog, themes.get(themeIndex).name());
		}
		finally {
			if (callbackQueryId != null && !callbackQueryId.isBlank()) {
				filingPort.answerCallbackQuery(callbackQueryId);
			}
		}
	}

	private FilingResult askThemePick(AcceptedDraft draft, List<ThemeTopic> themes) {
		pendingBySource.put(pendingKey(draft.chatId(), draft.sourceMessageId()), draft);
		List<FilingCallbackButton> buttons = IntStream.range(0, themes.size())
				.mapToObj(i -> new FilingCallbackButton(
						themes.get(i).name(),
						ThemePickCallback.encode(draft.sourceMessageId(), i)))
				.toList();
		filingPort.replyWithCallbackButtons(
				draft.chatId(), draft.sourceMessageId(), PICK_PROMPT, buttons);
		return new FilingResult.AwaitingThemePick();
	}

	private FilingResult fileToTheme(AcceptedDraft draft, Catalog catalog, String themeName) {
		ThemeTopic theme = findTheme(catalog, themeName)
				.orElseThrow(() -> new IllegalStateException("Unknown Theme Topic: " + themeName));
		EnrichmentResult enrichmentResult;
		try {
			enrichmentResult = savedItemEnricher.enrich(draft.url(), draft.bodyText());
		}
		catch (RuntimeException e) {
			log.warn("Saved Item enrichment failed for chat {}: {}", draft.chatId(), e.toString());
			filingPort.replyToMessage(draft.chatId(), draft.sourceMessageId(), ENRICH_FAILED);
			return new FilingResult.Failed(ENRICH_FAILED);
		}
		return switch (enrichmentResult) {
			case EnrichmentResult.Rejected rejected -> {
				filingPort.replyToMessage(draft.chatId(), draft.sourceMessageId(), rejected.message());
				yield new FilingResult.Failed(rejected.message());
			}
			case EnrichmentResult.Ok ok -> persistAndPost(draft, catalog, theme, ok.enrichment());
		};
	}

	private FilingResult persistAndPost(
			AcceptedDraft draft, Catalog catalog, ThemeTopic theme, SavedItemEnrichment enrichment) {
		SavedItem saved = savedItems.save(new SavedItem(
				null,
				catalog.chatId(),
				draft.url(),
				enrichment.bodyText(),
				theme.name(),
				draft.sourceMessageId(),
				Optional.empty(),
				Optional.empty(),
				enrichment.sourceType(),
				enrichment.title(),
				enrichment.recommendedBy(),
				enrichment.tags(),
				enrichment.searchText(),
				enrichment.thumbnailLink()));
		FormattedThemeTopicMessage themeMessage =
				ThemeTopicMessageFormatter.format(enrichment.bodyText(), enrichment.thumbnailLink());
		Optional<Long> themeMessageId = filingPort.sendTextToThread(
				catalog.chatId(), theme.threadId(), themeMessage.text(), themeMessage.parseMode());
		if (themeMessageId.isPresent()) {
			saved = savedItems.updateUserLib(
					saved.id(), SavedItem.USER_LIB_TYPE_TELEGRAM, Long.toString(themeMessageId.get()));
		}
		savedItemIndexer.index(saved);
		filingPort.replyToMessage(draft.chatId(), draft.sourceMessageId(), FILED_PREFIX + theme.name());
		return new FilingResult.Filed(theme.name(), saved);
	}

	private static Optional<ThemeTopic> findTheme(Catalog catalog, String themeName) {
		return catalog.themes().stream()
				.filter(t -> t.name().equals(themeName))
				.findFirst();
	}

	private static String draftText(AcceptedDraft draft) {
		if (draft.url().isPresent()) {
			return draft.bodyText() + "\nURL: " + draft.url().get();
		}
		return draft.bodyText();
	}

	private static String pendingKey(long chatId, long sourceMessageId) {
		return chatId + ":" + sourceMessageId;
	}
}
