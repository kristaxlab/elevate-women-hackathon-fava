package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class TelegramBotClientWebhookTest {

	private static final ObjectMapper MAPPER = new ObjectMapper();
	private static final String TOKEN = "test-token";

	private HttpServer server;
	private final AtomicReference<String> lastPath = new AtomicReference<>();
	private final AtomicReference<String> lastBody = new AtomicReference<>();
	private final AtomicInteger statusCode = new AtomicInteger(200);
	private final AtomicReference<String> responseBody =
			new AtomicReference<>("{\"ok\":true,\"result\":true}");
	private TelegramBotClient client;

	@BeforeEach
	void startServer() throws IOException {
		lastPath.set(null);
		lastBody.set(null);
		statusCode.set(200);
		responseBody.set("{\"ok\":true,\"result\":true}");
		server = HttpServer.create(new InetSocketAddress(0), 0);
		server.createContext("/", exchange -> {
			lastPath.set(exchange.getRequestURI().getPath());
			lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			byte[] response = responseBody.get().getBytes(StandardCharsets.UTF_8);
			exchange.getResponseHeaders().add("Content-Type", "application/json");
			exchange.sendResponseHeaders(statusCode.get(), response.length);
			exchange.getResponseBody().write(response);
			exchange.close();
		});
		server.start();
		String apiBase = "http://127.0.0.1:" + server.getAddress().getPort() + "/bot";
		client = new TelegramBotClient(
				TOKEN,
				MAPPER,
				HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(),
				apiBase);
	}

	@AfterEach
	void stopServer() {
		if (server != null) {
			server.stop(0);
		}
	}

	@Test
	void setWebhook_postsHttpsUrlAndSecretToken() throws Exception {
		client.setWebhook("https://example.com/telegram/webhook", "sec_ret-1");

		assertThat(lastPath.get()).isEqualTo("/bot" + TOKEN + "/setWebhook");
		JsonNode body = MAPPER.readTree(lastBody.get());
		assertThat(body.path("url").asText()).isEqualTo("https://example.com/telegram/webhook");
		assertThat(body.path("secret_token").asText()).isEqualTo("sec_ret-1");
	}

	@Test
	void setWebhook_omitsSecretTokenWhenBlank() throws Exception {
		client.setWebhook("https://example.com/telegram/webhook", "  ");

		JsonNode body = MAPPER.readTree(lastBody.get());
		assertThat(body.path("url").asText()).isEqualTo("https://example.com/telegram/webhook");
		assertThat(body.path("secret_token").isMissingNode() || body.path("secret_token").isNull()).isTrue();
	}

	@Test
	void setWebhook_whenNotOk_throws() {
		responseBody.set("{\"ok\":false,\"description\":\"bad\"}");

		assertThatThrownBy(() -> client.setWebhook("https://example.com/telegram/webhook", null))
				.isInstanceOf(IOException.class)
				.hasMessageContaining("setWebhook");
	}

	@Test
	void deleteWebhook_postsToDeleteWebhook() throws Exception {
		client.deleteWebhook();

		assertThat(lastPath.get()).isEqualTo("/bot" + TOKEN + "/deleteWebhook");
	}

	@Test
	void deleteWebhook_whenHttpError_throws() {
		statusCode.set(500);
		responseBody.set("nope");

		assertThatThrownBy(() -> client.deleteWebhook())
				.isInstanceOf(IOException.class)
				.hasMessageContaining("deleteWebhook");
	}
}
