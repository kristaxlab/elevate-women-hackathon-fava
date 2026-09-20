package com.fava.telegram;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;

class TelegramUpdateDispatcherTest {

	@Test
	void dispatch_invokesDmAndGroupHandlers() {
		DmUpdateHandler dm = mock(DmUpdateHandler.class);
		GroupUpdateHandler group = mock(GroupUpdateHandler.class);
		TelegramUpdateDispatcher dispatcher = new TelegramUpdateDispatcher(dm, group);
		TelegramUpdate update = new TelegramUpdate(1L, null);

		dispatcher.dispatch(update);

		verify(dm).handle(update);
		verify(group).handle(update);
	}

	@Test
	void dispatch_whenHandlerThrows_doesNotPropagate() {
		DmUpdateHandler dm = mock(DmUpdateHandler.class);
		GroupUpdateHandler group = mock(GroupUpdateHandler.class);
		doThrow(new RuntimeException("boom")).when(dm).handle(org.mockito.ArgumentMatchers.any());
		TelegramUpdateDispatcher dispatcher = new TelegramUpdateDispatcher(dm, group);

		assertThatCode(() -> dispatcher.dispatch(new TelegramUpdate(2L, null))).doesNotThrowAnyException();
	}
}
