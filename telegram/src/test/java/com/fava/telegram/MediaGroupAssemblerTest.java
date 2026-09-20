package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.fava.ingest.InboxImageRef;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class MediaGroupAssemblerTest {

	private MediaGroupAssembler assembler;

	@AfterEach
	void tearDown() {
		if (assembler != null) {
			assembler.shutdown();
		}
	}

	@Test
	void withoutMediaGroupId_notBuffered() {
		assembler = new MediaGroupAssembler(50, Executors.newSingleThreadScheduledExecutor());
		TelegramMessage message = photoMessage(1L, null, "f1");

		boolean buffered = assembler.offer(message, g -> {
			throw new AssertionError("should not emit");
		});

		assertThat(buffered).isFalse();
	}

	@Test
	void album_emitsOnceWithMergedImagesCappedAt5() throws Exception {
		assembler = new MediaGroupAssembler(80, Executors.newSingleThreadScheduledExecutor());
		CountDownLatch latch = new CountDownLatch(1);
		AtomicReference<MediaGroupAssembler.AssembledMediaGroup> assembled = new AtomicReference<>();

		for (int i = 1; i <= 6; i++) {
			boolean buffered = assembler.offer(
					photoMessage(i, "album-1", "file_" + i),
					g -> {
						assembled.set(g);
						latch.countDown();
					});
			assertThat(buffered).isTrue();
		}

		assertThat(latch.await(2, TimeUnit.SECONDS)).isTrue();
		assertThat(assembled.get().anchor().messageId()).isEqualTo(1L);
		assertThat(assembled.get().images()).hasSize(5);
		assertThat(assembled.get().images().stream().map(InboxImageRef::fileId).toList())
				.containsExactly("file_1", "file_2", "file_3", "file_4", "file_5");
	}

	private static TelegramMessage photoMessage(long messageId, String mediaGroupId, String fileId) {
		List<TelegramPhotoSize> photo = List.of(
				new TelegramPhotoSize(fileId, "uid-" + fileId, 100, 100, 500));
		return new TelegramMessage(
				messageId,
				new TelegramChat(-100L, "supergroup"),
				new TelegramUser(7L, false, "u"),
				null,
				messageId == 1L ? "album caption" : null,
				List.of(),
				null,
				1L,
				null,
				null,
				null,
				photo,
				null,
				mediaGroupId);
	}
}
