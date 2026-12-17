# Heraldry (for Arbor)

Coats of arms for players, shown on maps that unmodified Minecraft 26.3 clients see in hand and in item frames. An
[Arbor](https://github.com/Arborworks/arbor) mod (needs Arbor 0.9.0 or later), a port of the documented behaviour of the DPC plugin
[Heraldry](https://github.com/Dans-Plugins/Heraldry) (its code was not used). Faction arms are left out: Arbor's nations offer no API yet.

## Install

Put `heraldry.jar` in the server's `mods/` folder with Arbor 0.9.0 or later (`./gradlew jar` builds it against an Arbor checkout:
`ARBOR_REPO=<path> ./check.sh`). The import folder `arbor-data/heraldry/import` is made at start.

## Commands

| Command | Who | What it does |
|---|---|---|
| `/heraldry` | everyone | Shows the words to use |
| `/heraldry view [player]` | everyone (others: operators) | Says what arms a player has |
| `/heraldry design` | everyone | A form (the game's own dialog): division, two tinctures, a charge and its tincture |
| `/heraldry simple <division> <tincture> <tincture> <charge> <tincture>` | everyone | The same by command |
| `/heraldry set <file> [player]` | operators | Arms from a PNG in the import folder |
| `/heraldry files` | operators | Lists the PNG files that can be imported |
| `/heraldry issue [player]` | everyone (others: operators) | Gives a map of the arms; limited (below) |
| `/heraldry clear [player]` | everyone (others: operators) | Removes the arms and empties the issued map |

Permission nodes: `heraldry.view`, `heraldry.design`, `heraldry.issue` (everyone), `heraldry.set` (operators; also lets a player act on others).

Words: divisions plain, pale, fess, bend, saltire, chevron, quarterly; tinctures or, argent (metals), gules, azure, vert, sable, purpure
(colours); charges none, cross, saltire, chevron, roundel, lozenge, star, crescent, bordure. The charges are plain shapes drawn by the mod.
The rule of tincture (colour not on colour, metal not on metal) is shown as a note after saving; `enforce-rule-of-tincture=true` refuses instead.

## Importing a PNG

Place the file in `arbor-data/heraldry/import`, then `/heraldry set arms.png Anna`. The name uses letters, digits, `.`, `-`, `_`, starts with a
letter, digit or `_`, ends in lower-case `.png`, and names no folder. Before decoding, the file size (default 1 MiB) and the width, height
(2048) and pixel count (4 million) are read from the file's own header; a link out of the folder, a text file, a cut-off file or a too large
image is refused with the reason. The image is fitted into 128 x 128 keeping its proportions and drawn in the nearest of the game's 61 map
colours (no dithering; transparent pixels stay transparent). A copy is stored, so the file can be removed afterwards.

## The maps

A map is named `Arms of <player>` with the lore `Arms of a player` and `Issued by Heraldry`. Each player has one map id: changing arms
redraws it, and every copy follows it. Maps are normal locked maps saved by the game (`data/map_<id>.dat`), so after removing the mod the
maps still show the arms and the world loads as before. Issuing is limited per player to `issue-max` (3) per `issue-window-seconds` (600),
counted in memory.

## Config (`config/heraldry.properties`)

`import-folder`, `max-file-bytes`, `max-image-side`, `max-image-pixels`, `enforce-rule-of-tincture`, `issue-max`, `issue-window-seconds`.

## What differs from the plugin

No faction arms; no importer of the plugin's saved data (arms are set again); simple arms and the rule of tincture are new; arms are
stored in Arbor's player data, not in `plugins/Heraldry`; SVG is not read.

## Removal

Delete the jar. The maps stay in the world as ordinary maps; `arbor-data/heraldry/` holds the stored arms and can be deleted.

## Tests

`scripts/unit-test.sh` (no game); `scripts/run-heraldry-test.sh` runs a real server and is not yet run.

Licence: see LICENSE.
