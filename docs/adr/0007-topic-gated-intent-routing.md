# Topic-gated Action Intent routing

Status: superseded by [ADR-0011](0011-intent-dispatch-general-and-theme-topics.md)

Messages in Inbox, Smart Search, and Telegram General were classified for **Action Intent** (`save` | `search` | `unclear`) by the Intent Router. Forum topics gated execution: save only in Inbox, search only in Smart Search; mismatches and unclear intents got plain-text notify only; General was nudge-only. Theme Topics stayed silent.

Superseded: System Topics (Inbox / Smart Search) were removed; General and Theme Topics are the intake surfaces (see ADR-0011).
