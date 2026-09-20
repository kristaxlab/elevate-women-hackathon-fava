package com.fava.classify;

/**
 * Thin chat completion seam. Fake in tests; OpenAI-compatible HTTP in production.
 */
public interface ChatModelPort {

	/**
	 * Returns the assistant message text for a single-turn completion (no tools).
	 */
	String complete(String systemPrompt, String userMessage);

	/**
	 * Returns the assistant message text for a single-turn completion with options.
	 * Default ignores options and delegates to {@link #complete(String, String)} so fakes stay simple.
	 */
	default String complete(String systemPrompt, String userMessage, ChatCompletionOptions options) {
		return complete(systemPrompt, userMessage);
	}
}
