# Tidy Golem

Fabric mod (`dev.tidygolem`): copper golems get tidier. Bundles and shulker boxes inside a container act as labels for what that container is for, golems remember where each item goes (and their overflow chest), and `/tidygolem golem ...` commands clear, refresh or pause them. Server-side only; no blocks, items or registry entries. Players read [README.md](README.md); developers read [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), which explains each mixin. Don't duplicate that here.

## Where things are

- `src/main/java/dev/tidygolem/`
  - `TidyGolem`: entrypoint that only registers `/tidygolem golem clear|refresh|pause|zones|resume` (`TidyGolemCommand`) and loads/drops the pause zones (`TidyGolemZones`) on server start/stop. All behaviour lives in the mixins, so removing the mod is safe. `GolemMemory`: the per-golem memory interface the mixins share.
  - `TidyGolemConfig`: settings in `config/tidygolem.json` (`vanillaMode`, `golemsUseBarrels`, `golemsUseShulkerBoxes`, `golemMemory`, `golemsSeparateBundlesAndShulkerBoxes`).
  - `mixin/`: `TransportItemsBetweenContainersMixin` (bundle contents count as "already there"; a filled shulker box in a container is a strict allow-list, except for a carried shulker box), `TransportItemsSeparateMixin` (optional: golems put bundles and shulker boxes only into empty containers), `GolemContainerTargetsMixin` (optional barrel and shulker box targets), `ShulkerBoxOpenersMixin` (closes the lid after a golem), `CopperGolemMixin` and `TransportItemsMemoryMixin` (golem memory), `TransportItemsPauseMixin` (golems inside a pause zone do no work). Registered in `src/main/resources/tidygolem.mixins.json`.
- `src/client/java/dev/tidygolem/client/`: `TidyGolemModMenu` and `TidyGolemConfigScreen` (Mod Menu screen; edits the config live in singleplayer, read-only on a server).
- `src/gametest/java/dev/tidygolem/test/`: `TidyGolemGameTests`, `TidyGolemMoreGameTests`, `TidyGolemMemoryGameTests` (golem memory, bundle labels, clear and refresh commands, pause zones).
- `scripts/` and `.github/workflows/`: `lint`, `prepare-client`, `release`, `prerelease`; `ci`, `release`, `prerelease`.

## Rules for changes

- **Vanilla mode must stay a full off switch.** Every hook has to return to vanilla behaviour at once when it is on.
- **The golem must never put items into a bundle or an item shulker box.** They are only read, and only bundles and shulker boxes lying directly in the container count, one level deep (the items inside a shulker box in a chest count; a bundle inside that shulker box does not). A bundle only adds to what the container accepts; a filled shulker box restricts it to the shulker boxes' items. A placed shulker box as the destination is never strict: only bundles count in it. The delivery check and `GolemMemory.labelsOf` must agree on all this.
- **Don't touch hopper or inventory internals.** The mod is deliberately independent of Lithium. Hook the golem logic only.
- **A new setting touches several places:** `TidyGolemConfig`, the config screen, `lang/en_us.json`, the README settings table and JSON example, the checklist.
- **Compatibility:** works with Bundle Upgrade (it reads the `bundle_contents` component) and with Slot Control. Don't break either.
- **Tests:** add or update a game test for new logic. Behaviour that needs real golem walks goes in `docs/CLIENT_CHECKLIST.md` as an unchecked item; never tick items. Tests are not run by Claude (see workspace rules).

## Style

- Tabs for indentation. Javadoc `/** ... */` on classes and non-obvious methods, explaining why. Match the surrounding file.
- No new compiler lint warnings (`-Xlint:all`, strict in `npm run lint` and CI).

## Releases

- CI plans releases from commit messages (conventional commits): `feat!:` major, `feat:` minor, `fix:`/`perf:`/`revert:` patch. `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `style:` and `build:` alone make no release.
- Never edit `CHANGELOG.md`, the version in `gradle.properties`, or tags by hand. `release.yml` does it.
- Releases come from the `mc-<version>` branches (one per Minecraft version), never from `main`, which only follows the newest version. A push to an `mc-*` branch releases that version and uploads it to Modrinth. Details in [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
- Commit messages carry no co-author line.

See `../.claude/CLAUDE.md` for the workspace rules (no commands, no self-verifying, ask before commits).

<!-- code-review-graph MCP tools -->
## MCP Tools: code-review-graph

**IMPORTANT: This project has a knowledge graph. ALWAYS use the
code-review-graph MCP tools BEFORE using Grep/Glob/Read to explore
the codebase.** The graph is faster, cheaper (fewer tokens), and gives
you structural context (callers, dependents, test coverage) that file
scanning cannot.

### When to use graph tools FIRST

- **Exploring code**: `semantic_search_nodes` or `query_graph` instead of Grep
- **Understanding impact**: `get_impact_radius` instead of manually tracing imports
- **Code review**: `detect_changes` + `get_review_context` instead of reading entire files
- **Finding relationships**: `query_graph` with callers_of/callees_of/imports_of/tests_for
- **Architecture questions**: `get_architecture_overview` + `list_communities`

Fall back to Grep/Glob/Read **only** when the graph doesn't cover what you need.

### Key Tools

| Tool | Use when |
|------|----------|
| `detect_changes` | Reviewing code changes — gives risk-scored analysis |
| `get_review_context` | Need source snippets for review — token-efficient |
| `get_impact_radius` | Understanding blast radius of a change |
| `get_affected_flows` | Finding which execution paths are impacted |
| `query_graph` | Tracing callers, callees, imports, tests, dependencies |
| `semantic_search_nodes` | Finding functions/classes by name or keyword |
| `get_architecture_overview` | Understanding high-level codebase structure |
| `refactor_tool` | Planning renames, finding dead code |

### Workflow

1. The graph auto-updates on file changes (via hooks).
2. Use `detect_changes` for code review.
3. Use `get_affected_flows` to understand impact.
4. Use `query_graph` pattern="tests_for" to check coverage.
