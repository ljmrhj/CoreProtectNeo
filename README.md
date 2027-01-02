# CoreProtect Neo

Chinese documentation: [README.md](README.md)

> [!IMPORTANT]
> **AI Production Statement: This mod uses AI to participate in code writing and documentation.** AI-generated or modified content is tested and reviewed by the project maintainers, who bear the final maintenance responsibility.

## !!! WARN:THIS MOD WAS MADE BY AI !!!

> A NeoForge 1.21.1 port of CoreProtect 24.1: block protection, action logging, lookups and rollbacks.
>
> Configuration keys, language files (14 locales), database schema, commands and message text all
> match the original plugin.

---

## 1. What this is

The original CoreProtect is a Paper/Spigot plugin. This project ports it to NeoForge:

- **Original core kept**: database layer, write queue, language phrases, config keys, SQL statements
  and column order are all taken from the original plugin.
- **Platform layer replaced**: Bukkit events became NeoForge events, and the Bukkit world/item/block
  APIs were replaced with Minecraft/NeoForge APIs.
- **Identical messages**: every command response comes from the original `Phrase` entries and
  `lang/*.yml` files.

modid: `coreprotect` | version: `24.1-neoforge` | package: `net.coreprotect`

---

## 2. Requirements

| Item | Requirement |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.228 or newer |
| Java | 21 |
| Server | **Required** — all logging and commands run server side |
| Client | Optional — the mod has no client-only features |
| Database | Built-in SQLite (default), MySQL optional |

---

## 3. Installation and data folder

1. Put `coreprotect-24.1-neoforge.jar` into the server's `mods` folder.
2. Start the server once. A `coreprotect/` folder is created in the server directory:

| File / folder | Purpose |
|---|---|
| `config.yml` | Configuration (same keys as the original) |
| `database.db` | SQLite database (not created when MySQL is used) |
| `blacklist.txt` | Optional ignore list |
| `lang/` | Optional custom phrases and translations |

3. After editing `config.yml`, run `/co reload` or restart the server.

---

## 4. Logging coverage

| Type | Status |
|---|---|
| Block placing and breaking | Implemented |
| Container transactions (per-item changes; chests, barrels, shulker boxes, furnaces, hoppers, ...) | Implemented |
| Item drops and pickups | Implemented |
| Entity kills (player kills, mob kills, natural deaths) | Implemented |
| Player login/logout sessions | Implemented |
| Chat messages | Implemented |
| Natural changes (leaf decay, crop growth, fire, pistons, fluids) | Partially implemented: explosions and farmland trampling done, the rest pending |
| Explosions (TNT, creepers, end crystals, beds, ...) | Implemented (`#tnt` / `#creeper` / `#explosion` user markers, `explosions` switch) |
| Farmland trampling (including the crop above) | Implemented |
| Skulls (player head owner) | Implemented: a `skull` row is written on place/break and its id stored in `block.data` |
| Sign text | Pending: `SignStatement` is ported, but NeoForge has no SignChangeEvent — needs a mixin or polling listener |
| Hopper and dispenser transfers | Pending |
| Player commands | Implemented (NeoForge `CommandEvent`, no mixin needed) |

Every logger respects the switches in `config.yml` (`block-place`, `block-break`, `item-transactions`,
`entity-kills`, `player-sessions`, `player-messages`, ...) with the same names and meaning as the
original.

---

## 5. Differences from the original

The following features are not ported yet and do not affect the core logging, lookup and rollback
functionality:

- WorldEdit and FAWE change logging (no equivalent plugin ecosystem on NeoForge)
- bStats metrics (the port sends no telemetry at all)
- AdvancedChests compatibility
- API classes: `LookupFilter`, `LookupOptions`, `UsernameAPI` — they need Bukkit `Material`/`World`
  replaced with registry names and dimension ids
- Sign text recording (NeoForge has no SignChangeEvent); skull owner recording is implemented, but restoring skull owners / sign text during rollback is not wired yet
- Legacy database upgrade scripts 2.11 to 2.20, which need a rewrite to migrate very old databases;
  the files currently live in `src/pending-java`
- The inspector currently shows a single position's history on right-click; the original offers a
  clickable paginated list with separate interaction and container tabs

---

## 6. Porting progress

| Stage | Content | Status |
|---|---|---|
| 1 | Project skeleton, language files, platform independent code | Done |
| 2 | Configuration system and database layer (tables, connection pool, statements) | Done |
| 3 | Queue and consumer engine, block/session/chat logging | Done |
| 4 | Container transactions, item and entity kill logging | Done |
| 5 | Lookup engine, rollback and restore, `/co` command set | Done |
| 6 | Inspector `/co i`, purge `/co purge` | Done |
| 7 | Lookup pagination, `/co tp`, item pickups | Done |
| 8 | Natural changes, hoppers and dispensers, command logging, API layer, signs and skulls | **In progress**: command logging, explosions, farmland trampling and skull recording done; leaf decay/fire/pistons/fluids, hoppers, API layer and sign text pending |

//TODO:Supports versions 1.20.1 Forge, 1.21.1 Fabric, and 26.1 NeoForge/Fabric
