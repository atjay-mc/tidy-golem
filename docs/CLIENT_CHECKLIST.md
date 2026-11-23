# Tidy Golem: manual checklist

What the headless tests (`npm test`) cannot see. Run `npm run client` (Mod Menu is loaded in the dev client).

**GUI scale 5 is set automatically in the dev client** by the shared dev-only `dev_util` mod (the `../dev_util` folder) (`npm run client:fresh` also deletes the dev worlds first). It is the narrowest layout, so overlaps show up first. If the window is too small, Minecraft lowers the scale to what fits. Resize the window while a screen is open.

**Test world is always noon, time frozen.** A data pack in the shared dev-only `dev_util` mod (the `../dev_util` folder, loaded by `npm run client` / `runServer`, not in the released jar) runs `gamerule advance_time false` and `time set noon` whenever a world loads, so there is no night and no day cycle while testing. Use `/time set midnight` yourself if you need night (it resets to noon on the next world load).

## Real golem delivery (the tests only check the destination check)
- [x] Copper golem + a chest holding a bundle with oak logs + a source chest of oak logs: the golem delivers into the chest's normal slots, never into the bundle.
- [x] A golem carrying an item that is in neither the bundle nor the chest does not choose that chest.
- [x] Bundle only mode ON: a chest with a bundle (oak logs) and loose cobblestone accepts oak logs, refuses cobblestone; a chest without a bundle behaves like vanilla.
- [x] Vanilla mode ON: the same chests behave exactly like vanilla.
- [x] Barrels and placed shulker boxes as destinations (both switches are OFF by default, turn them ON in Mod Menu first; with them OFF golems ignore these containers): a golem carrying oak logs delivers into a barrel and into a placed shulker box that hold a bundle with oak logs; it ignores ones without a match; it picks up only from copper chests as in vanilla.
- [x] A shulker box and a barrel the golem delivers into close their lid again after the golem is done (the lid must not stay open).
- [x] A solid block above a barrel does not stop the golem (vanilla blocks chests that way); two golems at the same barrel do not get stuck.
- [x] Switching "Golems use barrels" / "Golems use shulker boxes" OFF in Mod Menu makes golems ignore them again (singleplayer, no restart).

## Golem memory (these need real golem walks)
- [x] After one delivery, the golem walks straight to the same chest for that item on the next trip.
- [x] Move the reference to another chest: the next trip fails at the old chest, then the golem searches like vanilla and finds the new one.
- [x] A full remembered chest is skipped (the item goes to an overflow chest) but not forgotten: the overflow chest does not become the remembered one, and once space is freed in the first chest the golem goes back to it.
- [x] A broken remembered chest is forgotten (no stuck golem).
- [x] Overflow chest (empty, with a hopper under it): break the remembered chest and let golems deliver to the overflow chest for a while. Place the filter chest back (bundle or the item inside). Golems then go to the filter chest again and never remember the overflow chest.
- [x] Learning from visits: a chest with a bundle listing oak logs and birch logs. A golem carrying anything else (say, sand) opens it on its search and refuses. Afterwards golems carrying oak logs or birch logs, without ever having delivered them anywhere, go straight to that chest. The copper source chests are never learned.
- [x] Overflow chest memory: an item with no chest of its own (say, dirt) goes into an empty overflow chest once. On the next trips the golem walks straight to that overflow chest for dirt without visiting the other chests. If the overflow chest is full or no longer takes dirt, the golem falls back to searching all chests. The overflow chest never becomes the golem's home for dirt, even once it holds some dirt.
- [x] Refresh: with that setup, place a chest with a bundle listing dirt and run `/tidygolem golem refresh` (and with a radius). On its next dirt trip the golem checks the chests again, finds the new labelled chest and goes there from then on. Homes it already had are unchanged. Golems outside the radius keep their overflow chests.
- [x] `/tidygolem golem clear` and sneak + right-click also forget the overflow chests.
- [x] Memory survives leaving and rejoining the world.
- [x] Sneak + right-click a golem with both hands empty clears its memory (action-bar message); the golem walks the normal search again. Un-sneaked click still takes the carried item.
- [x] Sneak + right-click a golem while holding an item (for example a stick) in either hand does NOT clear its memory; only with both hands empty.
- [x] `/tidygolem golem clear` clears golems within 16 blocks, `/tidygolem golem clear 4` only those within 4, and golems farther away keep their memory (tab completion and the result message work).
- [x] Permissions: as a non-operator (on a server, or singleplayer with cheats off) `/tidygolem golem pause`, `resume` and `refresh` are refused or don't appear in tab completion, while `clear` and `zones` work. As an operator all of them work.
- [x] Pause zones: `/tidygolem golem pause` (and with a radius and a name): golems inside stop mid-walk and stand still, keep what they carry, and no chest lid stays open afterwards (check a golem paused while at a chest); golems outside keep working. Make two zones in different places: `/tidygolem golem zones` lists both, `/tidygolem golem resume <name>` (tab completion offers the names) frees only that one's golems, `resume all` frees the rest. A used name is refused, and so is the name `all`. Zones are still there after leaving and rejoining the world and after restarting the server. Vanilla mode ON: zones have no effect.
- [x] Golem memory OFF in Mod Menu, and Vanilla mode ON: golems search like before, nothing is remembered.
- [x] Bundle reference as memory: a chest with a bundle listing oak logs (no loose logs). The golem delivers oak logs there because of the bundle, and on the next oak log trip goes straight to it. Then take the logs out of the chest and the oak logs out of the bundle (loose logs would still count as a match). On the next oak log trip the golem walks to that chest, it refuses, and the golem forgets it and searches like vanilla.
- [x] Feature 1 checks above still pass, with and without Lithium.

## Mod Menu > Tidy Golem
- [x] Controls-style background; five rows (Vanilla mode, Bundle only mode, Golems use barrels, Golems use shulker boxes, Golem memory) with ON/OFF switches and Done. At GUI scale 5 nothing overlaps and no text leaves its row; the same after resizing the window.
- [x] Vanilla mode ON greys out the other four switches and dims their text; OFF re-enables them with their old values.
- [x] Changes apply immediately in singleplayer (no restart); the values are in `config/tidygolem.json`.
- [x] Connected to another server: switches are read-only with the note.

## Other mods
- [x] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors; an enlarged bundle's contents all count.
- [x] Remove the mod: golems behave like vanilla, no errors.

## Rename (Bundle References to Tidy Golem)
- [ ] Start the game with a 1.1.0 `config/bundlerefs.json` and no `config/tidygolem.json`: the settings carry over and `config/tidygolem.json` is written. With both files, the new one wins.
- [ ] Open a world saved by 1.1.0 (use `npm run client:new-world` for a copy) with golems that had memory and pause zones: the golems still go to their remembered chests, and `/tidygolem golem zones` lists the old zones. After a save, `data/tidygolem_zones.json` exists.
- [ ] Mod Menu lists "Tidy Golem" with its settings screen, and `/tidygolem golem ...` works. The old `/bundlerefs golem zones` still works as an alias (also from a command block or a function).

## Minecraft 26.4 (snapshot 9)

Everything above was ticked on 26.3, except the rename items. Re-check on snapshot 9; the config screen was reworked for the new GUI API and Mod Menu is now `22.0.0-alpha.7`.

- [x] Mod Menu > Tidy Golem opens: background, header and footer separators, four rows with ON/OFF switches and Done. At GUI scale 5 nothing overlaps, and the same after resizing the window.
- [x] Vanilla mode ON greys out the other three switches; OFF re-enables them. Changes apply immediately in singleplayer and are saved in `config/tidygolem.json`. Connected to another server, the switches are read-only with the note.
- [x] Golem delivery: into a chest with a bundle (never into the bundle), Bundle only mode, Vanilla mode, and a golem carrying an unrelated item does not choose that chest.
- [x] Barrels and placed shulker boxes as destinations (switches ON): delivery works, lids close again afterwards, and a block above a barrel does not stop the golem.
- [x] Copper chests as pick-up sources still work, and a golem picks up only from copper chests as in vanilla.
- [x] Switching "Golems use barrels" / "Golems use shulker boxes" OFF makes golems ignore them again, with no restart.
- [x] No mixin errors in the log at startup or while golems work.
