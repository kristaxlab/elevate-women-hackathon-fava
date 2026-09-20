# Theme Topic Filing uses HTML with optional thumbnail preview

Theme Topic Filing always posts the enriched Saved Item body with Telegram `parse_mode=HTML` and HTML-escapes the visible body. When Enrichment provides an optional direct image `thumbnail_link` clearly associated with the intake (typically an Open Graph / hero image for a page URL), Filing prepends an invisible zero-width HTML anchor (`&#8203;`) so Telegram’s default link preview can show a thumbnail. The field is distinct from Saved Item `url`, optional (invalid or non-http(s) values are treated as absent; saves are never rejected for a missing thumbnail), and is not backfilled onto existing rows or old Theme Topic messages. Catalog Answers are unchanged.

We rejected inventing stock images for free-text-only saves, falling back to the page `url` for preview, and coupling Catalog Answer formatting to thumbnails.

**Status:** accepted
