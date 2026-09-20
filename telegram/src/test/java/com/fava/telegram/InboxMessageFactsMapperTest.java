package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThat;

import com.fava.ingest.InboxImageRef;
import com.fava.ingest.InboxMessageFacts;
import java.util.List;
import org.junit.jupiter.api.Test;

class InboxMessageFactsMapperTest {

	@Test
	void mapsLargestPhoto() {
		TelegramMessage message = new TelegramMessage(
				5L,
				new TelegramChat(-1L, "supergroup"),
				new TelegramUser(1L, false, "u"),
				null,
				"caption",
				List.of(),
				null,
				1L,
				null,
				null,
				null,
				List.of(
						new TelegramPhotoSize("small", "u1", 90, 90, 100),
						new TelegramPhotoSize("large", "u2", 800, 600, 50_000)),
				null,
				null);

		InboxMessageFacts facts = InboxMessageFactsMapper.from(message);

		assertThat(facts.text()).isEqualTo("caption");
		assertThat(facts.images()).containsExactly(new InboxImageRef("large", 50_000, "image/jpeg"));
	}

	@Test
	void mapsImageDocument_ignoresNonImage() {
		TelegramMessage imageDoc = withDocument(new TelegramDocument(
				"doc1", "u", "shot.png", "image/png", 2000));
		TelegramMessage pdf = withDocument(new TelegramDocument(
				"doc2", "u", "a.pdf", "application/pdf", 2000));

		assertThat(InboxMessageFactsMapper.from(imageDoc).images())
				.containsExactly(new InboxImageRef("doc1", 2000, "image/png"));
		assertThat(InboxMessageFactsMapper.from(pdf).images()).isEmpty();
	}

	private static TelegramMessage withDocument(TelegramDocument document) {
		return new TelegramMessage(
				5L,
				new TelegramChat(-1L, "supergroup"),
				new TelegramUser(1L, false, "u"),
				null,
				null,
				List.of(),
				null,
				1L,
				null,
				null,
				null,
				null,
				document,
				null);
	}
}
