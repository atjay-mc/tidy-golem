# Tidy Golem: development

Notes for people who build, test or change the mod. Players want the [README](../README.md).

## Requirements
- Java 25. Set `JAVA_HOME` to a JDK 25, or put `org.gradle.java.home=/path/to/jdk-25` in your own `~/.gradle/gradle.properties` (the repo contains no personal paths).
- Node 22+ (only for the npm scripts, lint and the release planner; no npm packages are installed).
- No Minecraft account is needed: Loom runs the dev client offline.

## Scripts (`npm run ...`)
| Script | What it does |
|---|---|
| `build` | `./gradlew build`: compiles, runs the game tests, writes `build/libs/*.jar` (ignore the `-sources` jar) |
| `test` | `./gradlew runGameTest`: headless game tests in `src/gametest` |
| `lint` | `node scripts/lint.mjs` plus a strict Java compile (`-PlintStrict`) |
| `lint:fast` | only the JSON / metadata checks |
| `client` | `./gradlew runClient` (Mod Menu is loaded; the shared dev-only `dev_util` mod (the `../dev_util` folder) starts the client at GUI scale 5 and makes the world always noon with time frozen) |
| `client:fresh` | the same, after deleting the dev worlds in `run/saves` |
| `client:new-world` | the same, after duplicating a dev world to `run/saves/tw_<minecraft_version>` (for example `tw_26.4-snapshot-9`). `npm run client:new-world -- <world>` copies that world from `run/saves`; with no name it copies the most recently played one. The copy's name in the world list is the same as its folder (`tw_26.4-snapshot-9`). A new Minecraft version upgrades a world for good, so open the copy: the original is untouched and no second copy is made when a world for that version already exists (the `tw_<version>` folder, or any world already saved by that version): it just says so. The version saved in the copy stays the original's until the game opens it. With no world to copy, nothing is created: make a new one in the game |
| `server` | `./gradlew runServer` |
| `release:dry` | shows the version CI would release next |

Manual checks the automated tests cannot do (real golem walks, screens, other mods) are in [CLIENT_CHECKLIST.md](CLIENT_CHECKLIST.md).

## Commits, versions and releases
CI decides the version and publishes the release; you only write commit messages and push. Do not add co-author lines to commit messages.
- `.github/workflows/release.yml` runs on every push to `main`: lint, game tests, build (the jar is kept as a workflow artifact). Then it plans a release from the commit messages since the last tag:
  - `feat!:` (or a `BREAKING CHANGE` line in the body) is a **major** release, `feat:` is **minor**, `fix:` / `perf:` / `revert:` is **patch**.
  - `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `style:`, `build:` alone make **no release**.
  - A release bumps `gradle.properties`, writes the `CHANGELOG.md` entry, commits `chore(release): vX.Y.Z [skip ci]`, tags it, and publishes a GitHub Release with the jar attached. The Minecraft suffix (`+26.3`) is part of the file name, not of the bump.
  - With no tag yet, the version already in `gradle.properties` is released as is.
- Force a bump: Actions > Release > Run workflow > `patch`, `minor` or `major`.
- `.github/workflows/ci.yml` runs lint, tests and build on pull requests and branches other than `main`.

## How it works
Six mixins, all on the server side of the game, plus one command:
- `TransportItemsBetweenContainersMixin` extends the vanilla check `hasItemMatchingHandItem` (used when a golem arrives with an item): bundles directly in the container are searched for the carried item type (`bundle_contents`, the component Bundle Upgrade also uses). In Bundle only mode a container holding a non-empty bundle accepts only what the bundle lists. It never touches the put-down code, so the golem still fills only normal slots.
- `GolemContainerTargetsMixin` (optional, off by default) widens the delivery side: barrels and placed shulker boxes become valid destinations. Vanilla only loops over chest block entities, so it adds its own search for the closest valid target, makes `isWantedBlock` accept those blocks for a golem that carries something, and keeps the chest-only "blocked" test from rejecting barrels. Pick-up stays at copper chests.
- `ShulkerBoxOpenersMixin` makes a shulker box report the golem that opened it, so the golem's normal cleanup closes the lid (shulker boxes inherited an empty opener list, which left the lid open).
- `CopperGolemMixin` gives the golem, through the `GolemMemory` interface, two maps: item type to the container it belongs in (home), and item type to its overflow chest (the chest that took it only because it was empty, no home known). It saves them under `tidygolem_memory` and `tidygolem_overflow` in the golem's data, and clears both on sneak + right-click with both hands empty.
- `TransportItemsMemoryMixin` uses that map. Before vanilla's target search (`getTransportTarget`) a golem with an item picks its remembered container if vanilla's own `isTargetValidToPick` accepts it. On arrival, `doReachedTargetInteraction` forgets the entry when vanilla's `hasItemMatchingHandItem` (extended by the bundle hook) finds no match, so an empty chest does not count. `putDownItem` remembers the container when the hand ends up empty and the container matched before the put-down (never replacing an existing entry, so an overflow chest that takes things only because it is empty is never remembered). A remembered container with no room is skipped for the trip but kept. A broken container is forgotten at the search. A put-down that empties the hand into a chest that did not match records that chest as the item's overflow chest (unless the golem already has a home for it); a delivery into the item's own overflow chest never becomes a home, even though that chest holds the item loose by then. In the search hook an item with no usable home goes to its overflow chest next, if it is empty or holds the item and has room (else the overflow entry is forgotten), and only then does vanilla search. The same arrival hook also learns from every delivery-trip visit: `GolemMemory.labelsOf(container)` (the items bundles directly in the container list, never loose items, so an overflow chest can't be learned) gets `putIfAbsent` to this chest and leaves the overflow map. Pick-up visits (empty hand) are ignored. Chunks are never loaded for any of this.
- `TidyGolemCommand` (registered in `TidyGolem`) adds `/tidygolem golem clear [radius]` (one-off, clears the memory and overflow chests of copper golems in a cube around the command's position), `refresh [radius]` (those golems forget their overflow chests and keep their homes), `pause [radius] [name]`, `zones` and `resume <name|all>` (radius default 16, max 128). `pause`, `resume` and `refresh` require `Commands.LEVEL_GAMEMASTERS` (like vanilla's `/time`); `clear` and `zones` are open to everyone, like the sneak + right-click clear.
- `TidyGolemZones` holds the pause zones (named cubes: dimension, centre, radius). They are loaded on server start and dropped on stop (hooks in `TidyGolem`), and saved to `<world>/data/tidygolem_zones.json` on every change: a plain file, not game saved data, so the game never reads it.
- `TransportItemsPauseMixin` makes a golem inside any zone refuse to start the transport behaviour (`checkExtraStartConditions`) and stop it (`canStillUse`), like a leashed golem. Pausing depends only on where the golem is, nothing is stored on it. Vanilla mode ignores the zones.

Vanilla mode makes every hook return to vanilla at once. Settings (including `golemMemory`, default on) live in `config/tidygolem.json` (`TidyGolemConfig`); the Mod Menu screen (`src/client`) edits it live in singleplayer. Only the command is registered and nothing is saved besides the golem memory data, so removing the mod is safe, and no hopper or inventory internals are touched, so Lithium is not involved.

## The rename (Bundle References to Tidy Golem)
The mod was called Bundle References (id `bundlerefs`, 1.1.0 and earlier). The id, package, classes, command, config file and saved keys are now `tidygolem`. To keep existing setups working, three places still read the old names once:
- `TidyGolemConfig`: `config/bundlerefs.json` when there is no `config/tidygolem.json`, then saves the new file.
- `TidyGolemZones`: `data/bundlerefs_zones.json` in a world when there is no `data/tidygolem_zones.json`, then saves the new file.
- `CopperGolemMixin`: the `bundlerefs_memory` and `bundlerefs_overflow` keys in a golem's data when the new keys are missing; the next save writes only the new ones.

`TidyGolemCommand` also registers `/bundlerefs` as a redirect to `/tidygolem`, and `fabric.mod.json` has `"provides": ["bundlerefs"]`, so scripts, command blocks and mods that depend on the old id still work. `golemDataSavedBeforeTheRenameStillLoads` (a game test) covers the golem keys; the config and zone fallbacks read real files, so they are checklist items. All of these can be removed in a later major version.
