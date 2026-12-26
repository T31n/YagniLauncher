---
name: yagni-launcher
description: Work in Yagni Launcher using its clean architecture, Android Compose patterns, naming style, Gradle conventions, and validation commands. Use for implementation, debugging, refactoring, tests, and code review in this repository.
---

> Curated by **@T31n**, the Yagni Launcher maintainer, to teach AI agents how to follow and mimic the project's code style and architecture.

# Yagni Launcher

## Purpose

Use this skill for changes in Yagni Launcher. Preserve existing architecture and naming rather than introducing a generic Android pattern.

## Start Every Task

1. Read `docs/ARCHITECTURE.md` before changing module boundaries or cross-module APIs.
2. Trace the nearest existing implementation and tests across Domain, Data, Platform, and Presentation as relevant.
3. Identify the smallest module set that owns the change.
4. Preserve behavior. Do not write tests unless the user explicitly asks for them.
5. Run the smallest relevant Gradle task, then run broader checks when the change warrants it.

## Architecture

- `domain:model`: pure Kotlin entities and value objects.
- `domain:repository`: Android-independent repository contracts.
- `domain:platform`: Android-independent contracts for platform capabilities.
- `domain:grid`: pure grid layout and conflict-resolution algorithms.
- `domain:use-case`: application business logic.
- `domain:common`: shared contracts and dispatcher qualifiers.
- `data:repository`: implementations of domain repository contracts.
- `data:room`: SQLite entities, DAOs, transactions, and migrations.
- `data:datastore` / `data:datastore-proto`: settings persistence.
- `platform`: Android system integrations and Android-facing wrappers.
- `design-system`: model-free Compose primitives.
- `ui`: application-aware Compose components shared across features.
- `feature:*`: feature-specific screens, ViewModels, routes, and UI models.
- `app`: Application, Hilt setup, Activities, and root navigation.
- `common`: shared infrastructure such as coroutine dispatcher providers.
- `build-logic`: Gradle convention plugins.

Keep Domain independent of Android SDK imports, Data, Platform, Presentation, and app entry points.

## Module and Dependency Rules

- Put cross-feature UI in `ui`; put model-free visual primitives in `design-system`.
- Put feature-specific UI and state in `feature:*`.
- Put Android system integrations behind domain contracts or platform wrappers.
- Put persistence operations behind domain repository interfaces.
- Implement repositories in `data:repository` and bind them through Hilt.
- Add modules and dependencies in `settings.gradle.kts` and the appropriate convention plugin or module build file.
- Use type-safe project accessors such as `projects.domain.repository` in Gradle build files.
- Do not reverse dependencies: Domain must not depend on Data or Presentation.

## Naming

Use exhaustive, descriptive identifiers that include the full object or domain concept.

Examples:

- `folderEblanApplicationInfos`
- `currentMoveGridItemResult`
- `eblanApplicationInfosByTag`
- `folderEblanApplicationInfoPopups`
- `getRecursiveFolderEblanApplicationInfosUseCase`

Prefer a descriptive parameter or local variable over `temp`, `kept`, `next`, `url`, `key`, or a similarly vague name.

Method names should describe the operation and result, for example `getGridItemByCoordinates`, `resolveCoordinateConflict`, and `upsertGridItems`. Method names may include the full object name too when it disambiguates the operation.

Keep established names and capitalization for Eblan domain concepts. Use `EblanApplicationInfo`, `GridItem`, `GridItems`, `Associate`, and related names consistently.

## Kotlin Style

- Put copyright headers on Kotlin, Kotlin script, and XML files using the repository Spotless templates.
- Package classes by layer and feature.
- Use immutable data and `copy(...)` for state changes when possible.
- Prefer sealed interfaces for small UI state sets and `data object` / `data class` implementations.
- Use constructor injection and Hilt for application wiring.
- Use `@HiltViewModel` for ViewModels and `@Inject constructor(...)`.
- Keep public and internal visibility explicit where it matches nearby code.
- Use named arguments for calls with several parameters or domain objects.
- Name every parameter of a callback function type that takes more than one parameter, for example `onGenerate: (name: String, stylePrompt: String, aiIconsScope: AiIconsScope) -> Unit`. Never write unnamed types such as `(String, String, AiIconsScope) -> Unit`. Match the names to the ViewModel function it invokes, and put each parameter on its own line when the type is long.
- Split calls and model constructors into readable block formatting.
- Preserve trailing commas.
- Add KDoc only when an exported or non-obvious class/function needs semantics that are not clear from its name.

## Compose and Presentation

- Separate route/composable entry points from state-only screens.
- Prefer actions that receive the composable's current UI state when the action operates on that state. Do not re-read private ViewModel state or cast private state values for the same action; this keeps the composable and ViewModel on one source of truth.
- Do not pass UI state as a callback parameter only because it is the rendered state; pass it only when the ViewModel action uses it to execute or update the operation.
- Avoid generic transform callbacks for updating state; use explicit session-ID guards and `copy(...)` updates at the operation call site.
- Pass stable UI-state models or their identifying values to ViewModel action callbacks so stale callbacks remain unambiguous. Use session, item, or entity IDs when the ViewModel must perform asynchronous updates safely.
- Collect flows with `collectAsStateWithLifecycle()`.
- Represent loading, success, and other states with a feature `UiState`.
- Use `MutableSharedFlow(replay = 1)` or the repository flow pattern already used by the neighboring feature.
- Use `viewModelScope.launch` for imperative ViewModel actions.
- Combine repository/settings flows in `combine(...)` and expose `stateIn(...)` with `SharingStarted.WhileSubscribed(5_000)`.
- Pass data and actions separately to screens. Use comments labeled `// State and Data` and `// Actions` when following existing feature conventions.
- Use `design-system` primitives for generic visual building blocks.
- Use `ui` components for shared application-aware UI.
- Keep Android framework types out of Domain.

## Coroutines and Dispatchers

- Inject `CoroutineDispatcher` with `@Dispatcher(EblanDispatchers.Default)` or the dispatcher appropriate to the operation.
- Move CPU work or blocking repository work onto an injected dispatcher with `withContext(...)`.
- Preserve dispatcher injection in tests with `StandardTestDispatcher`.
- Use `suspend` repository operations and repository transactions for persistence.
- Do not introduce a global scope or a new singleton coroutine scope.

## Repositories and Persistence

- Define contracts in `domain:repository`.
- Implement contracts in `data:repository` with `Default...Repository` classes.
- Bind implementations with `@Binds`, `@Singleton`, and Hilt's `SingletonComponent`.
- Map Room/Proto entities to domain models in dedicated mapper files.
- Wrap related writes in `withTransaction` when consistency matters.
- Use `insert...` only for genuinely new records.
- Use `update...` only when the record must already exist.
- Use upsert operations for fresh IDs or lists that may contain existing rows.
- For grid items, remember that `GridRepository.updateGridItem` delegates to Room `@Update` and cannot create a missing row. Use insert/upsert for new grid item IDs.
- Reuse existing fake repositories and test fixtures instead of mocking repositories ad hoc.

## Use Cases

- Name use-case classes after the operation: `Get...UseCase`, `Update...UseCase`, `Move...UseCase`, or `Apply...UseCase`.
- Construct use cases with `@Inject constructor(...)`.
- Expose a single `operator fun invoke(...)` or a named operation that matches existing local patterns.
- Treat use cases as domain boundaries. Validate their meaningful preconditions with `require(...)` and messages that describe the invalid value.
- Validate invariants that protect domain and persistence behavior even if the UI normally prevents them:
  - Positive counts, dimensions, spans, and indexes.
  - Non-empty required IDs and labels.
  - Valid enum/sealed-state combinations.
  - Compatible page, association, and grid relationships.
- Do not rely on UI validation alone. UI and use-case validation have separate jobs.
- Normalize or sanitize raw UI input when crossing the UI boundary, such as trimming text, constraining numeric values to supported ranges, converting an empty optional field, or disabling an action whose state is invalid.
- Present an invalid UI state as a disabled action or a visible error where the existing feature already has that pattern. Do not throw `require`, `check`, or `error` for ordinary user input.
- Keep use cases free of Android framework types and Compose/UI state.
- Do not catch domain precondition failures in a broad UI fallback. Let programmer bugs fail clearly; handle genuine user input before invoking the use case.
- Keep Android-independent algorithms in `domain:grid` or small use-case utility files.
- Use domain repository contracts, not concrete Data or Platform implementations.

## Input Boundaries

| Layer | Responsibility |
|---|---|
| Compose/ViewModel UI | Sanitize raw user input, enforce controls and supported ranges, and prevent invalid actions when possible. |
| Use case | Defensively validate domain preconditions and invariants with `require(...)`. |
| Repository | Assume valid domain operations and preserve persistence consistency; use transactions for related writes. |

Do not move UI error presentation or text sanitization into domain use cases. Do not make use cases reimplement Android text, focus, event, or navigation behavior.

## Tests

- Do not write or modify tests by default. Only write tests when the user explicitly asks for them.
- When tests are requested, use JUnit 5 and `runTest(StandardTestDispatcher)` for JVM coroutine tests.
- Test behavior, conflict handling, persistence results, and edge cases.
- Keep tests in the same package structure as the implementation.
- Put reusable fake repositories in `domain:repository/src/testFixtures`.
- Put reusable domain fixture helpers in `domain:model/src/testFixtures`.
- Add focused cases that fail if the behavior was removed or changed.
- For migrations, use the Room Android instrumentation test pattern and add tests for each changed migration only when schema behavior changes.

## Gradle

- Use convention plugins for module setup:
  - `com.eblan.launcher.jvmLibrary`
  - `com.eblan.launcher.library`
  - `com.eblan.launcher.libraryCompose`
  - `com.eblan.launcher.feature`
  - `com.eblan.launcher.hilt`
  - `com.eblan.launcher.room`
- Add `feature:*` modules to `settings.gradle.kts`.
- Feature modules automatically receive Compose/library/Hilt conventions and `design-system`/`ui` dependencies through `AndroidFeatureConventionPlugin`.
- Keep dependencies declared in module build files; do not add broadly to the root project.
- Do not edit generated build output or `.idea` files.

## Validation

Run the smallest covering task first:

- Relevant JVM tests: `./gradlew :domain:use-case:test` or the exact module test task.
- Grid tests: `./gradlew :domain:grid:test`.
- Repository or data tests: use the exact module test task.
- Build-logic: `./gradlew check -p build-logic`.
- Formatting: `./gradlew spotlessCheck --init-script gradle/init.gradle.kts --no-configuration-cache`.
- Standard CI build check: `./gradlew test :app:assembleDebug`.

Run Spotless for any source or Gradle file change. Do not report success until the relevant verification command has passed.

## Change Checklist

- The change stays within the owning layer and module.
- Domain contains no Android or Data dependencies.
- Repository contracts change together with implementations and fake test fixtures.
- New grid records use insert/upsert rather than update.
- ViewModels use the established flow and coroutine patterns.
- Compose state/actions follow existing feature conventions.
- Exhaustive names match the surrounding code style.
- Tests are added only if the user explicitly requested them.
- Spotless and the smallest relevant build task pass.
