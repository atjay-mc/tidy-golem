# Bundle References

Fabric mod (Minecraft 26.3, Fabric Loader 0.19.5+, Fabric API 0.165.0+26.3, Java 25). Server-side logic; also works in singleplayer. Adds no blocks or items.

A bundle inside a container acts as a reference for copper golems: every item type inside the bundle counts as present in that container, in addition to its normal items. The golem still deposits only into the container's normal slots, never into the bundle. Only bundles directly in the container count. Matching is by item type, like vanilla.

## Build
```
./gradlew build
```
Jar: `build/libs/bundlerefs-1.0.0+26.3.jar` (ignore the `-sources` jar). Drop it into `mods/` (server, or the client for singleplayer).
Gradle must run on Java 25. Set `JAVA_HOME` to a JDK 25, or put `org.gradle.java.home=/path/to/jdk-25` in your own `~/.gradle/gradle.properties` (the repo contains no personal paths).

## Config (Mod Menu > Bundle References, or `config/bundlerefs.json`)
- **Vanilla mode** (`"vanillaMode": true`, default off): soft-disables the mod, so copper golems behave exactly like vanilla. The options below are greyed out in Mod Menu and ignored while it is on.
- **Bundle only mode** (`"mode": "strict"`): a container holding a non-empty bundle accepts ONLY the item types in the bundle and ignores its loose items; containers without a bundle behave like vanilla. Off (`"mode": "add"`, default): bundle items count in addition to the container's items.
- **Golems use barrels** (`"golemsUseBarrels"`, default off): copper golems can deliver into barrels. Vanilla golems only use chests and trapped chests; pick-up stays at copper chests.
- **Golems use shulker boxes** (`"golemsUseShulkerBoxes"`, default off): the same for placed shulker boxes.

Mod Menu changes are saved to the file and apply immediately in singleplayer. On a dedicated server, edit that server's `config/bundlerefs.json` (the Mod Menu switches are read-only when connected to a server, and the file is read at startup). Mod Menu is optional; the mod works without it.

## How it works
One mixin, `TransportItemsBetweenContainersMixin`, extends the vanilla check `hasItemMatchingHandItem` (used when the golem arrives with an item): if vanilla finds no match, bundles directly in the container are searched for the carried item type. It never touches the put-down code. Nothing is registered, so removing the mod is safe, and it does not depend on any hopper or inventory internals, so it is independent of Lithium.

## Manual test checklist
1. [ ] Golem carrying oak logs delivers them to a chest holding a bundle that contains an oak log (the logs go into the chest's normal slots, not the bundle).
2. [ ] Golem does not use that chest for items that are in neither the bundle nor the chest.
3. [ ] A chest with both a bundle and loose items accepts matches from either.
4. [ ] A golem carrying oak logs delivers into a barrel and into a placed shulker box that hold a bundle with oak logs (and not into one without a match); with the switch off for that type it ignores it.
5. [ ] Same results with Lithium installed (also try with Easy Shulker Boxes and Bundle Upgrade).
6. [ ] Bundle only mode ON (toggle it in Mod Menu, no restart needed in singleplayer): chest with a bundle (oak log) and loose cobblestone: oak logs delivered, cobblestone refused. A chest with no bundle still behaves like vanilla.
7. [ ] Bundle Upgrade: an enlarged bundle's contents all count (it uses vanilla `bundle_contents`).

## Dev scripts (npm)
`npm run build` / `test` / `client` / `server` wrap Gradle (`./gradlew build`, `runGameTest`, `runClient`, `runServer`). `test` runs the headless game tests in `src/gametest`, no Minecraft account needed.
Releases: write commits as `feat: ...`, `fix: ...`, `docs: ...` (`feat!:` for a breaking change). `npm run release:dry` shows the next version and changelog; `npm run release` (or `release:patch|minor|major`) bumps `gradle.properties`, updates `CHANGELOG.md`, commits and tags `vX.Y.Z`. Do not add co-author lines to commit messages.

## CI and releases (GitHub Actions)
CI decides the version and publishes the release; you only write commit messages and push.
- `.github/workflows/release.yml` runs on every push to `main`: lint (`node scripts/lint.mjs` plus a strict Java compile), the game tests, and the build (the jar is kept as a workflow artifact). Then it plans a release from the commit messages since the last tag:
  - `feat!:` (or a `BREAKING CHANGE` line in the body) is a **major** release, `feat:` is **minor**, `fix:` / `perf:` / `revert:` is **patch**.
  - `docs:`, `chore:`, `ci:`, `test:`, `refactor:`, `style:`, `build:` alone make **no release**.
  - If there is a release, CI bumps `gradle.properties`, writes the `CHANGELOG.md` entry, commits `chore(release): vX.Y.Z [skip ci]`, tags it, and publishes a GitHub Release with the jar attached (the Minecraft suffix, e.g. `+26.3`, stays in the file name).
  - The first run, with no tag yet, releases the version already in `gradle.properties` (tag `v1.0.0`).
- Force a bump: Actions > Release > Run workflow > choose `patch`, `minor` or `major`.
- `.github/workflows/ci.yml` runs the same lint, tests and build on pull requests and on branches other than `main`.
- Locally: `npm run lint` runs the lint checks, and `npm run release:dry` shows the version CI would release next.
