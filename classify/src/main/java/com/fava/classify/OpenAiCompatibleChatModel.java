package com.fava.classify;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

/**
 * OpenAI-compatible chat completions client (OpenRouter or any replaceable base URL).
 */
public final class OpenAiCompatibleChatModel implements ChatModelPort {

	private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleChatModel.class);

	/** OpenRouter web-search tool budget (max_results and max_tool_calls). */
	static final int WEB_SEARCH_CAP = 10;

	private final String apiKey;
	private final String baseUrl;
	private final String model;
	private final ObjectMapper objectMapper;
	private final HttpClient httpClient;

	public OpenAiCompatibleChatModel(String apiKey, String baseUrl, String model, ObjectMapper objectMapper) {
		this(
				apiKey,
				baseUrl,
				model,
				objectMapper,
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build());
	}

	OpenAiCompatibleChatModel(
			String apiKey,
			String baseUrl,
			String model,
			ObjectMapper objectMapper,
			HttpClient httpClient) {
		this.apiKey = apiKey;
		this.baseUrl = trimTrailingSlash(baseUrl == null ? "" : baseUrl);
		this.model = model;
		this.objectMapper = objectMapper;
		this.httpClient = httpClient;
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
		ChatCompletionOptions effective = options == null ? ChatCompletionOptions.defaults() : options;
		try {
			ChatRequest body = buildRequest(systemPrompt, userMessage, images, effective);
			String json = objectMapper.writeValueAsString(body);
			HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
					.timeout(Duration.ofSeconds(60))
					.header("Content-Type", "application/json")
					.header("Authorization", "Bearer " + apiKey)
					.POST(HttpRequest.BodyPublishers.ofString(json))
					.build();
			HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new IllegalStateException(
						"chat/completions HTTP " + response.statusCode() + ": " + response.body());
			}
			ChatResponse parsed = objectMapper.readValue(response.body(), ChatResponse.class);
			if (parsed.choices() == null || parsed.choices().isEmpty() || parsed.choices().getFirst().message() == null) {
				throw new IllegalStateException("chat/completions missing choices: " + response.body());
			}
			String content = parsed.choices().getFirst().message().content();
			return content == null ? "" : content;
		}
		catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("chat/completions interrupted", e);
		}
		catch (IOException e) {
			log.warn("chat/completions failed: {}", e.toString());
			throw new IllegalStateException("chat/completions failed: " + e, e);
		}
	}

	private ChatRequest buildRequest(
			String systemPrompt,
			String userMessage,
			List<ChatImage> images,
			ChatCompletionOptions options) {
		List<ChatMessage> messages = List.of(
				new ChatMessage("system", systemPrompt),
				new ChatMessage("user", userContent(userMessage, images)));
		if (!options.webSearch()) {
			return new ChatRequest(model, messages, 0.0, null, null);
		}
		List<Map<String, Object>> tools = List.of(Map.of(
				"type",
				"openrouter:web_search",
				"parameters",
				Map.of("max_results", WEB_SEARCH_CAP)));
		return new ChatRequest(model, messages, 0.0, tools, WEB_SEARCH_CAP);
	}

	private static Object userContent(String userMessage, List<ChatImage> images) {
		if (images == null || images.isEmpty()) {
			return userMessage == null ? "" : userMessage;
		}
		List<Map<String, Object>> parts = new ArrayList<>();
		parts.add(Map.of("type", "text", "text", userMessage == null ? "" : userMessage));
		for (ChatImage image : images) {
			String dataUrl = "data:" + image.mimeType() + ";base64,"
					+ Base64.getEncoder().encodeToString(image.bytes());
			Map<String, Object> imageUrl = new LinkedHashMap<>();
			imageUrl.put("url", dataUrl);
			Map<String, Object> part = new LinkedHashMap<>();
			part.put("type", "image_url");
			part.put("image_url", imageUrl);
			parts.add(part);
		}
		return parts;
	}

	private static String trimTrailingSlash(String url) {
		if (url.endsWith("/")) {
			return url.substring(0, url.length() - 1);
		}
		return url;
	}

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private record ChatRequest(
			String model,
			List<ChatMessage> messages,
			double temperature,
			List<Map<String, Object>> tools,
			@JsonProperty("max_tool_calls") Integer maxToolCalls) {
	}

	private record ChatMessage(String role, Object content) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record ChatResponse(List<Choice> choices) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record Choice(ChatMessageBody message) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	private record ChatMessageBody(String content) {
	}
}
