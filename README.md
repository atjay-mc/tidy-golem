# Tidy Golem

Tidier copper golems. Put a bundle in a chest, put the items you want in the bundle, and copper golems deliver those items to that chest. Golems also remember where each item goes (and where the leftovers go), can use barrels and shulker boxes, and you can reset or pause them with a few commands. No new blocks or items.

> Formerly **Bundle References**. The old config file and the saved golem data and pause zones are read once and carried over, and the command is now `/tidygolem`. The old `/bundlerefs` still works as an alias for now, and the old mod id is provided too, so mods or modpacks that depend on `bundlerefs` keep loading.

## How it works
In vanilla, a copper golem carrying an item only delivers it to a chest that is empty or already holds that item. With this mod, **the items inside a bundle count as "already there"**. So a bundle in a chest works as a label for what that chest is for, even when the chest itself is empty.

- The golem still puts the items into the chest's normal slots, **never into the bundle**.
- Only bundles lying directly in the container count. Matching is by item type, like vanilla.
- A bundle with several item types labels all of them.

### Golem memory
Each copper golem also remembers, for every item type, the container it last delivered that item to. Next time it carries that item it walks **straight to that container first**. If that container no longer takes the item (the reference moved or it was broken), the golem forgets it and searches like normal. If it is only **full**, the golem keeps the memory: it uses another chest for now (an overflow chest does not replace the memory) and goes back once there is room.

- Only a chest that holds the item, or has a bundle listing it, is remembered. An empty overflow chest is never remembered.
- A golem also **learns from every chest it opens** while carrying an item: if that chest has a bundle, the golem remembers the chest for each item the bundle lists (when it has no chest for that item yet), even if the chest refused what the golem was carrying. Only bundle labels are learned this way, never loose items.
- When a golem delivers an item to a chest that doesn't match it (an empty overflow chest), it remembers that chest as the item's **overflow chest**. From then on an item with no chest of its own goes straight to its overflow chest instead of trying every chest. The golem keeps using it while it still takes the item and has room.
- **`/tidygolem golem refresh [radius]`** makes golems within `radius` blocks (default 16, up to 128) forget their overflow chests, so those items check all the chests again on the next trips. Nothing else a golem remembers is lost. Use it after you add a chest an overflow item belongs in.
- The memory is saved with the golem, so it survives leaving and rejoining the world.
- Bundle contents count as a match here too.
- **Sneak + right-click a golem with both hands empty** to clear its memory (un-sneak to take the item it carries; with something in either hand the click does nothing special).
- **`/tidygolem golem clear [radius]`** clears the memory (homes and overflow chests) of every copper golem within `radius` blocks (default 16, up to 128) of you, for golems you can't reach. Anyone can use it, and players don't need the mod installed on a server.
- **Permissions:** `pause`, `resume` and `refresh` need operator (game master) permission, because they change other players' golems or the server-wide zone list. `clear` and `zones` are open to everyone.
- **Pause zones**, for when you rebuild or repair part of a sorting system and want the golems there to stand still:
  - `/tidygolem golem pause [radius] [name]` adds a pause zone around you (a cube; radius default 16, up to 128; the name defaults to `pause-1`, `pause-2`, ...). Copper golems inside it stop working and keep what they carry.
  - You can have several zones. `/tidygolem golem zones` lists them, and `/tidygolem golem resume <name>` removes one (`/tidygolem golem resume all` removes every zone), so its golems work again.
  - Zones are saved with the world (`data/tidygolem_zones.json`), so they survive a restart. A golem that walks out of a zone works again. Vanilla mode ignores zones.
- Switch it off with **Golem memory** in the settings.

### A quick example
1. Place a chest next to your copper chest sorter.
2. Put a bundle holding oak logs, birch logs and spruce logs into that chest.
3. Copper golems carrying any of those logs now deliver them to that chest.

## Install
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) 0.165.0 or newer for Minecraft 26.3 (Java 25).
2. Download the jar from the [Releases page](https://github.com/adjay-mc/tidy-golem/releases) (the file without `-sources`) and put it in your `mods` folder.
3. It works on the **server** (no player needs it) and in singleplayer.
4. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings screen.

## Settings
Open **Mod Menu > Tidy Golem**, or edit `config/tidygolem.json`.

| Setting | Default | What it does |
|---|---|---|
| **Vanilla mode** | off | Turns the mod off: golems behave exactly like vanilla. The settings below are greyed out while it's on. |
| **Bundle only mode** | off | A container with a bundle only accepts the items listed in that bundle and ignores its other items. A container without a bundle works normally. |
| **Golems use barrels** | off | Golems can deliver into barrels. Vanilla golems only use chests and trapped chests. |
| **Golems use shulker boxes** | off | Golems can deliver into placed shulker boxes. |
| **Golem memory** | on | Each golem remembers where it last delivered each item and goes there first. |

Barrels and shulker boxes are delivery targets only: golems still pick items up from copper chests, as in vanilla.

Changes in Mod Menu apply immediately in singleplayer. On a dedicated server, edit that server's `config/tidygolem.json` and restart; the Mod Menu switches are read-only while you're connected to a server.

```json
{"vanillaMode": false, "mode": "add", "golemsUseBarrels": false, "golemsUseShulkerBoxes": false, "golemMemory": true}
```
`"mode"` is `"add"` (bundle items count in addition) or `"strict"` (Bundle only mode).

## Good to know
- Works with Bundle Upgrade (bigger bundles: everything inside counts) and Lithium.
- A bundle inside a shulker box inside a chest is **not** read: only bundles lying directly in the container count.
- Works nicely with [Slot Control](https://github.com/adjay-mc/slot-control).

## Removing the mod
Safe at any time. Nothing is added to your world apart from the optional memory data on each copper golem, which vanilla ignores, so golems just go back to vanilla behaviour.

## Problems
Open an [issue](https://github.com/adjay-mc/tidy-golem/issues) with your game log and what the golem did.

## FAQ
**The golem ignores my bundle.** The bundle has to be in the container itself, and hold the item the golem carries. An empty bundle does nothing. Check that Vanilla mode is off.

**The golem won't use my barrel or shulker box.** Switch on "Golems use barrels" or "Golems use shulker boxes". They are off by default so golems stay vanilla.

**The golem keeps going to the old chest.** It forgets a chest the first time that chest refuses the item (a full chest is kept on purpose). To reset a golem at once, sneak + right-click it with an empty hand, use `/tidygolem golem clear`, or switch off Golem memory.

**Does it put items into the bundle?** No. Bundles are only read.

**Do players need the mod on a server?** No, only the server.

## License
MIT. See [LICENSE](LICENSE). Developing or building the mod: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
