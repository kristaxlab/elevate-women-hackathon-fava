package com.fava.ingest;

import java.util.List;

/**
 * Pass-through when there are no images; fails loudly if download is required.
 */
public final class NoOpInboxMediaDownloader implements InboxMediaDownloader {

	@Override
	public List<DownloadedImage> download(List<InboxImageRef> images) {
		if (images == null || images.isEmpty()) {
			return List.of();
		}
		throw new IllegalStateException("Media download unavailable");
	}
}
