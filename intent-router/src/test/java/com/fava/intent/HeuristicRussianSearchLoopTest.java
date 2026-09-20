package com.fava.intent;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Feedback loop for General "Найди все рецепты" when Chat classifier is unavailable.
 */
class HeuristicRussianSearchLoopTest {

	@Test
	void najdiVseRecepty_inGeneral_isSearch() {
		ActionIntent intent = new HeuristicActionIntentClassifier().classify(new RoutedRequest(
				-1001L,
				50L,
				1L,
				MessageLocus.GENERAL,
				Optional.empty(),
				1L,
				"Найди все рецепты",
				List.of(),
				false,
				null));
		assertThat(intent).isEqualTo(ActionIntent.SEARCH);
	}
}
