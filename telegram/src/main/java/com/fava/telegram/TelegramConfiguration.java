package com.fava.telegram;

import com.fava.catalog.CatalogSetupService;
import com.fava.catalog.CatalogStore;
import com.fava.catalog.DefaultCatalogSetupService;
import com.fava.catalog.SavedItemIndexer;
import com.fava.catalog.SavedItemStore;
import com.fava.classify.TopicClassifier;
import com.fava.ingest.InboxFilingService;
import com.fava.ingest.InboxMessageNormalizer;
import com.fava.ingest.SavedItemEnricher;
import com.fava.intent.IntentRouter;
import com.fava.intent.ParticipantNotifyPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(TelegramProperties.class)
public class TelegramConfiguration {

	@Bean
	TelegramBotClient telegramBotClient(TelegramProperties properties, ObjectMapper objectMapper) {
		return new TelegramBotClient(properties.botToken(), objectMapper);
	}

	@Bean
	CatalogSetupService catalogSetupService(CatalogStore catalogStore, TelegramBotClient telegramBotClient) {
		return new DefaultCatalogSetupService(catalogStore, telegramBotClient);
	}

	@Bean
	InboxMessageNormalizer inboxMessageNormalizer() {
		return new InboxMessageNormalizer();
	}

	@Bean
	InboxFilingService inboxFilingService(
			SavedItemStore savedItemStore,
			TelegramBotClient telegramBotClient,
			TopicClassifier topicClassifier,
			SavedItemIndexer savedItemIndexer,
			SavedItemEnricher savedItemEnricher) {
		return new InboxFilingService(
				savedItemStore,
				telegramBotClient,
				topicClassifier,
				savedItemIndexer,
				savedItemEnricher,
				telegramBotClient);
	}

	@Bean
	ParticipantNotifyPort participantNotifyPort(TelegramBotClient telegramBotClient) {
		return new ParticipantNotifyPort() {
			@Override
			public void replyToMessage(long chatId, long messageId, String text, String parseMode) {
				if (parseMode == null) {
					telegramBotClient.replyText(chatId, messageId, text);
				}
				else {
					telegramBotClient.replyText(chatId, messageId, text, parseMode);
				}
			}

			@Override
			public void sendToThread(long chatId, long messageThreadId, String text) {
				telegramBotClient.sendTextToThread(chatId, messageThreadId, text);
			}

			@Override
			public boolean forwardMessageToThread(long chatId, long fromMessageId, long toMessageThreadId) {
				return telegramBotClient.forwardMessage(chatId, fromMessageId, toMessageThreadId);
			}
		};
	}

	@Bean
	BotUsernameHolder botUsernameHolder(TelegramProperties properties) {
		BotUsernameHolder holder = new BotUsernameHolder();
		if (properties.hasConfiguredUsername()) {
			holder.set(properties.botUsername());
		}
		return holder;
	}

	@Bean
	BotUserIdHolder botUserIdHolder() {
		return new BotUserIdHolder();
	}

	@Bean
	DmUpdateHandler dmUpdateHandler(
			MessageSource messageSource,
			TelegramBotClient telegramBotClient,
			BotUsernameHolder botUsernameHolder) {
		return new DmUpdateHandler(messageSource, telegramBotClient, botUsernameHolder::get);
	}

	@Bean
	GroupUpdateHandler groupUpdateHandler(
			MessageSource messageSource,
			TelegramBotClient telegramBotClient,
			CatalogStore catalogStore,
			CatalogSetupService catalogSetupService,
			BotUserIdHolder botUserIdHolder,
			InboxFilingService inboxFilingService,
			IntentRouter intentRouter) {
		return new GroupUpdateHandler(
				messageSource,
				telegramBotClient,
				catalogStore,
				catalogSetupService,
				telegramBotClient,
				botUserIdHolder::get,
				inboxFilingService,
				intentRouter);
	}

	@Bean
	TelegramUpdateDispatcher telegramUpdateDispatcher(
			DmUpdateHandler dmUpdateHandler, GroupUpdateHandler groupUpdateHandler) {
		return new TelegramUpdateDispatcher(dmUpdateHandler, groupUpdateHandler);
	}

	@Bean
	@Profile("!webhook")
	TelegramLongPollingLifecycle telegramLongPollingLifecycle(
			TelegramProperties properties,
			TelegramBotClient telegramBotClient,
			TelegramUpdateDispatcher updateDispatcher,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		return new TelegramLongPollingLifecycle(
				properties,
				telegramBotClient,
				updateDispatcher,
				botUsernameHolder,
				botUserIdHolder);
	}

	@Bean
	@Profile("webhook")
	TelegramWebhookLifecycle telegramWebhookLifecycle(
			TelegramProperties properties,
			TelegramBotClient telegramBotClient,
			BotUsernameHolder botUsernameHolder,
			BotUserIdHolder botUserIdHolder) {
		return new TelegramWebhookLifecycle(
				properties, telegramBotClient, botUsernameHolder, botUserIdHolder);
	}
}
