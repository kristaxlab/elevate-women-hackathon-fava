package com.fava.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class HttpUrlsTest {

	@Test
	void normalizeOptional_keepsHttpAndHttps() {
		assertThat(HttpUrls.normalizeOptional(Optional.of(" https://cdn.example/a.jpg ")))
				.contains("https://cdn.example/a.jpg");
		assertThat(HttpUrls.normalizeOptional(Optional.of("http://cdn.example/a.jpg")))
				.contains("http://cdn.example/a.jpg");
	}

	@Test
	void normalizeOptional_dropsBlankAndNonHttp() {
		assertThat(HttpUrls.normalizeOptional(Optional.empty())).isEmpty();
		assertThat(HttpUrls.normalizeOptional(Optional.of("  "))).isEmpty();
		assertThat(HttpUrls.normalizeOptional(Optional.of("ftp://cdn.example/a.jpg"))).isEmpty();
		assertThat(HttpUrls.normalizeOptional(Optional.of("not-a-url"))).isEmpty();
	}
}
