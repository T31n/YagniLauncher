# Yagni Launcher Agent Instructions

> Curated by **@T31n**, the Yagni Launcher maintainer, to teach AI agents how to follow and mimic the project's code style and architecture.

For repository-specific implementation work, use the `yagni-launcher` skill in `.github/skills/yagni-launcher/SKILL.md`.

Read `docs/ARCHITECTURE.md` before changing architecture, adding modules, or changing dependencies.

Follow these repository invariants:

- Keep Domain independent of Android SDK and concrete Data/Platform/Presentation implementations.
- Preserve the module responsibilities in `docs/ARCHITECTURE.md`.
- Use exhaustive descriptive names that include the full object or domain concept whenever practical. Avoid vague names such as `temp`, `kept`, `next`, `url`, or `key`.
- Use constructor injection, Hilt, ViewModels, Compose, Room, Proto DataStore, and existing convention plugins according to nearby code.
- Put application-aware UI shared by multiple modules in `ui`, model-free visual primitives in `design-system`, and feature-specific UI/state (including helpers used only by that feature) in `feature:*`.
- Use repository insert/update/upsert semantics correctly; fresh grid item IDs require insert/upsert, not `GridRepository.updateGridItem`.
- Sanitize raw input at the UI boundary: trim text, constrain supported ranges, convert empty optional fields, and disable or reject invalid actions. Do not treat UI validation as the only protection.
- Use cases must defensively validate domain preconditions with `require(...)`, including dimensions, spans, counts, IDs, state combinations, and cross-entity relationships. Do not throw precondition failures for ordinary invalid UI input.
- Do not put Compose, Android framework types, UI error presentation, or navigation behavior in Domain use cases.
- Add focused tests for behavior changes.
- Run `./gradlew spotlessCheck --init-script gradle/init.gradle.kts --no-configuration-cache` for source changes.
- Run the smallest relevant module test task, then broader CI checks when appropriate.
