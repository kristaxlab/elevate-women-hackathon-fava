package com.fava.ingest;

import java.util.List;

/**
 * Downloads inbound image refs for vision enrichment. Failures propagate (Filing fails loudly).
 */
public interface InboxMediaDownloader {

	/** Soft ceiling for a single image payload (~8MB). */
	int MAX_IMAGE_BYTES = 8 * 1024 * 1024;

	List<DownloadedImage> download(List<InboxImageRef> images);
}
