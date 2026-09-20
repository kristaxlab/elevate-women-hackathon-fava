package com.fava.ingest;

import com.fava.catalog.SourceType;
import com.fava.classify.ChatCompletionOptions;
import com.fava.classify.ChatImage;
import com.fava.classify.ChatModelPort;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * LLM Enrichment Strategy ({@code single-llm-query}): English body plus metadata via chat completion
 * with OpenRouter web search. Failures propagate; invalid saves return {@link EnrichmentResult.Rejected}.
 */
public final class ChatSavedItemEnricher implements SavedItemEnricher {

	private static final Logger log = LoggerFactory.getLogger(ChatSavedItemEnricher.class);

	private static final String SYSTEM = """
			You enrich a personal catalog save into an English Saved Item body and metadata. \
			You may use web search when needed to identify books, movies, recipes, or other references \
			and to fill gaps when the user named something specific but left details thin. \
			When images (screenshots) are attached, extract catalog-worthy information from them \
			(text, titles, places, events, products) and treat any caption as optional context. \
			Do not invent a specific item when the request is vague (e.g. "a good pasta recipe" with no title) \
			or when a screenshot has nothing useful to save.

			Reply with JSON only (no markdown), one of:
			{"status":"rejected","message":"short Participant-facing explanation of what is missing"}
			{"status":"ok","source_type":"instagram|youtube|linkedin|book|movie|game|recipe|article|note|other|unknown",\
			"title":"short English title","recommended_by":"person or null","tags":["lowercase","tags"],\
			"search_text":"English paragraph for semantic search","body_text":"English Participant-facing body"}

			body_text rules:
			- Always English.
			- Prefer the user's provided content; fill gaps via web search only when the referent is specific.
			- Use Telegram HTML bold only with exact tags <b> and </b> (no other HTML/Markdown). \
			  Bold the title line and important field labels/values so Theme Topic posts scan easily:
			  book: <b>Title</b>, <b>Author:</b> name, short description;
			  movie: <b>Title</b>, then bold labels for Year/Genre/Cast/Producer when present;
			  recipe: <b>Title</b>, <b>Ingredients:</b>, <b>Steps:</b> (lists stay plain);
			  article/note/other: <b>Title</b> (or heading) plus short description; bold key labels when used.
			- If the user said who recommended this and why, append at the end exactly:
			  <b>Note:</b> Recommended by {person}. {why}
			  (omit person or why fragments that are missing). Also set recommended_by when a person is identifiable.
			- recipe: include ingredients list and step-by-step cooking process.
			- book: include author and short description.
			- movie: include short description; add year, genre, main cast, and producer when known (omit unknown lines).
			- other types: title-ish heading plus short description.
			search_text must be English even if the intake is another language. Omit unknowns as null or [].
			Do not return a thumbnail or image URL field.
			""".trim();

	private final ChatModelPort chat;
	private final ObjectMapper objectMapper;

	public ChatSavedItemEnricher(ChatModelPort chat) {
		this(chat, new ObjectMapper());
	}

	ChatSavedItemEnricher(ChatModelPort chat, ObjectMapper objectMapper) {
		this.chat = chat;
		this.objectMapper = objectMapper;
	}

	@Override
	public EnrichmentResult enrich(Optional<String> url, String bodyText) {
		return enrich(url, bodyText, List.of());
	}

	@Override
	public EnrichmentResult enrich(Optional<String> url, String bodyText, List<DownloadedImage> images) {
		String user = buildUserMessage(url, bodyText, images != null && !images.isEmpty());
		List<ChatImage> chatImages = toChatImages(images);
		String raw;
		try {
			raw = chat.complete(SYSTEM, user, chatImages, ChatCompletionOptions.withWebSearch());
		}
		catch (RuntimeException e) {
			log.warn("Chat model failed during Saved Item enrichment: {}", e.toString());
			throw new IllegalStateException("Saved Item enrichment failed", e);
		}
		return parseOrThrow(raw);
	}

	private static List<ChatImage> toChatImages(List<DownloadedImage> images) {
		if (images == null || images.isEmpty()) {
			return List.of();
		}
		List<ChatImage> out = new ArrayList<>();
		for (DownloadedImage image : images) {
			out.add(new ChatImage(image.bytes(), image.mimeType()));
		}
		return List.copyOf(out);
	}

	private EnrichmentResult parseOrThrow(String raw) {
		Optional<JsonNode> json = extractJson(raw);
		if (json.isEmpty()) {
			throw new IllegalStateException("Saved Item enrichment returned invalid JSON");
		}
		JsonNode node = json.get();
		String status = textOrNull(node, "status");
		if (status != null && "rejected".equalsIgnoreCase(status.trim())) {
			String message = textOrNull(node, "message");
			if (message == null || message.isBlank()) {
				message = "Tell me what to save — a title, link, or forward with enough detail.";
			}
			return new EnrichmentResult.Rejected(message);
		}
		if (status != null && !"ok".equalsIgnoreCase(status.trim())) {
			throw new IllegalStateException("Saved Item enrichment returned unknown status");
		}
		Optional<String> body = optionalNonBlank(textOrNull(node, "body_text"));
		if (body.isEmpty()) {
			throw new IllegalStateException("Saved Item enrichment ok response missing body_text");
		}
		Optional<SourceType> sourceType = parseSourceType(textOrNull(node, "source_type"));
		Optional<String> title = optionalNonBlank(textOrNull(node, "title"));
		Optional<String> recommendedBy = optionalNonBlank(textOrNull(node, "recommended_by"));
		List<String> tags = parseTags(node.get("tags"));
		Optional<String> searchText = optionalNonBlank(textOrNull(node, "search_text"));
		return new EnrichmentResult.Ok(new SavedItemEnrichment(
				sourceType, title, recommendedBy, tags, searchText, body.get(), Optional.empty()));
	}

	private static String buildUserMessage(Optional<String> url, String bodyText, boolean hasImages) {
		String body = bodyText == null ? "" : bodyText;
		StringBuilder sb = new StringBuilder();
		if (hasImages) {
			sb.append(
					"Extract catalog-worthy information from the attached screenshot(s). ");
			sb.append("Caption/notes (optional context):\n");
		}
		sb.append(body);
		if (url != null && url.isPresent()) {
			sb.append("\nURL: ").append(url.get());
		}
		return sb.toString();
	}

	private Optional<JsonNode> extractJson(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String trimmed = stripMarkdownFence(raw.trim());
		try {
			return Optional.of(objectMapper.readTree(trimmed));
		}
		catch (Exception ignored) {
			int start = trimmed.indexOf('{');
			int end = trimmed.lastIndexOf('}');
			if (start >= 0 && end > start) {
				try {
					return Optional.of(objectMapper.readTree(trimmed.substring(start, end + 1)));
				}
				catch (Exception ignoredAgain) {
					return Optional.empty();
				}
			}
			return Optional.empty();
		}
	}

	private static String stripMarkdownFence(String raw) {
		if (!raw.startsWith("```")) {
			return raw;
		}
		int firstNl = raw.indexOf('\n');
		if (firstNl < 0) {
			return raw;
		}
		String withoutOpen = raw.substring(firstNl + 1);
		int fence = withoutOpen.lastIndexOf("```");
		if (fence >= 0) {
			return withoutOpen.substring(0, fence).trim();
		}
		return withoutOpen.trim();
	}

	private static Optional<SourceType> parseSourceType(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		try {
			return Optional.of(SourceType.fromWire(raw.trim().toLowerCase(Locale.ROOT)));
		}
		catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	private static List<String> parseTags(JsonNode tagsNode) {
		if (tagsNode == null || !tagsNode.isArray()) {
			return List.of();
		}
		List<String> tags = new ArrayList<>();
		for (JsonNode t : tagsNode) {
			if (t != null && t.isTextual()) {
				String s = t.asText();
				if (s != null && !s.isBlank()) {
					tags.add(s.trim().toLowerCase(Locale.ROOT));
				}
			}
		}
		return List.copyOf(tags);
	}

	private static String textOrNull(JsonNode node, String field) {
		JsonNode child = node.get(field);
		if (child == null || child.isNull() || !child.isTextual()) {
			return null;
		}
		String s = child.asText();
		return s == null || s.isBlank() || "null".equalsIgnoreCase(s) ? null : s;
	}

	private static Optional<String> optionalNonBlank(String value) {
		return value == null || value.isBlank() ? Optional.empty() : Optional.of(value.trim());
	}
}
