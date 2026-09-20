# Capture text only from Telegram (no platform scrapers in v1)

Saved Items store the URL (when present) and whatever caption, link-preview, or forwarded-post text Telegram already delivers. We do not call Instagram/Meta oEmbed or scrape HTML for captions in v1: those paths are fragile, ToS-hostile for building a searchable archive, and easy to burn demo time on.

**Clarification:** LLM Enrichment Strategy (including OpenRouter web search for book/movie identification) is allowed for metadata fields at Filing time. That is not the same as fetching page HTML or oEmbed. Scrapers/oEmbed remain a later, explicit decision.

**Status:** partially superseded by ADR-0009 for Inbox accept rules and enrichment-authored English bodies; scraper/oEmbed ban still stands.
