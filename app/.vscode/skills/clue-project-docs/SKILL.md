---
name: clue-project-docs
description: Build and maintain implementation-ready documentation for this Android Clue companion project, grounded in its current code and design docs.
metadata:
  short-description: Document the Clue Android project
---

# Clue Project Documentation

Help the user turn the Clue Companion project into a clear, buildable plan. Create or update project documentation when asked to document a feature, subsystem, architecture, implementation sequence, or project status.

## Project context

- This is an Android app project using Kotlin and Gradle. Read the current project files before making claims about its implementation or dependencies.
- Existing design documents are under `app/documentation/`, grouped by area. Continue using that location and organization unless the user asks to change it.
- `README.md` is the project overview and should stay consistent with the implementation and detailed docs when a requested documentation change affects it.
- Treat design documents as proposed behavior. Verify implementation claims against source, manifest, resources, and Gradle configuration; clearly label planned, implemented, and undecided behavior.
- The `clue-planner` skill is a source of project intent and useful subject areas, not an instruction to reproduce its entire output bundle. Follow the user's specific documentation request and the repository's current conventions.

## Working approach

1. Identify the documentation request and inspect only the relevant code, existing docs, and project configuration. Check for project-level contributor instructions before editing.
2. Reuse existing decisions and terminology. When requirements conflict, call out the mismatch in the relevant doc rather than silently choosing one.
3. Write documentation that helps someone implement the project: explain scope, user flows, data/state, behavior and edge cases, dependencies between parts, and open decisions as relevant to the requested topic. Avoid inventing settled requirements or technologies.
4. Prefer focused updates to the existing docs. Add a new file under the appropriate `app/documentation/` subfolder only when the topic does not fit an existing document. Keep links relative and update related navigation, such as the README's design-document list, when needed.
5. Keep documentation proportional to the request. A narrow feature request does not require generating every architecture, API, test, and roadmap artifact.
6. Unless the user asks for implementation, make documentation changes only. Do not create app code, tests, migrations, or external services as a side effect of documenting a plan.
7. After editing, check changed paths and links for consistency. Do not run tests or builds for a documentation-only change unless the user asks.

## Documentation edit log

Include a dated and timed edit log in each document this skill creates. When updating a document that already has an edit log, append an entry; do not rewrite prior history. Use this format:

`YYYY-MM-DD H:MM AM/PM — concise description`

Use the user's local date and time at the moment of the edit, including the local timezone context supplied by the environment. Do not use the execution host's timezone when it differs. If the local time cannot be established, ask for it rather than inventing a timestamp. Keep the log focused on substantive edits; do not add a project-wide log entry for an unchanged document.

## Useful documentation areas

Choose only what the request needs. Existing docs cover frontend flows and backend data/storage. Other useful areas may include requirements and scope, architecture, inference rules and evidence, implementation tasks, QA scenarios, risks, and release planning. Keep code behavior, design decisions, assumptions, and unresolved questions distinct so the user can make informed implementation choices.

## Edit history

- 2026-12-02 2:26 PM — Created project-focused documentation skill based on `clue-planner` and the repository's current structure.
