# Intent dispatch from General and Theme Topics

Status: accepted (supersedes [ADR-0007](0007-topic-gated-intent-routing.md))

Fava no longer creates Inbox or Smart Search forum topics. Participants save and ask Catalog Questions in **General** (catalog-wide classify + search) or in a **Theme Topic** (save pinned to that theme; search forced to that theme). The Intent Router classifies Action Intent and dispatches; there is no System Topic gate. Theme-originated saves post the enriched body as a reply in-theme, Telegram-forward it into General, and acknowledge with “Saved to {theme}.” in General. This replaces topic-gated routing (ADR-0007) so intent—not special folders—is the intake switch, while Theme Topics remain both archive folders and scoped intake surfaces.
