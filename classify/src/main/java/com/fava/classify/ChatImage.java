package com.fava.classify;

/**
 * Image bytes for a multimodal chat completion (vision).
 */
public record ChatImage(byte[] bytes, String mimeType) {

	public ChatImage {
		if (bytes == null || bytes.length == 0) {
			throw new IllegalArgumentException("bytes must not be empty");
		}
		mimeType = mimeType == null || mimeType.isBlank() ? "image/jpeg" : mimeType;
		bytes = bytes.clone();
	}

	@Override
	public byte[] bytes() {
		return bytes.clone();
	}
}
