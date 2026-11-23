# Changelog

## 2.0.0 (2026-11-23)

### Added
- rename the mod to Tidy Golem (id tidygolem) (BREAKING)

## 1.1.0 (2026-11-22)

### Added
- golem memory, bundle label learning, overflow chests and /bundlerefs golem commands

## 1.0.0 (2026-11-16)
First release.

### Added
- Copper golems treat the item types inside a bundle in a container as present, so a bundle works as a sorting reference. They never deposit into the bundle.
- Bundle only mode: a container with a bundle only accepts the items listed in it.
- Optional (off by default): golems can deliver into barrels and placed shulker boxes; the shulker box lid closes after use.
- Vanilla mode switches the mod off. Everything is configurable in Mod Menu or `config/bundlerefs.json`.
- Headless game tests (`npm test`) and a manual client checklist.

### Development history (before 1.0.0)
- 0.1: bundle contents count as present for golem deliveries.
- 0.2: bundle only mode.
- 0.3: Mod Menu screen and Vanilla mode, then barrels and placed shulker boxes as destinations.
