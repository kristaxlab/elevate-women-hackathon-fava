## Problem Statement

People save useful Instagram links, Telegram posts, and similar content in a messy pile of chats, bookmarks, and screenshots. When they later need something—“that DIY device idea” or “a dinner recipe I saved”—they cannot find it quickly, and search across those sources is not grounded in *their* library. Existing tools are either general note apps (extra friction, leave Telegram) or platform-native saves that do not support topic filing and natural-language questions over a personal archive.

For a hackathon prototype named **Fava**, the immediate need is: capture Instagram links and Telegram posts from inside Telegram, organize them under personal topics, and answer questions using only what was saved—without building a separate mobile/web client yet.

## Solution

Fava is a Telegram bot that turns a **forum-enabled supergroup** into a **personal catalog** of saved content.

A user starts (or reuses) a group with Fava’s help, enables Topics, adds the bot as admin, and runs setup to define topics (e.g. AI, Fitness, Preparing for marathon). Fava creates one forum topic per theme (no Inbox / Smart Search topics). The user posts notes, links, or forwards in **General** or a **Theme Topic**; the Intent Router classifies save vs search. Saves in General are classified into a theme (buttons when unsure) and filed there with a short `Saved to {theme}.` ack; saves in a Theme Topic pin that theme, reply with the enriched body, forward it into General, and ack `Saved to {theme}.` there. Catalog Questions in General search the whole catalog; in a Theme Topic they search only that theme. Answers use **only** that group’s catalog and cite matching saves.

The product is **personal favorites save & search**. Inviting others is ordinary Telegram behavior and needs no special Fava join/member flows. Strangers can each create their own catalog the same way. Stack: latest Java, Spring AI, Docker; OpenRouter (OpenAI-compatible, replaceable); Postgres + pgvector; Gradle multi-module monolith with clear package/module seams for later extraction.

## User Stories

1. As a Telegram user, I want to open a DM with Fava and understand what it does in one short message, so that I know how to create my personal catalog.
2. As a Telegram user, I want a **Create my catalog** action that deep-links me into adding Fava to a new or existing group with the right admin rights, so that I do not have to guess Bot API permissions.
3. As a Telegram user, I want an **I already have a group** path, so that I can attach Fava to a group I already created.
4. As a group owner, I want Fava to detect when it becomes an admin and nudge me to enable Topics and run `/setup`, so that I am not stuck after adding the bot.
5. As a group admin, I want clear instructions when the group is not forum-enabled yet, so that I know exactly which Telegram settings to flip before setup can proceed.
6. As a group admin, I want to run `/setup` and send a comma- or newline-separated list of topic names, so that I can define my filing taxonomy in one step.
7. As a group admin, I want Fava to create one forum topic per theme after I confirm topics, so that the group is ready to use immediately.
8. As a group admin, I want `/setup` to refuse if the catalog is already configured, so that an accidental re-run does not recreate or scramble topics in v1.
9. As a group member (including the owner), I want to forward an Instagram link into General or a Theme Topic and have it saved, so that it enters my personal library without leaving Telegram.
10. As a group member, I want to forward a Telegram post (with or without a URL) into General or a Theme Topic and have its text/caption stored, so that channel/group posts are first-class saves.
11. As a group member, I want vague saves without a concrete referent to get a brief rejection from enrichment, so that I understand what Fava accepts.
12. As a group member, I want Fava to take URL + caption/link-preview/forwarded/free-text from Telegram only (no Instagram scrapers), so that saving works without fragile external page fetch in v1.
13. As a group member, I want each new save from General classified into exactly one of my configured topics, so that the archive stays browsable by theme.
13a. As a group member, I want a save posted in a Theme Topic filed to that theme without classification, so that the folder I chose is the target.
14. As a group member, I want Fava to ask me with inline topic buttons when General classification confidence is low, so that misfiles are rare without forcing a menu every time.
15. As a group member, I want Fava to post the enriched Saved Item body into the chosen topic thread after filing, so that I can browse saves by opening that topic.
15a. As a group member, I want Theme Topic posts to show a link-preview thumbnail when enrichment finds an associated image URL, so that browsing a theme folder is visually scannable.
15b. As a group member, I want a Theme Topic save to reply with the enriched body in that theme and forward it into General with `Saved to {theme}.`, so that General mirrors theme-originated saves.
16. As a group member, I want a General save to ack with `Saved to {theme}.` on the source message, so that I get visible confirmation without hunting for the item.
17. As a group member, I want saving the same URL twice in the same catalog to yield `Already saved to {theme}.` and no duplicate file, so that search and folders stay clean.
18. As a group member, I want to ask a natural-language Catalog Question in General or a Theme Topic, so that I can retrieve ideas from my library without remembering exact titles.
18a. As a group member, I want Theme Topic search scoped to that theme and General search over the whole catalog, so that locus matches retrieval scope.
19. As a group member, I want Catalog Answers grounded only in this group’s saved items, so that the bot does not invent recipes or DIY ideas from the open web.
20. As a group member, I want answers to include a short citation list with titles/snippets and original URLs, so that I can open the underlying save.
21. As a group member, I want search to behave safely when the catalog is empty or has no relevant hits, so that I get an honest “nothing found” instead of hallucinations.
22. As a group member, I want messages before setup to prompt me (or point admins) to `/setup`, so that the bot does not appear broken.
23. As a group admin, I want only admins to run `/setup`, so that random members cannot redefine the catalog.
24. As a group member, I want to save and search in General or Theme Topics without DMing Fava first, so that invitees or co-users of my group have minimal friction (no special Fava invite flow).
25. As a Telegram user, I want to own more than one catalog group if I choose, so that personal vs project libraries can stay separate without a global “active catalog” concept.
26. As a demo presenter, I want the happy path (setup → forward → file → search) to work live with real AI, so that the hackathon pitch is credible.
27. As a developer, I want the app runnable via Docker Compose with Postgres/pgvector, so that any teammate or server can boot the stack quickly.
28. As a developer, I want long polling by default and a webhook profile for deployed HTTPS hosts, so that laptop demos and server deploys both work.
29. As a developer, I want LLM/embedding calls to go through an OpenAI-compatible gateway (OpenRouter) configured by env, so that models and vendors stay replaceable.
30. As a developer, I want domain logic split across Gradle modules (`telegram`, `ingest`, `catalog`, `classify`, `search`, `app`), so that future microservices extraction stays plausible without splitting deployables now.
31. As a future user, I want the design to allow screenshots, YouTube links, and media thumbnails later, so that v1 choices do not paint us into a corner—without implementing those in this PRD.
32. As a product owner, I want English UI strings structured for later i18n, so that we do not ship a second language in v1 but can add one without rewriting flows.
33. As a catalog owner, I want topic names like project titles (“Preparing for marathon”) as well as themes (“AI”), so that filing matches how I think, not only generic tags.
34. As a group member, I want forwarded Telegram posts without URLs to still be searchable by their text, so that screenshot-alternate captures (text posts) remain useful.
35. As a developer, I want configuration and secrets (bot token, OpenRouter key, DB URL) supplied via environment variables, so that Docker deploys stay simple and safe.

## Implementation Decisions

### Architecture
- Single deployable Spring Boot application; **Gradle multi-module** for boundaries; not separate networked microservices in v1.
- Modules:
  - **`telegram`** — Bot API adapter: updates (long polling / webhook profile), send/reply, forum topic create, send enriched text into `message_thread_id`, inline keyboards. Emits/handles application commands; does not own catalog or AI rules.
  - **`ingest`** — Normalize save candidates into a ContentItem draft (chat/catalog id, URLs, caption/forward text, message ids, sender). Apply URL dedupe check against catalog before classify/file.
  - **`intent-router`** — Classify Action Intent; dispatch save/search from General or Theme Topics; participant acks/notify.
  - **`catalog`** — Persistence for catalog setup state, topics (name ↔ Telegram `message_thread_id`), saved items, and vector/document linkage. Postgres + pgvector behind a small interface (setup, save, find-by-URL, retrieve for RAG).
  - **`classify`** — Map ContentItem + topic list → single topic or `needs_user_pick`. OpenRouter/Spring AI hidden behind this interface.
  - **`search`** — RAG: embed query, retrieve from catalog vectors, generate answer + citations. No Telegram dependency.
  - **`app`** — Bootstrapping, configuration, profile wiring, Docker entrypoint.
- Chat type: **forum-enabled supergroup** only (not broadcast channels). Bot needs admin rights including **manage topics** and ability to post/copy into topics.
- Tenancy: **one Telegram group = one catalog**. No Fava-side invite/member/join processing. Personal-use product; multi-member access is whatever Telegram allows.
- Onboarding: DM `/start` with Create / I already have a group → `startgroup` deep link requesting admin permissions → in-group nudge → `/setup`.

### Domain rules (v1)
- Topics configured **once** at setup; no reconfigure UI in v1.
- Setup creates **Theme Topics only** (no Inbox / Smart Search System Topics). Intake: **General** + Theme Topics via Intent Router.
- Ingest accepts: messages with a concrete saveable referent — **free-text note**, **http(s) URLs**, and/or **forwarded Telegram posts** (sufficiency judged at enrichment).
- Store: URL (if any), English body from Enrichment Strategy, optional thumbnail image URL for Theme Topic link preview, topic assignment, timestamps, Telegram message references, catalog (chat) id. **No Instagram API/oEmbed scrape** in v1. Media file download remains deferred.
- Filing Theme Topic posts use HTML; when a thumbnail image URL is present, an invisible leading link drives Telegram’s link-preview thumbnail.
- Classification (General saves): **exactly one** topic; low confidence → inline buttons listing configured themes. Theme Topic saves pin that theme.
- After successful General file: **`Saved to {theme}.`** on the Source Message; enriched body in the Theme Topic. After successful Theme file: enriched reply in-theme, forward into General, **`Saved to {theme}.`** in General.
- Dedupe: same **URL** within the same catalog → skip re-file, report existing theme (`Already saved to {theme}.`).
- Catalog Question: free text in General or a Theme Topic → answer + citations. Theme locus forces theme filter. Grounding = catalog only.
- Permissions: **admins** `/setup`; **any member** who can post may save and search in General or Theme Topics.
- UI language: English strings; keep copy centralized for later i18n (do not ship second locale).

### AI & data
- Spring AI with **OpenAI-compatible** client pointed at **OpenRouter** (`base-url`, api key, model ids via env).
- Chat model for classify + answer generation; embedding model for RAG; dimensions must match pgvector config.
- Vector store: **pgvector** in the same Postgres instance as relational catalog data.

### Telegram delivery
- Default: **long polling**.
- Optional Spring profile: **webhook** for HTTPS deployments.

### Explicit non-goals in implementation
- No channel-based “folders”; no bot-created groups (impossible via Bot API—guide the user instead).
- No multi-label filing; no per-user filter inside a shared group; no DM-global search across all of a user’s catalogs in v1.

## Testing Decisions

### What makes a good test
- Test **external behavior** through each module’s public interface (inputs/outputs, invariants, error cases).
- Do **not** assert on prompts, private helpers, or Spring wiring details unless a thin smoke test is needed.
- Prefer fakes at seams: fake `ChatModel`/`EmbeddingModel`, in-memory or Testcontainers catalog, fake Telegram sender—avoid live OpenRouter/Telegram in CI.

### Modules under test (v1)
- **`ingest`** — URL/forward/free-text intake; enrichment ok/reject; interaction with dedupe decisions.
- **`catalog`** — setup persistence; save/find-by-URL; topic thread id mapping; empty-catalog behavior. Prefer Testcontainers Postgres/pgvector where embeddings are involved.
- **`classify`** — maps model output to single topic vs needs-user-pick; does not call real LLM (fake model stub).
- **`search`** — retrieval + answer/citation shaping with fake LLM and controllable vector contents (Testcontainers or stubbed vector store).
- **`telegram`** — light mapping tests only if time (update → command); no live Bot API requirement in CI.
- **`app`** — optional context-load smoke; not a focus.

### Prior art
- Greenfield repository: no existing test suite. Establish module-local unit/integration tests as the pattern going forward.

## Out of Scope

- Screenshots as a first-class ingest type (and OCR).
- YouTube (and other platforms) specialized parsers beyond generic URL + Telegram text.
- Downloading/storing media files; thumbnail generation (stretch only if time remains after the happy path).
- Instagram/Meta API or HTML scraping for captions.
- Reconfiguring, renaming, or deleting topics after initial setup.
- Multi-label topic assignment; manual “move to topic” beyond low-confidence buttons.
- Team/workspace product features (invite workflows, roles beyond Telegram admin, per-user libraries inside one group).
- DM search across all catalogs a user owns; account system beyond Telegram identities implied by chat membership.
- Separate microservice deployments, Kubernetes, or multi-region ops.
- Native iOS/Android/web clients.
- Billing, usage quotas, or multi-tenant SaaS admin.
- Channel (broadcast) support; non-forum groups as a supported end state.
- Conversation memory / multi-turn agent tools beyond single-turn Catalog Question answering (unless trivially needed for button callbacks).

## Further Notes

- Product name in copy: **Fava**.
- Hackathon demo script: DM create/add bot → enable Topics → `/setup` with 2–3 topics → save 2–3 items from General and/or a Theme Topic → show filing + confirmation → ask one Catalog Question (General and/or theme-scoped) that cites a save.
- Preferred stretch if time remains after search works: thumbnail for items that already include Telegram photo media—without blocking v1.
- Legal/ToS note for later iterations: external Instagram fetch is restricted; v1’s Telegram-only capture is intentional.
- After this PRD is accepted, natural follow-ons are domain `CONTEXT.md` / ADRs and slicing into implementation issues—not part of this document’s delivery.
