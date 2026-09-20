package com.fava.classify;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class OpenAiCompatibleChatModelTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private HttpServer server;
	private final AtomicReference<String> lastBody = new AtomicReference<>();
	private String baseUrl;

	@BeforeEach
	void startServer() throws IOException {
		lastBody.set(null);
		server = HttpServer.create(new InetSocketAddress(0), 0);
		server.createContext("/chat/completions", exchange -> {
			lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] response = """
					{"choices":[{"message":{"content":"ok"}}]}
					""".getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(200, response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();
		baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@AfterEach
	void stopServer() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	void visionImages_sendsMultimodalUserContent() {
		OpenAiCompatibleChatModel model =
				new OpenAiCompatibleChatModel("key", baseUrl, "test-model", MAPPER);

		assertThat(model.complete(
						"sys",
						"read this",
						List.of(new ChatImage(new byte[] {1, 2, 3}, "image/png")),
						ChatCompletionOptions.defaults()))
				.isEqualTo("ok");

		JsonNode body = MAPPER.readTree(lastBody.get());
		JsonNode content = body.path("messages").get(1).path("content");
		assertThat(content.isArray()).isTrue();
		assertThat(content.get(0).path("type").asText()).isEqualTo("text");
		assertThat(content.get(0).path("text").asText()).isEqualTo("read this");
		assertThat(content.get(1).path("type").asText()).isEqualTo("image_url");
		assertThat(content.get(1).path("image_url").path("url").asText())
				.startsWith("data:image/png;base64,");
	}

	@Test
	void defaultComplete_omitsTools() {
		OpenAiCompatibleChatModel model =
				new OpenAiCompatibleChatModel("key", baseUrl, "test-model", MAPPER);

		assertThat(model.complete("sys", "user")).isEqualTo("ok");

		JsonNode body = MAPPER.readTree(lastBody.get());
		assertThat(body.path("tools").isMissingNode() || body.path("tools").isNull()).isTrue();
		assertThat(body.path("max_tool_calls").isMissingNode() || body.path("max_tool_calls").isNull())
				.isTrue();
	}

	@Test
	void webSearchOption_includesOpenRouterWebSearchToolWithCap10() {
		OpenAiCompatibleChatModel model =
				new OpenAiCompatibleChatModel("key", baseUrl, "test-model", MAPPER);

		assertThat(model.complete("sys", "user", ChatCompletionOptions.withWebSearch())).isEqualTo("ok");

		JsonNode body = MAPPER.readTree(lastBody.get());
		assertThat(body.path("tools").isArray()).isTrue();
		assertThat(body.path("tools")).hasSize(1);
		assertThat(body.path("tools").get(0).path("type").asText()).isEqualTo("openrouter:web_search");
		assertThat(body.path("tools").get(0).path("parameters").path("max_results").asInt()).isEqualTo(10);
		assertThat(body.path("max_tool_calls").asInt()).isEqualTo(10);
	}
}
