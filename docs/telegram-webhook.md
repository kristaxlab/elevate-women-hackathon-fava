# Telegram webhook deploy (Spring profile `webhook`)

Default local/demo mode uses **long polling** (`getUpdates`). No profile flag needed.

For a server with a public HTTPS URL, activate the webhook profile so Telegram pushes
updates to Fava instead of Fava polling.

## Switch on

```bash
export FAVA_TELEGRAM_BOT_TOKEN=...
export FAVA_TELEGRAM_WEBHOOK_URL=https://your.host/telegram/webhook
# Optional but recommended — Telegram sends it as X-Telegram-Bot-Api-Secret-Token
export FAVA_TELEGRAM_WEBHOOK_SECRET_TOKEN=choose-a-long-random-token

./gradlew :app:bootRun --args='--spring.profiles.active=webhook'
# or: SPRING_PROFILES_ACTIVE=webhook java -jar app.jar
```

`FAVA_TELEGRAM_WEBHOOK_URL` must be **https://** and should target the path
`/telegram/webhook` (the controller mapping). Missing token/URL or a non-HTTPS URL
fails startup loudly.

## Switch back to long polling

Omit the `webhook` profile (default). On start, Fava calls `deleteWebhook` so a
previous deploy’s webhook does not block `getUpdates`. DM `/start` and group
routing share the same update dispatcher in both modes.
