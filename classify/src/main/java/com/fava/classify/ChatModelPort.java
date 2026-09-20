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
	 * Default supports tool-free calls only; requesting web search must be overridden
	 * (e.g. by {@link OpenAiCompatibleChatModel}).
	 */
	default String complete(String systemPrompt, String userMessage, ChatCompletionOptions options) {
		ChatCompletionOptions effective = options == null ? ChatCompletionOptions.defaults() : options;
		if (effective.webSearch()) {
			throw new UnsupportedOperationException(
					"web search requested but this ChatModelPort does not support tools");
		}
		return complete(systemPrompt, userMessage);
	}
}
