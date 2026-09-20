package com.fava.telegram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class TelegramUpdateDeserializationTest {

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void deserializesUpdateIdFromTelegramSnakeCase() throws Exception {
		String json =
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

		TelegramUpdate update = objectMapper.readValue(json, TelegramUpdate.class);

		assertEquals(987654321L, update.updateId());
		assertNotNull(update.message());
		assertEquals(42L, update.message().chat().id());
	}
}
