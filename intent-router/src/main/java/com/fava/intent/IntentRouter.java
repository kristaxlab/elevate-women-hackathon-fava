package com.fava.intent;

import com.fava.catalog.Catalog;
import com.fava.ingest.FilingResult;
import com.fava.ingest.InboxFilingService;
import com.fava.ingest.InboxMessageNormalizer;
import com.fava.ingest.NormalizeResult;
import com.fava.search.CatalogAnswerFormatter;
import com.fava.search.CatalogSearchPort;
import com.fava.search.CatalogSearchResult;
import com.fava.search.FormattedCatalogAnswer;
import java.util.Optional;

/**
 * Intent Router: classify Action Intent, ack, dispatch to ingest/search (General or Theme Topic).
 */
public final class IntentRouter {

	static final String ACK_SAVE = "I received your message. Saving…";
	static final String ACK_SEARCH = "Looking for the best matches…";
	static final String CLARIFY =
			"I couldn't tell whether you want to save or search. Please rephrase.";
	static final String INTENT_FAILED =
			"I couldn't tell whether you want to save or search right now. Please try again in a moment.";
	static final String SAVED_PREFIX = "Saved to ";
	static final String MIRROR_FAILED =
			"Saved in this Theme Topic, but I couldn't forward it to General. Please try again in a moment.";

	/** Telegram forum General topic thread id. */
	static final long GENERAL_THREAD_ID = 1L;

	private final ActionIntentClassifier classifier;
	private final InboxMessageNormalizer normalizer;
	private final InboxFilingService filing;
	private final CatalogSearchPort catalogSearch;
	private final ParticipantNotifyPort notify;

	public IntentRouter(
			ActionIntentClassifier classifier,
			InboxMessageNormalizer normalizer,
			InboxFilingService filing,
			CatalogSearchPort catalogSearch,
			ParticipantNotifyPort notify) {
		this.classifier = classifier;
		this.normalizer = normalizer;
		this.filing = filing;
		this.catalogSearch = catalogSearch;
		this.notify = notify;
	}

	public void route(RoutedRequest request, Catalog catalog) {
		ActionIntent intent;
		if (request.hasImages()) {
			intent = ActionIntent.SAVE;
		}
		else {
			try {
				intent = classifier.classify(request);
			}
			catch (RuntimeException e) {
				notify.replyToMessage(request.chatId(), request.messageId(), INTENT_FAILED);
				return;
			}
		}

		if (intent == ActionIntent.UNCLEAR) {
			notify.replyToMessage(request.chatId(), request.messageId(), CLARIFY);
			return;
		}

		if (intent == ActionIntent.SAVE) {
			notify.replyToMessage(request.chatId(), request.messageId(), ACK_SAVE);
			dispatchSave(request, catalog);
			return;
		}

		notify.replyToMessage(request.chatId(), request.messageId(), ACK_SEARCH);
		dispatchSearch(request);
	}

	private void dispatchSave(RoutedRequest request, Catalog catalog) {
		NormalizeResult normalized = normalizer.normalize(request.toInboxFacts());
		switch (normalized) {
			case NormalizeResult.Rejected rejected ->
					notify.replyToMessage(request.chatId(), request.messageId(), rejected.reason());
			case NormalizeResult.Accepted accepted -> {
				FilingResult result = request.locus() == MessageLocus.THEME
						? filing.filePinned(accepted.draft(), catalog, request.themeName().orElseThrow())
						: filing.file(accepted.draft(), catalog);
				if (request.locus() == MessageLocus.THEME
						&& result instanceof FilingResult.Filed filed) {
					mirrorThemeSaveToGeneral(request, filed);
				}
			}
		}
	}

	private void mirrorThemeSaveToGeneral(RoutedRequest request, FilingResult.Filed filed) {
		Optional<Long> themeMessageId = filed.themeMessageId();
		if (themeMessageId.isEmpty()) {
			notify.replyToMessage(request.chatId(), request.messageId(), MIRROR_FAILED);
			return;
		}
		boolean forwarded = notify.forwardMessageToThread(
				request.chatId(), themeMessageId.get(), GENERAL_THREAD_ID);
		if (!forwarded) {
			notify.replyToMessage(request.chatId(), request.messageId(), MIRROR_FAILED);
			return;
		}
		notify.sendToThread(
				request.chatId(), GENERAL_THREAD_ID, SAVED_PREFIX + filed.themeName() + ".");
	}

	private void dispatchSearch(RoutedRequest request) {
		String question = request.text();
		if (question == null || question.isBlank()) {
			return;
		}
		Optional<String> forcedTheme =
				request.locus() == MessageLocus.THEME ? request.themeName() : Optional.empty();
		CatalogSearchResult result = catalogSearch.answer(request.chatId(), question, forcedTheme);
		FormattedCatalogAnswer formatted = CatalogAnswerFormatter.format(result);
		notify.replyToMessage(
				request.chatId(), request.messageId(), formatted.text(), formatted.parseMode());
	}
}
