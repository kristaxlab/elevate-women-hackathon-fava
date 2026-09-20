# Fava

Personal favorites catalog: people save links and Telegram posts into a Telegram forum group, file them under themes, and ask natural-language questions answered only from what they saved.

## Language

### Product & people

**Fava**:
The Telegram bot and product that hosts personal catalogs.
_Avoid_: the app, the service (when referring to the product people talk to)

**Catalog Owner**:
The person who creates or attaches a Catalog and runs setup; usually a Telegram group admin.
_Avoid_: account holder, tenant, customer

**Participant**:
Anyone who can post in the Catalog’s Telegram group and therefore can save items or ask Catalog Questions. Fava does not model membership beyond Telegram’s own access.
_Avoid_: member (as a Fava role), collaborator, teammate, invitee

### Catalog structure

**Catalog**:
A personal collection of Saved Items bound to exactly one forum-enabled Telegram supergroup.
_Avoid_: library, vault, collection, workspace, channel

**Theme Topic**:
A user-defined filing category within a Catalog (e.g. AI, Fitness, or a project name). Each Theme Topic has a corresponding Telegram forum topic used as its visible folder and as an intake surface for save and scoped search.
_Avoid_: tag, label, folder, category, channel section

**General**:
Telegram’s default forum topic. An intake surface where Participants save (catalog-wide theme classification) or ask Catalog Questions over the whole Catalog.
_Avoid_: System Topic, Inbox, Smart Search (as forum topics)

**Intent Router**:
The policy layer that classifies Action Intent for messages in General or a Theme Topic and dispatches to ingest or catalog search (or notifies only).
_Avoid_: orchestrator, multi-agent runtime, subagent (for these Java pipelines), topic gate (System Topics)

**Action Intent**:
The classified request type for a Catalog message: save, search, or unclear.
_Avoid_: theme classification (see Classifier Decision), routing (alone)

**Setup**:
The one-time configuration of a Catalog’s Theme Topics after Fava is admin in a forum group. v1 does not allow changing Theme Topics afterward.
_Avoid_: onboarding (for the in-group topic step), configuration wizard

### Saved content

**Saved Item**:
One unit of content stored in a Catalog: optional URL plus English body text produced at Filing (from a note, link, and/or forward), optional thumbnail image URL for Theme Topic link preview, assigned to exactly one Theme Topic.
_Avoid_: document, bookmark, entry, content item, post (alone), link (alone)

**Source Message**:
The Telegram message in General or a Theme Topic that triggered ingest of a Saved Item.
_Avoid_: update, event, raw message, Inbox message

**Filing**:
The assignment of a Saved Item to exactly one Theme Topic, including posting the enriched body into that theme’s forum topic (HTML, with an invisible leading thumbnail link when a thumbnail image URL is present) and acknowledging the save to the Participant.
_Avoid_: tagging, sorting, routing, classification (as the user-visible act; see Classifier Decision for the AI step)

**Classifier Decision**:
The outcome of choosing a Theme Topic for a Saved Item started in General: either a single Theme Topic or a request that the Participant pick via buttons when confidence is low. Saves started in a Theme Topic are pinned to that theme without this step.
_Avoid_: prediction, label, category score

**Duplicate**:
A new save candidate whose URL already exists as a Saved Item in the same Catalog. It is not filed again.
_Avoid_: conflict, merge

**Enrichment Strategy**:
How Filing builds the English Saved Item body and metadata (source type, title, recommended by, tags, search text) before persist. Thumbnail image URL is left empty for now (Filing still supports it when present). Requires a live LLM (`single-llm-query` with OpenRouter web search allowed); `no-op` fails Filing loudly. May reject vague saves without a concrete referent. Catalog Answers still must not use the open web.
_Avoid_: scraper, oEmbed, fetch (those remain out of scope; see ADR-0002 / ADR-0009)

### Search

**Catalog Question**:
A free-text question asked in General or a Theme Topic, answered using only Saved Items from that Catalog (whole Catalog from General; that Theme Topic only when asked in a theme thread).
_Avoid_: prompt, query (when talking to users), chat message, Smart Search (as a forum topic)

**Structured Query**:
The machine form of a Catalog Question used for retrieval: an English retrieval string, a result limit, and optional explicit filters (source type, since, recommended by, tags, theme name). Filters not clearly stated in the question are omitted; Theme Topic intake may force `theme_name`.
_Avoid_: prompt, SQL, embedding vector (as the user-facing idea)

**Catalog Answer**:
Fava’s reply to a Catalog Question: a short grounded intro plus a ranked list of matching Saved Items. Citation titles link to the Theme Topic copy when available (else the Saved Item URL). It does not invent items or answer from the open web.
_Avoid_: completion, hallucination (except when describing failure modes), RAG essay, prose-only answer

**Citation**:
A list entry in a Catalog Answer pointing at a Saved Item: display title (linked when a Theme Topic deep link or http(s) URL exists), optional source type, and optional why-selected note—so the Participant can open the save from the title.
_Avoid_: source, reference, hit, search result (alone)
