package com.fava.telegram;

import com.fava.ingest.ExtractedUrl;
import com.fava.ingest.InboxImageRef;
import com.fava.ingest.InboxMessageFacts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Maps Telegram message fields into ingest facts (no network).
 */
final class InboxMessageFactsMapper {

	private InboxMessageFactsMapper() {
	}

	static InboxMessageFacts from(TelegramMessage message) {
		String body = message.bodyText();
		List<ExtractedUrl> urls = new ArrayList<>();
		urls.addAll(fromEntities(body, message.entities()));
		urls.addAll(fromEntities(message.caption(), message.captionEntities()));
		return new InboxMessageFacts(
				message.chat().id(),
				message.messageId(),
				message.messageThreadId(),
				body,
				urls,
				message.isForwarded(),
				null,
				imageRefs(message));
	}

	static List<InboxImageRef> imageRefs(TelegramMessage message) {
		List<InboxImageRef> images = new ArrayList<>();
		InboxImageRef photo = largestPhoto(message.photo());
		if (photo != null) {
			images.add(photo);
		}
		InboxImageRef document = imageDocument(message.document());
		if (document != null) {
			images.add(document);
		}
		return List.copyOf(images);
	}

	private static InboxImageRef largestPhoto(List<TelegramPhotoSize> photo) {
		if (photo == null || photo.isEmpty()) {
			return null;
		}
		TelegramPhotoSize best = null;
		long bestArea = -1;
		for (TelegramPhotoSize size : photo) {
			if (size == null || size.fileId() == null || size.fileId().isBlank()) {
				continue;
			}
			long area = (long) size.width() * (long) size.height();
			if (area >= bestArea) {
				bestArea = area;
				best = size;
			}
		}
		if (best == null) {
			return null;
		}
		return new InboxImageRef(best.fileId(), best.fileSize(), "image/jpeg");
	}

	private static InboxImageRef imageDocument(TelegramDocument document) {
		if (document == null || document.fileId() == null || document.fileId().isBlank()) {
			return null;
		}
		String mime = document.mimeType();
		if (mime == null || !mime.toLowerCase(Locale.ROOT).startsWith("image/")) {
			return null;
		}
		return new InboxImageRef(document.fileId(), document.fileSize(), mime);
	}

	private static List<ExtractedUrl> fromEntities(String text, List<TelegramMessageEntity> entities) {
		if (entities == null || entities.isEmpty()) {
			return List.of();
		}
		List<ExtractedUrl> urls = new ArrayList<>();
		for (TelegramMessageEntity entity : entities) {
			if (entity == null || entity.type() == null) {
				continue;
			}
			if ("text_link".equals(entity.type()) && entity.url() != null && !entity.url().isBlank()) {
				urls.add(new ExtractedUrl(entity.url(), entity.offset(), entity.length()));
			}
			else if ("url".equals(entity.type()) && text != null) {
				int start = Math.max(0, entity.offset());
				int end = Math.min(text.length(), start + entity.length());
				if (start < end) {
					urls.add(new ExtractedUrl(text.substring(start, end), start, end - start));
				}
			}
		}
		return urls;
	}
}
