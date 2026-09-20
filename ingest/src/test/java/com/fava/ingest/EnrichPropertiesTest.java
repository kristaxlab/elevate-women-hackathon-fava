package com.fava.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class EnrichPropertiesTest {

	@Test
	void defaultStrategy_isSingleLlmQuery() {
		assertThat(new EnrichProperties(null).strategy()).isEqualTo(EnrichProperties.STRATEGY_SINGLE_LLM_QUERY);
		assertThat(new EnrichProperties("").useSingleLlmQuery()).isTrue();
	}

	@Test
	void noOpStrategy_recognized() {
		EnrichProperties props = new EnrichProperties("no-op");
		assertThat(props.useNoOp()).isTrue();
		assertThat(props.useSingleLlmQuery()).isFalse();
	}

	@Test
	void unknownStrategy_rejectedAtConstruction() {
		assertThatThrownBy(() -> new EnrichProperties("heuristic"))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("fava.enrich.strategy");
	}
}
