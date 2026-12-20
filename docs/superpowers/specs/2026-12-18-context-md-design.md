# CONTEXT.md Design

## Intent

Create a durable, repo-root `CONTEXT.md` that helps future contributors understand Navirom's product domain and current architecture without treating unsettled UX as decided.

## Goals

- Record Navirom's purpose and equally important local and Navidrome-server music sources.
- Define domain vocabulary, especially **local music** and **server music**.
- Capture core behaviors: independent offline local playback, mixed-source queues, sleep countdown, and the intended Overview priorities.
- Record known UX concerns: stale/incomplete server music lists, Songs/Albums/Artists categorization, and library navigation that still needs design discussion.
- Note Settings usability as an area to explore, without inventing a specific issue.
- Summarize observed architecture (single Android app module and current package/layer shape) as facts about the current code, not desired constraints.
- Keep unresolved product and architecture decisions explicitly open.

## Non-goals

- Redesign library tabs/slides or Settings.
- Recommend or implement architecture changes.
- Duplicate detailed setup, API, or implementation documentation.

## Approaches

- **Focused product/domain context:** short and product-first, leaving architecture details to the codebase. Rejected because the user selected broader architecture context.
- **Broader context (selected):** product/domain context plus a concise, evidence-based snapshot of the current repo architecture and explicit open questions. This supports both UX and architecture discussions while avoiding speculative prescriptions.

## Constraints and calls

- Use the product name **Navirom**.
- Use **server music**, not “cloud music,” for Navidrome tracks.
- Local and server music are equally important; the library should support combined and source-specific browsing.
- Recently played and most played are the highest-priority Overview collections. The tab/slide structure is not final.
- Local browsing and playback must work without the server or internet; a queue may mix local and server tracks.
- Server lists should reflect current server content and be browsable by songs, albums, and artists; the exact refresh behavior and navigation design remain open.
- Settings usability is a future exploration area; no specific pain point is yet established.
- Architecture notes will describe observed implementation only, not prescribe a target design.

## Approval gate

Do not create `CONTEXT.md` until the user approves this design.
