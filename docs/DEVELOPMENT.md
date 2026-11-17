# Bundle References: development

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
Three mixins, all on the server side of the game:
- `TransportItemsBetweenContainersMixin` extends the vanilla check `hasItemMatchingHandItem` (used when a golem arrives with an item): bundles directly in the container are searched for the carried item type (`bundle_contents`, the component Bundle Upgrade also uses). In Bundle only mode a container holding a non-empty bundle accepts only what the bundle lists. It never touches the put-down code, so the golem still fills only normal slots.
- `GolemContainerTargetsMixin` (optional, off by default) widens the delivery side: barrels and placed shulker boxes become valid destinations. Vanilla only loops over chest block entities, so it adds its own search for the closest valid target, makes `isWantedBlock` accept those blocks for a golem that carries something, and keeps the chest-only "blocked" test from rejecting barrels. Pick-up stays at copper chests.
- `ShulkerBoxOpenersMixin` makes a shulker box report the golem that opened it, so the golem's normal cleanup closes the lid (shulker boxes inherited an empty opener list, which left the lid open).

Vanilla mode makes every hook return to vanilla at once. Settings live in `config/bundlerefs.json` (`BundleRefsConfig`); the Mod Menu screen (`src/client`) edits it live in singleplayer. Nothing is registered, so removing the mod is safe, and no hopper or inventory internals are touched, so Lithium is not involved.
