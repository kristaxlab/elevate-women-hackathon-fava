# Theme Topic Filing uses HTML with optional thumbnail preview

Theme Topic Filing always posts the enriched Saved Item body with Telegram `parse_mode=HTML` and HTML-escapes the visible body, then restores only exact `<b>` / `</b>` tags so enrichment can bold titles and key field labels. When Enrichment provides an optional direct image `thumbnail_link`, Filing prepends an invisible zero-width HTML anchor (`&#8203;`) so Telegram’s default link preview can show a thumbnail. Enrichment must try hard (via web search) to find a real image for the saved referent—preferring the page Open Graph / hero / cover image when a URL is present, otherwise an official or widely used cover/poster/product image—and must not invent URLs or use unrelated stock. The field remains optional at persist time (invalid or non-http(s) values are treated as absent; saves are never rejected for a missing thumbnail). Distinct from Saved Item `url`. No backfill of existing rows or old Theme Topic messages. Catalog Answers are unchanged.

We rejected falling back to the page `url` for preview and coupling Catalog Answer formatting to thumbnails.

**Status:** accepted
