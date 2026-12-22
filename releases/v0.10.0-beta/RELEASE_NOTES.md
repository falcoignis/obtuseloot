# ObtuseLoot: next release (draft)

Rename this folder to the release tag when the version is set; `release.yml` publishes it as the release text.

**For:** Paper or Purpur 26.2, Java 25.
**Data:** formats changed. Files from 0.9.50-beta are refused, not converted; start with an empty plugin folder and database.

## For players

- Swords, axes, pickaxes, shovels, hoes, maces, spears, bows, crossbows, tridents, armor, elytra and shields can turn out to be artifacts. Their name, story and abilities are on the item, each ability with a line on how to use it.
- Abilities do real things in the world: replanting crops, reading blocks, sensing trails, movement and more. The first social one names the people you meet in your chunk.
- An artifact keeps its abilities until its genes change through use. It never changes because you looked at it or the server restarted.
- Artifacts with enough history awaken and later converge. Your item stays your item. Its name, story and abilities change.
- Names you give an item on an anvil and lore from other plugins are kept.

## For server owners

- `/ol reload` checks `config.yml` first, applies what can change while running, and names the settings that need a restart.
- `obtuseloot.debug` is given to nobody by default, operators included. The console can always use it.
- Storage problems at startup stop the plugin instead of starting empty. If a player's data can't be read later, that player's artifacts are left alone and retried.
- SQLite and MySQL 8 work with the drivers Purpur 26.2 includes. One connection is kept open and unchanged items are not saved again; the `mysql.connectionPool` settings are gone. YAML files are replaced in one step, so a crash cannot leave half a file.
- The built-in web server is gone. `/ol debug dashboard` writes a static HTML report from the items players have equipped.
- The niche and lineage state is saved and runs on game time, so a stopped server doesn't age it.
- Copies of the same artifact are reported in the server log, with both players' names. One copy works at a time and nothing is deleted.
- Offers placeholders through PlaceholderAPI, takes permissions from LuckPerms and leaves AuraSkills XP alone. None of them is required.

## Known limits

- A duplicated artifact is noticed only while both copies are equipped.
- Arriving in a chunk on a vehicle doesn't count as meeting someone.
- Balance comes from simulation and small test servers, not from a busy one.
