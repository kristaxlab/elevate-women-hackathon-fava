# Free-text Inbox saves with enrichment-authored English bodies

Inbox accepts a concrete saveable referent via free-text note, http(s) link, or Telegram forward. Filing no longer requires URL-or-forward. The Enrichment Strategy LLM owns the Participant-facing English `bodyText` (type-specific shapes for recipe/book/movie, recommendation note when present, with Telegram HTML `<b>` around titles and key labels) and posts that text into the Theme Topic thread; Telegram remains the intake channel, not the final body author.

This supersedes the accept-rule part of ADR-0002 (plain notes rejected; body equals Telegram-delivered text only). Scrapers/oEmbed stay out of scope; OpenRouter web search at Filing remains allowed to fill gaps for a specific referent. Vague saves without a concrete item are rejected by enrichment with a Participant-facing message. Saves require a live enrichment LLM (`no-op` fails loudly with try-later).

**Status:** accepted (supersedes accept-rule of ADR-0002)
