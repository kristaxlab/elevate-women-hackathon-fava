package com.fava.telegram;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

class TelegramWebhookControllerTest {

	private static final String UPDATE_JSON =
			"""
			{
			  "update_id": 987654321,
			  "message": {
			    "message_id": 1,
			    "date": 1,
			    "chat": { "id": 42, "type": "private" },
			    "text": "/start"
			  }
			}
			""";

	private TelegramUpdateDispatcher dispatcher;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		dispatcher = mock(TelegramUpdateDispatcher.class);
	}

	@Test
	void postUpdate_withoutSecretConfigured_dispatchesAndReturns200() throws Exception {
		mockMvc = mockMvc(props("", ""));

		mockMvc.perform(post("/telegram/webhook")
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_JSON))
				.andExpect(status().isOk());

		verify(dispatcher).dispatch(any(TelegramUpdate.class));
	}

	@Test
	void postUpdate_withMatchingSecret_dispatchesAndReturns200() throws Exception {
		mockMvc = mockMvc(props("", "my-secret"));

		mockMvc.perform(post("/telegram/webhook")
						.header("X-Telegram-Bot-Api-Secret-Token", "my-secret")
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_JSON))
				.andExpect(status().isOk());

		verify(dispatcher).dispatch(any(TelegramUpdate.class));
	}

	@Test
	void postUpdate_withWrongSecret_returns401AndDoesNotDispatch() throws Exception {
		mockMvc = mockMvc(props("", "my-secret"));

		mockMvc.perform(post("/telegram/webhook")
						.header("X-Telegram-Bot-Api-Secret-Token", "wrong")
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_JSON))
				.andExpect(status().isUnauthorized());

		verify(dispatcher, never()).dispatch(any());
	}

	@Test
	void postUpdate_missingSecretWhenConfigured_returns401() throws Exception {
		mockMvc = mockMvc(props("", "my-secret"));

		mockMvc.perform(post("/telegram/webhook")
						.contentType(MediaType.APPLICATION_JSON)
						.content(UPDATE_JSON))
				.andExpect(status().isUnauthorized());

		verify(dispatcher, never()).dispatch(any());
	}

	private MockMvc mockMvc(TelegramProperties properties) {
		return MockMvcBuilders.standaloneSetup(new TelegramWebhookController(properties, dispatcher))
				.setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
				.build();
	}

	private static TelegramProperties props(String token, String secret) {
		return new TelegramProperties(token, null, "https://example.com/telegram/webhook", secret);
	}
}
