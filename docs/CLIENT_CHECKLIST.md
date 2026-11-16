# Bundle References: manual checklist

What the headless tests (`npm test`) cannot see. Run `npm run client` (Mod Menu is loaded in the dev client).

## Real golem delivery (the tests only check the destination check)
- [ ] Copper golem + a chest holding a bundle with oak logs + a source chest of oak logs: the golem delivers into the chest's normal slots, never into the bundle.
- [ ] A golem carrying an item that is in neither the bundle nor the chest does not choose that chest.
- [ ] Bundle only mode ON: a chest with a bundle (oak logs) and loose cobblestone accepts oak logs, refuses cobblestone; a chest without a bundle behaves like vanilla.
- [ ] Vanilla mode ON: the same chests behave exactly like vanilla.
- [ ] Bundle in a barrel and in a shulker box inside the chest (with "Bundles in shulker boxes" on).

## Mod Menu > Bundle References
- [ ] Controls-style background; three rows (Vanilla mode, Bundle only mode, Bundles in shulker boxes) with ON/OFF switches and Done.
- [ ] Vanilla mode ON greys out the other two switches and dims their text; OFF re-enables them with their old values.
- [ ] Changes apply immediately in singleplayer (no restart); the values are in `config/bundlerefs.json`.
- [ ] Connected to another server: switches are read-only with the note.

## Other mods
- [ ] With Lithium, Easy Shulker Boxes, Bundle Upgrade: no mixin errors; an enlarged bundle's contents all count.
- [ ] Remove the mod: golems behave like vanilla, no errors.
