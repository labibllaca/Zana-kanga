# CONTEXT.md Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a repo-root `CONTEXT.md` that records Navirom's agreed product/domain context and a concise, evidence-based snapshot of the current architecture.

**Architecture:** Documentation only. Organize the file around product purpose, domain vocabulary and behaviors, current UX concerns, observed architecture, and explicitly open decisions. Describe current implementation as facts; do not prescribe refactors or imply undecided UX has been settled.

**Tech Stack:** Markdown; existing Android/Kotlin/Jetpack Compose/Room repository.

**Spec:** `docs/superpowers/specs/2026-12-18-context-md-design.md`

## Global Constraints

- Use the product name **Navirom**.
- Use **server music** for Navidrome tracks and **local music** for phone-stored tracks.
- Local music must remain browseable and playable without server/internet access.
- A playback queue may mix local and server tracks.
- Both combined and source-specific library browsing are desired; exact navigation is undecided.
- Recently played and most played are the highest-priority Overview collections.
- Do not invent a Settings usability problem; it remains an exploration area.
- Architecture notes must describe observed code, not prescribe a target design.

## Review Focus

- Product wording must not imply that Navidrome is a third-party cloud service; verify the document consistently says “server music.”
- Open library navigation must not be presented as decided; verify tabs/slides are marked unsettled.
- Local offline behavior must not depend on server availability; verify this is stated as a product requirement.
- Current architecture facts can become stale; verify claims against Gradle configuration and package structure before writing.
- Settings concerns are unspecified; verify no inferred Settings pain point is written as fact.

---

### Task 1: Add repository context

**Files:**
- Create: `CONTEXT.md`
- Reference: `docs/superpowers/specs/2026-12-18-context-md-design.md`
- Verify against: `settings.gradle.kts`, `app/build.gradle.kts`, `app/src/main/java/com/labix/navirom/`

**Interfaces:**
- Consumes: the approved design and the repository's current source/configuration.
- Produces: a root-level `CONTEXT.md` for future contributors and architecture reviews.

- [x] **Step 1: Verify architecture statements** by checking included Gradle modules, app dependencies, and package organization against the current repository.
- [x] **Step 2: Write `CONTEXT.md`** with sections for purpose/users, vocabulary, core behaviors, current UX concerns, observed architecture, and open decisions. Preserve all Global Constraints and avoid duplicating implementation details.
- [x] **Step 3: Review the document against the spec** and confirm product terminology, offline local behavior, mixed-source queues, overview priorities, and unresolved UX decisions are accurate.
- [x] **Step 4: Verify file and links** with `test -f CONTEXT.md` and inspect any referenced paths for existence.
