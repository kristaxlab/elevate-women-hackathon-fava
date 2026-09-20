package com.fava.telegram;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TelegramPhotoSize(
		@JsonProperty("file_id") String fileId,
		@JsonProperty("file_unique_id") String fileUniqueId,
		int width,
		int height,
		@JsonProperty("file_size") Integer fileSize) {
}
