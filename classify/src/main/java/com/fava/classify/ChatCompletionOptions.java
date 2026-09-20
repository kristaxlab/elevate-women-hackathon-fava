package com.fava.classify;

/**
 * Options for a single chat completion. Default is tool-free (catalog-safe).
 */
public record ChatCompletionOptions(boolean webSearch) {

	public static ChatCompletionOptions defaults() {
		return new ChatCompletionOptions(false);
	}

	public static ChatCompletionOptions withWebSearch() {
		return new ChatCompletionOptions(true);
	}
}
