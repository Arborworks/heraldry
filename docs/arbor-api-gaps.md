# Arbor API gaps met by Heraldry

Heraldry uses only Arbor's public API. What was missing, and what was done instead:

- **Faction (nation) arms.** Arbor's nations mod offers no API yet, so arms belong to players only. Left out.
- **A mod data folder.** `ModContext` gives key-value data but no file path. The import folder is a path from the server's working
  folder (`arbor-data/heraldry/import`, key `import-folder`). A start script that changes folder needs the key set.
- **Offline players.** `/heraldry set` and `issue` need the target online (the same as the DPC plugin). A lookup of an offline player's
  id by name for a mod would allow `set` for them.
- **Recognising a map item.** `ItemView` has no map id, so Heraldry cannot say "this held map is X's arms". Maps are labelled by
  name and lore only; the id is stored against the owner.
- **Cartography copies.** A copy cannot be prevented (the MVP asks whether it needs to be); every copy shares the id and is redrawn
  with it, which is the behaviour wanted here.
