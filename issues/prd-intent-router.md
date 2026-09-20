## Problem Statement

Fava used to route by System Topics (Inbox = save, Smart Search = search) with an Intent Router that only validated intent against those folders and nudged people out of General. That forced Participants into special threads and left Theme Topics silent browse-only folders.

The product now wants a single Intent Router that runs save and search from **General** and from **Theme Topics**, with theme scope when the message is in a theme thread—without a multi-agent runtime or open-web Catalog Answers.

## Solution

Keep the **Intent Router** (Gradle module `intent-router`) between the Telegram adapter and ingest/search.

For a configured Catalog, every message in **General** or a **Theme Topic** is turned into a Fava-owned message summary and passed to the Intent Router. The router classifies Action Intent (`save` | `search` | `unclear`) with an LLM, acks immediately, then dispatches:

- **save** in General → classify Theme Topic (buttons if low confidence) → file; enriched body in the theme; `Saved to {theme}.` on the General source.
- **save** in a Theme Topic → pin that theme (no classifier) → enriched body as reply in-theme → Telegram-forward that message into General → `Saved to {theme}.` in General.
- **search** in General → Catalog Answer over the whole Catalog (in-locus).
- **search** in a Theme Topic → Catalog Answer with forced `theme_name` for that theme (in-locus).
- **unclear** → clarify in-locus; no pipeline.
- Intent LLM failure → fail closed (retry copy; no locus fallback).

Immediate acks after intent is known:

- Save: `I received your message. Saving…`
- Search: `Looking for the best matches…`
- Unclear: `I couldn't tell whether you want to save or search. Please rephrase.`

Pipelines remain ordinary services. Search stays catalog-grounded (ADR-0005). No Inbox / Smart Search System Topics (ADR-0011).

## User Stories

1. As a Participant, I want to save a note, link, or forward in General and have it classified into a Theme Topic, so that I do not need a separate Inbox.
2. As a Participant, I want to ask a Catalog Question in General and get a Catalog Answer over my whole Catalog, so that search works without a Smart Search topic.
3. As a Participant, I want to save in a Theme Topic and have the item filed to that theme without classification, so that the folder I chose is the filing target.
4. As a Participant, I want Theme Topic saves to reply with the enriched body in that theme and forward it into General with a `Saved to {theme}.` ack, so that General is a feed of theme-originated saves.
5. As a Participant, I want to ask a Catalog Question in a Theme Topic and get answers only from that theme, so that scoped search matches the folder I am in.
6. As a Participant, I want an immediate ack after intent is detected (Saving… / Looking… / clarify), so that I know Fava heard me before the pipeline finishes.
7. As a Participant, I want unclear messages to get a plain-text clarify and no save or search, so that Fava does not guess wrongly.
8. As a Participant, I want dual-action messages treated as unclear when the model cannot pick one action, so that Fava does not run two pipelines in one turn.
9. As a Participant, I want a clear question that includes a URL to still be classifiable as search when appropriate, so that a link alone does not force clarify.
10. As a Participant asking with a URL, I want the answer grounded only in my Catalog and honesty that Fava cannot open external links, so that answers stay catalog-only.
11. As a Participant, I want save-shaped messages to still go through existing normalize/reject/file behavior after dispatch, so that accept rules do not move into the router.
12. As a Participant, I want search-shaped messages to still use existing Catalog Search after dispatch, so that RAG behavior stays in search.
13. As a Catalog Owner, I want `/setup`, admin nudges, and theme-pick callbacks to bypass the Intent Router, so that setup and filing completion keep working.
14. As a Participant in an unconfigured group, I want pre-setup prompts to behave as today (not Intent Router policy), so that onboarding is unchanged.
15. As a Participant, I want DMs with Fava to bypass the Intent Router, so that `/start` onboarding stays separate from catalog routing.
16. As a Participant, I want a clear retry message when Action Intent classification fails, so that I know to try again rather than getting a silent drop or wrong pipeline.
17. As a Participant, I want fail-closed behavior on intent errors (no silent “assume this locus = save”), so that availability never overrides intent safety.
18. As a developer, I want `intent-router` to own intent policy and dispatch, so that telegram does not keep accumulating product rules.
19. As a developer, I want telegram to pass a Fava-owned message summary (not Bot API DTOs) into the router, so that `intent-router` stays Telegram-free except via notify/forward ports.
20. As a developer, I want the router to call ports for filing, catalog search, participant notify, and General mirror/forward, so that policy is testable with fakes.
21. As a developer, I want Action Intent prompting/parsing to live inside `intent-router` (not `classify`), so that theme classification and action intent stay separate concerns.
22. As a product owner, I want CONTEXT / ADR language to match General + Theme intake (ADR-0011), so that agents and humans share one vocabulary.
23. As a Participant, I want English plain-text copy for acks, clarify, saved/already-saved, and intent-failure, so that v1 stays consistent with i18n-ready messaging.
24. As a Participant, I want low-confidence theme buttons on General saves after Saving…, then the same General save completion once I pick, so that unsure classify still works.
25. As a Participant, I want catalog-wide URL dedupe with `Already saved to {theme}.` and no second file or General forward, so that folders stay clean.
26. As a Participant, I want honest follow-ups when filing fails after Saving… (enrichment reject, mirror failure, pipeline error), so that Fava never claims Saved when it did not finish.
27. As a developer, I want the modular monolith to remain one Spring Boot deployable, so that `intent-router` is a seam, not a new service.
28. As a Catalog Owner, I want `/setup` to create only Theme Topics (no Inbox / Smart Search), so that the group matches the new intake model.

## Implementation Decisions

### Architecture
- Gradle module: **`intent-router`**.
- **`telegram`** maps General / Theme Topic messages for a configured Catalog into a Fava message summary and implements notify + forward-to-General.
- **`intent-router`**: classify Action Intent → ack → dispatch (filing / catalog search / notify). Deep interface: one primary entry for “handle this catalog message summary.”
- **`ingest`** and **`search`** remain callees; no multi-agent runtime.
- **`classify`** owns theme TopicClassifier only (General saves); Action Intent LLM lives in `intent-router`.
- **`app`** wires the module; modular monolith ADR unchanged.

### Domain rules (this slice)
- Action Intent: `save` | `search` | `unclear`.
- Loci that enter the router: General, Theme Topic (with theme identity).
- No System Topics; no topic gate to Inbox/Smart Search.
- Theme save pins theme; Theme search forces `theme_name`.
- Unclear / intent error → notify only.
- Dual-action / mush → `unclear` when the model cannot pick one action.
- Bypass router: DMs, `/setup` and setup flows, theme-pick callbacks, unconfigured-group handling, non-message updates as today.
- Greenfield persistence: no `inbox_thread_id` / `smart_search_thread_id`.

### Message summary (adapter → router)
- Catalog/chat id, locus (`GENERAL` | `THEME` + theme name/thread), message id, user id, text, extracted URLs, forward flag, and enough fields to build existing ingest facts when dispatching save.
- No raw Telegram types inside `intent-router`.

### Search / AI
- Catalog Answers remain grounded in Saved Items only (ADR-0005).
- Theme locus forces theme filter regardless of question wording (v1).
- No OpenRouter web-search / browse tool for Catalog Answers in this PRD.
- Action Intent uses the existing OpenRouter-compatible stack.

### Naming
- Product/docs: **Intent Router**, **Action Intent**, General, Theme Topic (no Inbox / Smart Search topics).
- Gradle module: **`intent-router`**. Java `Inbox*` type names may remain until a later rename.

### Docs follow-through
- CONTEXT + ADR-0011 (supersedes ADR-0007); align `issues/prd.md`.

## Testing Decisions

### What makes a good test
- Assert **external behavior** through the Intent Router’s public seam: given a message summary + fake ports/classifier, verify which port was called (or not) and what notify/forward outcome was requested.
- Do **not** assert prompt wording internals or Telegram JSON shape inside `intent-router` tests.
- Prefer fakes for Action Intent classifier, filing, search, notify, and forward.

### What we will test
- General+save → filing with classify path; General+search → search without forced theme.
- Theme+save → filing with pinned theme + forward-to-General + Saved ack; Theme+search → search with forced theme.
- Unclear → clarify notify; **no** filing/search.
- Intent classifier error → fail-closed notify; **no** filing/search.
- Dedupe / filing failure → honest notify; no Saved ack / no forward on failure.

### Explicitly not required in this PRD’s test plan
- Full `telegram` adapter mapping tests (optional follow-up).
- End-to-end Bot API tests.

## Out of Scope

- OpenRouter web-search / URL fetch for Catalog Answers; amending ADR-0005 toward open-web answers.
- Irrelevance checks when saving in a “wrong” Theme Topic.
- Button-based clarify UX (plain text only for unclear).
- Multi-action single-turn pipelines (save then search).
- Locus fallback when the intent LLM fails.
- Moving theme TopicClassifier into `intent-router`, or moving Action Intent into `classify`.
- Mass rename of Java `Inbox*` types.
- Legacy migration for old Inbox/Smart Search thread columns (greenfield / operator reset).
- New networked microservice; membership model changes.

## Further Notes

- ADR-0011 records the reversal of ADR-0007’s topic gate.
- Existing product PRD (`issues/prd.md`) is the catalog/setup/save/search baseline and should match this intake model.
