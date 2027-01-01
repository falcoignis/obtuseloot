# ObtuseLoot

**ObtuseLoot** is a Paper/Purpur plugin that turns weapons, tools and armor into **artifacts**: items with a name, a story
and abilities of their own that evolve from how players use them.

No table decides what an artifact can do. It remembers what was done with it, and over time that history changes what it can do.
New artifacts inherit from the ones that did well nearby.

> Version **0.10.0-dev**, for Paper or Purpur 26.2 and Java 25. **In development, not released yet.** See the [draft release notes](releases/unreleased/RELEASE_NOTES.md).

---

## How it plays

1. **Find one.** Equipment from generated chests and trial vaults, what monsters came with, and what you enchant at a
   table is an artifact. Its text says what it can do.
2. **Use it.** Its abilities replant crops, read blocks and animals, vault you over what you strike, hang an arrow in the
   air, or look for things its lineage learned to look for. Some mark a block, and other players' artifacts can lead them
   there.
3. **It changes.** Fighting and surviving shape its reputation and genes, and with them how well its abilities
   work. New loot nearby can inherit the abilities people really used, with small changes.
4. **It becomes something.** With enough hard-won fights an artifact awakens, and after a boss kill many kinds can converge
   with a second theme. The item itself stays the same item.

`/ol info` shows the artifact in your hand. Its name has the colour of its rarity, and its text says how rare it is,
which traits it inherited and what each ability does; see [how an artifact looks](docs/look.md). Nothing has to be
downloaded for any of it.

---

## Install

1. Put the jar in the server's `plugins/` folder.
2. Start the server once.
3. Look through `plugins/ObtuseLoot/config.yml`: choose the storage, and change what you like.
4. Restart, or use `/ol reload` for settings that don't need a restart. It says which ones do.

PlaceholderAPI, LuckPerms and AuraSkills work with it, and none is required. See
[plugin compatibility](docs/plugin-compatibility.md). Abilities ask claim plugins before they act:
[protection](docs/protection.md).

All commands and permissions: [commands and permissions](./commands%20and%20permissions.md).

### Storage

| `storage.backend` | Where artifacts are kept |
|---|---|
| `yaml` (default) | Files in the plugin folder |
| `sqlite` | One database file |
| `mysql` | A MySQL 8 server |

Every server needs a storage of its own, behind a proxy too: servers that share one overwrite each other's data.
If the chosen storage can't be opened, the plugin turns itself off. It never falls back to another one.

### Reports

`/ol debug dashboard` writes an HTML dashboard from the items players have equipped. It goes to `paths.analyticsRoot`, by
default `plugins/ObtuseLoot/analytics`, together with the telemetry the plugin keeps. Nothing is served over HTTP.

---

## How it works

```mermaid
flowchart TD
    A[A player uses an artifact]
    B[Reputation, memory and measured ability results]
    C[Genes change: drift, awakening, convergence]
    D[New abilities, name and story]
    E[Good results make an artifact<br/>a likelier parent for new ones]

    A --> B --> C --> D --> A
    B --> E --> A
```

- **Identity.** Every artifact has its own seed, genome, reputation and history, saved with the item's key.
- **Measured results.** What counts when a new artifact picks a parent is what a holder asked an ability for with a
  click, and what they went on to deal with after an ability told them of it or did something to it. What an item
  does by itself counts once trials on the server have shown that holders fare better with it. Abilities pass on with
  small changes, and now and then one that served somebody else near by joins them. The first abilities of an item without a
  parent still depend on hand-set weights. In a test world the owner's conditions for open-ended evolution hold; that
  is a model, not proof on a server, and the selection aids remain on. See [the measurements](docs/open-ended-evolution.md).
- **Ecology.** Artifacts used in similar ways share a niche and compete, and related artifacts form lineages.

The code starts in `obtuseloot.ObtuseLoot`; `src/main/java/obtuseloot/bootstrap/` puts the parts together. The same engine
runs without a server in `simulation/world-simulation-lab/`, for experiments.

---

## Build

Needs Java 25 and Maven 3.9 or newer.

```bash
mvn -B -ntp clean package          # quick tests, about a minute
mvn -B -ntp clean package -Pfull   # with the long simulations, as in CI
```

The jar is `target/ObtuseLoot-0.10.0-dev.jar`.

---

This is an alpha, for test servers: balance, reports and saved formats can change between versions.

License: see [`LICENSE`](./LICENSE).
