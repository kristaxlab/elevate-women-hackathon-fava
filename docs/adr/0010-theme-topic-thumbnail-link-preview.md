# Theme Topic Filing uses HTML with optional thumbnail preview

Theme Topic Filing always posts the enriched Saved Item body with Telegram `parse_mode=HTML` and HTML-escapes the visible body, then restores only exact `<b>` / `</b>` tags so enrichment can bold titles and key field labels. When a Saved Item has an optional direct image `thumbnail_link`, Filing prepends an invisible zero-width HTML anchor (`&#8203;`) so Telegram’s default link preview can show a thumbnail. Enrichment currently leaves `thumbnail_link` empty and does not ask the LLM for an image URL (persist/format path kept for later). Distinct from Saved Item `url`. No backfill of existing rows or old Theme Topic messages. Catalog Answers are unchanged.

We rejected falling back to the page `url` for preview and coupling Catalog Answer formatting to thumbnails.

**Status:** accepted
