package com.fava.search;

import com.fava.catalog.SavedItem;
import com.fava.catalog.SavedItemStore;
import com.fava.catalog.SourceType;
import com.fava.classify.ChatModelPort;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Smart Search strategy: dump newest Saved Items + Catalog Question to the LLM; LLM picks ids.
 *
 * <p>Uses {@link ChatModelPort} with JSON parse + one retry. TODO(#22): swap in Spring AI
 * structured output for this path only when wiring cost allows.
 */
public final class LlmSelectCatalogSearchService implements CatalogSearchPort {

	private static final Logger log = LoggerFactory.getLogger(LlmSelectCatalogSearchService.class);

	public static final int MAX_ITEMS = 100;

	public static final String EMPTY_CATALOG_MESSAGE = "Your catalog has no saved items yet.";

	public static final String NOTHING_MATCHED_MESSAGE =
			"I couldn't find anything matching that in your catalog.";

	public static final String AI_UNAVAILABLE_MESSAGE =
			UnavailableCatalogSearchService.AI_UNAVAILABLE_MESSAGE;

	static final String SYSTEM_PROMPT = """
			You search a personal Catalog of Saved Items for the user's question.
			Reply with JSON only (no markdown):
			{"intro":"1-2 sentence grounded intro","items":[{"id":123,"comment":"short why"}]}
			Select fairly from the provided items only. Do not invent ids, titles, URLs, or facts.
			Comments must refer only to fields in the dump. Intro must only mention selected items.
			Feel free to return an empty items array when nothing fairly matches.
			""";

	static final String RETRY_SYSTEM_PROMPT = SYSTEM_PROMPT
			+ "\nPrevious reply was not valid JSON of that shape. Reply with JSON only.";

	private final SavedItemStore savedItemStore;
	private final ChatModelPort chatModel;
	private final ObjectMapper objectMapper;

	public LlmSelectCatalogSearchService(
			SavedItemStore savedItemStore, ChatModelPort chatModel, ObjectMapper objectMapper) {
		this.savedItemStore = savedItemStore;
		this.chatModel = chatModel;
		this.objectMapper = objectMapper;
	}

	@Override
	public CatalogSearchResult answer(long chatId, String question) {
		return answer(chatId, question, Optional.empty());
	}

	@Override
	public CatalogSearchResult answer(long chatId, String question, Optional<String> forcedThemeName) {
		if (question == null || question.isBlank()) {
			return new CatalogSearchResult.NothingFound(NOTHING_MATCHED_MESSAGE);
		}
		List<SavedItem> candidates = savedItemStore.findNewestByCatalog(chatId, MAX_ITEMS);
		if (forcedThemeName != null && forcedThemeName.isPresent()) {
			String theme = forcedThemeName.get();
			candidates = candidates.stream().filter(item -> theme.equals(item.themeName())).toList();
		}
		if (candidates.isEmpty()) {
			return new CatalogSearchResult.NothingFound(
					forcedThemeName != null && forcedThemeName.isPresent()
							? NOTHING_MATCHED_MESSAGE
							: EMPTY_CATALOG_MESSAGE);
		}
		Map<Long, SavedItem> byId = new LinkedHashMap<>();
		for (SavedItem item : candidates) {
			byId.put(item.id(), item);
		}
		String userMessage = buildUserMessage(question.trim(), candidates);
		Optional<LlmSelection> selection = completeSelection(userMessage);
		if (selection.isEmpty()) {
			return new CatalogSearchResult.Unavailable(AI_UNAVAILABLE_MESSAGE);
		}
		List<CatalogSearchResult.Citation> citations = hydrate(chatId, selection.get(), byId);
		if (citations.isEmpty()) {
			return new CatalogSearchResult.NothingFound(NOTHING_MATCHED_MESSAGE);
		}
		String intro = selection.get().intro();
		if (intro == null || intro.isBlank()) {
			intro = CatalogSearchService.DEFAULT_INTRO_TEMPLATE;
		}
		return new CatalogSearchResult.Answer(intro.trim(), citations);
	}

	private Optional<LlmSelection> completeSelection(String userMessage) {
		try {
			String raw = chatModel.complete(SYSTEM_PROMPT, userMessage);
			Optional<LlmSelection> first = parseSelection(raw);
			if (first.isPresent()) {
				return first;
			}
			log.warn("llm-select parse failed on first reply; retrying. snippet={}", snippet(raw));
			String retryRaw = chatModel.complete(RETRY_SYSTEM_PROMPT, userMessage);
			Optional<LlmSelection> second = parseSelection(retryRaw);
			if (second.isEmpty()) {
				log.warn("llm-select parse failed after retry. snippet={}", snippet(retryRaw));
			}
			return second;
		}
		catch (RuntimeException e) {
			log.warn("llm-select chat failed: {}", e.toString());
			return Optional.empty();
		}
	}

	private Optional<LlmSelection> parseSelection(String raw) {
		Optional<JsonNode> json = extractJson(raw);
		if (json.isEmpty()) {
			return Optional.empty();
		}
		JsonNode node = json.get();
		if (!node.isObject()) {
			return Optional.empty();
		}
		JsonNode itemsNode = node.get("items");
		if (itemsNode == null || !itemsNode.isArray()) {
			return Optional.empty();
		}
		String intro = textOrEmpty(node, "intro");
		List<SelectedItem> items = new ArrayList<>();
		for (JsonNode entry : itemsNode) {
			if (entry == null || !entry.isObject()) {
				continue;
			}
			JsonNode idNode = entry.get("id");
			if (idNode == null || !idNode.isNumber()) {
				continue;
			}
			String comment = textOrEmpty(entry, "comment");
			items.add(new SelectedItem(idNode.numberValue().longValue(), comment));
		}
		return Optional.of(new LlmSelection(intro, items));
	}

	private List<CatalogSearchResult.Citation> hydrate(
			long chatId, LlmSelection selection, Map<Long, SavedItem> byId) {
		List<CatalogSearchResult.Citation> citations = new ArrayList<>();
		Set<Long> seen = new LinkedHashSet<>();
		for (SelectedItem selected : selection.items()) {
			if (!seen.add(selected.id())) {
				log.warn("llm-select dropped duplicate saved item id={}", selected.id());
				continue;
			}
			SavedItem item = byId.get(selected.id());
			if (item == null) {
				log.warn("llm-select dropped unknown saved item id={}", selected.id());
				continue;
			}
			citations.add(toCitation(chatId, item, selected.comment()));
		}
		return citations;
	}

	private static CatalogSearchResult.Citation toCitation(long chatId, SavedItem item, String comment) {
		Optional<String> commentOpt =
				comment == null || comment.isBlank() ? Optional.empty() : Optional.of(comment.trim());
		return new CatalogSearchResult.Citation(
				displayTitle(item),
				item.sourceType().map(SourceType::wireValue),
				item.url(),
				themeTopicLink(chatId, item),
				commentOpt);
	}

	private static Optional<String> themeTopicLink(long chatId, SavedItem item) {
		Optional<String> itemId = item.userLibItemId().filter(id -> !id.isBlank());
		if (itemId.isEmpty()) {
			return Optional.empty();
		}
		boolean telegramPointer = item.userLibType().isEmpty()
				|| SavedItem.USER_LIB_TYPE_TELEGRAM.equals(item.userLibType().orElse(null));
		if (!telegramPointer) {
			return Optional.empty();
		}
		return Optional.of(ThemeTopicDeepLink.forMessage(chatId, itemId.get()));
	}

	private static String displayTitle(SavedItem item) {
		return item.title()
				.filter(t -> !t.isBlank())
				.orElseGet(() -> snippet(item.bodyText()));
	}

	private static String buildUserMessage(String question, List<SavedItem> items) {
		String dump = items.stream().map(LlmSelectCatalogSearchService::dumpItem).collect(Collectors.joining("\n\n"));
		return "Catalog Question:\n" + question + "\n\nSaved Items (" + items.size() + "):\n" + dump;
	}

	private static String dumpItem(SavedItem item) {
		StringBuilder sb = new StringBuilder();
		sb.append("id=").append(item.id());
		sb.append("\ntheme=").append(item.themeName());
		item.title().ifPresent(t -> sb.append("\ntitle=").append(t));
		item.sourceType().ifPresent(t -> sb.append("\nsource_type=").append(t.wireValue()));
		item.url().ifPresent(u -> sb.append("\nurl=").append(u));
		item.recommendedBy().ifPresent(r -> sb.append("\nrecommended_by=").append(r));
		if (!item.tags().isEmpty()) {
			sb.append("\ntags=").append(String.join(",", item.tags()));
		}
		item.searchText().ifPresent(s -> sb.append("\nsearch_text=").append(s));
		sb.append("\nbody_text=").append(item.bodyText());
		return sb.toString();
	}

	private Optional<JsonNode> extractJson(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String trimmed = raw.trim();
		try {
			return Optional.of(objectMapper.readTree(trimmed));
		}
		catch (RuntimeException ignored) {
			int start = trimmed.indexOf('{');
			int end = trimmed.lastIndexOf('}');
			if (start >= 0 && end > start) {
				try {
					return Optional.of(objectMapper.readTree(trimmed.substring(start, end + 1)));
				}
				catch (RuntimeException e) {
					return Optional.empty();
				}
			}
			return Optional.empty();
		}
	}

	private static String textOrEmpty(JsonNode node, String field) {
		JsonNode value = node.get(field);
		if (value == null || value.isNull() || !value.isTextual()) {
			return "";
		}
		String text = value.asText();
		return text == null ? "" : text;
	}

	private static String snippet(String text) {
		if (text == null) {
			return "";
		}
		String trimmed = text.trim().replaceAll("\\s+", " ");
		if (trimmed.length() <= 200) {
			return trimmed;
		}
		return trimmed.substring(0, 197) + "...";
	}

	private record LlmSelection(String intro, List<SelectedItem> items) {
	}

	private record SelectedItem(long id, String comment) {
	}
}
