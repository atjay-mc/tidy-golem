# Tidy Golem

Tidier copper golems. Put a bundle in a chest, put the items you want in the bundle, and copper golems deliver those items to that chest. Golems also remember where each item goes (and where the leftovers go), can use barrels and shulker boxes, and you can reset or pause them with a few commands. No new blocks or items.

> Formerly **Bundle References**. The old config file and the saved golem data and pause zones are read once and carried over, and the command is now `/tidygolem` (the old `/bundlerefs` command has been removed, so update any command blocks or functions that use it). The old mod id is still provided, so mods or modpacks that depend on `bundlerefs` keep loading.

## How it works
In vanilla, a copper golem carrying an item only delivers it to a chest that is empty or already holds that item. With this mod, **the items inside a bundle count as "already there"**. So a bundle in a chest works as a label for what that chest is for, even when the chest itself is empty.

- The golem still puts the items into the chest's normal slots, **never into the bundle**.
- Only bundles lying directly in the container count. Matching is by item type, like vanilla.
- A bundle with several item types labels all of them.

### Shulker boxes: strict labels
A filled shulker box stored in a chest or barrel is a **strict** label: golems deliver there **only** what the shulker box holds. Bundles are cheap and give the simple rule; shulker boxes come later in the game and give the strict one, chosen per chest.

| In the chest | Golems deliver there |
|---|---|
| Loose items only | those items (or anything while it is empty, as in vanilla) |
| A bundle and loose items | the bundle's items and the loose items |
| A filled shulker box and loose items | only the shulker box's items |
| A filled shulker box, a bundle and loose items | only the shulker box's items |

- Several shulker boxes in one chest are combined. An empty shulker box has no effect.
- **There is no strict mode for a placed shulker box** that golems deliver into (**Golems use shulker boxes**): only bundles inside it count, along with its loose items. Vanilla doesn't allow a shulker box inside a shulker box, and if a command or mod puts one there, golems don't read it.
- This also applies to a shulker box you only **store** in a chest: while it holds items, that chest takes nothing else from golems. What goes in your chests is yours to manage.
- Only one level is read: a bundle inside a stored shulker box is **not** read.
- A golem **carrying** a shulker box is not bound by the strict rule, so a box can join others like it. A filled box that a golem delivers makes that chest strict too, like one you put there. Switch on **Separate bundles and boxes** (below) so golems only put boxes into empty chests.
- **Keep filled shulker boxes out of overflow chests.** While one is there, golems follow it like any other label.
- The golem never puts items into the shulker box; it fills the chest's normal slots.

> **Bundle only mode has been removed.** For a chest that takes only listed items, use a shulker box instead of a bundle. An old `"mode"` entry in the config file is ignored.

### Separate bundles and boxes
An optional setting, off by default. Golems still pick up bundles and shulker boxes, filled or empty, so the copper chest empties (useful if a comparator reads it), but they keep them apart:

- They put each one only into an **empty** chest, so every bundle or box takes a chest of its own.
- While carrying one, a golem doesn't walk to chests with anything in them.
- **If there is no empty chest, the golem keeps holding it** and moves nothing else until it finds one. Leave your golems enough empty chests.
- **The chest it ends up in is labelled by it**, as always: a filled shulker box makes it strict, a filled bundle is a soft label. So golems may bring those items there as loose stacks. A hopper under the chest takes the bundle or box away, which also frees the chest for the next one; golems can still deliver there while it is inside.
- Golem memory isn't used for bundles and shulker boxes while this is on.
- Barrels and placed shulker boxes are included when their own settings are on.

### Golem memory
Each copper golem also remembers, for every item type, the container it last delivered that item to. Next time it carries that item it walks **straight to that container first**. If that container no longer takes the item (the reference moved or it was broken), the golem forgets it and searches like normal. If it is only **full**, the golem keeps the memory: it uses another chest for now (an overflow chest does not replace the memory) and goes back once there is room.

- Only a chest that holds the item, or has a bundle or shulker box listing it, is remembered. An empty overflow chest is never remembered.
- If a golem's remembered chest is now **empty**, the golem forgets it and doesn't use it on that visit, so it looks at other chests first. It may still use the empty chest later if no chest it tries first takes the item.
- A golem **learns nothing from its own overflow chests**: a bundle or shulker box there is taken to be temporary. That chest doesn't become a home in its memory, and while the label keeps an item out, the golem remembers it as that item's overflow chest and goes back once the label is gone. If you turn an overflow chest into a labelled chest on purpose, run `/tidygolem golem refresh`.
- A golem remembers which chests have **ever** been an item's overflow chest, also after a refresh. Such a chest becomes that item's home only if a bundle or shulker box in it **lists the item**; loose items in it are not enough. `/tidygolem golem clear` forgets this too.
- Otherwise, a golem also **learns from every chest it opens** while carrying an item: the golem remembers the chest for each item its bundles or shulker boxes list (when it has no chest for that item yet), even if the chest refused what the golem was carrying. With a filled shulker box in the chest, only the shulker box's items are learned. Loose items are never learned this way.
- When a golem delivers an item to a chest that doesn't match it (an empty overflow chest), it remembers that chest as the item's **overflow chest**. From then on an item with no chest of its own goes straight to its overflow chest instead of trying every chest. The golem keeps using it while it still takes the item and has room.
- **`/tidygolem golem refresh [radius]`** makes golems within `radius` blocks (default 16, up to 128) forget their overflow chests, so those items check all the chests again on the next trips. Nothing else a golem remembers is lost. Use it after you add a chest an overflow item belongs in. To do this for one item only, use **`/tidygolem golem refresh item <item> [radius]`**: only that item's overflow chest is forgotten, so the other items keep going straight to theirs.
- The memory is saved with the golem, so it survives leaving and rejoining the world.
- Bundle and shulker box contents count as a match here too, by the rules above.
- **Sneak + right-click a golem with both hands empty** to clear its memory (un-sneak to take the item it carries; with something in either hand the click does nothing special).
- **`/tidygolem golem clear [radius]`** clears the memory (homes and overflow chests) of every copper golem within `radius` blocks (default 16, up to 128) of you, for golems you can't reach. Anyone can use it, and players don't need the mod installed on a server. **`/tidygolem golem clear item <item> [radius]`** forgets only that item (its chest and its overflow chest) and leaves everything else the golems remember.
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
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer and [Fabric API](https://modrinth.com/mod/fabric-api) 0.165.0 or newer for Minecraft 26.4 Pre-Release 1 (Java 25).
2. Download the jar from the [Releases page](https://github.com/adjay-mc/tidy-golem/releases) (the file without `-sources`) and put it in your `mods` folder.
3. It works on the **server** (no player needs it) and in singleplayer.
4. Optional: [Mod Menu](https://modrinth.com/mod/modmenu) adds a settings screen.

## Settings
Open **Mod Menu > Tidy Golem**, or edit `config/tidygolem.json`.

| Setting | Default | What it does |
|---|---|---|
| **Vanilla mode** | off | Turns the mod off: golems behave exactly like vanilla. The settings below are greyed out while it's on. |
| **Golems use barrels** | off | Golems can deliver into barrels. Vanilla golems only use chests and trapped chests. |
| **Golems use shulker boxes** | off | Golems can deliver into placed shulker boxes. |
| **Golem memory** | on | Each golem remembers where it last delivered each item and goes there first. |
| **Separate bundles and boxes** | off | Golems put bundles and shulker boxes only into empty chests. See [Separate bundles and boxes](#separate-bundles-and-boxes). |

Barrels and shulker boxes are delivery targets only: golems still pick items up from copper chests, as in vanilla. A golem never puts a shulker box into a placed shulker box.

In a small window the settings screen shows each description as a tooltip on its switch.

Changes in Mod Menu apply immediately in singleplayer. On a dedicated server, edit that server's `config/tidygolem.json` and restart; the Mod Menu switches are read-only while you're connected to a server.

```json
{"vanillaMode": false, "golemsUseBarrels": false, "golemsUseShulkerBoxes": false, "golemMemory": true, "golemsSeparateBundlesAndShulkerBoxes": false}
```

## Good to know
- Works with Bundle Upgrade (bigger bundles: everything inside counts) and Lithium.
- Only bundles and shulker boxes lying directly in the container count.
- Works nicely with [Slot Control](https://github.com/adjay-mc/slot-control).

## Removing the mod
Safe at any time. The mod only adds the memory data on each copper golem and, if you used pause zones, the file `data/tidygolem_zones.json` in the world folder. Vanilla ignores both, so golems just go back to vanilla behaviour.

## Problems
Open an [issue](https://github.com/adjay-mc/tidy-golem/issues) with your game log and what the golem did.

## FAQ
**The golem ignores my bundle.** The bundle has to be in the container itself, and hold the item the golem carries. An empty bundle does nothing. Check that Vanilla mode is off.

**The golem suddenly ignores a chest's items.** Check for a filled shulker box in it: golems then deliver there only what the shulker box holds.

**The golem won't use my barrel or shulker box.** Switch on "Golems use barrels" or "Golems use shulker boxes". They are off by default so golems stay vanilla.

**The golem keeps going to the old chest.** It forgets a chest the first time that chest refuses the item (a full chest is kept on purpose). To reset a golem at once, sneak + right-click it with both hands empty, use `/tidygolem golem clear`, or switch off Golem memory.

**Does it put items into the bundle?** No. Bundles are only read.

**Do players need the mod on a server?** No, only the server.

## License
MIT. See [LICENSE](LICENSE). Developing or building the mod: [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
