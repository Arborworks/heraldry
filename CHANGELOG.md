# Changelog

## 0.1.0

First version, an Arbor port of the documented behaviour of the DPC plugin Heraldry (no code of it was used).

- `/heraldry view [player]`, `design` (a form), `simple <division> <tincture> <tincture> <charge> <tincture>`, `set <file> [player]` and
  `files` (operators), `issue [player]`, `clear [player]`.
- Arms from a PNG in the import folder: file size, dimensions and pixel count are checked from the PNG header before anything is decoded;
  names with a path, a link out of the folder or a wrong extension are refused with a reason.
- Simple arms without a file: a field division, two tinctures and one charge from the mod's own plain shapes, drawn in code on a heater
  shield. The rule of tincture is checked and shown as advice (`enforce-rule-of-tincture` makes it a refusal).
- One map id per player (Arbor's map images, 0.9.0): changing arms redraws every issued map and its copies. The map is a normal locked
  map of the world, so it stays when the mod is removed. Arms and the map id survive a restart (player data).
- Issuing is limited per issuer (`issue-max` per `issue-window-seconds`, default 3 per 10 minutes; in memory).
- Not in this version: faction arms, SVG import, an importer of the plugin's data. See docs/arbor-api-gaps.md.
- Proof: `scripts/unit-test.sh` (156 checks). `scripts/run-heraldry-test.sh` (real server) is written and not yet run.
