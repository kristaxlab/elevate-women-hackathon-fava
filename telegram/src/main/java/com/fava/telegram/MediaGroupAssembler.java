package com.fava.telegram;

import com.fava.ingest.InboxImageRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Buffers Telegram photo album updates ({@code media_group_id}) and emits one assembled group
 * after a short debounce. In-memory only.
 */
final class MediaGroupAssembler {

	static final long DEFAULT_DEBOUNCE_MS = 600L;
	static final int MAX_IMAGES = 5;

	private final long debounceMs;
	private final ScheduledExecutorService scheduler;
	private final Map<String, PendingGroup> pending = new ConcurrentHashMap<>();

	MediaGroupAssembler() {
		this(DEFAULT_DEBOUNCE_MS, Executors.newSingleThreadScheduledExecutor(r -> {
			Thread t = new Thread(r, "media-group-assembler");
			t.setDaemon(true);
			return t;
		}));
	}

	MediaGroupAssembler(long debounceMs, ScheduledExecutorService scheduler) {
		this.debounceMs = debounceMs;
		this.scheduler = scheduler;
	}

	/**
	 * @return true if the message was buffered as part of a media group; false if caller should
	 *         route immediately (no media_group_id)
	 */
	boolean offer(TelegramMessage message, Consumer<AssembledMediaGroup> onReady) {
		String groupId = message.mediaGroupId();
		if (groupId == null || groupId.isBlank()) {
			return false;
		}
		String key = message.chat().id() + ":" + groupId;
		PendingGroup group = pending.compute(key, (k, existing) -> {
			if (existing == null) {
				existing = new PendingGroup(message);
			}
			else {
				existing.add(message);
			}
			existing.reschedule(scheduler, debounceMs, () -> {
				PendingGroup done = pending.remove(key);
				if (done != null) {
					onReady.accept(done.toAssembled());
				}
			});
			return existing;
		});
		return group != null;
	}

	void shutdown() {
		scheduler.shutdownNow();
	}

	record AssembledMediaGroup(TelegramMessage anchor, List<InboxImageRef> images) {
	}

	private static final class PendingGroup {
		private final TelegramMessage anchor;
		private final List<InboxImageRef> images = new ArrayList<>();
		private ScheduledFuture<?> future;

		PendingGroup(TelegramMessage first) {
			this.anchor = first;
			add(first);
		}

		synchronized void add(TelegramMessage message) {
			for (InboxImageRef ref : InboxMessageFactsMapper.imageRefs(message)) {
				if (images.size() >= MAX_IMAGES) {
					break;
				}
				images.add(ref);
			}
		}

		synchronized void reschedule(
				ScheduledExecutorService scheduler, long debounceMs, Runnable emit) {
			if (future != null) {
				future.cancel(false);
			}
			future = scheduler.schedule(emit, debounceMs, TimeUnit.MILLISECONDS);
		}

		synchronized AssembledMediaGroup toAssembled() {
			return new AssembledMediaGroup(anchor, List.copyOf(images));
		}
	}
}
