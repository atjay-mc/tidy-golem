# Tidy Golem: manual checklist

What the headless tests (`npm test`) cannot see. Run `npm run client` (Mod Menu is loaded in the dev client).

**GUI scale 5 is set automatically in the dev client** by the shared dev-only `dev_util` mod (the `../dev_util` folder) (`npm run client:fresh` also deletes the dev worlds first). It is the narrowest layout, so overlaps show up first. If the window is too small, Minecraft lowers the scale to what fits. Resize the window while a screen is open.

**Test world is always noon, time frozen.** A data pack in the shared dev-only `dev_util` mod (the `../dev_util` folder, loaded by `npm run client` / `runServer`, not in the released jar) runs `gamerule advance_time false` and `time set noon` whenever a world loads, so there is no night and no day cycle while testing. Use `/time set midnight` yourself if you need night (it resets to noon on the next world load).

## Real golem delivery (the tests only check the destination check)
- [x] Copper golem + a chest holding a bundle with item A + a source chest of item A: the golem delivers into the chest's normal slots, never into the bundle.
- [x] A golem carrying an item that is in neither the bundle nor the chest does not choose that chest.
- [x] Bundle only mode is gone: Mod Menu has no switch for it, and an old config containing `"mode": "strict"` loads without errors, with bundle chests accepting loose items again.
- [x] Vanilla mode ON: the same chests behave exactly like vanilla.
- [x] Barrels and placed shulker boxes as destinations (both switches are OFF by default, turn them ON in Mod Menu first; with them OFF golems ignore these containers): a golem carrying item A delivers into a barrel and into a placed shulker box that hold a bundle with item A; it ignores ones without a match; it picks up only from copper chests as in vanilla.
- [x] A shulker box and a barrel the golem delivers into close their lid again after the golem is done (the lid must not stay open).
- [x] A solid block above a barrel does not stop the golem (vanilla blocks chests that way); two golems at the same barrel do not get stuck.
- [x] Switching "Golems use barrels" / "Golems use shulker boxes" OFF in Mod Menu makes golems ignore them again (singleplayer, no restart).
- [x] Shulker box as a strict label: a chest holding an item shulker box with item A inside, a bundle listing item B, and loose item C. A golem carrying item A delivers into that chest's normal slots, never into the shulker box; golems carrying item B or C do not choose it. A bundle placed inside that shulker box is NOT read. With the shulker box emptied (or removed), items B and C are accepted again. After one visit the golem remembers the chest for item A only.
- [x] Carried shulker boxes: with two filled shulker boxes of one colour in a copper chest (Separate bundles and boxes OFF), golems put both into the same chest, although the first one makes it strict for other items.
- [x] "Separate bundles and boxes" ON: golems empty the copper chest, bundles and shulker boxes included. They put each one only into an empty chest (one per chest, never next to another bundle or box). While carrying one they don't walk to chests with anything in them. With no empty chest the golem keeps holding it, and delivers once an empty chest is added or one is emptied. OFF, and Vanilla mode ON: boxes are delivered by the normal rules.
- [x] Separate bundles and boxes ON, with barrels and placed shulker boxes also ON: a barrel can receive a bundle or box; a golem carrying a shulker box never puts it into a placed shulker box.

## Golem memory (these need real golem walks)
- [x] After one delivery, the golem walks straight to the same chest for that item on the next trip.
- [x] Move the reference to another chest: the next trip fails at the old chest, then the golem searches like vanilla and finds the new one.
- [x] A full remembered chest is skipped (the item goes to an overflow chest) but not forgotten: the overflow chest does not become the remembered one, and once space is freed in the first chest the golem goes back to it.
- [x] A broken remembered chest is forgotten (no stuck golem).
- [x] Overflow chest (empty, with a hopper under it): break the remembered chest and let golems deliver to the overflow chest for a while. Place the filter chest back (bundle or the item inside). Golems then go to the filter chest again and never remember the overflow chest.
- [x] Learning from visits: a chest with a bundle listing items A and B. A golem carrying anything else opens it on its search and refuses. Afterwards golems carrying item A or B, without ever having delivered them anywhere, go straight to that chest. The copper source chests are never learned.
- [x] Overflow chest memory: item A, with no chest of its own, goes into an empty overflow chest once. On the next trips the golem walks straight to that overflow chest for item A without visiting the other chests. If the overflow chest is full or no longer takes item A, the golem falls back to searching all chests. The overflow chest never becomes the golem's home for item A, even once it holds some of it.
- [x] Refresh: with that setup, place a chest with a bundle listing item A and run `/tidygolem golem refresh` (and with a radius). On its next trip with item A the golem checks the chests again, finds the new labelled chest and goes there from then on. Homes it already had are unchanged. Golems outside the radius keep their overflow chests.
- [x] `/tidygolem golem clear` and sneak + right-click also forget the overflow chests.
- [x] One item only: with a golem that has an overflow chest for item A and a home for item B, `/tidygolem golem refresh item <item A>` makes only item A search all the chests again (item tab completion works), and `/tidygolem golem clear item <item B>` makes only item B forget its chest. Both also work with a radius after the item, and `refresh item` still needs operator permission.
- [x] Emptied home: with a golem whose home for item A is a chest, empty that chest completely and put a labelled chest for item A elsewhere. On its next trip with item A the golem walks to the old chest, puts nothing in, and goes on to search. With no other chest that takes item A, it can use the empty one on a later search.
- [x] Temporary label in an overflow chest: let a golem use a chest as item A's overflow chest, then put a shulker box with item B in it. The golem refuses to put item A there while the box is inside and does not remember the chest for item B. Remove the box: the golem takes item A to that chest again. After `/tidygolem golem refresh`, a golem opening the chest with the box inside learns it for item B.
- [x] Memory survives leaving and rejoining the world.
- [x] Sneak + right-click a golem with both hands empty clears its memory (action-bar message); the golem walks the normal search again. Un-sneaked click still takes the carried item.
- [x] Sneak + right-click a golem while holding any item in either hand does NOT clear its memory; only with both hands empty.
- [x] `/tidygolem golem clear` clears golems within 16 blocks, `/tidygolem golem clear 4` only those within 4, and golems farther away keep their memory (tab completion and the result message work).
- [x] Permissions: as a non-operator (on a server, or singleplayer with cheats off) `/tidygolem golem pause`, `resume` and `refresh` are refused or don't appear in tab completion, while `clear` and `zones` work. As an operator all of them work.
- [x] Pause zones: `/tidygolem golem pause` (and with a radius and a name): golems inside stop mid-walk and stand still, keep what they carry, and no chest lid stays open afterwards (check a golem paused while at a chest); golems outside keep working. Make two zones in different places: `/tidygolem golem zones` lists both, `/tidygolem golem resume <name>` (tab completion offers the names) frees only that one's golems, `resume all` frees the rest. A used name is refused, and so is the name `all`. Zones are still there after leaving and rejoining the world and after restarting the server. Vanilla mode ON: zones have no effect.
- [x] Golem memory OFF in Mod Menu, and Vanilla mode ON: golems search like before, nothing is remembered.
- [x] Bundle reference as memory: a chest with a bundle listing item A (no loose item A). The golem delivers item A there because of the bundle, and on the next trip with item A goes straight to it. Then take item A out of both the chest and the bundle (loose ones would still count as a match). On the next trip with item A the golem walks to that chest, it refuses, and the golem forgets it and searches like vanilla.
- [x] Feature 1 checks above still pass, with and without Lithium.

## Mod Menu > Tidy Golem
- [x] Controls-style background; five rows (Vanilla mode, Golems use barrels, Golems use shulker boxes, Golem memory, Separate bundles and boxes) with ON/OFF switches and Done. At GUI scale 5 nothing overlaps and no text leaves its row; the same after resizing the window.
- [x] Vanilla mode ON greys out the other four switches and dims their text; OFF re-enables them with their old values.
- [x] Changes apply immediately in singleplayer (no restart); the values are in `config/tidygolem.json`.
- [x] Connected to another server: switches are read-only with the note.

- [x] Small window (resize until the rows with descriptions no longer fit, for example 854x480 at GUI scale 2 or the default window at a high scale): the descriptions disappear and show as tooltips on the switches (also on greyed-out ones), all five rows stay above Done, also with the note when connected to a server. Enlarging the window brings the descriptions back.
- [x] A shulker box in a golem's hand never goes into a placed shulker box, with "Separate bundles and boxes" both ON and OFF.
- [x] Label in an overflow chest, single and double: start with an empty chest and let a golem use it for item A. Put a shulker box containing item B in it. When that golem visits it, it doesn't learn the chest as item B's home. For a double chest this holds from either side.
- [x] Overflow chest that fills up, single and double: start with an empty chest without a hopper and let it become item A's overflow chest. Fill it with item A, with no other chest available for item A. After the golem tries again, free a slot: the golem uses it again, and `/tidygolem golem refresh` still makes the golem forget it as overflow.

## Other mods
- [x] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors; an enlarged bundle's contents all count.
- [x] Remove the mod: golems behave like vanilla, no errors.

## Rename (Bundle References to Tidy Golem)
- [x] Start the game with a 1.1.0 `config/bundlerefs.json` and no `config/tidygolem.json`: the settings carry over and `config/tidygolem.json` is written. With both files, the new one wins.
- [x] Open a world saved by 1.1.0 (use `npm run client:new-world` for a copy) with golems that had memory and pause zones: the golems still go to their remembered chests, and `/tidygolem golem zones` lists the old zones. After a save, `data/tidygolem_zones.json` exists.
- [x] Mod Menu lists "Tidy Golem" with its settings screen, and `/tidygolem golem ...` works. The old `/bundlerefs` command no longer exists (unknown command, not in tab completion).

## Minecraft 26.4 (snapshot 9)

Everything above was ticked on 26.3. Re-check on snapshot 9; the config screen was reworked for the new GUI API and Mod Menu is now `22.0.0-alpha.7`.

- [x] Mod Menu > Tidy Golem opens: background, header and footer separators, five rows with ON/OFF switches and Done. At GUI scale 5 nothing overlaps, and the same after resizing the window.
- [x] Vanilla mode ON greys out the other four switches; OFF re-enables them. Changes apply immediately in singleplayer and are saved in `config/tidygolem.json`. Connected to another server, the switches are read-only with the note.
- [x] Golem delivery: into a chest with a bundle (never into the bundle), a chest with a filled shulker box (only its items), "Separate bundles and boxes" ON (only into empty chests), Vanilla mode, and a golem carrying an unrelated item does not choose that chest.
- [x] Commands: `/tidygolem golem clear item <item>` and `refresh item <item>` work with item tab completion, `resume` offers the zone names, and `/bundlerefs` is unknown.
- [x] Barrels and placed shulker boxes as destinations (switches ON): delivery works, lids close again afterwards, and a block above a barrel does not stop the golem.
- [x] Copper chests as pick-up sources still work, and a golem picks up only from copper chests as in vanilla.
- [x] Switching "Golems use barrels" / "Golems use shulker boxes" OFF makes golems ignore them again, with no restart.
- [ ] No mixin errors in the log at startup or while golems work.

## Minecraft 26.4 (Pre-Release 1)

Mod Menu `22.0.0-alpha.7` was built for snapshot 9 (there is no Pre-Release 1 build yet).

- [x] Every item in the snapshot 9 list above passes again on Pre-Release 1, including no mixin errors and Mod Menu loading.
