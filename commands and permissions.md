# Commands and permissions

`/ol` is short for `/obtuseloot`. `/ol help` lists only the commands you may use. The plugin asks for permission per
command, not for `/ol` as a whole.

## For everyone

| Command | What it does | Permission |
|---|---|---|
| `/ol help` | Show the commands you can use | `obtuseloot.help` |
| `/ol info` | Show the artifact you are holding: its name, story and abilities | `obtuseloot.info` |
| `/ol ecosystem [health]` | Show how many artifacts are in use and their most common abilities | `obtuseloot.info` |
| `/ol ecosystem environment` | Show the current season and which traits it favors or holds back | `obtuseloot.info` |

## For administrators

`[player]` can be left out by a player to mean themselves. The console must name an online player.

| Command | What it does | Permission |
|---|---|---|
| `/ol reload` | Check and reload `config.yml`. Storage, paths, safety and cache size need a restart, and it says so | `obtuseloot.admin` |
| `/ol refresh [player]` | Rebuild the text of a player's held artifact. Its genes and abilities don't change | `obtuseloot.admin` |
| `/ol reset [player]` | Save a player's artifact data and load it again. Nothing is lost | `obtuseloot.admin` |
| `/ol dashboard` | Show `/ol ecosystem`, the safety metrics and where reports are | `obtuseloot.admin` |
| `/ol ecosystem map [lineage\|species]` | Show ecosystem hotspots as particles that only you see | `obtuseloot.admin` |
| `/ol ecosystem map genome <trait>` | Show hotspots of one gene | `obtuseloot.admin` |
| `/ol ecosystem map off` | Stop the map | `obtuseloot.admin` |
| `/ol ecosystem dump` | Write a JSON snapshot of the safety metrics | `obtuseloot.admin` |
| `/ol ecosystem reset-metrics` | Clear the safety metrics | `obtuseloot.admin` |
| `/ol addname <pool> <value>` | Add a name part to `prefixes` or `suffixes`, for new artifacts | `obtuseloot.edit` |
| `/ol removename <pool> <value>` | Remove a name part. Existing artifacts keep their names | `obtuseloot.edit` |
| `/ol give <player>` | Give a new artifact. It drops at their feet if the inventory is full | `obtuseloot.command.give` |
| `/ol give-specific <player> <archetype\|family>` | Give a new artifact of one equipment type or ability family | `obtuseloot.command.givespecific` |

The safety metrics are filled by the offline ecosystem simulator only, so they are empty on a running server.

These act on the artifact in your own hand, so the console can't use them:

| Command | What it does | Permission |
|---|---|---|
| `/ol convert` | Turn held ordinary equipment into an artifact | `obtuseloot.command.convert` |
| `/ol reroll` | Give the held artifact a new identity on the same equipment | `obtuseloot.command.reroll` |
| `/ol inspect` | Show identity details | `obtuseloot.command.inspect` |
| `/ol debug-profile` | Show detailed diagnostics | `obtuseloot.command.debugprofile` |
| `/ol dump-held` | Write a snapshot of it to the server log | `obtuseloot.command.dumpheld` |
| `/ol force-awaken` | Awaken it, if it hasn't awakened and a path fits it | `obtuseloot.command.forceawaken` |
| `/ol force-converge` | Converge it, if a path fits it | `obtuseloot.command.forceconverge` |
| `/ol repair-state` | Rebuild its name, text and other derived data | `obtuseloot.command.repairstate` |

## Permissions

| Permission | Default | Notes |
|---|---|---|
| `obtuseloot.help`, `obtuseloot.info` | everyone | |
| `obtuseloot.abilities` | everyone | Turns every ability on or off for a player |
| `obtuseloot.ability.<id>` | everyone | Turns off one ability when denied, for example `obtuseloot.ability.mobility.fleetfoot` |
| `obtuseloot.admin` | operators | |
| `obtuseloot.edit` | operators | Both name pools |
| `obtuseloot.edit.prefixes`, `obtuseloot.edit.suffixes` | operators | One name pool |
| `obtuseloot.command.*` | operators | One permission for each command above |
| `obtuseloot.debug` | nobody | Everything under `/ol debug`, operators included. The console can always use it |

Denying an ability also works on operators. A change takes effect within a second.

Ability ids: `mobility.fleetfoot`, `mobility.double_jump`, `precision.material_insight`, `mobility.footprint_memory`,
`survival.gentle_harvest`, `survival.weather_omen`, `survival.herd_instinct`, `social.witness_imprint`,
`engineering.redstone_sympathy`, `perception.sense` (every sense, such as Wheat Sense).

## Debug commands

For testing on a server where progress doesn't matter: many of these change artifacts for good. `/ol debug help` lists
them all.

| Commands | What they do |
|---|---|
| `debug inspect`, `ability`, `memory`, `lineage`, `lore`, `artifact`, `subscriptions`, `projection` | Show internal state |
| `debug ecosystem health [player]` | Show measured local ecology around a player: [guide](docs/local-ecosystem-health.md) |
| `debug ecosystem bias`, `debug ecosystem balance`, `debug genome interactions` | Show trait statistics |
| `debug dashboard` | Write the HTML dashboard and heatmap from the items players have equipped |
| `debug persistence` | Show the storage in use |
| `debug save`, `debug reload` | Save a player; the same as `/ol reload` |
| `debug rep`, `seed`, `archetype set`, `path set`, `instability clear`, `reset` | Change stored values |
| `debug evolve`, `drift`, `awaken`, `fuse` | Run one step of the engine |
| `debug simulate …` | Play through hits, kills, movement and other events without a fight |

## Placeholders

With PlaceholderAPI: `%obtuseloot_equipped_count%`, `%obtuseloot_integration_<plugin>%` and
`%obtuseloot_<slot>_<field>%`.

- Slots: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`
- Fields: `present`, `name`, `abilities`, `passives`, `generation`, `reputation`, `evolution`, `lineage`, `seed`, `key`
