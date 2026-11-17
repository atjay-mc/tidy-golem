# Bundle References

Teach copper golems what belongs where, using a bundle. Put a bundle in a chest, put the items you want in the bundle, and copper golems will deliver those items to that chest. No new blocks or items.

## How it works
In vanilla, a copper golem carrying an item only delivers it to a chest that is empty or already holds that item. With this mod, **the items inside a bundle count as "already there"**. So a bundle in a chest works as a label for what that chest is for, even when the chest itself is empty.

- The golem still puts the items into the chest's normal slots, **never into the bundle**.
- Only bundles lying directly in the container count. Matching is by item type, like vanilla.
- A bundle with several item types labels all of them.

### A quick example
1. Place a chest next to your copper chest sorter.
2. Put a bundle holding oak logs, birch logs and spruce logs into that chest.
3. Copper golems carrying any of those logs now deliver them to that chest.

## Install
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) 0.165.0 or newer for Minecraft 26.3 (Java 25).
2. Download the jar from the [Releases page](https://github.com/adjay-mc/bundle-references/releases) (the file without `-sources`) and put it in your `mods` folder.
3. It works on the **server** (no player needs it) and in singleplayer.
4. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings screen.

## Settings
Open **Mod Menu > Bundle References**, or edit `config/bundlerefs.json`.

| Setting | Default | What it does |
|---|---|---|
| **Vanilla mode** | off | Turns the mod off: golems behave exactly like vanilla. The three settings below are greyed out while it's on. |
| **Bundle only mode** | off | A container with a bundle only accepts the items listed in that bundle and ignores its other items. A container without a bundle works normally. |
| **Golems use barrels** | off | Golems can deliver into barrels. Vanilla golems only use chests and trapped chests. |
| **Golems use shulker boxes** | off | Golems can deliver into placed shulker boxes. |

Barrels and shulker boxes are delivery targets only: golems still pick items up from copper chests, as in vanilla.

Changes in Mod Menu apply immediately in singleplayer. On a dedicated server, edit that server's `config/bundlerefs.json` and restart; the Mod Menu switches are read-only while you're connected to a server.

```json
{"vanillaMode": false, "mode": "add", "golemsUseBarrels": false, "golemsUseShulkerBoxes": false}
```
`"mode"` is `"add"` (bundle items count in addition) or `"strict"` (Bundle only mode).

## Good to know
- Works with Bundle Upgrade (bigger bundles: everything inside counts) and Lithium.
- A bundle inside a shulker box inside a chest is **not** read: only bundles lying directly in the container count.
- Works nicely with [Slot Control](https://github.com/adjay-mc/slot-control).

## Removing the mod
Safe at any time. Nothing is added to your world, so golems just go back to vanilla behaviour.

## Problems
Open an [issue](https://github.com/adjay-mc/bundle-references/issues) with your game log and what the golem did.

## FAQ
**The golem ignores my bundle.** The bundle has to be in the container itself, and hold the item the golem carries. An empty bundle does nothing. Check that Vanilla mode is off.

**The golem won't use my barrel or shulker box.** Switch on "Golems use barrels" or "Golems use shulker boxes". They are off by default so golems stay vanilla.

**Does it put items into the bundle?** No. Bundles are only read.

**Do players need the mod on a server?** No, only the server.

## License
MIT. See [LICENSE](LICENSE). Developing or building the mod: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
