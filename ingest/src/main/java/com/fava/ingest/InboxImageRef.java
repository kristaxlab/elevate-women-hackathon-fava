package com.fava.ingest;

/**
 * Reference to an inbound image to download at Filing time (Telegram file_id today).
 * Bytes are not retained on the Saved Item.
 */
public record InboxImageRef(String fileId, Integer fileSizeBytes, String mimeType) {

	public InboxImageRef {
		if (fileId == null || fileId.isBlank()) {
			throw new IllegalArgumentException("fileId must not be blank");
		}
	}
}
