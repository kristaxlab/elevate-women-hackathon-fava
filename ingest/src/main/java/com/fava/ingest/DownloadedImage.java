package com.fava.ingest;

/**
 * Image bytes fetched for vision enrichment; discarded after the enricher returns.
 */
public record DownloadedImage(byte[] bytes, String mimeType) {

	public DownloadedImage {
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
