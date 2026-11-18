# Bundle References: manual checklist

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

## Mod Menu > Bundle References
- [x] Controls-style background; four rows (Vanilla mode, Bundle only mode, Golems use barrels, Golems use shulker boxes) with ON/OFF switches and Done. At GUI scale 5 nothing overlaps and no text leaves its row; the same after resizing the window.
- [x] Vanilla mode ON greys out the other three switches and dims their text; OFF re-enables them with their old values.
- [x] Changes apply immediately in singleplayer (no restart); the values are in `config/bundlerefs.json`.
- [x] Connected to another server: switches are read-only with the note.

## Other mods
- [x] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors; an enlarged bundle's contents all count.
- [x] Remove the mod: golems behave like vanilla, no errors.

## Minecraft 26.4 (snapshot 9)

Everything above was ticked on 26.3. Re-check on snapshot 9; the config screen was reworked for the new GUI API and Mod Menu is now `22.0.0-alpha.7`.

- [x] Mod Menu > Bundle References opens: background, header and footer separators, four rows with ON/OFF switches and Done. At GUI scale 5 nothing overlaps, and the same after resizing the window.
- [x] Vanilla mode ON greys out the other three switches; OFF re-enables them. Changes apply immediately in singleplayer and are saved in `config/bundlerefs.json`. Connected to another server, the switches are read-only with the note.
- [x] Golem delivery: into a chest with a bundle (never into the bundle), Bundle only mode, Vanilla mode, and a golem carrying an unrelated item does not choose that chest.
- [x] Barrels and placed shulker boxes as destinations (switches ON): delivery works, lids close again afterwards, and a block above a barrel does not stop the golem.
- [x] Copper chests as pick-up sources still work, and a golem picks up only from copper chests as in vanilla.
- [x] Switching "Golems use barrels" / "Golems use shulker boxes" OFF makes golems ignore them again, with no restart.
- [x] No mixin errors in the log at startup or while golems work.
