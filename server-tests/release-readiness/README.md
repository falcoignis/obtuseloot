# Disposable release-readiness test

Checks the features added after `0.9.50-beta` on a real Purpur server with one or two protocol clients: the text on
found and enchanted items, Witness Imprint, duplicate copies, hand-over, shared recovery, the operator map, command
permissions, and everything that must survive a restart on YAML, SQLite and MySQL.

Use it only on a fresh, explicitly authorized, unpublished server. Never install it on an existing world: the probe
creates synthetic gear, grants OP, rewrites terrain and shuts the server down. A failed expectation is a finding for the
owner. Do not change production code or these expectations to obtain a pass; keep failing evidence separately.

## Isolation

`run.sh` starts every server in its own Linux network namespace that contains only a loopback interface, so nothing
inside it can reach, or be reached from, any other network. The server binds `127.0.0.1:25598`, RCON and query are
off, offline mode is used only there, the world is an empty flat world, and every process has a finite deadline.
MySQL, when tested, is a throwaway instance inside the same namespace. This replaces the Docker containers of the older
probes where no Docker daemon is available; the server build, Java version and client dependencies are the same.

    run.sh <work-dir> storage <yaml|sqlite|mysql>    # core and probe only: seed, stop, start again, compare
    run.sh <work-dir> play <yaml|sqlite|mysql>       # two clients, then a restart with one of them
    run.sh <work-dir> fights <yaml|sqlite|mysql>     # four clients fight until their artifacts awaken and converge, then a restart
    ONLY='boots|copy' run.sh ...                     # only the matching client scenarios
    MINUTES=2 run.sh ... fights ...                  # stop fighting after two minutes instead of twelve
    COMPANIONS=<dir> run.sh ... play ...             # also copy that folder's contents into plugins/
    AUTOSAVE=3600 run.sh ...                         # the plugin's save interval in seconds (300 as shipped)

`<work-dir>/dl` holds the verified `purpur.jar`, `viaversion.jar`, `viabackwards.jar` and any companion plugins,
`<work-dir>/base` the prepared server libraries, `<work-dir>/client` the installed client dependencies of
`../double-jump/package.json`, and `<work-dir>/jars` the production JAR and the compiled probe.

## Expectations, written before the first run

Storage (`storage`, no optional plugin and no player):

- S1. The core enables on each storage type with ViaVersion, ViaBackwards, LuckPerms, PlaceholderAPI and AuraSkills absent.
- S2. After a stop and start, 40 items keep their seed, genome revision, genes, name, abilities, holder, parent and
  recovery deadline.
- S3. Local reproductive evidence, niches grown from splits, lineage identities, split species and each item's own species
  are identical after the restart. The root species of a lineage nobody uses is forgotten on purpose since 0.10.0.
- S4. Neither start logs a warning, an error or an exception from ObtuseLoot, and both exit with status 0.

Items (`play`):

- I1. Every single equipment item in a naturally generated End City chest reaches the client with an artifact name and an
  `Abilities` list or `No abilities have formed yet.`; other loot has no ObtuseLoot text; enchantments are unchanged.
- I2. An item enchanted at a table by the client keeps its new enchantments and receives the same text.
- I3. After the client takes a found item, `/ol info` prints the same name and lines as the item shows.
- I4. A name set in an anvil is kept when the abilities are rendered again; other lore lines are kept.
- Pictures (added 2026-12-25 on the owner's instruction "you need to have the script take screenshots or something so you
  can test tooltips etc."). No game client with a screen runs here, so a run keeps what the two players were sent and
  draws it: for every artifact a player held, its tooltip (name, enchantments, the plugin's lines, and the game's own
  "When in Main Hand" lines); every different chat line, line above the hotbar and bar title. The client writes
  `look-play.json` and `look-restart.json`; `run.sh` draws them with `render/render.cjs` into `look-play/` and
  `look-restart/` in the run's directory: one picture per tooltip, `chat.png`, `actionbar.png`, `bossbar.png`, an
  `index.html` with all of them, and `report.json` with every line's width in the game's pixels and warnings (a tooltip
  too wide for a small window, a chat line that wraps, a name that would be italic, a line in the game's default purple).
  Colours, sizes and line breaks are the game's, from measurements of the 26.2 client; letter shapes are a stand-in font
  (`render/README.md` says what is exact). The pictures are for looking at. No check passes or fails by them, and a run
  prints `LOOK` with their number and place.
- L1. The look of an item (added 2026-12-25 with the look, before its first run). The held artifact's name begins with
  the colour of its rarity; the first line of its text is the rarity with its sign in that colour (`◇ Common`,
  `◆ Uncommon`, `✦ Rare` or `★ Epic`), a dot and what the item is; the game's own rarity on the item is the same one;
  the second line names three traits; and under `Abilities` every ability is listed in gold after `▸`.
  Two script mistakes in its first two runs (2026-12-25), changed before the third; what is expected of the plugin is
  unchanged. The probe asked the item whether it carries a rarity of its own, and the game keeps none on an item whose
  rarity is the one its material has anyway (a common axe), so it now reads the rarity the item has in effect. And the
  check took the second line of a wrapped hint for an ability, because that line begins with its colour and then the
  indent; it now looks at the text without colours.
- I5. `/ol force-awaken` and `/ol force-converge` keep the material, enchantments, damage and storage key. A second later,
  and after the restart, the item is still awakened and converged, and its text names no other equipment and no internal id.
- I6. An ordinary melee kill by an item with enough history awakens and converges it, with the same guarantees.

Trial vaults and spawners (added for 0.10.0, before their first run):

- V1. Ordinary and ominous vaults opened with their key: every single equipment item is an artifact of the player who opened
  the vault, and lies in the world or in their inventory with an artifact name and the text of I1. Other loot has no
  ObtuseLoot text. Types, amounts and enchantments are what the vault rolled.
- V2. After the player picks such an item up and holds it, `/ol info` prints the same name and lines as the item shows.
- V3. A trial spawner whose reward holds equipment gives artifacts too, held by nobody until someone uses them.

What players read (added for 0.10.0, before the first run):

- M1. A zombie that came with an iron helmet drops it. It has no artifact identity on the ground, and becomes an artifact of
  the player who picks it up, with readable text. A new iron helmet and the iron boots that the zombie had picked up stay
  ordinary, and so does the golden axe that an allay was given. (Changed on 2026-12-23 with the code: before, a monster's sword
  became an artifact when it dropped, and an identical new piece that it had picked up could become one too. The first run of the new check also counted the
  zombie's rotten flesh, and a later one a carrot that a zombie drops now and then. Both were mistakes of the script; it now
  counts the three kinds of equipment only. A third, on 2026-12-23: an allay always drops what it holds, and about one death
  in twelve the game's general rule for a mob's hand drops it once more, so two ordinary axes lay there. The probe now
  sets that chance to zero.)
- T1. No line on an item is longer than 40 visible characters, and none holds an internal id, a `[` tag or an underscore.
- T2. An awakening and a convergence tell the player `Your <kind> awakened: <name>` or `converged`, then one or two whole
  sentences on a line of their own.
- T3. A normal player's `/ol info` with an empty hand says where artifacts come from, and `/ol ecosystem` counts at least
  one artifact in use while they hold one. Tab completion offers a normal player only `help`, `info` and `ecosystem`.

- T4. Footprint Memory (no point yet, marking, the way back), Herd Instinct (adult and young) and Weather Omen (clear and
  rain) each answer once, in words: no `true`, `false`, `null`, brackets or underscores.

Witness Imprint:

- W1. When a player walks into the holder's chunk the holder gets exactly one `Witness Imprint: <name> shares this chunk`.
  The visitor, who has no such item, gets nothing.
- W2. Leaving and returning at once is not announced again.
- W3. Arrival by teleport and by joining the server is announced once each.
- W4. Two holders each see the other named.
- W5. A player standing in the next chunk, an invisible player, a spectator and a player hidden from the holder are never
  named.

Copies and hand-over:

- D1. Two copies on one player: one click gives one Material Insight report, and within three seconds the holder gets
  exactly one message that the copy is dormant. The server logs one matching warning.
- D2. A copy on a second player: that player gets one dormant message, `/ol info` says it is dormant, and clicks give
  nothing; the first player gets no message and their copy still works. The log names both players once.
- D3. When the first copy is put away, the second works.
- D4. Dropping an item and another player picking it up gives no duplicate message or warning. The item works for the new
  holder with the same identity.

Abilities:

- A1. Gentle Harvest does not replant while its item is recovering from Material Insight, and replants, using one seed,
  once the recovery is over.
- A2. Fleetfoot boots raise movement speed by 5% (0.1 to 0.105) and taking them off restores 0.1.
- A3. Redstone Sympathy reports a comparator with its mode as it was before the click.

Commands:

- C1. A normal player's `/ol help` lists `help` and `info` and does not list `give`, `reload` or `debug`.
- C2. An operator without `obtuseloot.debug` is refused `/ol debug help`; the console may use it.
- C3. A normal player is refused `/ol ecosystem map`. An operator gets particles that no other player receives, and no
  entity is added to the world; the action bar says how far the strongest spot is, without an id; `/ol ecosystem map off`
  stops them.
- C4. `/ol reload` succeeds and abilities still work afterwards.

Real fights (`fights`, added for 0.10.0, before the first run). Four players each turn an ordinary weapon into an
artifact with `/ol convert` and fight waves of zombies with attack and bow packets, each with their own habits. The probe
only spawns enemies, and heals and arms the player between waves. It never touches an artifact's progress.

- N1. At least two of the four artifacts awaken within twelve minutes, and none does before its first kill.
- N2. No artifact converges before its player kills a boss. After boss kills at least one of the four converges.
- N3. Each change keeps the material, enchantments and storage key, and tells the player once, as in T2. The item's text
  meets T1, and `/ol info` prints the same name and lines as the item shows.
- N4. After a restart every artifact is the same as before, kills and memories included, and `/ol info` prints the same.
- N5. No warning, error or exception from ObtuseLoot.

Restart with a player:

- R1. After a stop with both players online, the first player rejoins with the same held item, `/ol info` text, and a
  working ability; movement speed is 0.1 without the boots.
- R2. The only ObtuseLoot warnings in the whole session are the two duplicate reports of D1 and D2, and there is no
  exception.
- R3. A mark left before the stop is still there: another item tells the way to it, and breaking the ore makes both items
  possible parents. (Added 2026-12-23, before its first run. That run expected 21 to 23 blocks where the player stood 24 away.)

With LuckPerms, PlaceholderAPI and AuraSkills installed (`COMPANIONS=<dir> run.sh ... play ...`):

- X1. All three are enabled, `%obtuseloot_integration_<name>%` is `true` for each, and R2 still holds.
- X2. Denying `obtuseloot.ability.mobility.fleetfoot` through LuckPerms removes the boots' speed even from an operator;
  removing that entry gives it back.
- X3. PlaceholderAPI shows the worn boots' abilities and an equipped count of 1.
- X4. AuraSkills leaves the walking speed alone: 0.1 without the boots, 0.105 with them, 0.1 again afterwards.
- X5. Every other expectation above still holds.
- X6. More placeholders (added 2026-12-24 with the closer integration, before their first run). Boots whose ability
  holds two charges: `%obtuseloot_feet_charges%` ends in ` 2/2`, `feet_ready` is `true`, `feet_recovery` is `0`,
  `feet_awakened` and `feet_converged` are `false`; after one jump the charges end in ` 1/2`. An empty slot gives an
  empty string for its charges and `false` for `ready`.
- X9. Rarity and traits (added 2027-01-01, before its first run). `%obtuseloot_feet_rarity%` and
  `%obtuseloot_feet_traits%` give a word for worn boots and an empty string for an empty slot, never the placeholder
  itself.
- X7. The line above the hotbar with AuraSkills installed (added with X6). AuraSkills owns that line for health and
  mana and writes it all the time; what the plugin has to say is sent through it. That jump throws the player and puts a
  line ending in `· 1 of 2 charges` above the hotbar; for two and a half seconds after it nothing else is written
  there, and within six seconds AuraSkills writes its own line again. (Corrected 2026-12-25 after the first runs: the
  script had asked for exactly one line in the second after the jump, and AuraSkills' own line, written just before
  ours, was counted against it. Ours had arrived. The corrected script then read "nothing else for two and a half
  seconds" after three commands that together took longer than that; it now goes by the time each line arrived.
  The arrival times of that run already showed what is expected: AuraSkills' line every quarter of a second before
  ours, then nothing for 3.0 seconds, then its line again.)
- X8. A LuckPerms context (added with X6). A permission set to false in the context `obtuseloot:equipped=true` is
  refused to an operator who wears an artifact and held by the same operator once the boots are off.

Results beside LuckPerms 5.5.95, PlaceholderAPI 2.12.3 and AuraSkills 2.4.2 (2026-12-25, YAML, the `companions`
scenarios alone): X1 to X4 and X6 to X8 pass, 8 of 8 before the restart and 8 of 8 after. X6: `Springing Leap 2/2`,
`true`, `0`, `false`, `false`, then `Springing Leap 1/2`; an empty slot gives an empty string and `false`. X7:
AuraSkills wrote its line every quarter of a second, then ours arrived, then nothing for 3.2 seconds, then its line
again. X8: the permission was refused with the boots on and held with them off. X5, the whole kit beside the three,
was not run on this state. LuckPerms and AuraSkills fetch their libraries when they first start and the kit's server
has no network, so the first run found both disabled; the libraries were fetched once by starting them outside the
kit, and LuckPerms' `libs` folder is given with the plugins.

2027-01-01, the same three plugins and scenarios: on the build before the fix X9 fails, as it should
(`%obtuseloot_feet_rarity%` comes back as it was asked), 8 of 9; with it 9 of 9 (`Common`, `steady, hardy, unruly`), and
8 of 8 after the restart.

Senses and inheritance (`play`, added with inherited abilities, before their first run). The probe gives an item a sense with
a known program; everything after that is ordinary play.

- E1. After a chunk crossing, an item that looks for poppies names the nearest one with its distance and compass
  direction, in a bar at the top of the screen. Nothing appears in chat or above the hotbar. (Until 2026-12-24 the line
  stood above the hotbar. The owner then kept that line for changes of state, because their server always shows health
  and mana there. E2, E10, E11 and E12 read the top of the screen since then, and ask that nothing stands above the
  hotbar. Changed before the first run with the new place.)
- E2. The same poppy behind a wall is not told.
- E3. The item becomes a possible parent when its holder breaks that poppy, not when told, and not when they click another
  block.
- E4. A sense that names the clicked block answers two clicks on it and earns nothing from them. Breaking the block does.
- E5. Every item found beside parents descends from one of the items the place holds as a possible parent for this holder,
  the item that just earned credit is one of them, and all have at least one ability. Items are made twenty at a time until
  sixteen descend from that item, at most 240; of those some but not all have its sense unchanged.
  (**Rewritten 2026-12-25 on the owner's instruction to find the cause of its failures and fix it.** It used to say "of
  twenty items found beside a parent all descend from it". That is true only while no other item nearby has been of use.
  In a run of the whole kit the same player has farmed and looked at blocks on the same ground minutes before, and the
  plugin's rule is that a new item is meant for one of the kinds of thing its holder deals with, each kind equally likely,
  and descends from an item that was of use for that kind (`LocalInheritancePool.selectionCandidates`). So the poppy item
  gets its share and not all twenty, which is the plugin doing what it is meant to do; the check held whenever the sense
  checks ran alone. The mistake was in the expectation, not in the plugin. The new wording is the same rule said for a
  place with several parents, and with only one parent it asks what the old one asked. Sixteen descendants, because about
  a third keep the sense, so fewer could all have changed by chance. What follows in brackets is the history of the old
  wording.) (Was: "Of twenty items found beside a parent all descend from it, some but not all have its sense unchanged,
  and all have at least one ability.") (Changed 2026-12-23 before the run, because the rule changed: a birth now changes one thing on average
  instead of half a thing, so about 8 of 20 keep a sense like this one. It was "more than half". That all descend from it is
  unchanged, and so is the open finding below.) (The rule changed again in the fourth round, before the run of that round: every sense
  now changes in one thing per birth on average. A sense with a single reading and no condition, as here, stays as it is
  when the change drawn is one it cannot take, so about a third of twenty keep it. The check itself is unchanged: some but
  not all.)
- E7. A sense that asks for the block two below the one clicked says nothing while solid ground hides it, and names it once
  the clicked column is open to view, with the way to it. (The way was added 2026-12-23 before the run: whatever a sense finds
  is now told with the way to it.)
- E8. A sense that remembers where its holder stands and tells the way back earns nothing while they stay there. Walking
  seven blocks away, asking, and walking back earns credit.
- E9. A sense that remembers a diamond ore marks it. The other player's item, which looks for marks on diamond ore, says
  nothing before that and gives distance and direction from 22 blocks away afterwards. When that player breaks the ore, both
  items become possible parents, and the mark is gone. (Added 2026-12-23, before its first run. In that run the test
  player only began to dig, so the ore was never broken; the player now finishes. The expectations are unchanged.)
- E10. A sense that has taken over Kindle. The travelling form (`on_world_scan … near:campfire[lit=false]:8.do-kindle`) says
  nothing and leaves an unlit campfire cold: by itself an item does nothing to the world. The click form
  (`on_block_inspect tell target/near:campfire[lit=false]:8.do-kindle`) does nothing while its holder is denied
  `obtuseloot.ability.survival.kindle`. With the permission, a right-click on another block lights the campfire, says
  "Campfire Kindle Reflex: campfire … blocks …, lit the campfire", and the item is a possible parent at once. (Added
  2026-12-23. Its first form expected the travelling sense to light the campfire, and that passed on YAML; a review then
  showed that such an act asks protection plugins for leave while its holder only walks past, so the rule and this
  expectation were changed before the next run.)
- E11. Two worn items whose senses both answer one chunk crossing: the client gets the first line and then, in the same
  tick, one line that holds both, joined by " · " and no longer than 80 characters. A new line takes the place of the
  one before, so sent apart the first would never be seen. (Added 2026-12-24, before its first run.)
- E12. The same with a second line that finds no room beside the first: only the first is sent. With the first item gone
  the second tells its line at the next crossing. (Added 2026-12-24, before its first run.)
- E6. After the restart a sense has the same program, and `/ol info` prints the same lines.

Abilities that act (`play`, scenarios `wards`, `strikes`, `harvests`, `gestures`, `company` and `moves`; added 2026-12-23,
before their first run). The probe gives an item exactly one ability and middling genes, so each does what the catalog says
by default. Blows in D1, D3, D5 and D6 come from the server's own damage call with the game's kind of damage, and the probe sets
health, food and blocks; everything else is done by the two players. Health does not mend by itself in these scenarios.

- D1. Feather Landing: a fall worth 7 points leaves 13 of 20 health without it and 19 with it, and the action bar says
  `Feather Landing: softened your fall`. A second fall right after costs the full 7.
- D2. Quench: a player set on fire loses health within a second and a half; with it they have lost none and no longer burn.
- D3. Deep Breath: drowning damage with no air left costs nothing, and a third of the air is back. (Changed before the third
  run because the ability changed: full air and a short recovery made it water breathing for good.)
- D4. Hardy Skin: leaning on a cactus for a second and a half costs health without it and none with it, and neither the
  action bar nor chat says anything. (Script mistake found in the first run and changed before the second: the probe dealt
  cactus damage itself, and the server calls damage "contact" only when a block did it, so the ability rightly did not
  answer. The player now leans on a real cactus. What is expected of the ability is unchanged.)
- D5. Soft Wings: a crash worth 10 points leaves 18.
- D6. Second Wind: a blow that leaves 12 health gives nothing; the next, which leaves 5, gives speed.
- D7. Marking Strike: a cow that the holder strikes glows, and the action bar says `Marking Strike: marked the cow`.
- D8. Staggering Blow: a cow that the holder strikes is slowed.
- D9. Grapple Strike: a cow struck while standing is no nearer afterwards; a cow three blocks away struck while sneaking is.
- D10. Guardian Strike: two husks are after the other player; once the holder strikes one, both are after the holder.
  (Changed before the third run because the ability changed: a monster turns on whoever strikes it anyway, so the ability
  now turns the others that hunt that player, and counts only then.)
- D11. Magnet Hands: the cobblestone from stone broken four blocks away lies on the ground without it and is in the
  breaker's inventory with it.
- D12. Smelter's Touch: iron ore drops one iron ingot and no raw iron.
- D13. Sapling Promise: an oak log on dirt, felled by a holder with two oak saplings, leaves an oak sapling standing there
  and one sapling in the inventory.
- D14. Kindle: an unlit campfire is lit after a right-click.
- D15. Nurture: wheat of age 3 stays as it is after a click, and has age 4 after a click while sneaking, which costs one
  point of food.
- D16. Twin Doors: opening one wing of a double door leaves both wings open.
- D17. Town Crier: when the holder clicks a bell, the other player, three blocks away, gets one line above the hotbar that
  begins `Town Crier: OLAlpha rings the bell`, and nothing in chat. (Changed before the third run because the ability
  changed: a chat line every ten seconds from a stranger was too loud.)
- D18. Stoke: a furnace that is cooking is at least 55 ticks further on a third of a second after the click.
- D19. Mender's Touch: the other player goes from 10 to 14 health and the holder from 20 to 16, and the other player is
  told who gave it.
- D20. Open Hand: sneaking and clicking the other player with three bread in the other hand leaves two and gives one. An
  artifact shield in the other hand stays where it is.
- D21. Pack Order: telling one of two own wolves to sit makes both sit.
- D22. Soothing Hand: an angry wolf that is after the holder is neither afterwards.
- D23. Shepherd's Call: two cows seven and nine blocks away come within four blocks in the four seconds after the holder
  clicks a third. (Until 2026-12-23 the check looked once, after four seconds. It failed in two of six runs with one cow some
  blocks off again, which is what a cow does that has arrived: it strolls on. The check now reads where both are every 0.4
  seconds and prints the whole way, so a cow that never came still fails it. What is expected of the ability is unchanged.)
- D24. Companion's Pace: a player who arrives in the chunk of a player wearing it has speed, and the wearer does not.
- D25. Night Eyes: sneaking by day gives nothing; at midnight it gives night vision.
- D26. Unhaunted: a phantom above a player is after them within eight seconds; above a wearer it is after nobody in that
  time.
- D27. Light Step: a three-block fall onto farmland leaves dirt without it and farmland with it.
- D28. Each of the seven worn abilities raises its attribute by the catalog's amount while worn, and the attribute is back
  where it was once the item is off.
- D29. Shared Meal: when the holder, at 10 food, eats bread, they have 15 and the other player beside them goes from 10 to 12.
- D30. Nursery: the calf of two cows that the holder fed is between 16,000 and 17,500 ticks from grown instead of 24,000.
- D31. Slide: sneaking while standing gives no push; sneaking while sprinting gives one.

Script mistakes found in the second run and changed before the third; what is expected of the abilities is unchanged. D20:
the click packet itself says whether the player sneaks, and the script's said no, so the server stood the player up. D22: the
server was in peaceful, where nothing stays after a player, so the wolf was angry at nobody. D26: Paper lets phantoms come
only for players who have not slept for three days, so no phantom came for the bare-headed player either; the probe now sets
that time.

Found when the three storage types first ran at once (2026-12-23). D30 on YAML: the probe counted every young animal in the
world, and a wild one that had wandered near was taken for the calf before the cows had bred; it now counts calves on the
platform. A script mistake. D23 on YAML: one of the two cows did not come. An animal told once to come can take up its own
wandering on the way, so the ability now calls again every half second for three seconds. A product fault, fixed. The cost
measurement of chunk crossings did not finish on MySQL with three servers on four processors; it is measured alone.

Added 2026-12-23 after the first full runs and before their own first run:

- D32. Clean Blood: a pufferfish gives hunger, nausea and poison; with the ability, two of the three.
- D33. Reaper's Reach: what a cow slain three blocks away drops lies on the ground without it and is in the slayer's
  inventory with it, and nothing is left on the ground.
- D34. Smoke Veil: after a husk's blow that leaves the player weak, the husk is after nobody for the next second and a half.
  After a blow to a healthy player without the ability it stays after them.
- D35. Glide Burst: sneaking while gliding with it launches a rocket and says `Glide Burst: the wind takes you`.
- D36. Shepherd's Call brings back an animal that is on its way elsewhere: a cow nine blocks off that the probe gave a
  standing wish to walk away (a goal as low as wandering) has left its place when the holder clicks another cow, and comes
  within four blocks in the four seconds after, and half a second after the click coming is one of the goals it runs.
  (Added 2026-12-23 with the fix below.)

D23 once more (2026-12-25): it failed once in a run of the whole kit on MySQL, the far cow stopping two blocks short. Thirty
repeats of the check alone all passed (`AGAIN=30 ONLY=company`). With a cow put to stand in the far cow's line (`BLOCKER=5`)
the far cow came only half as fast and was still short of three blocks when the call ended. So the cause: the clicked cow,
which nothing held, had strolled into the line of the cow that was coming, and two animals that meet head-on push against
each other and neither gets by. The call also lasted three seconds whatever the distance. A product fault, fixed: the call
now lasts as long as the farthest animal needs, and those that are beside the caller stay there until it is over. What D23
expects is unchanged. The repeats and the cow in the way stay in the kit as `AGAIN` and `BLOCKER`, for failures that come
once in many runs.

D23 again (2026-12-23, later): with the half-second calls it still failed in 4 of 8 runs of the whole kit, and never in 7
runs of its scenario alone. The check now also prints where each cow's path ends and which of its goals run. In the three
failures that have that, one cow's path ended somewhere of its own (11,-1; 7,-2) from the second look on and stayed there.
The cause, found by reading the animal's goals from the running server: the plugin's "after so many ticks" was a chain of
next-tick tasks, and a task that a running task schedules for at once runs in the same tick. So every one of the half-second
calls happened one tick after the click, and a cow that began to stroll later was never called again. Nothing else used
that delay. A product fault, fixed twice over: the delay is now the server's own, and coming to the caller is one of the
animal's goals for three seconds, ahead of wandering, in place of the repeated calls. What D23 expects is unchanged. D36
also expects the cow to hold that goal at the first look, half a second after the click (added with this fix, before the
run that first passed it); without that, D36 passed with the old plugin too, because a goal that already runs does not
stop the first call. The logs of the failed runs are kept. E8 failed once in those runs, on SQLite (no credit after walking back to the remembered place);
it passed in every other run, and the cause is not known. A3 failed once
in them, on MySQL (the comparator changed, the message was not received); it passed in every other run, cause not known. D32
failed once in an earlier run on YAML (no effect was spared) and passed in every run since; cause not known either.

**The whole kit with both fixes (2026-12-23):** 126 of 127 with two players on YAML, on SQLite and on MySQL, and 7 of 7
after the restart on each. The one failure is E5 on all three (3, 4 and 5 of 20 offspring keep the parent's sense), the
open finding above. After that run a second review changed where a sense may carry a borrowed act, what Shepherd's Call
counts and which rank its goal has, what Shared Meal takes for eating, and that a spectator's items do nothing. The sense,
ability and company scenarios were run again on YAML with that plugin: 46 of 46, and 7 of 7 after the restart. The other
scenarios and the other two storage types were not run again with it.

Script mistake in their first run (2026-12-23): the test player was left sprinting after the Slide check, so R1, which
reads the walking speed before the restart, saw 0.1365 instead of 0.105 when the abilities were run without the scenarios
that normally come between. The player now stops sprinting. No expectation changed.

Not run on the server, because the test players cannot yet shoot or raise a shield: Arrow Recall and Shield Shove, and
Averted Gaze and Hive Friend, which are the same code as Unhaunted with another creature. These four are covered by unit
tests only.

Measured without a pass mark: main-thread time of the move event of a chunk crossing (which only books the search; until
2026-12-24 this was taken for the cost of the search), of the search itself in four cases (see "What a search costs"
below), per melee hit with an artifact and with an empty hand, and per item switch. Since 2026-12-24 also what the
plugin's periodic save holds the main thread for (`saves` in the probe, scenario `save-cost`, the last one of a `play`
run): once with everything changed since the last save, and once more straight after, when nothing has changed. With
`AUTOSAVE=3600` no save falls into the run, so the first of the two writes everything the run changed. The scenario is
counted among the results and cannot fail, so a `play` run now has 131.

What evolved abilities do (`play`, scenarios `feats-vault`, `feats-size`, `feats-view`, `feats-charges`, `feats-shows`,
`feats-creatures` and `feats-kept`; added 2026-12-24 with round 6, before their first run). The probe gives an item one
evolved ability, written out as its program. The test players are protocol clients: they send what a game client sends
and are sent what one is sent. Nobody looks at a screen, so "reaches" below means the packet arrived, and whether a
motion looks right is not checked. Where the server's own state is meant, the probe reads it.

- F1. The owner's vault. An iron spear with `on_strike tell target.do-push-over-2`; a cow stands three blocks east. One
  strike: the server throws the striker up and east (a velocity for themselves reaches their client, upward and
  eastward), cloud particles reach both players, and neither chat nor the line above
  the hotbar says anything. The spear then rests and is no possible parent yet. A second strike while it rests throws
  nobody, and makes the spear a possible parent: its holder went on with the creature. (Changed 2026-12-25 with the
  counting rule, before its next run. Until then the throw itself made the spear a possible parent.)
  A fall of five blocks straight after a throw costs no health; the same fall without a throw costs 2.
- F2. Without `obtuseloot.verb.push` a strike throws nobody and the spear does not rest.
- F3. Iron spears are found beside that spear until sixty descend from it, or two hundred are found. At least one of
  its descendants has the vault unchanged. If forty or more descend from it, at least one has a push that differs in
  its way, its reach, its occasion or how it comes back; with fewer, how many do is recorded. How many still do
  anything at all is recorded without a pass mark.
- F4. The owner's two armors. A helmet with `on_worn tell holder.do-size-2-5`: within a second and a half the wearer is
  0.556 times their size (one block tall) and was some size in between on the way. Taking it off brings 1.0 back the
  same way. A helmet with `on_worn tell holder.do-size-6-5` makes them 1.667 times their size in the open. Under a
  ceiling that leaves two blocks of room they stay 1.0, and grow once it is gone. Neither helmet rests or says anything.
- F5. The owner's bow, as the plugin starts it: `on_projectile_apex tell target.do-hold-10 + target.do-view-10`. The
  player shoots steeply upward. Four seconds later the arrow hangs (no gravity, no speed), the player is a spectator
  looking through an item display, their client was told to look through another entity, and a likeness (a mannequin)
  is in the world. Four seconds on, the arrow is at the same height. After the ten seconds and the way back the player
  is in survival where they stood, their client looks through themselves again, likeness and display are gone, and the
  arrow has its gravity back and comes down. Nothing was said in chat or above the hotbar. The bow rests.
- F6. A view ended early, with `…do-hold-3 + …do-view-8`. The viewer sneaks: within a second they are in survival where
  they stood and the likeness is gone. With a second such bow the other player strikes the likeness: within a second the
  viewer is back, the likeness is gone, and the viewer has lost health.
- F7. Charges by the clock. Boots with `on_jump holds 2 by clock tell holder.do-push-up-3`. `/ol info` says they hold 2
  charges and after how many seconds one returns. First jump: thrown up, and the line above the hotbar ends in
  `· 1 of 2 charges`. Second: thrown, `0 of 2`. Third: nothing. After half the named time a jump still does nothing;
  after all of it and a second more a jump throws again. The boots never rest.
- F8. Charges by a deed. A sword with `on_strike holds 1 by on_slay tell target.do-toss-up-2`. A strike throws the cow
  more than a block up and leaves `0 of 1 charge`; a second strike throws nothing. Killing a chicken with the sword
  brings the charge back, told above the hotbar as `1 of 1 charge`, and the next strike throws the cow again.
- F9. Shows cost nothing. A chestplate with `on_worn tell holder.do-show-flame-spiral`: flame particles reach both
  players again and again while it is worn and stop when it is taken off. Worn again by an invisible wearer they reach
  the wearer and not the other player. A sword with `on_strike tell target.do-show-flame-burst +
  target.do-sound-block.amethyst_block.chime-12`: a strike sends both players flame particles and a sound at that pitch,
  the sword does not rest, and it is no possible parent afterwards.
- F10. Creatures. `on_strike tell target.do-hold-3`: the cow has neither gravity nor a will of its own, and both again
  four seconds later. `on_strike tell target.do-swap`: the striker stands where the cow stood and the cow where the
  striker stood. `on_strike tell target.do-size-2-10`: the cow is 0.556 times its size within a second and a half. A bow
  with `on_projectile_land tell target.do-put-48`: after a level shot along the lane the player stands where the arrow
  struck.
- F13. A shot that strikes a creature (added 2026-12-24 with the occasion, before its first run). A bow with
  `on_projectile_hit tell target.do-toss-up-3`; a cow stands seven blocks east in the lane. After one level shot the
  cow is hurt and is thrown more than a block and a half up, nothing is said, the bow rests and is no possible parent
  yet. A second shot that strikes the same cow makes it one. (Changed 2026-12-25 with the counting rule, before its
  next run. Until then the lift itself made the bow a possible parent, and a shot was no way of going on with a
  creature.)
  (First run, on MySQL and YAML: failed, and rightly. The plugin took the shooter for what the occasion is about, as
  it does for a blow taken, so there was nothing to throw. Fixed in `ServerSurroundings`. The script also asked for a
  creature's health, which the probe did not report; it does now.)
- F11. Kept while a condition holds. A helmet with `on_worn when holder.time is night tell
  holder.do-give-night_vision-5`: no night vision by day, night vision within two seconds of nightfall, and none within
  two seconds of the next day.
- F12. After the restart the wearer of the first helmet of F4 is one block tall again within two seconds of joining,
  and 1.0 once it is taken off. Items that had spent charges have spent the same after the restart (part of the item
  comparison the probe makes).

Script mistakes in their first run (2026-12-24), changed before the second; what is expected of the plugin is unchanged
except where said:

- F1, second run: the script asked the server how fast the thrown player was moving a third of a second later. A
  server does not move a player through the air, their own game does, so that number says nothing. The check now reads
  the throw as it reached the player's game: upward and eastward, not sideways.
- F3, second run: "all descend from it" cannot be asked in a full run, where items of earlier checks have earned
  something and stand within reach as possible parents. Spears are now found until sixty descend from the vault spear
  (at most 400), and the rest of F3 is asked of those sixty.
- F10, the arrow, second run: the second test player stood in the lane, four blocks ahead, and the arrow struck them. A
  shot that strikes a creature does not land, as the plugin has it. They now stand behind the shooter.
- F10, the arrow, third run: the player was put exactly where the game said the arrow struck (18.3 blocks east), and
  picked the arrow up by arriving on it. The script compared their place with a stuck arrow that an earlier check had
  left 35 blocks east. It now compares with where the game reported the hit, and asks that the bow rests.
- F3, first full run to reach it: 16 of 400 spears descended from the vault spear (8 unchanged, 3 with another push),
  because after a full run the finder deals with many kinds of thing and many items have earned something. Sixty
  descendants cannot be had there without storing over a thousand items before the checks that measure saving. The
  variation is therefore only asked for when forty or more descend from it, which a run of these checks alone gives.
- The same run stopped at its time limit of 800 seconds during F8: the new checks take about five minutes. The limit
  for a full run is now 1150 seconds.
- The first full run with these checks stopped at the cost measurement ("sense-cost") after 83 results: the probe's
  helper that makes an item with a sense had gained a parameter for the kind of item, and one older caller passed its
  program in that place. Corrected; nothing of the plugin was involved.
- F1 to F3: the test player struck with the spear as with a sword. The game's spear jabs with a packet of its own, along
  the way its holder looks and at two to four and a half blocks, and the server did nothing with the sword's blow. The
  player now jabs, and the cow stands three blocks east. F2 passed for that wrong reason; it now also asks that the cow
  was struck.
- F4: the game's own announcement of an advancement for the first iron armor was taken for something the plugin said.
- F5: the player was looked at 0.8 seconds before the view was due to end (the eyes were back above their body, and the
  arrow had its gravity back and was falling).
- F7: the line about charges is wrapped over several lines of `/ol info`; the script read each line alone.
- F8: a blow that throws nothing still knocks a cow 0.9 blocks up, as any blow does. Thrown now means more than a block
  and a half, and not thrown less than 1.2. Added: the line above the hotbar says the charge count and nothing else.
- F10, changing places: the blow lands after the two have changed places and knocks the cow on from where the striker
  stood. Expected now: the striker stands where the cow stood, and the cow is west of where the striker stood or on it.

What these checks found in the plugin (2026-12-24), both fixed before the run recorded below:

- An act that says nothing of itself (every plain verb) was passed over when it was on the holder, so a leap on a jump
  never happened (F7), and it left the bare name of the thing as its report when it was on anything else ("Zenith Halt
  and Gaze: arrow", "Striking Heave: cow"; F5, F8).
- Of the offspring of the vault spear, those that lost the push kept nothing that acts and could not come by an act
  again (F3, second run). Every line can now come by any of the ten verbs.

Results on the state committed as `f6af3e2` plus these scripts (2026-12-24, late):

- YAML, every check of the kit: 160 of 161 before the restart, 8 of 8 after, item comparison passed, no unexpected log
  lines. The one failure is E5, the open finding from before this round (only part of twenty offspring descend from
  the one parent). All of F1 to F12 passed. F3 there: 7 of 200 spears descended from the vault spear, 2 unchanged, 3
  with another push, 5 that still do something.
- The new checks alone, YAML (third run, before the last script correction): 30 of 31 and 8 of 8; F3 with sixty
  descendants: 37 unchanged, 15 with another push, 53 that still do something.
- The new checks alone on that state, SQLite: 31 of 31 and 8 of 8.

Results on the state after it, which adds the occasion of a shot that strikes a creature (F13) and drops the charges
of abilities an item no longer has (2026-12-24, late): the new checks alone, F1 to F13, on YAML, SQLite and MySQL:
32 of 32 before the restart and 8 of 8 after on each, no unexpected log lines. F13 on MySQL: the cow lost 8 of 100
health, was thrown three blocks up, and the bow rested.

The full kit was not run again on this last state; what changed since the full run on YAML is that occasion and the
pruning.

## Findings of the first runs (2026-12-22)

Each was a fault in the plugin, was fixed there and has a unit test. After the fixes every expectation held on YAML, SQLite
and MySQL: 55 checks with two players and 5 after the restart.

- **Awakenings and convergences were lost** (I5, I6). The equipment check took the replaced identity for an item that had
  been put away and saved it over the new one. This was so since 2026-10-21, for natural ones too.
- **A new item changed its genes and abilities after its first use** (D3, D4). Its rolled drift alignment counted as an
  evolution step.
- **Walking up to someone was not noticed** (W4). The plugin's own checks while a player walks, and counting every use
  twice, filled the limit of three uses per second or so.
- **The item text** showed pieces of generated ids, a `[mutated:...]` tag and "Common line", its age never moved on, and an
  item with equal affinities could read "guarding" before a restart and "swift" after it (I1, I3, R1).
- **Awakened and converged items** called themselves by the equipment the engine had scored ("Netherite Sword" on a diamond
  axe), showed internal records and broke off mid-sentence. Nobody had seen it, because the first fault undid them.
- **`/ol ecosystem map`** without a mode printed a file path instead of starting the map (C3).

Failed preparations, corrected in the probe: lineages were compared before anything had loaded them, a chest kept its
old contents, a replaced item was compared by its old object, a second item also had Fleetfoot, the awakening item had
no history, a zombie was spawned on Peaceful, the probe's own permission grants outranked LuckPerms, AuraSkills lacked
a library, and one start used the wrong Java version. I5 was made stricter and I6 added after the first finding.

Measured on the three servers, all running at once on four cores: a hit with an artifact took 1.31 to 1.36 ms of main-thread
time (median, vanilla damage included) against 0.69 to 0.75 ms with an empty hand; switching the held item took 2.5 ms.

## Findings of the 0.10.0 runs (2026-12-22)

Both were faults in what the plugin says, were fixed there and have a unit test. After the fixes every expectation held on
YAML, SQLite and MySQL: 73 checks with two players and 5 after the restart, and the storage restart checks. LuckPerms,
PlaceholderAPI and AuraSkills were not installed this time.

- **Material Insight said "light level 0" for every solid block,** because no light gets into one. It now reports the light
  on the clicked side (D1).
- **The map's action bar** named an internal lineage id. It now says how far away the strongest spot is (C3).

Trial vaults and spawners needed no fix. Failed preparations, corrected in the client: `/ol info` was compared without its
first line, an awakening was expected as one message although the game delivers its two lines separately, the client did not
print the game's own messages, a block was out of reach, and a walk did not cross into another chunk. T4 was added after the
first run. D1 and C3 were made stricter after their findings.

## Findings of the sense runs (2026-12-22)

Both were faults in the plugin and were fixed there. After the fixes E1 to E8 held on YAML when run by themselves.

- **Flowers and vines were never seen** (E1). The sight line ended in the middle of the block, where such a plant is not.
- **Travel right after a teleport went unnoticed** (E1). Walking back into the last chunk counted before the teleport was
  ignored.

A code review of the same change found eight more faults, among them senses that read through walls and credit without use.
E7 and E8 were added for those. Failed preparation, corrected in the client: E1 expected another compass direction.

(2026-12-25: the cause of the E5 failure described next was found and it was a mistake in the expectation; see E5 above.)

**One expectation fails in the full run, on YAML, SQLite and MySQL alike: E5.** It held when only the sense checks ran.
After the farming checks on the same ground, none to three of the twenty items keep the sense of the item that earned credit
with it, and most descend from Gentle Harvest items instead, which earn credit for every crop. This is the finding of
`docs/open-ended-evolution.md` on a real server. It is open; the expectation stays. All other checks passed: 80 of 81 with
two players, 6 of 6 after the restart, and the storage restart checks.

V3 failed once on MySQL because that reward held no equipment, which happens in one of eleven. The client now asks for
another reward. It passed on all three storage types afterwards. R1 failed once because the game's "player joined" line counted
as item text; the client now leaves such lines out.

**Withdrawn (2026-12-24): "the worst chunk crossing, with 18 senses that search ten blocks in vain, took 0.47 ms".** That
figure timed the move event of a crossing. The event only books the search for four ticks later, and the probe sent a new
event before those were up, so no search was in the time. It is the cost of noticing a crossing (0.5 to 0.7 ms in the
median in later runs) and nothing more.

**What a search costs** (measured 2026-12-24, `scans` in the probe; the call the booked task makes, 20 calls 1.5 seconds
apart for each case, one player, main-thread time). The player wears six items, each with one sense of its own. In each
sense two readings ask for a state the ground does not have, two ask for the deepslate that fills the ground and is all
out of sight, and the rest look for kinds that are not there; so nothing is found, no item rests, and every reading goes
through its whole range. The plugin's own budget lets a holder's items answer a scan three times in 1.2 seconds, so 2.45
of the six senses ran in a call on average.

| Readings in each sense, reach | Before, median / most | Since, median / most |
| --- | --- | --- |
| 12, ten blocks | 9.5 ms / 17.0 ms | 6.5 ms / 10.8 ms |
| 20, ten blocks | 9.1 ms / 14.4 ms | 5.3 ms / 8.1 ms |
| 12, six blocks | 3.9 ms / 5.9 ms | 3.7 ms / 7.8 ms |
| 2 (one sense runs: all six are alike), ten blocks | 2.2 ms / 4.4 ms | 2.1 ms / 3.6 ms |

"Before" is the plugin of `a738f85`, where each reading went through every block read and read a block's state again;
"since" a reading goes through the blocks of its kind only and a block's state is read once a tick. What is left at ten
blocks is the reading of the 9,261 blocks around the holder, once a tick, and up to 24 looks along a ray for each reading
whose kind is near but out of sight. A tick has 50 ms. This is the worst a crossing can be made to cost, not what one
costs in play, where a sense that finds something stops at the line it fills; that was not measured. Twenty calls a
case is few, and "most" is the largest of twenty.

This is a controlled server and protocol test. It does not certify a graphical client, claim or anticheat plugins, natural
balance, or long-running ecology. It grants no live deployment authority.

**With the shared line (2026-12-24):** E11 and E12 run against the code before the change (`605992c`) failed as the fault
predicts: two lines sent one after the other at one crossing. On the code with the change 129 of 130 with two players on
YAML and 7 of 7 after the restart; the one failure is E5. SQLite and MySQL were not run on this state.

**With new searches at full reach and the cheaper search (2026-12-24):** 129 of 130 with two players on YAML and 7 of 7
after the restart; the one failure is E5 again (2 of 20 offspring keep the parent's sense). SQLite and MySQL were not
run on this state. In this run the four search cases of the table above took 5.5 ms / 11.0 ms, 4.7 ms / 6.1 ms,
2.9 ms / 4.6 ms and 2.1 ms / 4.1 ms.

**On SQLite and MySQL (2026-12-24, state `87d8346`, two players, the save every five minutes as shipped):** 128 of 130
on each and 7 of 7 after the restart. Both fail E5, as YAML does. Each failed one check more:

- **D36 on SQLite: the preparation fell short; the ability did what is expected.** The check wants the cow more than 9.6
  blocks off when it is called, and it had strolled to 9.54. Called, it came back to 3.1 blocks, with coming among its
  goals. The expectation stays. The margin of the preparation is small and is on the list of later work.
- **E8 on MySQL: no credit when asked after the walk back to the remembered place** (`back: false`). The plugin had been
  enabled 300 seconds before, so its periodic save fell into the walk. E8 had failed once before on SQLite, cause
  unknown. **Shown since:** a save by itself loses no credit (with a save every two seconds E8 held 3 times of 3). With
  the main thread held for 4.5 seconds while the holder walks back (a scratch copy of the probe that sleeps on request;
  not part of this kit), E8 failed 3 times of 3 with the same picture, and asked again 1.5 seconds later the credit was
  there all 3 times; without the hold it held. Arrival is looked for once a second, and the check asks 3.4 seconds after
  the walk begins, by the client's clock. So the credit came, later than the check asked for it. The expectation stays
  as it is. What it found is the pause.

In nine further full runs that day (states and saves as below) neither D36 nor E8 failed again. E5 failed in every run
of the day: 0 to 9 of the 20 offspring kept the parent's sense.

**What the periodic save holds the server for** (measured 2026-12-24; a measurement without a pass mark). The save runs
on the main thread every five minutes. Timed here is one save of everything a full `play` run changed in about eleven
minutes (`AUTOSAVE=3600`), which is far more than play changes in five: the run makes some 1,700 to 2,000 items.

| One save of a whole run | MySQL | SQLite | YAML |
|---|---|---|---|
| State `87d8346`: in all | 6.1 s | 3.6 s | 2.0 s |
| of that the changed items | 4.1 s (2,048 in memory) | 2.1 s (1,686) | 1.3 s (1,686) |
| of that lineages and the rest of the evolution state | 2.0 s | 1.4 s | 0.7 s |
| The same save again, nothing changed | 9 ms | 6 ms | 7 ms |
| With the change below: in all | 2.6 s | 1.3 s | 2.5 s |
| of that the changed items | 2.0 s (2,048) | 1.0 s (1,711) | 1.9 s (1,732) |
| of that lineages and the rest | 0.6 s | 0.3 s | 0.6 s |

On `87d8346` every changed item and every changed lineage was a database transaction of its own, so the server waited
for the disk once for each. **Changed in the plugin:** a periodic save hands a database all changed items as one
transaction and all changed lineages as another. If such a transaction cannot be kept, nothing of it counts as saved and
the records are written one by one as before, so that one that cannot be written holds up only itself. Files (YAML) are
written one by one as before; YAML's two figures, 2.0 s and 2.5 s, are the same code and show how much one run differs
from the next. All of these are one run each.

The same comparison outside the server, where nothing else differs: the 1,729 items of one run, changed and written
eight times each way. One transaction each: 1,870 ms on SQLite (1,690 to 2,200) and 2,360 ms on MySQL (2,190 to 2,800),
in the median. One transaction in all: 830 ms (790 to 990) and 1,490 ms (1,420 to 1,750). Of each of these about 700 ms
is turning the items into text (0.4 ms for an item of 6.4 KB), which the change does not touch. So the writing itself
fell from 0.68 ms to 0.08 ms an item on SQLite and from 0.95 ms to 0.45 ms on MySQL. **The save is still on the main
thread.** What a save costs in ordinary play was not measured: there the changed items are the ones in use, a few for
each player.

**With that change (final state of the day, the save every five minutes as shipped):** 130 of 131 with two players on
MySQL, SQLite and YAML alike, and 7 of 7 after the restart; the one failure is E5 (6, 8 and 2 of 20).

**2026-12-25, with the counting rule and the look (YAML, two players):** the whole kit 163 of 165 and 8 of 8 after the
restart. The two failures: E5 again (7 of 20 offspring keep the parent's sense), and L1 in its first run, by the two
script mistakes noted at L1; run again alone with its scenario, 4 of 4 and 8 of 8. F1 and F13, rewritten for the
counting rule before this run, passed: a leap at a blow and a lift at a shot leave the item no possible parent, and
it becomes one when its holder strikes or shoots the creature again. SQLite and MySQL were not run on this state.

**2026-12-25, final state of the day (`8440790`, two players):** SQLite 164 of 165 and 8 of 8 after the restart; the
one failure is E5 (9 of 20). MySQL 163 of 165 and 8 of 8; the failures are E5 (3 of 20) and **D23**: the farther cow
came from seven blocks to five and a half while it held the goal of coming, with its path ending at the caller, and
stopped there, so it never came within four and a half. The other cow came. D23 last failed before the fix of
2026-12-23. Its scenario run alone on MySQL twice afterwards: 10 of 10 and 8 of 8 both times, the cow at three and a
half blocks. The cause is not known; nothing in this state touches the ability. The logs of the failed run are kept.
Beside LuckPerms, PlaceholderAPI and AuraSkills on YAML, the companion scenarios alone: 8 of 8 and 8 of 8.

## Guards: abilities obey claim and region plugins (G1 to G7, added 2026-12-26, before their first run)

What `docs/protection.md` says of the gate, asked of a real WorldGuard and a real GriefPrevention. One run for each,
because each run is about one guard:

    COMPANIONS=<dir with worldguard and worldedit> GUARD=WorldGuard ONLY='guards' run.sh <work-dir> play yaml
    COMPANIONS=<dir with GriefPrevention> GUARD=GriefPrevention ONLY='guards' run.sh <work-dir> play yaml

Without `GUARD` the scenarios are left out. The versions used: WorldGuard 7.0.19 with WorldEdit 7.4.6, and
GriefPrevention 16.18.7, each with its shipped configuration.

**The guarded ground** is everything from x 28 on, over the whole height. OLAlpha (A) has no rights there, OLBeta (B) has.

- WorldGuard: two regions written before the start into `<dir>/WorldGuard/worlds/world/regions.yml`, both with OLBeta
  as a member by unique id: `guarded` (x 28 to 35, z -8 to 8) and `petting` (x 36 to 40, flag `interact: allow`).
  WorldGuard cancels a stranger's click on a creature in a region by itself, and then no ability is asked for at all; in
  `petting` the click passes and only the harm is forbidden, so the gate is what refuses.
- GriefPrevention: a claim of OLBeta's over x 28 to 40, z -8 to 8, made by the probe through GriefPrevention's own
  `DataStore.createClaim`, by reflection (request `claim`). GriefPrevention cancels a stranger's click on a farm animal
  in a claim by itself; it lets anyone click an iron golem, so the creature tossed there is an iron golem.

**The four acts**, one for each kind of question, each from a clean slate. "Costs nothing" is read from the item by the
probe: it does not rest, no charge is spent, and no food is taken.

- build: Nurture, a sneaking click on wheat of age 3 two blocks from the player. Done: age 4 and one food less.
- use: Twin Doors. The clicked wing of an oak double door and the other wing one block east of it. Done: both open.
  Twin Doors has no recovery, so there is nothing a refusal could cost.
- tend: Shepherd's Call. The cow two blocks from the caller is clicked; two more stand seven and nine blocks from the
  caller. Done: one of the two is seen with the goal of coming and comes within four and a half blocks, and the item rests.
- harm: an item with `on_entity_inspect holds 2 by clock tell target.do-toss-up-3`. A creature of 100 health two blocks
  away is clicked. Done: it rises above 65.2 and a charge is spent. Not done: it stays below 64.2, keeps its health and
  the client is sent no blow on it.

"Refused" below means for each act: not done, the thing unchanged, nothing spent, and exactly one line above the hotbar
that ends in "may not do that here". "Done" means done, paid for, and no such line.

- **G1:found-log, G1:debug, G1:claim.** The start log has "<plugin> found: abilities ask it before they act", written
  by ObtuseLoot. `/ol debug protection`, run by A with `obtuseloot.debug`, names the plugin after "asked directly=" and
  says `hooks=true` and `ask-by-events=true`; the gate's own list of hooks holds exactly the guards installed. Under
  GriefPrevention the claim was made.
- **G2:refused-build, -use, -tend, -harm.** A, no operator, with the thing acted on in guarded ground: refused. The
  click that asks for the act is one the guard itself lets through, so that it is the gate that refuses: the wheat and A
  stand inside (build); the clicked wing stands at x 27 and the other at x 28 (use, and the clicked wing does open); A
  and the clicked cow stand outside and the two others inside (tend); the creature stands in `petting` or is the iron
  golem (harm).
- **G3:outside-..., G3:member-....** The same four acts wholly outside the guarded ground by A, and wholly inside it by
  B: done.
- **G5:bypass-....** The acts of G2 with `obtuseloot.protection.bypass` given to A by a permission attachment: done.
  Nurture also calls the game's own event for bone meal, which a guard may refuse by itself whatever the gate was
  told; the record of that event ("settled" in the client log) shows it if this check fails for that reason.
- **G7:own-event-....** The probe cancels `ArtifactActEvent` for A, as a plugin that guards something in its own way
  would. The four acts wholly outside the guarded ground: refused, and the event was seen cancelled for each kind.
- **G4:hooks-off, G4:by-events-....** `protection.hooks: false` written into config.yml and `/ol reload`: the setting
  is read, and the acts of G2 are refused all the same, each after a question by event (the probe's first listener
  saw one of that kind that `Questions.asked` knows).
- **G4:both-off, G4:unasked-..., G4:unasked-nobody.** With `protection.ask-by-events: false` as well, the acts of G2
  are done and no question was asked. The same remark about Nurture as at G5.
- **G4:restored.** Both settings are true again afterwards.
- **G6:watchers.** Over all rounds: questions of all four kinds were asked, and a listener at MONITOR with
  `ignoreCancelled`, registered after ObtuseLoot's (the probe depends on it) and counting placed blocks, clicks on
  blocks, clicks on creatures and blows by a player, was handed none of them and saw no blow of no damage. That no
  creature was really hurt is part of "refused" for the harm.

For each round the client log has a line `GUARDS <scenario> <player>` with what was asked (the gate's own event by
kind, questions by event, what the watcher saw) and what the guard made of each real click and of the real event
Nurture calls.

Not checked here: Vulcan. There is no copy of it for this kit, so what `docs/protection.md` says of it stays unverified.
Kindle and Gentle Harvest, containers, other players as the target, and the place a holder is carried to were not run
against the two guards either.

**First run, beside WorldGuard (2026-12-26): 31 of 36 before the restart, 7 of 8 after.** All six failures were mistakes
of the script, corrected before the second run; what is expected of the plugin is unchanged.

- G2, G7 and G4 for the harm: the script took any record of charges on the item for a spent charge. A refusal leaves a
  record that says nothing is used ("0.0"); a toss leaves "1.0". The script now reads how much is used.
- G4:by-events-build and G6: the probe counts a question about building under the name of its event ("place"); the
  script looked for "build".
- R3 after the restart: the guarded ground began at x 22, and that older check has OLAlpha mine a block at x 24, which
  WorldGuard rightly refused. The guarded ground now begins at x 28 (the numbers above are the new ones).

What that run found in the plugin, twice (G5:bypass-build and G4:unasked-build, which both passed): Nurture hands the
game's bone meal event a list that cannot be changed. WorldGuard answers that event for a stranger by taking the block
out of the list, which throws `UnsupportedOperationException` inside WorldGuard ("Could not pass event
PlaceBlockEvent to WorldGuard" in the server log); the event is not cancelled, WorldGuard tells the player "Hey!
Sorry, but you can't place that block here.", and the wheat grows. It happens when the gate said yes and WorldGuard says
no to the real event: with the bypass permission and with both settings off. With the settings as shipped the hook is
asked first and refuses, and the event is never called. The run counts as failed for the exception in the log.

**Second run beside WorldGuard, first beside GriefPrevention (2026-12-26).** WorldGuard: 36 of 36 and 8 of 8; the run
still counts as failed for the two exceptions described above. GriefPrevention: 34 of 37 and 8 of 8. The three
failures are not timing:

- G5:bypass-build and G4:unasked-build. The gate asked nobody, as it should. GriefPrevention then cancelled the bone
  meal event Nurture calls and told the player "You don't have OLBeta's permission to build here."; the wheat stayed
  and nothing was spent. So the bypass permission does not make Nurture work in somebody else's claim (nor, by the
  same code, Kindle): the guard's answer to the real event stands. This is what the remark at G5 foresaw.
- G4:by-events-use. With the hook off, the question by event about the other wing was asked and GriefPrevention said
  yes: as shipped it lets anyone open a wooden door in a claim (`LockWoodenDoors: false`), and Twin Doors opened the
  other wing. With the hook on (G2) the same act is refused, because the hook asks for access trust. The hook is
  stricter than GriefPrevention's own rule for a door opened by hand.
- **G4:by-events-use-locked**, added after that run and before its own first run, beside GriefPrevention only: with
  GriefPrevention told to lock wooden doors (its own setting, changed in memory by the probe and changed back), the
  act of G4:by-events-use is refused.

Seen in both, with the hooks off: each question by event makes the guard tell the player its own refusal in chat,
beside the plugin's line above the hotbar. WorldGuard: "Hey! Sorry, but you can't place that block here." (or "use
that", "harm that"); GriefPrevention: "You don't have OLBeta's permission to build here." and "That belongs to
OLBeta.", once for each creature asked about. With the hooks on the guards are asked directly and say nothing.

## Announced movement (P1 to P7, added 2026-12-26, before their first run)

`docs/protection.md`, "How players are moved": whatever an ability does to where its holder is, the holder's game is
told by the server, in the message the game has for it. No guard plugin is needed:

    ONLY='announced' run.sh <work-dir> play yaml

The probe records what the server did to OLAlpha, with the server's tick and clock: every `PlayerVelocityEvent` (the
server calls it as it sends a speed to the player's own game), every `PlayerTeleportEvent`, and once a tick how the
player flies and how big they are. The client records every message about its own movement as it was parsed and as
it came (hex). Both are written to `announced-play.json` in the probe's folder, for each movement.

- **P1:push.** Boots with `on_jump tell holder.do-push-up-3`, one jump: the server set one speed; one velocity message
  of that speed arrived, upward, within a second and a half, and not faster than 3.0 blocks a tick.
- **P2:spaced.** `on_jump tell holder.do-push-up-3 + holder.do-push-over-2`: every speed the server set arrived, and
  no two were set less than two ticks apart.
- **P3:capped, P3:restored.** `motion.max-speed: 0.4` written into config.yml and `/ol reload`: the push of P1 arrives
  at no more than 0.4. The setting is 3.0 again afterwards. (The pushes abilities make as shipped stay well under 3.0,
  so the cap is shown by lowering it.)
- **P4:slide.** Slide, sprinting and then sneaking: one speed set, one velocity message of that speed.
- **P5:hold.** Boots with `on_jump tell holder.do-hold-2`: the server makes the player fly at speed 0; the game is sent
  an abilities message with flying and may-fly set and flying speed 0 within a second and a half of it, and one
  without flying when the hold ends, at least 30 ticks later, with a flying speed again.
- **P6:put.** `on_block_inspect tell target.do-put-8`, a click on the floor three and a half blocks away: one teleport
  on the server, one position message with the same place, and the player is there.
- **P7:size.** A helmet with `on_worn tell holder.do-size-2-5`: the scale the game is told goes through values between
  1 and 1/1.8 and ends at 1/1.8, as the server's does, the first smaller value within a second and a half.

Not checked: the double jump (off as shipped, and its switch needs a restart; `../double-jump` has its own probe),
Grapple Strike and Shield Shove, changing places, the end of a view, and what any anticheat makes of these messages.

**First run of P1 to P7 (2026-12-26): 7 of 9 before the restart, 8 of 8 after.** P1 to P4 and P6 passed. P2: the
second push of the same jump did not happen; one speed was set and one message sent. The two failures were mistakes
of the script, corrected before the second run; what is expected of the plugin is unchanged.

- P5: the server sends three abilities messages in the tick the hold begins (may fly; flying; flying at speed 0) and
  two when it ends (the speed back; not flying). The script took the first that says flying, which still has the old
  speed. It now looks for the one that says flying at speed 0.
- P7: the client library's table for the attributes message gives the game's attribute number 25 the name
  "submerged_mining_speed"; in 26.1 that number is `minecraft:scale` (the library's own list of attributes says so,
  and the modifier in the message is `obtuseloot:size`). The script now reads the attributes from the bytes of the
  message, by number.

**Results on `662fb00` plus these scripts (2026-12-26, YAML, two players, each scenario group alone):**

- Beside WorldGuard, second run: G1 to G7 36 of 36, 8 of 8 after the restart. The run counts as failed for the two
  `UnsupportedOperationException` lines of the finding above.
- Beside GriefPrevention, second run: 35 of 38 and 8 of 8, no unexpected log lines. G4:by-events-use-locked passed in
  its first run. G5:bypass-build, G4:unasked-build and G4:by-events-use failed again exactly as in the first run, for
  the reasons given above.
- P1 to P7, second run: 9 of 9 and 8 of 8, no unexpected log lines.

The whole kit was not run on this state, and the older companions run (LuckPerms, PlaceholderAPI, AuraSkills) was not
repeated; without `GUARD` it does not reach the new scenarios.

## 2026-12-26 (later): three findings of the guards runs acted on; expectations changed before their next run

The guards runs above failed three checks beside GriefPrevention and logged two exceptions beside WorldGuard. All
were findings about the plugin or about what it should promise, and each was decided before the checks ran again.

1. **Nurture's bone-meal event (a defect, fixed).** The event carried a list that cannot be changed, and WorldGuard
   refuses by taking the block out of that list: it threw, and the wheat grew. The list can be changed now and is
   looked at after the event.
2. **The bypass and the settings do not overrule a guard's answer to a real event of the game (decided, documented in
   `docs/protection.md`).** Nurture raises the game's own bone-meal event so that loggers and guards see it. A guard
   answers that event for itself, whatever the gate was told. `G5:bypass-build` and `G4:unasked-build` therefore
   expect nothing grown and nothing spent, beside either guard. Whoever is to act everywhere needs the guard's own
   bypass as well.
3. **GriefPrevention's own rule for doors (the hook was stricter than the plugin it asks; changed).** As shipped,
   GriefPrevention lets anybody open a wooden door in a claim. The hook asked for access trust and refused. It now
   answers only for what holds things; doors, gates, buttons and levers get GriefPrevention's own answer through the
   question by event. Beside GriefPrevention `G2:refused-use` and `G4:by-events-use` therefore expect the other wing
   to open; `G4:by-events-use-locked` still expects a refusal once GriefPrevention is told to lock wooden doors.

## 2026-12-26 (evening): trials of what is done unasked are off in the kit, and have a check of their own (T1)

The first whole run after the trials came in (files, `play-yaml`, 168 of 173) failed D4, D26, D30, F7 and F10: each
is an ability that acts unasked, and each was let pass once, as one occasion in ten is. That is what the plugin is
meant to do, and it is what a player will see: a reaction that now and then does nothing. The checks expect an answer
every time, so the kit starts the server with `ecology.unasked-pass-one-in: 0` (a deliberate change, made before the
next run). U1, new and not yet run when written, turns trials on at one in two for sixteen jumps with boots that
push up, expects some pushed and some not with nothing said, then turns them off and expects six of six.

Later the same day: the check's first run (files, 173 of 174) stopped in my own script before it looked at anything:
I had put it after the line that switches the record of movements off, and had called it T1, a name the loot checks
already use. Moved before that line and renamed U1; nothing about what it expects changed. The other 173 checks of
that run passed, the five that failed with trials on among them.

## 2026-12-26 (night): results with trials off

On the jar of `61c4e8a`, two test players, each run once:

| Storage | play | after the restart | storage run |
|---|---|---|---|
| files | 173 of 174: the one failure was the script mistake above, in U1 itself | 8 of 8 | passed |
| SQLite | 175 of 175 | 8 of 8 | passed |
| MySQL | 175 of 175 | 8 of 8 | passed |

These are the first whole runs of the storage threads on a server, with a restart on each backend. E5 and D23, the
two open findings of round 6, passed in all three.

On the jar of `1519d46` (the gate's later changes: the GriefDefender hook, questions by kind, the seat, the lure):
the whole play run on files 175 of 175 and 8 of 8, U1 among them; beside WorldGuard 36 of 36 and 8 of 8; beside
GriefPrevention 38 of 38 and 8 of 8. The only exceptions in the
server logs are the offline server failing to fetch Mojang's keys.

Not covered by this kit: Vulcan, GriefDefender, GSit, AuraSkills' record of placed blocks, PvPToggle. Those were seen
on a sandbox by a helper session on the owner's machine; `docs/protection.md` has what was seen.

## Round 7's new abilities on a server (N7-1 to N7-12, added 2026-12-26, before their first run)

Written by the helper session on the owner's machine, on the primary session's request. The eleven abilities added in
round 7 (nine verbs and three hand-made abilities; lantern and strew are counted as one check each) had unit tests and
had never been seen on a server. One scenario each, `ONLY='^n7-'`, trials off as everywhere in the kit, so every
unasked ability should answer every time. What is recorded: the server's state from the probe's snapshot, and what
the client was sent (passenger lists, block changes, its own position).

For this the probe has four more requests and the snapshot six more fields, none of which changes an older check:
`read` (the real block at a place), `arrow` (a creature's arrow along the lane toward lower x at 1.6 blocks a tick),
`strike` (a creature's own blow against the player), `loose` (an item lying about that nobody can pick up); for players
`vehicle`, `passengers`, `sneaking`, `blocking`; for creatures `vehicle`, `passengers`, `targetType`; for shots `z` and
`vx`. The client keeps the block changes and passenger lists it is sent.

**Status when written: not yet run (2026-12-26). Run the same day; the results are in their own section below.**

- N7-1 carry (`on_entity_inspect tell target.do-carry-20`). `lifted`: after the click the cow is the holder's
  passenger on the server and the holder's client is sent a passenger list for themselves that names it.
  `set-down-on-sneak`: half a second after the holder sneaks they have no passenger, the cow has no vehicle and stands
  within 1.6 blocks of them. `set-down-in-time`: with `do-carry-5`, the cow is a passenger at once and none 6 seconds
  later.
- N7-2 ride (`on_entity_inspect holds 2 by clock tell target.do-ride-30`). `mounted`: after the click the holder's
  vehicle is the cow. `goes-where-looked`: looking east for 3 seconds takes the cow more than 1.5 blocks east, looking
  west for 3.5 seconds more than 1.5 blocks back west, the holder still mounted. `sneak-dismounts`: after sneaking the
  holder has no vehicle and the cow no passenger.
- N7-3 tether (`on_entity_inspect tell target.do-tether-6-15`). `drawn-after`: the holder goes 14 blocks away; 3
  seconds later the cow (which decides nothing for itself) has come more than 2 blocks after them. `ends-in-time`: 15.5
  seconds after the click the holder goes 14 blocks away again and the cow moves less than half a block in 2.5 seconds.
- N7-4 lure (`on_hurt when holder.health below 8 tell holder.do-lure-8`, on a chestplate). `likeness`: a zombie is
  after the holder; a blow at 7 health makes one likeness appear and the zombie's target is no longer the holder but a
  likeness. `gone-in-time`: 8.5 seconds later there is no likeness. `refused-at-a-plate`: with a stone pressure plate in
  the next block and the holder standing a quarter of a block from its edge (so that the likeness, six tenths of a
  block wide, would stand on it and the holder does not), the same blow makes no likeness, and the plate is unpowered
  before and after. (The primary's wording was "with the holder standing on a pressure plate"; a holder standing on a
  plate powers it by their own weight, so the plate's state would show nothing. That case is recorded beside it and
  judges only that no likeness appears.)
- N7-5 recall (`on_hurt holds 1 by clock when holder.health below 6 tell holder.do-recall-5`, on a chestplate).
  `back`: the holder wears it for 7.5 seconds at x 0.5, is put at x 10.5, and 2 seconds later is hurt at 5 health:
  server and client then have them within 0.6 of x 0.5.
- N7-6 guide (`on_shoot tell target.do-guide-6-3`). `bends`: an arrow shot east along the lane while the holder turns
  to look north goes more than 2 blocks north of the lane's middle; the same shot from an ordinary bow, the holder
  turning the same way, stays within 0.4 of it.
- N7-7 gather (`on_projectile_land tell target.do-gather-6-5`). `drifts`: a diamond laid 3 blocks short of where the
  arrow landed is within 1.3 blocks of that place 2.5 seconds later, and the item rests.
- N7-8 lantern (`on_worn tell holder.do-lantern-12-60`, on a helmet). `shown`: within 1.5 seconds the holder's client
  and that of a player 3 blocks away are sent a block that is not air for the block the holder's head is in, and the
  real block there is air. `taken-back-on-moving`: after the holder is put 6 blocks on, their client is sent air for
  the old block and a block that is not air for the new one; both real blocks are air. `dark-when-taken-off`: within 3
  seconds of the helmet being taken off, the client is sent air for that block.
- N7-9 strew (`on_world_scan tell holder.do-strew-poppy`). `shown`: on a patch of grass, within 30 seconds the
  holder's client is sent blocks that are not air one block above the ground within 2 blocks of the holder, and the
  real block at the first of them is air. `taken-back`: 4.5 seconds after the first, every one of those places has been
  sent air again after it was shown, and the real block is still air.
- N7-10 Returned Fire (`combat.returned_fire`, on a shield in the other hand). `flies-back`: the holder faces east
  with the shield raised (the server says blocking), an arrow comes at 1.6 blocks a tick, the holder loses no health,
  the arrow is then seen flying east faster than 1.2 blocks a tick and the item rests; with an ordinary shield the same
  arrow is never seen flying east faster than 1.0 (the game's own shield turns a shot round at half its speed).
- N7-11 Ground Slam (`mobility.ground_slam`). `spares-and-tosses`: the holder rises 8 blocks, falls 4, sneaks and
  lands: they lose no health and a cow 2 blocks from the landing is seen above the ground within a second; the same
  fall without the ability costs health and leaves the cow on the ground.
- N7-12 Shield Shove (`combat.shield_shove`, on a shield in the other hand). `shoved`: a zombie 1.3 blocks east
  strikes the holder's raised shield: no health is lost, the item rests, and within a second the zombie is more than a
  block farther east than the same zombie after the same blow on an ordinary shield.

Server and method: Purpur 26.2 build 2633 (the probe refuses any other game version), files as storage, the jar built
from `6105053`, two protocol clients as in every `play` run.

### N7-9b, added 2026-12-26 after N7-9's first runs and before its own first run (run since; results below)

N7-9 failed on grass (see the results below) and stays as written. So that the rest of strew is seen at all, the same
check on plain dirt, which the server's own "dirt" tag does hold:

- N7-9b strew on dirt. `shown-on-dirt`: on a patch of dirt, within 5 seconds of the holder walking into the next
  chunk their client is sent blocks that are not air one block above the ground within 2 blocks of where they were
  when the world was looked over (x 14 to 19), and the real block at the first of them is air. `taken-back-on-dirt`:
  4.5 seconds after the first, every one of those places has been sent air again after it was shown, and the real
  block is still air.

### 2026-12-26: results of N7-1 to N7-12 and N7-9b (jar from `6105053`, Purpur 26.2 build 2633, files as storage)

Final run, `ONLY='^n7-'`: play 23 of 25, restart 8 of 8. Two expectations failed and stay as written.

| Check | Result |
| --- | --- |
| N7-1 carry: lifted, set-down-on-sneak, set-down-in-time | pass |
| N7-2 ride: mounted, goes-where-looked, sneak-dismounts | pass |
| N7-3 tether: drawn-after, ends-in-time | pass |
| N7-4 lure: likeness, gone-in-time, refused-at-a-plate, refused-on-a-plate | pass |
| N7-5 recall: back | pass |
| N7-6 guide: bends | **FAIL** |
| N7-7 gather: drifts | pass |
| N7-8 lantern: shown, taken-back-on-moving, dark-when-taken-off | pass |
| N7-9 strew on grass: shown | **FAIL** (taken-back not reached) |
| N7-9b strew on dirt: shown-on-dirt, taken-back-on-dirt | pass |
| N7-10 Returned Fire: flies-back | pass |
| N7-11 Ground Slam: spares-and-tosses | pass |
| N7-12 Shield Shove: shoved | pass |

**N7-6 guide fails: the ability never answers a shot.** Evidence, the same in four runs:
`FAIL N7-6:bends {"plain":{"north":0.3157,"seen":1},"guided":{"north":0.3237,"seen":2},"rests":false,"programs":["on_shoot tell target.do-guide-6-3"],"readyAt":0,"loosed":{"type":"ARROW","valid":false,"inWorld":false,"cancelled":false,"listens":true,"validNextTick":true}}`.
The guided arrow flew as straight as the ordinary one and the item never rested. `loosed` is what the probe saw in
`EntityShootBowEvent` at MONITOR, where the plugin's own listener hears of the shot: the arrow is not yet in the
world there (`isValid()` false, true one tick later). `MoreVerbs.Guide.act` returns nothing for a shot that is not
valid, so on a server `on_shoot … do-guide` can do nothing. Read from the code, not run: the unit test hands the verb
a shot that is already valid.

**N7-9 strew fails on grass: nothing is shown.** Evidence:
`FAIL N7-9:shown {"askedDirectly":{"NO_OP":1},"sentAfterAsking":0,"soil":{"block":"GRASS_BLOCK","tagged":false,"tag":["COARSE_DIRT","DIRT","ROOTED_DIRT"],"bonds":true},"y":64,"sent":0,"crossed":{"player":"OLAlpha","from":15.75,"to":16,"cancelled":false,"listens":true},"x":17.5,"ground":"minecraft:grass_block[snowy=false]","above":"minecraft:air"}`.
The holder walked into the next chunk with the item listening, the world was looked over (asked once more directly,
the ability ran and did nothing), and no block change reached the client. `soil` is the server's own `Tag.DIRT` on
26.2: coarse dirt, dirt and rooted dirt, and nothing else. `Stage`'s `soil` asks for that tag beneath the plant, so
on this server grass, podzol, moss and the rest are no soil. On plain dirt (N7-9b) twelve poppies were shown around
the holder and all taken back, the real blocks air throughout.

What the script got wrong first, corrected without touching an expectation: the first strew script stood still, and
the world is looked over only when the holder walks into another chunk.

Other things seen:

- The very first run stopped after N7-1 with `IllegalStateException: Storage is refusing writes; not creating
  artifact:…` from `ArtifactManager.registerItem`, 15 seconds after the players joined, when the probe made the next
  item. Nothing else was in the log, the machine's disk answered a sync in 2 ms when measured afterwards, and it did
  not happen again in six later runs. Not explained. The run's folder is kept on the helper's machine.
- N7-4: a holder standing on a plate is refused too (`refused-on-a-plate`), with the plate powered by their own weight
  before and after, as expected.
- N7-10: the game's own shield sends the arrow back at about 0.15 blocks a tick; Returned Fire at 1.49.
- N7-12: the zombie went from x 1.8 to 5.5; with an ordinary shield it did not move.
- N7-2: the cow covered 8 blocks in 3 seconds each way, with the holder looking level.

### 2026-12-26 (after the results above): the two failures acted on; not yet run again

Both failures were faults of the plugin, not of the checks, and the expectations stand as written.

- **N7-6 (guide).** The loosing of a shot was answered inside the bow's event, when the shot is not yet in the world,
  so nothing done to the holder's own shot on that occasion could take: not the steering, and by the same look not a
  hold or a push either. The loosing is now answered at the start of the next tick, when the shot flies
  (`ReactionAbilityListener.onceThere`). The apex and landing occasions were never affected.
- **N7-9 (strew on grass).** The ground a flower stands on is now named by the plugin (grass, dirt, coarse and rooted
  dirt, podzol, mycelium, moss, mud, farmland) and no longer taken from the game's list of dirt alone, which on this
  server held three kinds.
- **The refused write of the very first run** is not explained. The refusal now says which of its two causes it had
  (a write that failed, or the writer at one batch for longer than five seconds, with the time), so the next one can
  be read from the log.

### 2026-12-26 (night): run again on the jar of `bbd277c` (Purpur 26.2, files as storage, the kit's own machine)

- All N7 checks in one run: 25 of 26, restart 8 of 8. N7-9 on grass passed (12 poppies shown, all taken back, the real
  blocks air). **N7-6 failed again, for a mistake of the script:** the ability answered and the shot was steered, but
  toward the east, because the look packet the script sent after loosing never turned the player on the server (the
  probe reports the player facing -90 throughout; the shot flew 69 blocks along the lane and came back).
- **Script corrected, expectation unchanged:** after loosing, the probe turns the player to face north (`goto` with
  `yaw`). The evidence now carries each shot's path and the player's facing. N7-6 alone, run again: passed; the plain
  shot stays at z 0.44, the guided one reaches z -51.9.
- Probe addition: `yaw` in a player's row of the snapshot.
- Not run again after the script's correction: the other N7 checks (they passed in the run above and the correction
  touches only the guide scenario's helper).

## Round 9 (R9-1 and R9-2, added 2026-12-26, before their first run)

- R9-1 a trade is a trade (`on_entity_inspect tell target.do-tether-6-15` in the hand). `a-trade-is-a-trade`: the
  holder right-clicks a wandering trader: the client is sent a window, the item does not rest, and when the holder is
  put 14 blocks off the trader stays where it was. (N7-3 is the other half: the same click on a cow ties it.) Before
  the change of this round the trader was expected to be tied as well; the scenario is run once on the jar from before
  the change to see that it tells the two apart.
- R9-2 Wall Kick (`mobility.wall_kick`). `kicks-off-a-wall`: the holder rises three blocks in the open and sneaks:
  the client is sent no push and the item does not rest. With a wall of stone one block to the west, 0.35 of a block
  from the holder, the same rise and sneak: the client is sent a push that goes east and up, and the item rests.

### 2026-12-26: results of R9-1 and R9-2 (Purpur 26.2, files as storage)

- R9-1 on the jar from before the change (`7cfa3da`), run once to see that the check tells the two apart: **failed
  as meant**: the trade window opened, the item rested and the trader was dragged from x 2.5 to 9.4.
- On the jar with the change: R9-1 passed (window opened, the item does not rest, the trader stays at 2.5); N7-3,
  the same click on a cow, still ties and draws it; R9-2 passed (no push in the open; beside the wall one push of
  0.45 east and 0.60 up, and the item rests). Restart 8 of 8.

### 2026-12-26: N7-7 failed in two of three full runs; what it was, and R9-3 (added before its first run)

The whole kit on the state `4daa68c`: play 202 of 202 on MySQL; **201 of 202 on files and on SQLite, N7-7 gather
failing in both** (`{"lay":16.34,"diamond":[16.34],"rests":true}`: the item had been used, and the diamond never
moved). Storage passed on all three; the guards scenarios passed beside WorldGuard (36 of 36) and GriefPrevention
(38 of 38). The failing evidence is kept. N7-7 passed when run after N7-6 alone, so it was a matter of timing.

What the evidence says: the gather pulls to one place for each holder, and the item was resting while nothing was
pulled to where its own arrow landed. So it had answered a landing somewhere else, and the only shot in the air was
the steered arrow of N7-6, loosed from the bow of that scenario a second or two before and flying far north since the
script correction of the same day. The plugin answered a landing with whatever its shooter held at that moment. That
is a fault of the plugin's, not of the script: a bow answered for an arrow it never loosed. The expectation of N7-7
is not changed; the check now also records the landing before its own and the item's recovery, as evidence.

- R9-3 `a-shot-belongs-to-its-bow`: an arrow is shot nearly straight up from an ordinary bow; while it flies the
  shooter is given a bow with `on_projectile_land tell target.do-gather-6-5`. When the arrow lands on a block, with
  the shooter's items listening, that bow does not rest. Four seconds later an arrow from that bow lands and the bow
  rests.

Results of R9-3 (Purpur 26.2, files): on the jar of `4daa68c`, run once: **failed as meant** (the other bow rested
when the stray arrow landed 33 blocks off). With the fix (a shot is answered by the items that loosed it, while they
are still where they were): R9-3 passed, and N7-6 and N7-7 passed one after the other. The whole kit is run again
on this state; see the status entry of the day.

### 2026-12-27: the whole kit on the state with the fix (`9f017ef`, Purpur 26.2)

| | files | SQLite | MySQL |
|---|---|---|---|
| play | 203 of 203, restart 8 of 8 | 203 of 203, restart 8 of 8 | 203 of 203, restart 8 of 8 |
| storage | passed | passed | passed |

Guards scenarios: beside WorldGuard 36 of 36, beside GriefPrevention 38 of 38, restart 8 of 8 each. The first MySQL
play run of this state was cut off at 135 checks by a restart of the machine it ran on, none failed until then, and
it was run again whole; its evidence is kept apart. One full run on files before that was cut short by the runner's
own time limit before it reached the N7 checks and counts for nothing.

## Round 10 (R10-1, added 2026-12-27, before its first run)

A thrown trident is its own shot: by the time it lands it has left the hand, so under the rule that the items a
shooter has on answer for a shot, nothing a trident carries for its highest point, its landing or its hit could ever
answer. A trident can be born with such an ability and its text would promise what cannot happen.

- R10-1 thrown trident (`on_projectile_land tell target.do-gather-6-5` on a trident). `a-thrown-trident-answers-its-
  landing`: the trident is thrown along the lane; when it has landed on a block the item rests, and a diamond laid 3
  blocks short of the landing is within 1.3 blocks of it 2.5 seconds later. `kept-when-picked-up`: the thrower is put
  half a block from the landing; 1.5 seconds later the item is with the thrower again and its recovery is the one it
  had after the landing.
- R10-2 (`on_projectile_apex tell target.do-hold-10` on a trident), added before its first run. `hangs-at-its-
  highest`: thrown nearly straight up, 3.8 seconds later the trident is the one shot in the world, without gravity,
  still, above y 70, and the item rests.
- R10-3 (`on_projectile_hit tell target.do-toss-up-3` on a trident), added before its first run. `tosses-what-it-
  strikes`: thrown at a cow 7 blocks off, within a second the cow is hurt and has been above y 65.5, and the item
  rests.

2026-12-27, first runs of R10-1 (Purpur 26.2, files). On the jar of `42123d8`, once: **failed as meant** (the
landing found nothing listening; the item did not rest, the diamond stayed). With the change, `a-thrown-trident-
answers-its-landing` passed. `kept-when-picked-up` failed on that first run for a script mistake: it looked for
where the item is in the item's own row, which has no such field; the place is in the snapshot's list of what is
visible. The script was corrected, the expectation not, and it then passed (the item is with the thrower, recovery
255 before and after).

First runs of R10-2 and R10-3, with the change (Purpur 26.2, files): both passed (the trident hung still at y 112
without gravity and the item rested; the cow was hurt, rose to y 67 and the item rested). Neither was run on the jar
from before the change; R10-1 is the control for the mechanism all three share.

2026-12-27, the first whole run with R10 (files, `9bdf155`): play 206 of 207, **R10-2 failing**, restart 8 of 8.
The evidence: three shots in the world, two of them arrows of earlier scenarios stuck in the ground at y 64, the
third the trident at y 112, without gravity and still, and the item resting. The check as written asked that the
trident be the only shot in the world, which holds when the scenario runs alone and not in a whole run. That was a
mistake in how the check was written, not in what it is for: it now takes the one shot that is not stuck in the
ground, and asks of it what it asked before. The failing evidence is kept, and the whole run on files is made again.

2026-12-27, the rest of that first whole round with R10 (`9bdf155`): storage passed on files, SQLite and MySQL; the
guards scenarios passed beside WorldGuard (36 of 36) and GriefPrevention (38 of 38). **The play runs on SQLite and
MySQL were cut off by the kit's own time limit** before their summaries (the checks of rounds 9 and 10 made a whole
play run longer than the 1,150 seconds it was given; the run on files ended inside it by seconds). The limit for a
play run is now 1,500 seconds (`run.sh`), and the three play runs are made again. Two things seen in the cut-off run
on SQLite, both kept:

- **N7-4 `likeness` failed once**: half a second after the blow the likeness stood and the zombie was after the
  holder, not the likeness. It had passed in every run before.
- The server did not answer for 15 seconds once, four minutes in. Its thread was in the probe's own search for a test
  item that happens to have a wanted ability (up to 1,500 new items a kind, each with its abilities chosen, in one
  tick). That is the kit's cost, not the plugin's in play; it says that choosing a new item's abilities is not free,
  which is measured apart (see the status entry of the day).

- N7-4b `stays-drawn`, added 2026-12-27 before its first run, because of the failure above: from half a second after
  the blow, what the zombie is after is read ten times a second for three seconds; in at least 27 of the 30 readings
  it is the likeness.
- N7-4c, added 2026-12-27 before its first run. Three runs of N7-4b alone, with every turn of the zombie written down,
  saw no turn at all, and three before them saw the holder in 2 readings of 30 once: the turn back is the zombie's own
  look for the nearest player, which the game makes at odd moments. So the probe raises that look on purpose (`finds`:
  the event the server raises when a creature finds the nearest player, answered the way the server answers it).
  `found-again-is-the-likeness`: while the likeness stands, a zombie that was drawn and finds the holder is after the
  likeness when the event is settled (asked: the holder; settled: the likeness). `and-the-holder-once-it-is-gone`:
  after the likeness is gone the same look leaves the zombie after the holder.

2026-12-27, first runs of N7-4b and N7-4c (the lure scenario alone, on files):

| jar | N7-4b `stays-drawn` | N7-4c `found-again-is-the-likeness` | N7-4c `and-the-holder-once-it-is-gone` |
|---|---|---|---|
| before the change (`9bdf155`) | pass in 7 runs of 7; in one of them the holder in 2 readings of 30 | **fail** as meant: asked the holder, settled the holder | pass |
| with it (`08a17dc`) | pass, 30 of 30 | pass: asked the holder, settled the likeness | pass |

The zombie's own look was seen too, with nothing raised by the probe: in the run with the change its turn log reads
`CLOSEST_PLAYER>PLAYER` as asked and `CLOSEST_PLAYER>MANNEQUIN` as settled in the same tick. N7-4's expectation is
unchanged. The failing evidence of the whole run on SQLite and of N7-4c on the old jar is kept apart from the passing
runs.

2026-12-27, the cut-off runs in numbers: the play servers on SQLite and MySQL each ran 1,149 seconds and ended with
no restart phase (the limit was 1,150); the one on files ran 1,132 seconds.

2026-12-27, the whole kit on `08a17dc` (the decoy's change, the corrected R10-2, the new limit), Purpur 26.2:

| storage | play | restart | storage run |
|---|---|---|---|
| files | 210 of 210 | 8 of 8 | passed |
| SQLite | 210 of 210 | 8 of 8 | passed |
| MySQL | 210 of 210 | 8 of 8 | passed |

Guards: 36 of 36 beside WorldGuard and 38 of 38 beside GriefPrevention, restart 8 of 8 each. The play run on files
had one report of the server not answering for 10 seconds, again in the probe's search for a test item; the others
had none.

2026-12-27, the whole kit on `5d5155a` (the same, with the choice of a new item's abilities made quicker; the same
abilities are chosen), Purpur 26.2:

| storage | play | restart | storage run |
|---|---|---|---|
| files | 210 of 210 | 8 of 8 | passed |
| SQLite | 210 of 210 | 8 of 8 | passed |
| MySQL | 210 of 210 | 8 of 8 | passed |

Guards: 36 of 36 beside WorldGuard and 38 of 38 beside GriefPrevention, restart 8 of 8 each. No run reported the
server not answering.

## Round 11 (R11-1 to R11-6, thirteen checks, added 2026-12-27, before their first run)

Two new verbs (`follow`, `sky`), a new reading of the holder (`stance`), and two things about a view that the game's
own code showed: a sneak held from before a view began ended it at once, and a trident that comes back was dropped
where it lay if it wanted to come back while its owner's eyes were away. The probe has a new request `enchant`
(loyalty on what is held, as an anvil would put it there) and its snapshot says where a player's eyes are, what sky
they alone are shown, the world's time, and each shot's kind and loyalty. The client writes down every clock the
server tells it.

- R11-1 (`on_shoot when holder.stance is sneaking tell target.do-follow-8` on a bow). `standing-it-is-not-asked-for`:
  shot standing, the holder stays in survival and the item does not rest. `the-eyes-go-with-the-shot`: shot sneaking,
  with the sneak held, the holder looks through an item display, a likeness stands where they stood, in at least
  ten readings the eyes are within 8 blocks of the flying arrow nearest them (all but one of those taken), they get
  more than 30 blocks above where the holder stands, and the item rests. `and-are-back-when-it-has-landed`: within 8
  seconds (the view would last 9.5) the holder is in survival where they stood and no likeness is left.
  *As first written (and first run): the shot went out at 16 degrees, at least four readings, more than 20 blocks
  down the lane, back within 7 seconds. Changed 2026-12-27 after that run, see below.*
- R11-2 (`on_entity_inspect tell target.do-follow-4`). `never-out-of-another-players-eyes`: clicking the other player
  does nothing and costs nothing. `over-a-creatures-shoulder`: clicking a cow, the holder's eyes are within 2 blocks of
  it and above its back, a likeness stands, the item rests, the cow is unhurt. `and-back`: 5.5 seconds later the holder
  is in survival where they stood.
- R11-3 (`on_worn when holder.time is night tell holder.do-sky-noon-60` on a helmet, the world set to midnight).
  `the-wearer-alone-sees-noon`: the server shows the wearer hour 6000 and the other player nothing of their own; the
  last thing the wearer's game was told of this world's clock is 6000; everything the other player's game was told
  stays within 400 of 18000, and so does the world's time. `the-sun-slides-there`: the wearer's game was told at least
  ten hours on the way, none more than 600 from the one before. `and-back-when-it-comes-off`: three seconds after the
  helmet is off the wearer is shown no sky of their own, was told at least ten hours on the way back in steps of at
  most 600, and the last is within 400 of the world's time.
- R11-4 (`on_sneak tell holder.do-sky-dusk-10`, the world at hour 1000). `a-sky-that-runs-out`: 1.5 seconds after the
  sneak the holder is shown hour 12800 and the item rests; 11 seconds later they are shown none, and the world's time
  is within 400 of 1000.
- R11-5 (`on_projectile_apex tell target.do-hold-3 + target.do-view-4` on a bow, existing verbs).
  `a-sneak-held-from-before-does-not-end-a-view`: shot while sneaking, the holder is looking on a second into the
  view and still is when the sneak is let go; sneaking again ends it and they are where they stood. **Expected to
  fail on a jar from before this round** (the view ends at once).
- R11-6 (a trident with Loyalty III). `a-trident-that-comes-back-does` (`on_projectile_land tell
  target.do-show-flame-burst`, no view): thrown along the lane it is seen flying with loyalty 3, never lies as an
  item, and is in the hand again within 12 seconds. This is the control for the kit itself. `and-waits-for-its-
  owners-eyes` (`on_projectile_land tell target.do-view-4`): the holder looks on when it lands, the trident never
  lies as an item, and it is in the hand again within 12 seconds. **Expected to fail on a jar from before this
  round** (the trident lies where it landed).

### 2026-12-27: first runs of R11 (Purpur 26.2, files as storage)

On the jar from before this round (`5d5155a`), the two checks that need no new verb, once: **R11-5 failed as meant**
(shot crouching, the holder was in survival a second into the view: `held SURVIVAL`), **R11-6 `and-waits` failed as
meant** (the holder looked on, the trident lay as an item where it landed and was never in the hand again), and the
control `a-trident-that-comes-back-does` passed (in the hand again at the seventh reading, under a second).

On the jar with the change, first run of all thirteen (the summary's 9 of 14 counts the kit's own check of the
server's warnings as well): 8 passed. R11-5 and both of R11-6 passed (the trident stuck in
the ground with loyalty 0 while its owner looked on, had 3 again when they were back and was in the hand at the 43rd
reading, three readings after its owner), R11-2 passed, and so did `standing-it-is-not-asked-for` and `and-are-back`. Five failed, **all five
by mistakes of the script, none by the plugin**:

- `R11-1:the-eyes-go-with-the-shot`: the lane is 40 blocks long and both shots went out at 16 degrees, off its end
  into a part of the world the server was not running, where the first (standing) arrow hung in the air. The check
  compared the eyes with the first arrow in the list, which was that one. The eyes had gone with the second: 13, 29,
  44, 58, 71, 84 blocks down the lane, 0.3 seconds apart, to the farthest a view may be. Corrected: both shots go up
  at 80 degrees and come down on the lane, the eyes are compared with the flying arrow nearest them, and since the
  flight is now five seconds the numbers are at least ten readings, 30 blocks up, back within 8 seconds.
- `R11-3` (all three): the script took the world's clock from the last thing the other player's game was told, and
  the check of the wearer's sky compared the server's count, which carries the days along (54000 for noon on the
  third day), with 6000. Corrected: the clock is looked for in everything told since the hour was set, and the probe
  gives the hour of the day.
- `R11-4`: the same count (108800 for hour 12800). Corrected with it.

Run again with the corrections, R11-1 to R11-4, once: **10 of 10** (eyes within 8 blocks of the arrow in 50 readings
of 50, highest at y 132, back after 6.5 seconds; the wearer's game told 18032, 18632, ... 5432, 6000 while the other's
was told 18032 to 18093; back the same way when the helmet came off; a sky of ten seconds gone after it). On this
server every game is told the clock on every tick, sky or no sky; that is the server's own doing (seen for the player
with no sky as well).

### 2026-12-27: the whole kit on the round 11 state (`4a1a733`, Purpur 26.2)

| storage | play | restart | storage run |
|---|---|---|---|
| files | 223 of 223 | 8 of 8 | passed |
| SQLite | 223 of 223 | 8 of 8 | passed |
| MySQL | 223 of 223 | 8 of 8 | passed |

The thirteen checks of R11 are among the 223 on each. Guards: 36 of 36 beside WorldGuard and 38 of 38 beside
GriefPrevention, restart 8 of 8 each. No run reported the server not answering.

## Round 12 (R12-1 to R12-5, nine checks, added 2026-12-27, before their first run)

Three new plain acts: `hitch` (the holder goes along with a shot of their own), `mimic` (the holder takes after a
creature they clicked) and `tune` (five notes of the item's own). They do not exist on the jar from before, so there is
no control run on it.

- **R12-1** A bow with `on_shoot tell target.do-hitch-10`, loosed almost straight up from the near end of the lane. The
  holder sits on the arrow (at least twenty readings of ten a second), is more than 30 blocks above the lane at the
  highest, stays in survival, and the item rests. Afterwards they sit on nothing, stand on the lane within 4 blocks of
  where they were last seen on the arrow and more than 15 blocks along from where they loosed, and at no reading had
  less than full health: the arrow did not strike them and coming down did not hurt.
- **R12-2** The same with a sneak held from before the shot. After a second they still sit on the arrow, and still
  when the sneak is let go; sneaking again gets them off, more than 16 blocks up, and they come down on the lane with
  full health at every reading.
- **R12-3** An item with `on_entity_inspect tell target.do-mimic-30`. A click at a cow gives the holder nothing and
  costs nothing; so does a click at the other player. A click at a hen gives the holder slow falling and the item
  rests; the hen is there, has its 4 health and no effect, and the other player has not got slow falling.
- **R12-4** An item with `on_sneak tell holder.do-tune-harp-0-2-4-5-7`. On sneaking, the holder's game and the other
  player's, 4 blocks off, are each told to play five sounds at the cues' loudness with the pitches 0.5, 0.63, 0.84, 1
  and 1.26 in that order, all five the same sound of the game's, the last between 0.6 and 1.1 seconds after the first
  (a note every four ticks).
- **R12-5** Another item with `on_sneak tell holder.do-tune-bell-9-0-4-4-1`: 1.68, 0.5, 0.84, 0.84, 0.56, in one sound
  that is not the harp's.

### 2026-12-27: first runs of R12 (Purpur 26.2, files as storage)

**First run, 7 of 9.** R12-3, R12-4 and R12-5 passed, and so did the first check of R12-1 (33 readings on the arrow,
130 at the highest, survival throughout, the item rests) and of R12-2 (on the arrow at y 121 after 1.2 seconds with the
sneak held, still on after letting go). Two failed:

- `R12-1:and-is-set-down-unhurt-where-it-came-down`: **a mistake in the script.** The holder was set down at y 66.05,
  0.18 blocks along from where they were last seen on the arrow, with full health, and stayed there: the kit's client
  has no body and falls only when the script has it report a fall. The script now reads where they were set down and
  then has the client report the fall to the lane.
- `R12-2:sneaking-again-gets-off-and-the-fall-does-not-hurt`: health 16 after getting off at y 128. **A fault in the
  plugin.** The probe was given one more reading (`hurtBy`: what last hurt the player) and the riding checks were run
  again on the same jar: `PROJECTILE:ARROW:3.0` at the first reading after getting off. A rider who gets off in
  mid-air is struck at once by the arrow they rode. Fixed in the plugin: a shot never strikes whoever rode it. The
  failing evidence of both runs is kept.

Also changed in the script before the third run, dated there: above the lane the client now says it is in the air, as
a player's game would, and hangs half a second, not one and a half, before it reports its fall.

**Third run, with the fix, riding checks only, 3 of 4.** R12-2 passed: off at y 128, on the lane with health 20 at
every reading, nothing hurt them. `R12-1:and-is-set-down…` failed again by **a second mistake in the script**: the
first correction compared how high they were set down (65.28) with how high they were last seen on the arrow (69.42).
That sighting is up to 150 ms old and an arrow coming down flies some four blocks a tick, so it says little. How high
they are set down is now held against the lane itself (on it, or within one tick of flight above it); along the lane
the measure is as written above, within 4 blocks of the last sighting.

**Fourth run, all R12 checks, 9 of 9**, and the restart checks 8 of 8.

### A rocket ride (R12-6, two checks, added 2026-12-27, before their first run)

Found by reading the riding code again while the whole kit ran: `on_shoot` answers a crossbow as well, a crossbow may be
charged with a rocket, and a rocket that carries a star bursts where it stops, hurting whoever is within five blocks.
Parting Shot answers a shot loosed with little health left, so its holder could be killed by their own way out. The
whole-kit run begun on `1ffec50` was stopped by me after three minutes for this, with nothing of it read but the last
lines of its output; its partial evidence is kept.

- **R12-6** A crossbow with `on_shoot tell target.do-hitch-10`, charged with a rocket of the shortest flight and one
  star, loosed a little upward along the lane. The holder sits on the rocket for at least two readings, is carried
  more than 9 blocks along and more than 3 up, and the item rests. After the burst they sit on nothing, come down on
  the lane, and had full health at every reading.

Control: on the jar of `1ffec50` the first check is expected to pass and the second to fail, with the holder hurt by
the rocket.

**Control, jar of `1ffec50`: as expected.** The holder sat on the rocket for 14 readings and was carried 40 blocks
along and 16 up; at its burst they lost 5.65 health (`ENTITY_EXPLOSION:FIREWORK_ROCKET`). **With the fix** (a shot
never hurts whoever rode it, by a hit or otherwise): both checks passed, full health at every reading, and with them
all nine of R12-1 to R12-5 again, 11 of 11.

### Arriving as by a pearl beside a guard (G8, G9, added 2026-12-27, before their first run)

Found by reading GriefPrevention's own code while the ride was written: when it refuses a teleport by ender pearl into
a claim, it puts an ender pearl into the player's inventory, to give back the one thrown. `put` and `swap` arrive "as
a pearl would" so that ground closed to pearls is closed to them, and no pearl was thrown: each refusal would hand out
a pearl for nothing. The kit's guard checks had none about arriving. The ground from x 28 on is OLBeta's, as for G1 to
G7; OLAlpha looses level along the lane from x 14.5, and the shot comes down in it.

- **G8** `on_projectile_land tell target.do-put-48`. Beside GriefPrevention: the shot lands beyond x 28, OLAlpha is
  still at x 14.5 and has no ender pearl, having had none. Beside WorldGuard, whose region as set up here lets pearls
  in: OLAlpha is where the shot landed, with no pearl.
- **G9** `on_shoot tell target.do-hitch-10`. OLAlpha sits on the arrow for at least two readings. Beside
  GriefPrevention they were carried beyond x 28 and are afterwards back at x 14.5, on the lane, with full health and no
  pearl. Beside WorldGuard they are set down beyond x 28, on the lane, with full health and no pearl.

Control: G8 beside GriefPrevention on the jar from before (`5d5155a`, where `put` is as on `main`) is expected to fail
with one pearl in hand.

### 2026-12-27: first runs of G8 and G9 (Purpur 26.2, files as storage)

**Control, jar from before, beside GriefPrevention: G8 failed as meant.** The shot landed at x 33.0, OLAlpha was still
at x 14.5, told "You don't have OLBeta's permission to use that.", and had one ender pearl, having had none. (G9 means
nothing on that jar, which has no `hitch`.)

**With the fix, first runs.** Beside GriefPrevention G8 passed (no pearl, still at x 14.5); beside WorldGuard G8 passed
(at x 32.75, where the shot landed, no pearl). G9 failed beside both by **a mistake in the script**: it asked for two
sightings on the arrow, and a level shot is down within a second, most of which the helper that looses it waits itself.
There was one sighting each time, at x 29.1 and 29.4, already beyond the border. What the check is about was as
expected in both: beside GriefPrevention back at x 14.5 on the lane with full health and no pearl, beside WorldGuard
set down at x 32.2 with full health and no pearl. The script now asks for one sighting.

**Second runs.** Beside GriefPrevention 6 of 6 (G1, G8, G9), beside WorldGuard 5 of 5.

### 2026-12-27: the whole kit on the round 12 state (`781fb72`, Purpur 26.2)

| storage | play | restart | storage run |
|---|---|---|---|
| files | 234 of 234 | 8 of 8 | passed |
| SQLite | 234 of 234 | 8 of 8 | passed |
| MySQL | 234 of 234 | 8 of 8 | passed |

The eleven checks of R12 are among the 234 on each. Guards: 38 of 38 beside WorldGuard and 40 of 40 beside
GriefPrevention, G8 and G9 among them, restart 8 of 8 each. No run reported the server not answering.

## Round 13 (R13-1 to R13-10, seventeen checks, added 2026-12-27, before their first run)

Three new plain acts: `soar` (the holder glides without wings), `bounce` (hard landings throw the holder back up) and
`flare` (a harmless firework burst in the item's own shape and colours). They do not exist on the jar from before, so
there is no control run on it. The probe now says of every player whether they glide, writes down every firework
that bursts (where, its stars by the game's names for shape and dye, whether it was made silent and shown to all),
and can end the invisibility it gives; the client counts the bursts its game is told of.

- **R13-1** An item with `on_sneak tell holder.do-soar-4`. Sneaking while standing on the lane: no glide, and the item
  does not rest.
- **R13-2** Twelve blocks above the lane, saying it is in the air as a player's game would, the client sneaks. Not
  gliding before; gliding at every one of at least fifteen readings over the next 3.2 seconds, though they have no
  wings; the item rests. Within the 1.8 seconds after that the glide is over and stays over (four seconds on the
  dial). The client then reports the fall of twelve blocks: they stand on the lane with full health.
- **R13-3** An item with `on_sneak tell holder.do-soar-20`, six blocks up: gliding half a second after the sneak; after
  coming down to the lane, not gliding. What the landing cost is written down and not judged: a landing on wings is
  the game's own affair.
- **R13-4** With no item, a fall of eight blocks costs health (the control). Then an item with
  `on_jump holds 1 by on_craft tell holder.do-bounce-2` and one jump. A fall of eight blocks: one speed is set on the
  holder, straight up, 0.89 blocks a tick within 0.02 (what carries a body 4.8 blocks), and they have full health.
  A fall of six blocks: one speed, 0.76 within 0.02 (3.6 blocks); the client then goes up three and a half blocks and
  comes down, as a thrown player would, and still has full health. A third fall of eight blocks: no speed is set and
  it costs health.
- **R13-5** An item with a spring of three and one jump. A fall of eight blocks with sneak held: no speed is set, full
  health. The next fall of eight blocks, not sneaking: no speed is set and it costs health.
- **R13-6** The other player three blocks behind the holder and a cow two blocks behind, both within the five blocks
  in which a firework of the game's hurts. An item with `on_sneak tell holder.do-flare-star-red-yellow-trail`. On
  sneaking, one firework bursts: one star, shape star, red fading to yellow, with a trail, over the holder (within 0.1
  of them along the lane, between 3 and 5 blocks above it), not refused. It was made silent and not shown to all;
  both players' games are told of one burst. The holder, the other player and the cow have the health they had.
- **R13-7** Sneaking twice within about a second: one burst.
- **R13-8** Another item with `on_sneak tell holder.do-flare-creeper-lime-lime-both`: one burst, a creeper face, lime
  to lime, trail and twinkle.
- **R13-9** A bow with `on_projectile_land tell target.do-flare-burst-blue-white-twinkle`, loosed along the lane: one
  burst, shape burst, blue fading to white, twinkling, within a block of where the arrow struck a block and about a
  block above it.
- **R13-10** The holder made invisible, an item with `on_sneak tell holder.do-flare-ball-white-white-plain`: one
  firework bursts, the holder's game is told of it and the other player's is not.

Not checked by these: how a glide feels and steers in a real game (the test client has no body and stays where it
is); how a burst looks; whether a real player's game follows a throw as the test client is made to.

### 2026-12-27: first run of R13 (Purpur 26.2, files as storage)

Run with `ONLY='r13-'`: 16 of 18 (the seventeen of R13 and the kit's own). Fifteen of the seventeen passed as
written. Evidence: `play-yaml-r13-first-run-two-script-mistakes`.

- **Two script mistakes, one cause.** "R13-4: a spent spring spares nothing" and "R13-5: and the spring is spent
  whole" each asked that a fall which costs health sets no speed on the holder. It always does: the game itself sends
  whoever is hurt their speed. Both falls did cost health (15 of 20) and neither threw anybody. Corrected in the
  script with a dated comment: the two checks now ask that no speed upward was set. Nothing in the plugin changed for
  this.
- **Written down, not judged (R13-3):** coming down six blocks while gliding cost no health.

### An armour stand beside a burst (R13-11, added 2026-12-27, before its first run)

A burst of the game's hurts what is alive within five blocks, and an armour stand, which is not alive, is broken by
it. The probe can now put an armour stand on the lane and says whether it still stands.

- **R13-11** In the scenario of R13-6 an armour stand two blocks from the holder: after the burst it stands.

### 2026-12-27: second run of R13 and a control (Purpur 26.2, files as storage)

- **Control**, on a jar built from the same code with the one line taken out that refuses a burst's hurt
  (`ONLY='r13-flare'`): "R13-6: it hurts nobody" failed (the holder lost 3.3 health, the other player 0.9, the cow
  2.5, each by `ENTITY_EXPLOSION` from a `FIREWORK_ROCKET`) and "R13-11: and breaks nothing" failed (the armour stand
  was gone). The other seven passed. So both checks fail when the burst is the game's own. Evidence:
  `play-yaml-r13-control-burst-hurts`.
- **The real jar** (`ONLY='r13-'`): 19 of 19 (the eighteen of R13 and the kit's own), restart 8 of 8. The two
  corrected checks: each fall cost 5 health and the speed the game sent with the hurt pointed down (-0.16), not up.
  Evidence: `play-yaml-r13-second-run-all-pass`.

### 2026-12-27: after a review of round 13 (corrections, a change of design, and four more checks, all before the third run)

Three reviewers read the round's code against the server's own, and a second reader checked each finding. What that
changed in the plugin is in `docs/abilities-that-act.md`. What it changed here:

- **A change of design (R13-6 to R13-11).** The burst was one of the game's fireworks that the server burst, with the
  hurt it does refused. A server's burst does more than hurt: it wakes sleepers before anybody is asked, is heard by
  sculk, and a firework that begins inside a block strikes that block as a shot does (a decorated pot breaks). Now the
  firework is made, shown, told to burst in the players' games and taken away within one tick, and the server never
  bursts it. The probe therefore writes a firework down when it comes into the world instead of when the server
  bursts it, with how many ticks it was there and whether the server burst it, and "R13-6: a burst in the item's
  shape and colours" asks `exploded === false` and `lived === 0` where it asked that the server's burst was not
  cancelled. The test client now counts a burst only for a thing its game was told of before and has not been told
  is gone, and "R13-6: seen by whoever is near" asks that there was no burst for anything else. The control run above
  (a jar with the hurt let through) belongs to the earlier design and stays as history.
- **Script weakness, R13-2.** "For the time on the dial" passed if the glide was over at any time in a watch that ran
  until some 5.3 seconds after the crouch, so five seconds would have passed for four. It now asks that the glide is
  over no later than 4.6 seconds after the crouch (the watch before it has it gliding up to 3.3).
- **Script mistake, R13-4.** After the last throw the client went up three and a half blocks, a fall that costs nobody
  anything, so "comes down unhurt too" could not fail. It now goes up five: more than the three a body falls unhurt,
  less than the 6.6 the throw spares.

Added before their first run:

- **R13-12** An item that glides at a jump: the climb's jump begins the glide, though the server still has the holder
  on the ground at that moment, and the item rests.
- **R13-13** A spring of two on an item with two charges that only crafting brings back: the first jump takes a
  charge, the second none, because the spring is there and no emptier.
- **R13-14** A glide in the hand and boots that would hang their holder in the air, both at a crouch: the holder
  still glides 850 ms later, the glide's item rests and the boots do not.
- **R13-15** (two checks, a scenario of its own) The holder leaves the server twelve blocks up in a glide and comes
  back: they are where they were, with the game's slow fall, and the way down costs nothing.
  (Changed with the design after the sixth review, below.)

Not checked by these: a glide refused in water and on a ladder (the lane has neither); that a throw is no longer
taken for a jump (the client has no body and makes no move the server could take for one).

### 2026-12-27: third run of R13 and a control for R13-15 (Purpur 26.2, files as storage)

- **Control**, on the jar of the second run, from before the fixes (`ONLY='r13-leave'`): both checks of R13-15
  failed. The holder was back twelve blocks up with no glide and no effect, and the way down cost 9 health
  (`FALL:9.0`). Evidence: `play-yaml-r13-control-leave-before-the-fix`.
- **The jar with the fixes** (`ONLY='r13-'`): 24 of 24 (the twenty-three of R13 and the kit's own), restart 8 of 8.
  The glide was over 4.1 seconds after the crouch. After the last throw a fall of five blocks cost nothing. The
  firework was there for no tick, the server did not burst it, both games were told of it and then to burst it, and
  neither was told to burst anything else. Back from leaving in a glide: slow falling, and the way down cost nothing.
  Evidence: `play-yaml-r13-third-run-all-pass`.

### A throw on the way down from a glide (R13-16, added 2026-12-27, before its first run)

- **R13-16** A glide of two seconds twelve blocks up, and boots that throw their holder up a little at the same
  crouch. The first crouch spends only the glide (the boots are refused to whoever glides). Let go of, the holder
  crouches again and is thrown; the fall of twelve blocks from there costs nothing. Before the fix the throw's own
  allowance of a few blocks replaced the whole way down that the glide had spared.

### 2026-12-27: fourth run of R13 (the glide's scenario) and a control for R13-14 and R13-16

- **Control**, on the jar of the second run, from before the fixes (`ONLY='r13-soar'`): 6 of 8. "R13-14: a hover does
  not end the glide the same crouch began" failed (not gliding 850 ms on, and the boots were spent), and "R13-16: a
  throw on the way down does not take the spared fall away" failed (the fall cost 9 health, `FALL:9.0`). Evidence:
  `play-yaml-r13-control-soar-before-the-fix`.
- **The jar with the fixes** (`ONLY='r13-soar'`): 8 of 8; after the throw the fall of twelve blocks cost nothing.
  Evidence: `play-yaml-r13-fourth-run-soar`.

### 2026-12-27: the whole kit on the round 13 state (`107e692`, Purpur 26.2), first time

| storage | play | restart | storage run |
|---|---|---|---|
| files | 257 of 258 | 8 of 8 | passed |
| SQLite | 257 of 258 | 8 of 8 | passed |
| MySQL | 257 of 258 | 8 of 8 | passed |

The one check that failed was the same on each: "R13-15: and the way down costs nothing"
(`{"y":76,"health":20,"hurtBy":null}`). Back from leaving in a glide the player had the slow fall, as the check
before it found, and then never came down: twelve blocks up, unhurt. The other twenty-three checks of R13 passed on
each. Guards: 38 of 38 beside WorldGuard and 40 of 40 beside GriefPrevention, restart 8 of 8 each. No run reported
the server not answering. Evidence: `play-yaml-r13-107e692-*`, `play-sqlite-r13-107e692-*`,
`play-mysql-r13-107e692-*`, the three `storage-*-r13-107e692-*` and the two
`play-yaml-companions-r13-107e692-guards-*`.

### A mistake in the test client, corrected 2026-12-27: a player who came back kept the last connection's view

The failure was the test client's and not the plugin's. The client says where its player is only while that player
looks through their own eyes, and it knows that by setting the view it was last told of beside its own entity
number. A player who comes back is given a new number. The client kept the view the last connection had ended
with, which was the player's own by the old number, so after any view earlier in the run a player who left and came
back said nothing more of where they were. R13-15 is the only place in the kit where the first player leaves and
comes back. Run with the other scenarios of R13 only, as in its third run, no view had gone before it, and it
passed.

Shown both ways with `ONLY='feats-view|r13-leave'` on the same jar:

- **The client as it was:** 10 of 11, with the same failure and the same numbers (`y` 76, health 20). Evidence:
  `play-yaml-r13-leave-after-a-view-script-uncorrected`.
- **The client corrected** (`join()` forgets the last view, with a dated comment): 11 of 11; the player came down to
  64 unhurt. Evidence: `play-yaml-r13-leave-after-a-view-script-corrected`.

No production code and no expectation changed.

### 2026-12-27: the whole kit again with the client corrected (`107e692`), stopped after two storage kinds

| storage | play | restart | storage run |
|---|---|---|---|
| files | 258 of 258 | 8 of 8 | passed |
| SQLite | 258 of 258 | 8 of 8 | not run |

"R13-15: and the way down costs nothing" passed in the whole run on both. I stopped the run there, before MySQL and
the guards: a second review of the round had by then found faults in the plugin (below), so the code under test was
about to change and the whole kit is run again on what came of it. Evidence: `play-yaml-r13-client-corrected-*`,
`storage-yaml-r13-client-corrected-*`, `play-sqlite-r13-client-corrected-*`, and
`storage-sqlite-r13-client-corrected-stopped-by-me-code-changing` (begun and stopped).

### 2026-12-27: after a second review of round 13 (changes of design, and seven more checks, all before their first run)

A second review, of the fixes that followed the first, found faults that were real. These are deliberate changes of
the plugin; the checks of R13 that were there keep their expectations, and all of them still hold.

- **Water high up is not the ground.** A glide that came into water, lava or onto a ladder was ended as if it had
  landed, so whoever glided through a waterfall forty blocks up paid the whole fall beyond it. That was my own fix
  after the first review. The glide still ends there; the fall beyond is spared like any fall a glide lets go into.
- **The slow fall on leaving is for a fall that would hurt, and lasts as long as that fall.** It was a minute for
  anyone who left in a glide, a block off the ground included. Now none over a drop of three blocks or less, and
  otherwise about two ticks a block and ten seconds over, at most a minute.
- **It is given for every fall that was to be spared**, not only a glide's: to whoever is thrown up by a spring that
  still waits, and to whoever was thrown, ridden or let go of by anything else of the plugin's.
- **A landing's throw is told from a jump by what follows it.** The first jump the server sees within two seconds
  of a throw upward off the ground is the throw, once. Before, any jump within eight ticks of any throw was ignored:
  too short for a slow connection, and a real jump right after a slide was swallowed.
- **No view takes a glider out of the glide**, and a glide, a hover and a view are each asked again at the moment
  they would begin. A view that begins during a spared fall puts its holder back into it spared.
- **The spring has the last word on a landing again**, so a fall another plugin refuses spends none; a ward is not
  looked at for a landing a spring waits for.
- **A burst is counted against its two seconds only when somebody can be shown it**: nobody further than 64 blocks.
- **An item's reputation reads a hurt last**, so a fall that an ability or another plugin then refuses is no brush
  with death. This one was there before the round.

The probe has one new request, `nofall`: it refuses a player's falls at a late priority, as a guard does.

- **R13-17** One block of water eight blocks up, set without telling its neighbours so that it stays. A holder
  glides twelve blocks up, comes down into the water and on through it. The glide is over in the water, and the
  fall beyond costs nothing.
- **R13-18** A holder who leaves two blocks up in a glide comes back with no slow fall.
- **R13-19** A spring of three, a fall of eight blocks, and the holder gone at the top of the throw, eight blocks
  up. Back there, they have the slow fall and come down unhurt. (Changed with the design after the sixth review, below.)
- **R13-20** A glider with a bow whose shot shows the view from its highest point shoots straight up. They are still
  gliding and still themselves four seconds on; the bow is not spent.
- **R13-21** Feather Landing in the hand and a spring of one. The spring takes a fall of eight blocks and the ward
  says nothing; afterwards a fall of 7 costs 1, as a fresh ward makes it (D1).
- **R13-22** The probe refuses the holder's falls. A fall of eight blocks sets no speed; with the refusal off again,
  the next fall is thrown back at full strength.
- **R13-23** An item that shows flames at every jump, and a spring of two. The client's first move upward after
  each landing's throw shows none, the first of them 700 ms after the throw; the jump after that shows them.
  (Rewritten with the design after the fourth review, below.)

Two of these were written with mistakes that their first run on the fixed jar found, each corrected with a dated
comment before it was counted:

- **R13-23** counted charges, and an act that costs nothing takes none; no charge was ever taken. It counts the
  flames the player's game is shown.
- **R13-21** began with the spring R13-13 winds and never lands on still there, so the spring it asked for was
  refused and the fall meant for the ward was thrown back as well. That spring is spent first, by a landing crouched.

### 2026-12-27: fifth run of R13 and controls for the seven new checks (Purpur 26.2, files as storage)

- **The jar with the second set of fixes** (`ONLY='r13-'`): 30 of 32, the two script mistakes above. Evidence:
  `play-yaml-r13-fifth-first-two-script-mistakes`. The bounce scenario again (`ONLY='r13-bounce'`): 10 of 11 with
  R13-23 corrected (`play-yaml-r13-fifth-bounce-one-script-mistake`), then 11 of 11 with both
  (`play-yaml-r13-fifth-bounce-all-pass`): flames shown 0, 12, 24, 24, 24, 36.
- **Control on `107e692`**, the jar from before these fixes (`ONLY='r13-'`): 26 of 32, and the six that failed are
  the six that should. R13-17: the fall beyond the water cost 3 health (`FALL:3.0`). R13-18: back with slow falling.
  R13-19: back with none, and the fall cost 5 (`FALL:5.0`). R13-20: a spectator, the glide gone, the bow spent.
  R13-22: the refused fall set a speed of 0.89 (the spring was spent on it). R13-23: flames at every move upward (0,
  12, 24, 36, 48, 60). Evidence: `play-yaml-r13-control-new-checks-on-107e692`.
- **Control on `d6141a4`**, the round's first jar, for R13-21 (`ONLY='r13-bounce'`): 9 of 11. R13-21 failed as
  meant: the ward said "Feather Landing: softened your fall" at the landing the spring was there for. R13-23 failed
  there too, as on `107e692`. Evidence: `play-yaml-r13-control-ward-check-on-d6141a4`.

### 2026-12-27: after a third review of round 13 (changes of design, and three more checks)

A third review, of the second set of fixes, confirmed five more faults, two of them in what leaving the server does.
These are again deliberate changes of the plugin. No earlier expectation changed, and all still hold.

- **Leaving makes no fall harmless that staying would not have.** The slow fall went to anyone who left with any
  spared fall, however short, over any drop: a throw of two blocks and a disconnect took the hurt out of a fall from
  any height. Now the whole fall, what lies behind and what lies below, is measured against what was spared.
- **Leaving leaves no spared fall to be paid.** Within three blocks of the ground nothing was done at all, and the
  server keeps how far a player has fallen: they came back, dropped the last blocks and paid the whole fall. What
  they fell so far is now forgotten in every such case; the slow fall is still only for a drop that would hurt.
- **Where a leaver is, is asked of the world.** Whether they were in water was read from what the game last noted of
  them, which is where their eyes were for one put back from a view in that moment.
- **A throw in the air can look like a jump too**, when the player's game touches the ground before the throw
  reaches it. The first jump after such a throw is the throw for as long as a message takes there and back. A throw
  another plugin refuses is followed by none.
- **A spring's minute does not run during a view.**

- **R13-24** A throw of two blocks, twenty blocks up, and the holder gone. Back there: no slow fall, and the fall
  costs what a fall of twenty blocks costs.
- **R13-25** A glide of two seconds lets its holder go twelve blocks up; they come down to two and a half blocks
  above the ground and leave. Back there: no slow fall, and the landing costs nothing.
- **R13-26** An item that shows flames at every jump, and boots that throw two blocks up at a crouch. Half a block
  off the ground the holder crouches; two ticks later their game says it has landed and then left the ground again.
  No flames for that; flames at the jump after.

R13-26 was written with a mistake its first run found, corrected with a dated comment before it was counted: the
landing and the leaving were written in the same instant as the crouch and so reached the server before the throw,
which the plugin makes in the tick after the crouch. What that showed was a jump before any throw, answered as one.

Runs (Purpur 26.2, files as storage):

- **The jar with the third set of fixes** (`ONLY='r13-'`): 34 of 35, the script mistake above. Evidence:
  `play-yaml-r13-sixth-first-one-script-mistake`. The bounce scenario again with it corrected: 12 of 12
  (`play-yaml-r13-sixth-bounce-all-pass`), flames 36, 48, 48, 60.
- **Control on the jar with the second set of fixes** (`ONLY='r13-leave|r13-bounce'`): 15 of 18, and the three
  that failed are the three that should. R13-24: back with slow falling, and the fall cost nothing. R13-25: the
  landing cost 9 (`FALL:9.0`). R13-26: flames for the throw (36, 48, 60, 72). Evidence:
  `play-yaml-r13-control-three-new-checks-on-the-second-fixes`.

### 2026-12-27: after a fourth review of round 13 (one change of design with its check rewritten, and two more checks)

A fourth reader, of the third set of fixes, found one fault that mattered and three small ones. I had started the
whole kit on that set meanwhile and stopped it during its first play run, since the code under test was changing
again; what there was of it is in `play-yaml-r13-third-fixes-whole-run-stopped-by-me-code-changing`.

- **A jump after a throw is a jump (design change; R13-23 rewritten before its next run).** The third set took the
  first jump within two seconds of a throw off the ground for the throw. The reader read in the server's code that
  it mostly sees no jump for a throw at all: it moves the player by the speed itself in the tick it sends it and has
  them in the air from then on. The mark then waited, unused, for the jump the player made after coming down. Now a
  speed upward is taken for a jump only for as long as a message takes there and back, counted from when it is sent
  (so one that another plugin refuses counts for nothing), and whoever set it. R13-23 said the opposite of the new
  rule in one of its steps (a move upward 700 ms after a throw, on a connection that answers at once, was to be no
  jump) and is rewritten: first a game that stands still after the landing, rises by the throw, comes down and jumps
  a second after it, which is a jump; then the throw's own leaving of the ground, seen as a jump because the game
  said it stood just before, which is not, and the jump after it, which is.
- **The slow fall is taken back once they are down.** It was given with ten seconds to spare and left on.
- **The way down is measured under the whole body**, not along one line through the middle of the feet.

The test client can now be `quiet`: a game whose player stands still says nothing of where it is, where this client
says it every tick. R13-23 uses it between a landing and the throw's arrival. R13-26 waits for the speed to arrive
before it answers it, where it waited two ticks: the same scenario, without depending on how the ticks fall.

- **R13-27** After R13-15's return in a glide and the way down: half a second after they stand, the slow fall is gone.
  (Withdrawn with the design after the sixth review, below.)
- **R13-28** One block of the floor is taken out. The holder stands at its rim, the middle of their feet over the
  hole, is thrown six blocks up (a fall of nine is spared) and leaves at the top. Back there: the slow fall, a
  landing on the rim that costs nothing, and no slow fall once they stand. (Changed with the design after the sixth review, below.)

Mistakes of mine in these, each found by a run and corrected with a dated comment:

- **R13-23**, in its new form, took its readings across each climb, and a climb from the ground begins with a jump
  of its own. Its first run read 0, 12, 36, 48, 60: every jump answered and neither throw. The readings are now
  taken once each climb is under way.
- **R13-28** was put between R13-25's last reading and its verdict, so R13-25 was judged on R13-28's reading. On
  the fixed jar both were right and nothing showed; the control on the earlier jar showed R13-25 failing, which it
  does not. R13-28 now follows it, and both jars were run again.

Runs (Purpur 26.2, files as storage):

- **The jar with the fourth set of fixes** (`ONLY='r13-'`): 36 of 37, R13-23's readings as above
  (`play-yaml-r13-seventh-first-one-script-mistake`). The bounce scenario with that corrected: 12 of 12, flames 0,
  12, 24, 24, 36, 48, 48, 60 (`play-yaml-r13-seventh-bounce-all-pass`). The leave scenario with R13-28 moved: 9 of 9
  (`play-yaml-r13-seventh-leave-all-pass-script-corrected`).
- **Control on the jar with the third set of fixes** (`ONLY='r13-leave|r13-bounce'`): R13-23 failed as meant, and it
  is the reader's finding on a server: flames 0, 12, 24, 24, 24, 36, 36, 48, so the jump a second after the first
  throw showed none. R13-27 failed as meant (slow falling still there after the landing). R13-28 failed as meant (no
  slow fall, and the landing cost 3: `FALL:3.0`). Evidence:
  `play-yaml-r13-control-fourth-review-checks-on-the-third-fixes` (with R13-25 misjudged as above) and, with the
  script corrected, the leave scenario again: 7 of 9, the same two (`play-yaml-r13-control-leave-on-the-third-fixes-script-corrected`).

### 2026-12-27: after a fifth review of round 13 (five more checks)

A fifth reader, of the fourth set of fixes, confirmed five faults: two that mattered and three small ones. The whole
kit had been started on that set and was stopped during its SQLite play run, since the code under test was changing
again. What had finished of it passed (play on files 270 of 270 and 8 of 8 after the restart, storage on files);
those and the part that was stopped are in `play-yaml-r13-fourth-fixes-*`, `storage-yaml-r13-fourth-fixes-*` and
`play-sqlite-r13-fourth-fixes-stopped-by-me-code-changing`.

What changed in the plugin (the design is in `docs/abilities-that-act.md`):

- **The knock of a player's blow is not a jump.** For a blow dealt by a player the server asks about the speed from
  before the blow and sends the one the blow left, so the fourth set, which went by what is asked about, marked
  nothing. What is on the struck player when the server asks now counts as well. An explosion's push counts too.
- **A jump of the player's own is told by its first step**, even in the short time after a speed was sent.
- **The slow fall is not taken back in water or on a vine high up**, only where there is nothing further to fall.
- **The way down is measured for the body they come back with**, not for one an item has made larger.
- **The slow fall handed out is told from others by how long it has left**, and a shorter one it took the place of
  is given back.

The probe has one more request, `slowfall` (slow falling as a potion gives it, for so many ticks), and writes two
more things of each player into a reading: `wet` (whether the server has them in water) and `slow` (what slow fall
is on them: how long, ambient or not, with particles or not).

- **R13-29** The holder stands and says nothing, as a game does whose player stands. The other player strikes them.
  Their game rises by exactly the speed it was sent (0.36): no flames from an item that shows them at every jump.
  The jump after it shows them.
- **R13-30** The holder is thrown six blocks up and hurt on the way. The server sends the speed they have, still
  upward (0.91). At once their game says it stands and then jumps (a first step of 0.42): flames. A game on a slow
  connection could have come down by then; this client, which answers at once, stands in for one. The hurt is asked
  for without waiting for the probe's answer, so that the jump follows the speed within the four ticks allowed.
- **R13-31** In R13-15's flow, back twelve blocks up with the slow fall: water is put where they are. The server has
  them in water and the slow fall is still theirs. The water is taken away again and the way down follows.
  (Changed with the design after the sixth review, below.)
- **R13-32** A worn item makes the holder three blocks tall and one wide (`do-size-6-5`). They glide twelve blocks
  up at x 0.6; a block is put two below them at x 1, where only the larger body is over it. They leave and come
  back at their own size: the slow fall, and a way down of twelve blocks that costs nothing. (Changed with the design after the sixth review, below.)
- **R13-33** Gliding twelve blocks up, the holder is given a potion's slow fall of 150 ticks and leaves. Back: one
  slow fall, the plugin's, longer than the potion's. After the landing: the potion's again, not ambient, with its
  particles, with between 20 and 150 ticks left. (Changed with the design after the sixth review, below.)

Runs (Purpur 26.2, files as storage). No script mistake this time: each of the five passed at its first run.

- **The jar with the fifth set of fixes** (`ONLY='r13-leave|r13-bounce'`): 25 of 25
  (`play-yaml-r13-eighth-leave-and-bounce-all-pass`). Readings of the new checks: R13-29 flames 84, 84, 96 with a
  knock of 0.3608; R13-30 flames 96, 108 after a speed of 0.909; R13-31 in water at y 76 with slow falling;
  R13-32 scale 1.667, back with slow falling, down with 20 health; R13-33 the potion's 149 ticks before, the
  plugin's 196 ambient on return, the potion's 83 after the landing. Then every round 13 scenario in one run
  (`ONLY='r13-'`): 42 of 42 (`play-yaml-r13-eighth-all-r13-pass`).
- **Control on the jar with the fourth set of fixes**, same scenarios: 19 of 25, the five new checks failing as
  meant and one more because of one of them (`play-yaml-r13-control-fifth-review-checks-on-the-fourth-fixes`).
  R13-29: flames 84, 96, 108, the knock answered as a jump. R13-30: flames 108, 108, the jump not answered.
  R13-31: in water at y 76 and no slow fall left. **R13-15's second half failed with it, and that is the reader's
  finding on a server**: with the slow fall gone in the water, the way down cost 9 health (`FALL:9.0`). R13-32: no
  slow fall on return, 9 health for the way down. R13-33: no slow fall after the landing.

### 2026-12-27: after a sixth review of round 13 (a change of design, seven checks changed with it, four more checks)

A sixth reader, of the fifth set of fixes, confirmed five faults, all small. Four of them were in the slow fall
handed to whoever leaves in the air, and each was a way for it to go wrong beside other effects of the same kind: a
shorter slow fall that reached the player on the way down was taken away with it at the landing; a hand-out another
plugin refused was written down as made, and the player's own potion was then cut short; a second hand-out while the
first was on took the first for a potion and gave it back after the landing; and a knock that another plugin had
lowered was still counted as upward, so the jump after it went unanswered. The fifth was the remainder of an older
one: a jump off honey has half the first step.

The whole kit had been started on the fifth set and was stopped during its SQLite play run, since the code under
test was changing again. What had finished of it passed (play on files 275 of 275 and 8 of 8 after the restart,
storage on files); those and the part that was stopped are in `play-yaml-r13-fifth-fixes-*`,
`storage-yaml-r13-fifth-fixes-*` and `play-sqlite-r13-fifth-fixes-stopped-by-me-code-changing`.

**The change of design.** No slow fall is handed out any more. This was the fifth form of it and every review found
new holes: the game's effect is shared with every potion, arrow and plugin that gives it, and the plugin's part of
it cannot be told from the rest reliably. Now what fall was to be spared is written on the player as they leave (a
number of blocks), and when they are back the plugin spares that fall itself, exactly as it does for a player who
stays: once, up to that many blocks, until they are down, and for a minute at most. Nothing is measured and no effect
is touched. This is a deliberate change of what is expected, made by me, so the checks that asked for the slow fall
are changed before their next run, each with a dated note in the script:

- **R13-15** now asks that the holder is back in the air with no glide and **no** effect, and, as before, that the
  way down costs nothing.
- **R13-31** now asks that water put where they are, twelve blocks up, ends nothing: they are in water, have no
  effect, and the way down after it (R13-15's second half) still costs nothing.
- **R13-27** (the slow fall is taken back once they are down) is withdrawn: there is none to take back, and R13-15
  asks that none is on them.
- **R13-19** now asks that one who leaves at the top of a spring's throw is back there with no effect and comes
  down unhurt.
- **R13-28** now asks that one who leaves above the rim has no effect on return and lands on it unhurt.
- **R13-32** now asks that one a worn item made larger has no effect on return and comes down unhurt.
- **R13-33** now asks that a potion's slow fall is left as it was: on return it is the potion's, not ambient, with
  its particles, and it is the same one after the landing.
- R13-18, R13-24 and R13-25 ask what they asked before and are unchanged.

The other changes in the plugin: a speed another plugin changed counts as changed (what is sent), and one nobody
changed counts as what is on the player; honey's half is counted into a jump's first step.

The probe has one more request, `flat` (as a plugin that takes the rise out of every speed this player is sent,
without refusing it).

Four checks added before their first run:

- **R13-34** With `flat` on, the other player sprints and strikes the holder. The knock the blow left on them goes
  0.4 up, as near a jump's first step as a speed gets, but what is sent goes nowhere up. The holder's jump right
  after it is a jump: flames.
- **R13-35** After R13-18's return two blocks up and the landing: a second later the holder goes eight blocks up
  and comes down, and that fall costs its 5 health. What was kept for the return was spent at the landing.
- **R13-36** The holder leaves twelve blocks up in a glide, comes back, and does not move for 22 seconds, longer
  than a fall is spared after a throw. The way down still costs nothing.
- **R13-37** R13-30 again with honey for the floor under the holder: thrown, hurt on the way, and then their game
  says it stands and jumps with a first step of 0.21. Flames.

Runs (Purpur 26.2, files as storage). No script mistake this time: each new or changed check passed at its first
run.

- **The jar with the design changed** (`ONLY='r13-leave|r13-bounce'`): 27 of 27
  (`play-yaml-r13-ninth-leave-and-bounce-all-pass`). Readings: R13-15 back at y 76, not gliding, no effects, down
  with 20 health; R13-31 in water at y 76, no effects; R13-35 `FALL:5.0`, 15 health; R13-19 back at y 72, no
  effects, 20 health; R13-24 the fall paid as before (`FALL:17.0`); R13-25 20 health; R13-28 20 health on the rim;
  R13-32 20 health; R13-33 the potion's 149 ticks before, 118 on return, 84 after the landing, never ambient;
  R13-34 a speed of 0 upward sent, flames 108 then 120; R13-36 back at y 76, 20 health after 22 seconds.
- **Control on the jar with the fifth set of fixes**, same scenarios: 19 of 27
  (`play-yaml-r13-control-sixth-review-checks-on-the-fifth-fixes`). The seven that ask for no effect or for the
  potion left alone fail there because that jar hands out the slow fall, which is the old design and no fault by
  itself. Two fail on faults: **R13-34** (flames 108, 108: the jump after the lowered knock unanswered, the
  reader's finding on a server) and **R13-36** (the late return cost 9 health, `FALL:9.0`: the slow fall, sized for
  the drop with ten seconds over, had run out; nobody had reported this one). R13-35 passes on both jars: it guards
  the new design against sparing a later fall and shows no fault of the old.
- **R13-37 with its control.** On the jar with the design changed but honey not yet counted: 15 of 16 in
  `ONLY='r13-bounce'`, R13-37 failing as meant (flames 120, 120)
  (`play-yaml-r13-control-honey-check-on-the-ninth-jar`). On the final jar every round 13 scenario in one run
  (`ONLY='r13-'`): 45 of 45, R13-37 with flames 120 then 132 (`play-yaml-r13-tenth-all-r13-pass`).

### 2026-12-27: after a seventh review of round 13 (the kit's time limit, and two more checks)

**The whole kit, begun on the jar above, was cut off by its own time limit.** The play run on files reached 274
checks with none failed and was stopped after 1,480 seconds, four checks before its end: the checks of round 13 had
made a whole play run longer than the 1,500 seconds it was given. The limit for a play run is now 1,800 seconds
(`run.sh`, with a dated note). I stopped the kit during the SQLite play run that followed. Evidence:
`play-yaml-r13-sixth-fixes-cut-off-by-the-kits-time-limit-274-pass-none-failed`,
`storage-yaml-r13-sixth-fixes-*` (passed) and `play-sqlite-r13-sixth-fixes-stopped-by-me-time-limit-being-raised`.

A seventh reader, of the design above, confirmed six things: one that matters, four small, and a comment left over
from the old design. What changed in the plugin (the design is in `docs/abilities-that-act.md`):

- **The time a fall is spared runs only while they move.** A connection that goes silent takes about half a minute
  to become a leave; the spared fall had run out after twenty seconds, nothing was written, and the fall was paid on
  return. Now every tick a player is found exactly where they were puts the end off by one.
- **What is written on a leaver includes the time left**, and no new time is given for coming back. Before, a
  return gave a fresh minute, so leaving again and again kept a spared fall alive.
- **Nobody is written on who is down, which is standing with no fall behind them.** Standing alone was asked
  before, and the server also takes a player for standing in the last blocks of a fall.
- **Whether a speed was changed after a player's blow** is told by the struck player's own speed at the blow, not by
  what the first listener to the question saw, which depended on the order plugins are asked in.
- **Honey:** where honey is among the blocks under a player, a first step of either kind is a jump's. Before, only
  the block under the middle of the feet was looked at, which is not always the one the game goes by.

R13-36 asks what it asked (a return that does not begin to fall for 22 seconds is still spared); its comment in the
script is brought up to date, since the reason is now the clock that stands still and no longer a longer time.

Two checks added before their first run:

- **R13-38** A glide of two seconds lets its holder go twelve blocks up. They stay exactly there for 22 seconds and
  only then leave. Back, the way down costs nothing.
- **R13-39** Let go of twelve blocks up as before, the holder drifts sideways without falling for 14 seconds,
  leaves, comes back and drifts for 14 more. Then they fall, and it costs 9 health: 28 seconds of moving, where a
  fall is spared for 20, and coming back gave no new time.

Runs (Purpur 26.2, files as storage). No script mistake: both passed at their first run.

- **The final jar** (`ONLY='r13-leave|r13-bounce'`): 30 of 30 (`play-yaml-r13-eleventh-leave-and-bounce-all-pass`).
  R13-38: back at y 76, down with 20 health. R13-39: 20 health after the 28 seconds, then `FALL:9.0`, 11 health.
  R13-34 and R13-37 as before (a speed of 0 upward sent, flames 108 then 120; flames 120 then 132 off honey).
- **Control on the jar before** (`ONLY='r13-leave'`): 13 of 15, the two new checks failing as meant
  (`play-yaml-r13-control-seventh-review-checks-on-the-tenth-jar`). R13-38: the way down cost 9 health
  (`FALL:9.0`), the reader's finding on a server. R13-39: 20 health after the fall, the spared fall kept alive by
  leaving.

### 2026-12-27: after an eighth review of round 13 (three more checks, and the time limit once more)

**The whole kit, begun on the jar above, was stopped by me part-way,** when the eighth reader's findings came in and
the code under test changed. What it had done: play on files 280 of 280 with restart 8 of 8, and storage on files
passed. Evidence: `play-yaml-r13-seventh-fixes-*`, `storage-yaml-r13-seventh-fixes-*` and
`play-sqlite-r13-seventh-fixes-stopped-by-me-code-changing`.

An eighth reader found three small things; the second reader confirmed two and called one possible, and that one was
then shown on a server (R13-40's control, below). What changed in the plugin:

- **Down means standing on something.** With "no fall behind them" added after the seventh review, a player whose
  game was silent a few blocks over a ledge still read as down after some seconds: the server tries a step for them
  each tick with a speed of its own, which grows while their game says nothing, and takes them for standing when
  that step reaches something. The spared fall was dropped while they hung. Now the world is asked whether anything
  is under their feet as well.
- **A mace's smash.** It sends two speeds that nobody is asked about: whoever stands near what it strikes is pushed
  away and 0.7 upward, and its wielder is sent their own speed with a rise of 0.01 in it. Both now count as a speed
  sent, when they are made, like an explosion's push.
- **What speed a struck player had is kept for every player struck in a tick.** One blow was kept before, and a
  plugin that strikes a second player from inside a blow replaced it. (Nothing here does that; not tried on a
  server.)

A play run's time limit is now 2,100 seconds (`run.sh`, with a dated note): the whole play run above took about
1,600 of the 1,780 seconds its client was given, and three checks were added after it.

Three checks added before their first run:

- **R13-40** Let go of twelve blocks up by a glide, with a block put three blocks under their feet, the holder's
  game says nothing for six seconds. The block is taken away, they fall the twelve blocks, and it costs nothing.
- **R13-41** The other player falls two and a half blocks with a mace beside a cow and strikes it. The holder, two
  blocks from the cow, is sent the push (0.62 upward); their game says it stands and then rises by that. No flames
  from an item that shows them at every jump, and flames at the jump after.
- **R13-42** The holder brings the mace down themselves, in boots that show flames at every jump. They are sent 0.01
  upward; their game, down by then, leaves the ground by that hair. No flames, and flames at the jump after.

One script mistake, corrected with a dated comment before any run that counts: R13-41 first sent only the rise.
Its control on the jar before the fix passed, and so told nothing: the server moves a pushed player up by itself in
its next tick and no longer has them standing when the rise arrives after that, and whether a tick fell between was
chance. The holder's game now says it stands and then rises in one, as one that walks does each tick
(`play-yaml-r13-control-mace-checks-on-the-eleventh-jar` is the run that showed the mistake: 17 of 18, R13-42
failing as meant and R13-41 passing).

Runs (Purpur 26.2, files as storage):

- **Controls on the jar before** (the eleventh). `ONLY='r13-leave'`: 15 of 16, R13-40 failing as meant: the fall
  cost 9 health (`FALL:9.0`), the reader's finding on a server
  (`play-yaml-r13-control-eighth-review-check-on-the-eleventh-jar`). `ONLY='r13-bounce'`, with R13-41 corrected: 16
  of 18, R13-41 and R13-42 failing as meant, flames at the push's rise (132 then 144) and at the hair's (168 then
  180) (`play-yaml-r13-control-mace-checks-corrected-on-the-eleventh-jar`).
- **The final jar.** `ONLY='r13-'`, before the mace checks were written: 48 of 48, R13-40 with 20 health after the
  fall (`play-yaml-r13-twelfth-all-r13-pass`). `ONLY='r13-bounce'` with them: 18 of 18, no flames at either rise
  (132, 132, 144 and 156, 156, 168) (`play-yaml-r13-twelfth-bounce-with-mace-checks`).

The whole kit on this jar was stopped by me during its first play run, which had passed 280 checks with none failed:
a ninth reader's finding came in and the code under test changed
(`play-yaml-r13-eighth-fixes-stopped-by-me-code-changing`).

### 2026-12-27: after a ninth review of round 13 (the mace fix narrowed, and one more check)

A ninth reader, of the three fixes above, found one small thing in the first of them, and the second reader
confirmed it: counting every upward push by a thing was too wide. A perched ender dragon's wings push whoever is near
0.2 upward in every tick with no hurt, and the server tells that speed only to the other players, never to the
pushed player's own game. The plugin marked them all the same, so a jump of theirs within the short time after it
could go unanswered. Now a push counts only if whoever pushes brought a mace down in that same tick. Nothing was
found in the other two fixes. A tenth reader, of the narrowed rule alone, found nothing.

For this the probe has one more request, `wing`: the server's own push of a player by a creature, 0.2 upward, once
a tick for six ticks, by the server's own code (reached by reflection, since it is no part of the API).

One check added before its first run:

- **R13-43** The holder is given that push in the cow's name. No speed reaches their game. Their jump meanwhile,
  with a first step of half a block (no jump's height, as against a slab's edge), shows flames from an item that
  shows them at every jump.

Runs (Purpur 26.2, files as storage, `ONLY='r13-bounce'`). No script mistake: the check failed on the jar before
and passed on the final one at its first run on each.

- **Control on the jar before** (the twelfth): 18 of 19, R13-43 failing as meant: no flames (168, 168), with the
  server's own speed for the player at 0.12 upward and no speed sent
  (`play-yaml-r13-control-ninth-review-check-on-the-twelfth-jar`).
- **The final jar:** 19 of 19, flames at that jump (168, 180); R13-41 and R13-42 as before, no flames at the push's
  rise or the hair's (`play-yaml-r13-thirteenth-bounce-all-pass`).

The whole kit on the final jar is in the next entry.

### 2026-12-27: the whole kit on the final jar of round 13 (`ec0091f`)

Purpur 26.2, the jar built from `ec0091f`, one run of each, nothing repeated. Nothing failed.

| Storage | Play | After a restart | Storage run |
|---|---|---|---|
| files | 284 of 284 | 8 of 8 | passed |
| SQLite | 284 of 284 | 8 of 8 | passed |
| MySQL | 284 of 284 | 8 of 8 | passed |

| Beside a guard (files) | Play | After a restart |
|---|---|---|
| WorldGuard | 38 of 38 | 8 of 8 |
| GriefPrevention | 40 of 40 | 8 of 8 |

A play run took about 1,650 seconds of the 2,100 it is given. Evidence: `play-*-r13-ninth-fixes-*`,
`storage-*-r13-ninth-fixes-*` and `play-yaml-companions-r13-ninth-fixes-guards-*`. Both test tiers on the same code:
1,257 tests with 0 failures and 5 skipped; the slow tier 56 with 0 failures and 8 skipped.

The whole kit was begun four times on this round's later jars and stopped or cut off three times, each noted above:
cut off by its own time limit (274 passed, none failed), then stopped by me twice when a review's finding changed
the code under test (280 passed, none failed, each time). No run of it on any of these jars had a failed check.

## Round 14 (R14-1 to R14-24, twenty-seven checks, and G10, four checks; added 2026-12-27, before their first run)

Four new plain acts, each done through one of the game's own measures of a body and not by moving anybody: `weight`
(a quarter to three times one's own weight for a time, for the holder or a creature they met), `slide` (any ground as
slick as ice or slime under them), `reach` (the holder's hands reach blocks further off, for a time or while worn) and
`tint` (the edges of the holder's own sight redden, for a time or while worn). They do not exist on the jar from
before, so there is no control run on it. The probe now reads three more measures of every player (weight, hold on
the ground, harm from falls), says for how many ticks more the plugin has a player marked as moved by it, which
border a player alone is shown and where the world's own is, and the same measures of every creature it made; on
request it shows a player a border of its own, standing in for another plugin's. The client writes down every change
of those measures it is told of, for any creature, and everything it is told of a border.

- **R14-1** (two checks) An item with `on_sneak tell holder.do-weight-quarter-12`. After a sneak the server has the
  holder at a quarter of their weight and falls cost them nothing, the other player is unchanged, the item rests and
  the holder is marked as moved. Their own game and the other player's are told of the new weight in five or more
  steps, each lighter than the last.
- **R14-2** Ten blocks up and down again while light: no health lost.
- **R14-3** Twenty up, ten down, and there they hang until the twelve seconds are over. The server has counted ten
  blocks of fall; when the weight is back it counts none, and the ten blocks still under them cost what ten blocks
  cost anyone (seven).
- **R14-4** A sword with `on_strike tell target.do-weight-quarter-5`: the struck cow is a quarter of its weight and
  unhurt by falls, the other player's game is told in steps, the holder's own weight is untouched, and six seconds
  later the cow is as it was.
- **R14-5** The holder leaves the server at half their weight and comes back at their own, hurt by falls as anyone.
- **R14-6** (two checks) A sword with `on_strike tell target.do-slide-ice-6`: the struck cow's hold on the ground is
  a twentieth of its own, nothing else of it has changed, and it is its own again afterwards. And the thing itself:
  from the same blow it slides half a block or more further than a cow struck with a plain sword.
- **R14-7** `on_sneak tell holder.do-slide-slime-5`: the holder's hold is half their own, theirs alone, they are
  marked as moved a second in and three seconds in, and it is over when the five seconds are.
- **R14-8** A chestplate with `on_worn tell holder.do-reach-3-60`: the holder's reach for blocks is 7.5 where it was
  4.5, the other player's is 4.5, and their own game is told in steps.
- **R14-9** A lever 7.5 blocks from the holder's eyes cannot be thrown before, and can while the chestplate is worn;
  one 9.5 blocks off cannot.
- **R14-10** Taken off: 4.5 again, and the nearer lever no longer answers.
- **R14-11** Worn three and a sneak that lends six for five seconds: 10.5, then 7.5 again. A sneak that would lend
  two is not begun and the item does not rest.
- **R14-12** (two checks) A helmet with `on_worn when holder.time is night tell holder.do-tint-faint-10`. By day the
  holder is shown no border of their own. At night they are: of the world's own size and at its place, with a warning
  distance that makes three tenths of red where they stand; the other player is shown none and told nothing, and the
  world's own border is as it was. The holder's game is told six or more warning distances, each larger than the last.
- **R14-13** By day again: six or more, each smaller, the last the world's own five; the border they are shown is the
  world's again.
- **R14-14** `on_sneak tell holder.do-tint-deep-3`: eight tenths, the item rests, and three seconds later it is gone.
- **R14-15** The probe shows the holder a border of its own. A sneak: that border is still theirs, untouched, the
  item does not rest, and their game was told nothing.
- **R14-16** A sneak first, then the probe's border: the probe's is shown, and stays when ours would have ended; when
  the probe takes it away they are shown the world's.
- **R14-17** `on_sneak tell holder.do-weight-quarter-20 + holder.do-tint-deep-20`, and the holder is killed: they
  come back at their own weight, hurt by falls as anyone, and shown no border.
- **G10** (four checks, in the guards runs only) An item whose holder clicks a creature to make it a quarter of its
  weight, and one that makes the ground slick under it. In guarded ground: the creature keeps its own measure,
  nothing rests and the holder is told once. Outside: done and paid for.

Not checked here, because nothing here can: what the reddened edges look like in a real game, and whether a game on
its fastest graphics draws them; how a lighter body or slick ground feels to the player whose own game moves them.

### 2026-12-27: first runs on files, and two mistakes in one check

- **First run** (`play-yaml-r14-first-grip-not-heard`): 17 of 19. R14-6 and R14-7 failed on the one thing they
  asked that was wrong: that the two games be told of the new hold on the ground, as they are of a new weight. The
  test games speak the version of the game before this one, through ViaBackwards, and that version has no such
  measure; the bridge leaves it out of what it passes on (the raw packets are in
  `play-yaml-r14-debug-2`: none names it). Everything they asked of the server was as expected. **Script mistake,
  corrected the same day** with a dated comment in the script: the two checks no longer ask what a game is told, and
  R14-6 gained the check of the slide itself. That a game of the server's own version is told is read from the
  server (the measure is one it sends to games) and not seen here.
- **Second run** (`play-yaml-r14-second-slick-cow-slides-less`): 19 of 20. The new check failed: the slick cow had
  moved 0.28 blocks and the plain one 0.93. A trace of both cows (`play-yaml-r14-debug-3-trace-cow-bounces-off-other-player`)
  showed why: the other player stood four blocks off in the way, both cows were knocked into them and pushed back, and
  the slick one slid further back. **Script mistake, corrected the same day**: the other player stands thirty blocks
  off, and "further" is half a block or more.
- **Third and fourth runs** (`play-yaml-r14-third-slide`, and the tint checks with R14-17 added): all passed. The
  plain cow slid 1.99 blocks and the slick one 2.60.
- **G10, first runs**: 4 of 4 beside WorldGuard and 4 of 4 beside GriefPrevention
  (`play-yaml-companions-r14-g10-first-*`). In guarded ground the creature kept its weight (0.08) and its hold (1),
  nothing rested and the holder read "may not do that here" once; outside, a quarter of its weight and a twentieth of
  its hold, paid for.

What this means for players on an older game through such a bridge: slick ground under themselves does nothing they
can feel, since their own game moves them and was never told; under a creature it works as for anyone, since the
server moves creatures.

### 2026-12-27: a review of round 14, and five checks for what it found (R14-18 to R14-22)

Two independent reviewers read the round's change. Seven of what they reported was real and is changed in the plugin;
each of the five that can be seen on a server got a check, added before its first run on the build with the fix and
run first on the build before it (the jar of the first runs above), where it has to fail.

- **R14-18** Twelve blocks up, a quarter of their weight for twenty seconds, the holder leaves a second and a half in
  and comes back: at their own weight, twelve blocks up, and the fall costs nothing.
- **R14-19** A helmet keeps the sight deeply red; a sneak asks for a faint red for thirty seconds. Not begun, and the
  item does not rest.
- **R14-20** The probe calls the holder's death off, as an arena plugin does, and they live on with ten health: the
  worn reach is still 7.5, they are still a quarter of their weight and unhurt by falls, and still shown the border
  that reddens their sight.
- **R14-21** The other player rides a pig; the holder strikes the pig lighter. The rider is marked as moved.
- **R14-22** A deep tint, and the world's border is set to shrink: within a second and a half the holder is shown the
  world's own border; three and a half seconds after it is set back and stands, ours again.

The probe gained two requests for them: one calls a player's deaths off, one seats a player on a creature it made.

- **Control on the build before** (`play-yaml-r14-control-review-checks-on-the-first-jar`): 21 of 26, the five new
  checks failing as meant. R14-18: nine health lost to the fall. R14-19: the item rested. R14-20: their own weight
  again and no border (the worn reach was still 7.5: that part of the finding did not show on a server). R14-21: the
  rider marked for 0 ticks. R14-22: shown a border of ours while the world's moved.
- **The build with the fixes, first run** (`play-yaml-r14-fixed-first-five-pass-three-fail-on-a-leftover-tint`): 22
  of 26. The five new checks passed. R14-12 (both), R14-13 and R14-14 failed, and not on the plugin: R14-20 had left
  a holder whose red sight, begun for twenty seconds and now outliving the death that was called off, ran on into
  them, and they begin with a holder who is shown no border. **Script mistake, corrected the same day** with a dated
  comment: what R14-20 begins lasts six seconds and is waited out, and so is what R14-22 begins.
- **Second run** (`play-yaml-r14-fixed-second-all-26-pass`): 26 of 26.

Not given a check: that a weight and slick ground rest longer than they last (their cost, in unit tests), and the
name of a heavier weight (unit test).

### 2026-12-27: a second review, of those fixes, and two more checks (R14-23, R14-24)

One more independent reviewer read only what was changed in answer to the first two. Three things reported, all real,
all changed in the plugin: under a world's border that never stands still a tint was paid for and never shown; a
leaver was owed as far as the fastest fall of their weight would take them in the time left, which is up to some
forty-eight blocks further than a body that light comes down from standing; and the record of a world's border, kept
for each player, could go stale under another plugin's border and hold a later tint back for two seconds. The border
is now watched once a tick for each world, asked before anything is begun; what a leaver is owed is the game's own
arithmetic from how fast they were coming down.

- **R14-23** The world's border is set to shrink for ten minutes; a sneak asks for a deep tint: not begun, the item
  does not rest, and the holder is shown the world's border. The border is set back; two and a half seconds later
  the same sneak begins it.
- **R14-24** Fifty-five blocks up with a hundred health, a quarter of their weight for five seconds, the holder
  leaves with about four of them left and comes back. They fall the fifty-five at two blocks a tick: it costs
  fifty-two, as for anybody. (Had they stayed they would have come down some forty unhurt and paid for the rest.)

- **Control on the build before** (the build with the first fixes, `play-yaml-r14-control-second-review-checks-on-the-second-jar`,
  only the weight and tint checks): 18 of 20, the two new checks failing as meant. R14-23: the item rested and no
  border of ours was shown. R14-24: a hundred health after fifty-five blocks.
- **The build with these fixes** (`play-yaml-r14-fixed-third-all-28-pass`): 28 of 28, all of round 14.

The stale record got no check of its own (it needs another plugin's border, a world change and a second world with
another border); the record it was is gone. There is one for each world now, looked at every tick, and R14-22 and
R14-23 run through it.

### 2026-12-28: the first whole run with round 14 stopped: a helper's name (script mistake)

The first whole play run on files with round 14 in it was stopped by hand after its first ten scenarios had all
ended with "Cannot access 'told' before initialization" (`play-yaml-r14-whole-kit-first-stopped-helper-name-clash`).
Not the plugin: round 14's scenarios brought a helper named `told` that reads what a game was told of a measure, and
the script already had one of that name, which reads chat. The new one hid the old one from every scenario before
it. The runs of round 14 alone never reached those. Renamed to `measuredAs`, with a dated comment; no other name in
the script is declared at both places. Nothing of that run is counted.

### 2026-12-28: the whole kit on the final build of round 14

One run of each on the build with every fix above, nothing failed:

- Play: 311 of 311, and 8 of 8 after a restart, on files, on SQLite and on MySQL (`play-yaml-r14-final-…`,
  `play-sqlite-r14-final-…`, `play-mysql-r14-final-…`).
- Storage: passed on files, SQLite and MySQL.
- Beside WorldGuard 42 of 42 and beside GriefPrevention 44 of 44, each with 8 of 8 after a restart.

A whole play run now takes just under 1,800 of the 2,400 seconds it is given (1,776 on files, 1,738 on MySQL).

## Round 16 (R16-1 to R16-13 and R16-20 to R16-28, twenty-two checks; added 2026-12-28, before their first run)

Two new plain acts that show something to the holder alone: `beacon` (a thing the item found, or a creature its
holder met, on the holder's own locator bar) and `window` (the walls before the holder, or behind a found thing, look
like glass to them). They do not exist on the jar from before, so there is no control run on it. The probe now says
which of the plugin's markers stand in the world, where, for whom, who may see each, and how it is made; it counts
what really stands in the lane where a wall is built; and on request it turns the world's locator bar on or off, sets
a creature somewhere else, and builds a wall across the lane. The client writes down everything it is told of what
its locator bar shows.

- **R16-1** A clicked cow, with `on_entity_inspect tell target.do-beacon-red-10`: one marker stands where the cow
  stands, it is the holder's, it shows from 512 blocks, the holder's game is told to track it, and the item rests.
- **R16-2** Only the holder may see it, and the other player's game is told nothing of it.
- **R16-3** It is a marker, invisible, not kept by a stopped server, and told to tick.
- **R16-4** Its color is the red of the dye (176, 46, 38) and its shape is the game's second one, on the server and in
  what the holder's game is told.
- **R16-5** The cow is set four blocks off: the same marker stands there, and the other player's game is still told
  nothing.
- **R16-6** The item is rested and the same cow is clicked again: the same marker, and the item does not rest.
- **R16-7** A pig is clicked: one marker, another one, where the pig stands; the holder's game is told the first is
  gone and the second is there.
- **R16-8** Ten and a half seconds on: no marker, and the holder's game was told it is gone.
- **R16-9** With the world's locator bar off, a click: no marker, and the item does not rest.
- **R16-10** A marker stands; the holder dies: no marker.
- **R16-11** A gold block six blocks off, with `on_sneak tell holder/near:gold_block[]:8.do-beacon-blue-10`: one
  marker within the block, blue (60, 68, 170), the holder's game told, the other's not, the item rests.
- **R16-12** The other player leaves and comes back while it stands: still only the holder may see it, and the other
  player's game is told nothing of it.
- **R16-13** Eight seconds later no marker stands.
- **R16-20** A stone wall four thick, three high and three wide, with a furnace, packed ice and soul sand in it. With
  `on_sneak tell holder.do-window-6-clear-5` the holder's game is shown glass in exactly the 33 stone blocks, in none
  of the other three, and the item rests.
- **R16-21** The other player's game is shown nothing, and the lane holds 33 stone, the furnace, the ice and the sand.
- **R16-22** The nearest layer is shown first and the farthest last, at least a tenth of a second apart.
- **R16-23** Five seconds on, the holder's game is shown stone in all 33 again, the farthest layer first.
- **R16-24** With a window open, the holder begins to break a block of it: their game is shown stone in all 33, and
  the wall is whole.
- **R16-25** A second crouch after the item is rested, the window still open: nothing is shown and the item does not
  rest.
- **R16-26** Looking where there is no wall: nothing is shown and the item does not rest.
- **R16-27** A gold block in the face of the wall, with `on_sneak tell holder/near:gold_block[]:8.do-window-9-blue-5`:
  the holder's game is shown blue glass behind it, not in the gold block and not in the furnace; the other player's
  game nothing; the item rests.
- **R16-28** With a window open the holder dies: their game is shown stone in all 33.

### 2026-12-28: first runs on files, and one check corrected with the design

- First run (`play-yaml-r16-first-22-of-23-found-thing-in-wall`): 21 of the 22, and the restart checks 8 of 8.
  R16-27 failed. As first written, the gold block stood inside the wall and the act was to open the walls between the
  holder and the thing. Nothing was shown and the item did not rest: an item finds only what its holder could see, so
  the block was never found. That is the plugin's rule for finding and it stands; the act was wrong to promise what it
  cannot meet. The design was changed before anything was merged (the walls behind the thing), and the check with it,
  with a dated comment in the script: the gold block stands in the face of the wall.
- Second run, on the build with that change: 22 of 22, and 8 of 8 after a restart. What was measured: the marker's
  color and shape as registered; the wall opened 39, 89 and 140 milliseconds after its nearest layer and closed 50,
  100 and 151 milliseconds after its farthest; behind the gold block 38 blocks were shown as blue glass, in the wall
  and in the floor under it.

### 2026-12-28: changed with the design after a review, and six checks added (R16-14 twice, R16-15, R16-29 to R16-31)

Both acts were reviewed before anything was merged, and changed where the review was right. The checks were changed
with them, each with a dated comment in the script, before their next run. This is a deliberate change of design, not
a check loosened to pass: on the build from before, every changed and every new check fails (the control below).

What changed in the plugin: a wall is shown as the game's unseen block and not as glass, so the window has a size
(`wide` or `narrow`) where it had a color; a block with wall on every side is left alone; a block the holder is
already breaking is left alone; toward a found thing the line runs through the thing's middle; the marker is small
and nothing can be put on it; a mark outlasts the sleep of the world about its thing; whoever hides is on no bar.

Checks changed (what is listed above is how they were first written):

- **R16-3** also: the marker is small, a sixteenth of its size, and all six of its slots are closed.
- **R16-20, R16-21, R16-23, R16-24, R16-28** the program is `do-window-6-wide-5` (or `-8`), what the holder's game is
  shown is the unseen block, and it is shown in 30 blocks and not 33: three stone blocks of the wall have wall on
  every side (the furnace and the floor counting) and stay stone. R16-21 also: no barrier stands in the lane.
- **R16-27** the program is `do-window-9-wide-5`; the line goes through the middle of the gold block, so what is shown
  is level with it: 29 blocks of the wall, none of the floor, not the gold block, the furnace or the two walled in.

Checks added, before their first run on the build with the fixes:

- **R16-14** (two) A gold block is marked for a minute. Both players are set a thousand blocks off, each their own
  way, so the world sleeps where the block is. Fourteen seconds on: one marker of the holder's, sixteen blocks from
  them on the straight way back, seen from 512 blocks, and their game was told of it. Back at the block: one marker,
  in the block, and no second one anywhere.
- **R16-15** The other player is clicked and is on the holder's bar. They crouch: no marker. Clicked again while they
  crouch: no marker, and the item does not rest.
- **R16-29** The holder is breaking a block of the wall when the window opens: 29 blocks are shown unseen, that one
  is not among them, and the item rests.
- **R16-30** The three blocks walled in on every side are not shown; blocks in the face, the back and the top of the
  wall are.
- **R16-31** With `do-window-8-narrow-3`: exactly two blocks, the one in the face of the wall and the one in its back
  at the height of the holder's eyes (between them are the furnace and a block walled in).

Control, on the build from before the review (`play-yaml-r16-control-new-checks-on-the-build-before-the-review-fixes`;
the old words for the window's dials were put into a copy of the script for this run only, and glass for the unseen
block): 25 passed, 12 failed, and the 12 are the changed and the new ones. R16-3: not small, two slots closed.
R16-14: no marker fourteen seconds on, and none back at the block (the mark had ended when the world slept). R16-15:
the marker still stood when the other player crouched. R16-20, R16-23, R16-24, R16-28: 33 blocks and not 30. R16-30:
all three walled-in blocks were shown. R16-27: 53 blocks, the floor under the wall and beyond it among them. R16-31:
the whole wall. R16-29: the block being broken was shown as glass.

Runs on the build with the fixes, on files:

- Third run (`play-yaml-r16-third-36-of-37-script-counted-six-slots-of-eight`): 28 of the 29 play checks and 8 of 8
  after a restart. R16-3 failed, and the mistake was the script's: it expected six slots closed, this game has eight
  (a body and a saddle besides the six), and all eight were closed. The probe now says how many slots there are and
  the check compares with that; dated comment in the script. Nothing in the plugin was changed for it.
- Fourth run (`play-yaml-r16-fourth-37-of-37-after-review-fixes`): 29 of 29 and 8 of 8. What was measured: a thousand
  blocks from the marked block the marker stood at 984.5, sixteen blocks from the holder at 1000.5, and was another
  body than the first; the wall opened 47, 97 and 147 milliseconds after its nearest layer and closed 50, 101 and 151
  after its farthest; the unseen block's number in the test client's table is 12534.

### 2026-12-28: a second review, and two checks added (R16-16, R16-32)

The fixes were reviewed again before anything was merged. Two of the findings can be checked on a server, and each
has a check, added before its first run on the build with its fix.

- **R16-16** A gold block is marked for a minute. The other player stays beside it, so the world is awake there, and
  the holder is set a thousand blocks off. Three seconds on: one marker of the holder's, sixteen blocks from them on
  the straight way back (a dot shows from 512 blocks at most, so one that stayed in the block would show nothing).
  Back near the block: one marker, in the block.
- **R16-32** The block over one of the three walled-in blocks is a double slab. With `do-window-6-wide-3`: 29 blocks
  are shown unseen; the block under the slab is not among them (a double slab closes a side as stone does), nor is
  the slab, and the block beside the slab in the top of the wall is.

Control, on the build with the first review's fixes and not the second's
(`play-yaml-r16-control2-two-new-checks-on-the-build-before-the-second-fixes`): 37 passed and 2 failed, and the 2 are
these. R16-16: the marker stood in the block, 994 blocks from its holder. R16-32: 30 blocks, the one under the slab
among them. This run was made while a run of the test world was still using the machine; nothing in it is timed
more finely than the checks allow for.

Fifth run, on the build with both sets of fixes, which is the one that was merged
(`play-yaml-r16-fifth-39-of-39-final-jar-after-second-review`): 31 of 31 play checks and 8 of 8 after a restart.
R16-16: the marker at 984.5 with the holder at 1000.5, and at 6.5 when they were back. R16-32: 29 blocks, neither the
block under the slab nor the slab.

### 2026-12-28: the whole kit on the final jar, and one more check corrected

- First whole run on files (`play-yaml-r16-whole-339-of-341-check-found-a-leftover-block`): 339 of 341. R16-26 and
  R16-27 failed, and the mistake was the script's. R16-26 has the holder look where "no wall is". In a whole run an
  earlier scenario (the remembered place) leaves one stone block at x -7, a block outside the ground every case
  resets and exactly where a window six deep and wide ends behind the holder. The plugin rightly found that wall
  and opened a window on it, the item rested, and R16-27 straight after was refused its window (one at a time).
  Run alone the round's checks never met that block. Corrected with a dated comment in the script: the block is
  taken away first, and the check now counts everything the holder's game is shown, not only what is in the lane.
  Nothing in the plugin was changed for it. The SQLite part then under way was stopped and its output kept
  (`play-sqlite-r16-stopped-by-me-to-correct-a-check`).
- The whole kit again, on the same jar: play 341 of 341 and 8 of 8 after a restart on files, on SQLite and on MySQL;
  the storage runs passed on all three; beside WorldGuard 42 of 42 and beside GriefPrevention 44 of 44, each with 8
  of 8 after a restart.

## Round 17 (R17-1 to R17-5, R17-10 to R17-16 and R17-20 to R17-26, nineteen checks; added 2026-12-28, before their first run)

Three new acts: `stride` (whoever it is done to walks up ledges one to three blocks high for a while), `hush` (sculk
and wardens do not hear what the holder does) and `bench` (one of the game's benches opens before the holder wherever
they stand, and only when they asked by a click). They do not exist on the jar from before, so there is no control
run on it. The probe now says which screen the server has open before each player and how high a creature steps, and
on request lays something on the bench that is open before a player. The client keeps which of the game's screens it
was shown, and the game's own number for a measure the plugin changed.

- **R17-1** With `on_sneak tell holder.do-stride-2-6`, a sneak: the holder's step is 2.1 blocks where it was 0.6, their
  own game was told of the change more than twice on the way there, never downward, the last time at 1.5 more, the
  change in their game is the plugin's own, and the item rests.
- **R17-2** It is said ahead as a change of moving (the mark other plugins can read), and the other player's step is
  what it was and they are not marked.
- **R17-3** Six seconds on the step is 0.6 again and nothing of the plugin's is on it in the holder's game.
- **R17-4** With thirty seconds of it begun, the holder leaves and comes back: the step is their own.
- **R17-5** A struck cow, with `on_strike tell target.do-stride-1-6`: the cow steps 1.1 where it stepped 0.6, the
  holder's step is unchanged, and six seconds on the cow's is 0.6 again.
- **R17-10** The test of the test: a sculk sensor three blocks from the holder is at rest, the holder is hurt for one
  point through the server's own path, and the sensor is active. Without this the next checks would show nothing.
- **R17-11** With `on_sneak tell holder.do-hush-6`, a sneak, and the same hurt: the holder lost the health as always,
  the sensor stayed at rest for the three quarters of a second it was watched, and the item rests.
- **R17-12** Both players' games were sent the sound of its beginning (wool being placed, at the pitch the plugin
  gives it).
- **R17-13** The other player, three blocks further off, is hurt the same way while the holder is hushed: the sensor
  is active.
- **R17-14** More than seven seconds after the sneak the holder is hurt again: the sensor is active.
- **R17-15** A sensor lies in the floor and the holder walks across it: it is active. With a hush begun they walk
  back across it: it stayed at rest through the walk and after, and the item rests. This is the game's other way of
  telling sculk of a player, a step on it, which is not something it hears.
- **R17-16** Worn (`on_worn tell holder.do-hush-5` on boots): the sensor stays at rest when the holder is hurt, and
  again seven seconds later, which is past the time the dial names; with the boots taken off it is active.
- **R17-20** With `on_block_inspect tell holder.do-bench-loom`, a click on a block with the item: the server has a
  loom open before the holder and their game was shown a screen; the other player has none and was shown none; the
  item rests.
- **R17-21** Closed by the holder, none is open.
- **R17-22** A workbench opened the same way; three sticks are laid on it; the holder walks ten blocks: it is still
  open before them and the sticks are not in their pockets.
- **R17-23** Closed, the three sticks are in the holder's pockets and none lies on the ground.
- **R17-24** The same act written for a sneak (`on_sneak tell holder.do-bench-loom`), which evolution cannot build
  and the probe can: a sneak opens nothing, shows the holder's game nothing, and the item does not rest.
- **R17-25** A chest stands where the holder clicks: the chest is what is open, and the item does not rest.
- **R17-26** With `obtuseloot.verb.bench` denied to the holder: nothing opens and the item does not rest.

### 2026-12-28: the first runs

- First run (`play-yaml-r17-first-17-of-20-script-looked-for-names-where-the-game-sends-numbers`): 17 of 20 play
  checks (the nineteen and the check for warnings before a restart) and 8 of 8 after a restart. R17-1, R17-3 and R17-12 failed, and the
  mistake was the script's in all three. This client is told of a measure and of a sound by the game's number for
  it, not by its name; the script searched for the words "step_height" and "wool" and so found nothing to look at.
  What those checks are about had happened, by the rest of their own evidence: the server's step was 2.1 and 0.6
  again, the plugin's change was seen eight times on the way, and the bench's sound arrived. Corrected with dated
  comments in the script: the measure is the one the plugin's own change was seen on, and the sound is the number
  this client's data has for it, less one (the offset the bench's sound showed in that run). Nothing in the plugin
  was changed for it.
- Second run (`play-yaml-r17-second-20-of-20-before-review`): 20 of 20 and 8 of 8 after a restart, on the same
  build of the plugin.

### 2026-12-28: after the first review (R17-30 to R17-40, R17-47 and R17-48; thirteen checks, added before their first run)

Two reviewers read the three acts and found eleven faults, which are listed with what was changed in
`docs/abilities-that-act.md`. The probe gained what the checks need and nothing else: a request that makes it refuse
a player every screen (`refuse`, as a plugin that tags fighters does), one that lets a player drop something as
their own key does (`drop`), one that puts something in the other hand (`offhand`), a count of the game's tellings
that anybody called off since the last case (`silenced`), a list of what something that is no block of sculk was
offered to hear and whether that was called off (`offered`), and a warden's anger at the first player.

- **R17-30** A lever stands where the holder clicks with a bench item: the lever is thrown, no bench is open, the
  holder's game was shown no screen, and the item does not rest.
- **R17-31** A torch in the other hand, and the two clicks a player's game sends back to back: the torch stands, one
  is gone from the stack, no bench is open, and the item does not rest.
- **R17-32** The test of that test: the same two clicks again, where no torch can go any more, open the bench.
- **R17-33** The probe refuses the holder every screen: none is open, the holder's game was shown none, and the
  sound of a bench opening was not sent. The item rests all the same; that is said in the document.
- **R17-34** A grindstone opened the same way is still open five blocks on and has closed ten blocks on.
- **R17-35** An ability that names two benches (`holder.do-bench-stonecutter + holder.do-bench-loom`) opens the
  first and rests within thirty ticks of what one that names one rests.
- **R17-36** With a stride of two blocks begun, the holder's step is 2.1; crouching, it is 0.6 at the next look and
  a second and a half later; standing again, 2.1.
- **R17-37** A struck zombie, with `on_strike tell target.do-stride-2-10`: it steps 0.6, it was hurt, and the item
  does not rest.
- **R17-38** The test of the next: a stick the holder drops is heard by a sensor three blocks off.
- **R17-39** With a hush begun, the same: the sensor stays at rest, and the stick lies on the ground.
- **R17-40** While a hushed holder is hurt beside a sensor, which stays at rest, nobody called off any of the game's
  own tellings (`silenced` is 0): another plugin that listens for them is told as always.
- **R17-47** The test of the next: a warden ten blocks off, which is further than one smells. The holder is hurt
  for one point; the warden was offered the sound at its head (the block at 10, 66, 0), nobody called it off, and it
  is angry at the holder.
- **R17-48** With a hush begun, the same: the sound was offered to the warden and called off, its anger at the
  holder is nothing, and the holder lost the health.

**The control.** Each of these was run on the build from before the fixes
(`play-yaml-r17-control-new-checks-on-the-build-before-the-review-fixes`, and again once the checks below were
corrected, `play-yaml-r17-control-2-corrected-checks-on-the-build-before-the-review-fixes`). In the second, 4 of 14:
the three tests of the test pass (R17-32, R17-38, R17-47), and every check of a fix fails: a loom open over the
thrown lever, a workbench open over the placed torch, the opening sound sent for a refused screen, the grindstone
open ten blocks on, a rest of 237 ticks for two benches against 117 for one, a step of 2.1 while crouching, a zombie
that steps 2.1, the hushed stick heard, one telling called off for everybody, and nothing offered to the warden at
all (that build called the game's telling off before any listener had it, so R17-48 fails there for the way it was
done, not because the warden heard).

**The runs on the fixed build, and three mistakes of the script.**

- Third run (`play-yaml-r17-third-32-of-33-after-review-fixes-warden-check-of-mine-shows-nothing`): 32 of 33 and 8
  of 8 after a restart; every check from R17-1 to R17-40 passed. R17-47 failed: the warden was not angry even
  without the ability, so R17-48 showed nothing.
- Why, found in four short runs of these checks alone (`play-yaml-r17-diagnosis-1` to `-4`), with the probe made to
  show what the warden was offered and to ask the game's own classes about it: the sound was offered to the warden
  and called off, though the game would have let it hear (it may notice the player, it is not digging, it has no
  rest from hearing). The one who called it off was the plugin, rightly: the check before had begun a hush of ten
  seconds, a new case does not end a hush, and the holder was still hushed. The mistake was the script's. The hush
  before is five seconds now and the warden check waits it out; R17-47 and R17-48 now also ask what the warden was
  offered. Dated comment in the script.
- In the second of those four runs R17-39 failed once: the sensor was active a moment after the hushed drop, with
  timing that puts its start at about the moment the holder began to crouch. The run did not record where the
  sticks lay. The likely cause, from the game's code: a thing lying on a sensor steps on it again every fourth tick,
  and the stick of R17-38, dropped by a player who was heard then, was still there. The hushed drop has a ground of
  its own now, and the check also asks that the sensor is at rest before the drop. Dated comment in the script.
- Fourth run (`play-yaml-r17-fourth-33-of-33-after-review-fixes`): 33 of 33 and 8 of 8 after a restart.

### 2026-12-28: after a second review (R17-41 to R17-44, four checks, added before their first run; R17-33 changed)

Two reviewers read the fixed build and found fifteen things, listed with what was changed in
`docs/abilities-that-act.md`. Most are covered by unit tests alone. Four can be seen on a server. The probe gained
one fact for them: whether a player has a fishing rod cast (`hook`).

- **R17-41** A chest stands where the holder clicks, and the holder crouches with a bench item in hand: the loom is
  what is open, not the chest, and the item rests. (R17-25, the same click standing, still opens the chest.)
- **R17-42** A fishing rod in the other hand, and for each hand what a player's game sends: the click on the block
  and, since the block did nothing with it, the use of what the hand holds. The rod is cast, no bench is open, the
  holder's game was shown no screen, and the item does not rest.
- **R17-43** The other player is struck with `on_strike tell target.do-stride-2-10`: their step is 0.6, they were
  hurt, and the item does not rest.
- **R17-44** With a stride begun on a sneak, the other player's game was sent the sound of its beginning once and
  the holder's step is 2.1. Through three crouches after that, the other player's game was sent neither the sound of
  its end nor of its beginning, and the step is 2.1 afterwards.
- **R17-33, changed before its next run:** it now also asks that the item rests after a screen another plugin
  refused. Every run so far recorded that it does; the check now holds the plugin to it, because the document says
  so and a later change should not undo it unnoticed.

**The control**, on the build from between the two reviews
(`play-yaml-r17-control-4-second-review-checks-on-the-build-before-those-fixes`): 14 of 18. All four new checks fail
there: nothing open over the chest and the item not resting; a workbench open beside the cast rod; the other player
stepping 2.1; three sounds of an end and three of a beginning for three crouches. The changed R17-33 passes there,
as it should, since nothing about it was changed in the plugin. A first try at this control
(`play-yaml-r17-control-3-stopped-by-the-script-closing-a-screen-that-was-not-open`) stopped at R17-41 with an error
of the script's: on that build no screen opens there, and the script closed one all the same. It now closes one only
when one is open. That is a mistake of the script, corrected before the checks had a result on either build.

**On the fixed build** (`play-yaml-r17-fifth-37-of-37-after-second-review-fixes`): 37 of 37 and 8 of 8 after a
restart.

### 2026-12-28: after a third review (R17-45 and R17-49 to R17-52, five checks, added before their first run)

Two reviewers read the fixes of the second review and found ten things, listed with what was changed in
`docs/abilities-that-act.md`. Two of the five checks are for what they found. Three are for fixes of the second
review that no check held, which was one of the ten. The probe gained two things: a creature can be made at
another size (`scale` on `mob`), and the probe can call a player's crouch off as a plugin that holds players in a
lobby does (`upright`).

- **R17-45** First the test: a clicked cow, with `on_entity_inspect tell holder.do-bench-loom`, opens the loom. Then
  the holder's own wolf, standing: clicked, it sits, no bench is open, the holder's game was shown no screen, and the
  item does not rest.
- **R17-49** The test of the next: a warden at half its size, ten blocks off, is offered the sound of the holder's
  hurt at the block where its head was when it was made, nobody calls it off, and it is angry at the holder.
- **R17-50** With a hush begun, the same: the sound is offered and called off, its anger is nothing, and the holder
  lost the health.
- **R17-51** With a stride begun (step 2.1) and the probe calling the holder's crouch off, the holder's game says it
  crouches: the server does not have them crouching, their step is 0.6, and 2.1 again when their game stands up.
- **R17-52** A wolf that is after nobody, struck with `on_strike tell target.do-stride-2-10` where the game lets
  creatures turn on players: 1.8 seconds on the wolf is after the holder, steps 0.6, was hurt, and the item rests
  (the stride was given and paid for, and taken back when the wolf turned).

**R17-52 was rewritten once before it had a result that counted.** As first written it asked that the wolf be
refused the stride outright, because the first fix refused every creature the game gives a measure of the harm it
does. The first run on that build (`play-yaml-r17-sixth-41-of-42-cow-refused-the-stride-by-the-attack-measure-this-server-gives-cows`)
passed it and failed R17-5: the struck cow stepped 0.6. Purpur gives a cow that measure. That was a fault of the
fix, found by a check that was already there; the fix was replaced (a striding creature that takes a player for its
mark strides no more) and R17-52 with it, with a dated comment in the script.

**The controls.** On the build from before the third review's fixes, first with R17-52 as first written
(`play-yaml-r17-control-5-third-review-checks-on-the-build-before-those-fixes`) and again with it as it is now
(`play-yaml-r17-control-7-changed-wolf-check-on-the-build-before-the-third-review-fixes`): 21 of 23 both times.
R17-45 fails (the loom is open over the sitting wolf and the item rests) and R17-52 fails (the wolf is after the
holder and steps 2.1); R17-49, R17-50 and R17-51 pass there, as they must, since that build has the fixes they are
for. On the build from before the second review
(`play-yaml-r17-control-6-third-review-checks-on-the-build-before-the-second-review`): R17-50 fails (the small
warden's anger is 34 and nothing was called off) and R17-51 fails (the step stays 2.1); R17-49, the test of the
test, passes; the four checks of the second review fail there again as they did.

**On the fixed build** (`play-yaml-r17-seventh-after-third-review-fixes`): 42 of 42 and 8 of 8 after a restart.

### 2026-12-28: after a fourth review (R17-53 and R17-54, two checks, added before their first run)

One reviewer read the fixes of the third review and found three things. The probe gained two: a creature can be
made on the player's lead (`led` on `mob`), and each creature's row says what holds its lead (`leash`).

- **R17-53** A cow, shown wheat in the holder's other hand, is given a stride of twenty seconds by a click: two and
  a half seconds on it still steps 1.1 and the item rests. The game announces a tempted cow the way it announces a
  wolf that turns on somebody, and the fix of the third review ended the cow's stride on that.
- **R17-54** The holder's cow is on their lead. Crouching, with the bench item in one hand and a lead in the other,
  they click a fence post: the cow is tied to the post, no bench is open, and the item does not rest. This is the
  check the reviewer found missing: the fix that sees a lead being tied could have been taken out with every other
  check passing.

**On the fixed build** (`play-yaml-r17-eighth-reviewed-checks-after-fourth-review-fixes`, the reviewed checks only):
25 of 25 and 8 of 8 after a restart.

**The controls.** On the build from before the fourth review's fixes
(`play-yaml-r17-control-8-fourth-review-checks-on-the-build-before-those-fixes`): 24 of 25. R17-53 fails (the cow
steps 0.6 again); R17-54 passes there, as it must, since that build has the fix it is for. On the build from before
the third review's fixes (`play-yaml-r17-control-9-lead-check-on-the-build-before-the-third-review-fixes`): R17-54
fails (the cow is tied, the loom is open and the item rests); R17-53 passes there (that build never ended a
creature's stride early); R17-45 and R17-52 fail there as they did.

**A slip of the script, found by that last control run and corrected the same day.** R17-48 was counted as failed
there with evidence that is a pass: the sound offered to the warden and called off, its anger nothing, the holder
hurt. The four warden checks (R17-47 to R17-50) asked that the sound be offered in the very block the warden was
made in (`at 10,66,0`), and that once the warden had taken a step first (`at 9,66,0`). Where it stands is not what
those checks ask. They now accept the block beside. The plugin is unchanged; on every other run so far the warden
had not moved.

**The whole kit on the final build of round 17** (after the fourth review's fixes, with the warden checks as
corrected above): play 384 of 384 and 8 of 8 after a restart on files, on SQLite and on MySQL; storage passed on
all three; beside WorldGuard 42 of 42 and beside GriefPrevention 44 of 44, each with 8 of 8 after a restart.

## Round 18 (R18-1 to R18-10 and G11, twelve checks; added 2026-12-28, before their first run)

Three new acts: `vantage` (the holder's view from behind stands further back), `gauge` (the health of a creature the
holder met stands as a bar at the top of their screen) and `douse` (fires burning in the open near the holder go
out). They do not exist on the jar from before, so there is no control run on it. The probe now reads the game's
measure of where a player's view from behind stands. The client keeps everything it is told of bars at the top of
the screen (a bar appears, how full it is, its colour and notches, it goes), and what it is told of the plugin's own
change to the view.

- **R18-1** With `on_worn tell holder.do-vantage-4-60` on the head: the holder's view from behind stands at 8 blocks
  where it stood at 4, their own game was told of the change more than four times on the way there, never downward,
  the last time at 4 more; the other player's stands at 4, and the holder's weight is what it was.
- **R18-2** With that worn, `on_sneak tell holder.do-vantage-10-10` and a sneak: the view stands at 14 and the item
  rests; twelve seconds on it stands at 8 again.
- **R18-3** With that worn, `on_sneak tell holder.do-vantage-2-10` and a sneak: the view stays at 8 and the item
  does not rest.
- **R18-4** Taken off: the view stands at 4.
- **R18-5** With `on_strike tell target.do-gauge-10`, a cow of ten health is struck: the holder's game is shown one
  bar, under a name that says cow, with ten notches, as full as the cow was before the blow or as it is after it,
  in the colour that goes with that; a moment later the bar is as full as the cow is hale and in the colour for
  that; the other player's game is told of no bar at all; the item rests.
- **R18-6** Struck again while the item rests: no second bar; the same bar is as full as the cow is now, in the
  colour for that, and has not gone.
- **R18-7** Eleven and a half seconds after the first blow: that bar went, once, no sooner than nine seconds after
  the blow, and the cow's health is what it was.
- **R18-8** With `on_strike tell target.do-gauge-60`, a cow of one health is struck and dies: one bar appeared, was
  emptied, and went between one and two and a half seconds after it was emptied.
- **R18-9** Fire on netherrack two and three blocks from the holder, soul fire on soul soil two blocks to the side,
  fire on netherrack five blocks off, and a lit campfire; with `on_sneak tell holder.do-douse-3`, a sneak: the first
  three are air, the fourth burns, the campfire is lit, and the item rests.
- **R18-10** A second item with the same act and a sneak, with nothing burning within three blocks: the item does
  not rest and the fire five blocks off still burns.
- **G11** (beside WorldGuard or GriefPrevention, in the `guards` run) A fire on netherrack two blocks from the
  holder, and a sneak with `on_sneak tell holder.do-douse-3`. On guarded ground: the fire burns and the item does
  not rest. Outside: the fire is air and the item rests. The holder is told nothing either way: the plugin says
  "may not do that here" only in answer to a click, and a sneak is none.

What these do not show: that a view from further back looks right on a real screen (no graphical client was used),
that a bar stands for no player, for no hidden creature and from no farther than 48 blocks (unit tests only), and
anything beside an anticheat.

### 2026-12-28: the first runs

Before the first run a reviewer read the checks against the probe and the plugin, and two were corrected while they
had not yet run. R18-8 asked that the dead cow be missing from what the probe reports; the probe keeps reporting a
creature it made and says that it is no longer there, and the check asks for that. G11 asked that a holder refused
on guarded ground be told so once; the plugin says that only in answer to a click, and a sneak is none, so the check
asks that they be told nothing.

**On files** (`play-yaml-r18-first-run-of-the-ten-checks`, the round's checks only): 10 of 10, and 8 of 8 after a
restart. The bar appeared full with the blow and was at the cow's new health a tick later (R18-5); the cow of one
health died of the blow, its bar was emptied in the same moment and went a second and a half later (R18-8).

**Beside WorldGuard** (`play-yaml-companions-r18-first-guards-run-beside-WorldGuard`): 44 of 44, G11 among them, and
8 of 8 after a restart. **Beside GriefPrevention** (`play-yaml-companions-r18-first-guards-run-beside-GriefPrevention`):
46 of 46 and 8 of 8 after a restart. (The first try beside GriefPrevention did not start: the run before had left
its evidence under the name the kit uses, and the kit refuses to write over evidence. Moved aside, as always.)

These runs were made while my own evolution jobs for the twelfth registered run were still going on the same
machine, turned down to the lowest priority for the time. Nothing failed, so nothing here rests on that; the whole
kit is run again on the final build with nothing beside it.

### 2026-12-28: after the second review (R18-11 to R18-14 and G12; five checks, added with the fixes)

A second review of round 18 found five things (`docs/abilities-that-act.md` has them). Four changed what the plugin
does, and each has a check that was first run on the build before the fixes, where it has to fail.

| | What it asks | On the build before the fixes | After |
|---|---|---|---|
| R18-11 | a fire put out is asked about as a block broken by the holder, once for each fire, and never as a fire placed; no watching plugin sees a break | failed: two questions, both as placements | passed: two as breaks, none as a placement |
| R18-12 | in adventure mode no fire is put out and nothing is spent; back in survival it goes out | failed: the fire went out and the item rested | passed |
| R18-13 | an ability that names a view twice (12 blocks, then 2) sets the first | failed: the view stood at 6, the second's | passed: 16, and 4 again after its time |
| R18-14 | an ability that names a bar twice (20 seconds, then 5) shows the first for its time | failed: the bar went after five seconds | passed: still there after seven |
| G12 beside WorldGuard | with `lighter deny` on the whole world, a fire outside every region goes out | failed: the fire burned on, nothing spent | passed |
| G12 beside GriefPrevention | with the other player beside the fire, on ground nobody claimed, the fire goes out and the holder is told nothing about fires | failed: the fire burned on and GriefPrevention told the holder "You can't start a fire this close to another player." | passed |

Runs: `play-yaml-r18-control-1-…` (1 of 5), `play-yaml-r18-second-run-all-fourteen-…` (15 of 15),
`play-yaml-companions-r18-control-2-…` (5 of 6), `…-control-3-…` (6 of 7), and the two `…-r18-second-douse-checks-…`
(6 of 6 and 7 of 7).

**Changed in the test setup, and why.** The probe hears and watches `BlockBreakEvent` as it does the other four
events (`asked:break`, `watcher:break`). G12 beside GriefPrevention turns off its two settings that allow fires lit
near other players (`config_pvp_allowFireNearPlayers` and the one for worlds without fights) for its own length
and puts them back. As GriefPrevention ships, only worlds without fights between players refuse such fires, which
is the usual survival world and not the kit's; without the setting the check could not fail on any build. In its
first runs that setting stood in a config file beside the kit and not in the script (the third review found it);
the file is gone and the run below is the control for the check as it is now. G12 beside WorldGuard sets the
`lighter` flag on `__global__` for its own length and clears it again.

### 2026-12-28: after the third review (R18-15 and G13; two checks, added with the fixes)

A third review read the fixes above and found five more things; two changed what the plugin does.

| | What it asks | On the build before these fixes | After |
|---|---|---|---|
| R18-15 | in adventure mode a likeness is still set down for a holder who is hurt: an act that changes no block is not held to the rule for a hand at a block | failed: no likeness, nothing spent | passed: one likeness, the item rests |
| G13, beside GriefPrevention | told to let nobody build outside a claim (`Claims.Mode: SurvivalRequiringClaims`, set through the probe for the check's length), a douse on ground nobody claimed is refused and nobody tells the holder anything | failed: refused, and GriefPrevention wrote "You can't build here unless you claim some land first." to the holder | passed: refused, nothing written |
| G12, beside GriefPrevention, as rewritten | as above, with the setting made by the check | failed on the first build: the fire burned on and GriefPrevention wrote its line about fires | passed |

Runs: `play-yaml-r18-control-4-…` (5 of 6), `play-yaml-companions-r18-control-5-…` (7 of 8, on the build after the
second review), `…-control-6-…` (6 of 8, on the first build), then on the fixed build
`play-yaml-r18-third-run-all-fifteen-…` (16 of 16) and the two `…-r18-third-douse-checks-…` (8 of 8 beside
GriefPrevention, 6 of 6 beside WorldGuard, where G13 does not apply).

### 2026-12-28: after the fourth review (G13 widened, G14 added)

A fourth review found no fault in what the plugin does after the third and four smaller things, two of them about
this kit.

- **G13 could not tell a refusal from nothing having happened** once the build was right: nothing asked means
  nothing written. It now also expects that the plugin's own question was put once and no break was announced, and
  that the same sneak puts the fire out once GriefPrevention's rule is put back. A correction of the script, made
  before its second run; its control stays the run on the build after the second review, where the line in chat
  failed it.
- **G14 is new**, for the same fault in the other question: a likeness for a holder who is hurt, on ground nobody
  claimed where GriefPrevention lets nobody build outside a claim. It expects no likeness, nothing spent, nothing
  written to the holder, the plugin's question put once and no placement announced, and the likeness standing once
  building is free. On the build after the third review it failed: the likeness
  was refused, a placement was announced, and GriefPrevention wrote "You can't build here unless you claim some
  land first." (`play-yaml-companions-r18-control-7-…`, 8 of 9; the widened G13 passed in the same run).

**What these do not show.** Nothing beside GriefDefender (unit tests against the shape of its API only), nothing
beside an anticheat or a plugin that acts on every block broken, and no other act that changes a block in
adventure mode than douse. Kindle, Nurture, Sapling Promise and Gentle Harvest ask the same form of the question
(unit tests say which form each act asks, and what that form is answered in adventure mode). Gather in adventure
mode has those two unit tests and no live check.

### 2026-12-28: the whole kit on the final build of round 18

One build (after the fourth review), nothing running beside it.

| Run | Result |
|---|---|
| play, files | 399 of 399, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | **398 of 399**: `C3:entities` failed (below); restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 399 of 399, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 45 of 45, restart 8 of 8 |
| guards beside GriefPrevention | 49 of 49, restart 8 of 8 |

The 399 are the 384 of round 17 and R18-1 to R18-15. The first try at the run beside GriefPrevention was cut off
by a time limit of mine on the whole job, not by anything in it; it was run again from the start and its
half-made evidence is kept apart.

**The one failure, kept as a finding: `C3:entities` on SQLite.** The check lists every entity in the world before
`/ol ecosystem map` and three and a half seconds after it, and expects no armour stand, no display and no more
entities than before, since the map is drawn with particles. In this run one dropped item was there afterwards
that was not there before. What item it was is not known: the list gave only its kind. The world of a whole run
holds wild animals that the game puts there, different ones each time (this run: four chickens, five horses, three
sheep), and the check counts them all. A chicken lays an egg every five to ten minutes, which for four chickens is
about a three in a hundred chance within the check's three and a half seconds. That is the likeliest cause and it
is **not shown**. Against the plugin having made it: the same check passed on files and on MySQL with the same
build, the storage has no part in drawing the map, and the plugin has no code that drops an item for this command.

What was done: nothing in the plugin, and the expectation is as it was. The probe now lists a dropped item with
what it is (`ITEM:EGG`), so the next time names its cause. The scenario was run three more times on SQLite by
itself and passed each time (`play-sqlite-r18-commands-scenario-again-…`), which shows little: run by itself the
world has no animals at all. If an egg is ever named, the check should stop counting eggs; until then it stays
strict.

## Round 19 (R19-1 to R19-22 and G15 to G17; added 2026-12-28, before their first run)

Three new acts: `soak` (dry farmland near the holder is watered), `dye` (a sheep, or a wolf or a cat of the holder's
own, takes a colour) and `camp` (asked for by a click; should the holder die before its time is up they wake there,
once). They do not exist on the jar from before, so R19-1 to R19-19 and G15 to G17 have no control run on it.

The probe now tells the colour of a sheep's wool and of a wolf's or a cat's collar, can make one of that colour or
shorn, counts each time farmland was announced as wet, lists each dyeing that was announced, and tells where a
player's own place to wake is. It stands in for four other plugins: one that lets nothing be dyed (`undyed`), one
that lets no farmland get wet (`unwetted`), one that has its own place for whoever dies (`elsewhere`, said last, at
the highest priority; with `early` said at the ordinary one), and one that does the respawning itself a tick after a
death (`respawns`). `bed` gives a player a place of their own to wake at, as a bed would. The client can be told to
stay on the death screen (`stays`).

A review read these checks before their first run and found three that could not pass as written: R19-5 read a
field that the reset before it had taken away, R19-18 met the camp that R19-17 leaves unused, and G16 put its sheep
outside the guarded ground. All three were put right before the first run, so no run of the faulty ones exists.

- **R19-1** Dry farmland two blocks from the holder on two sides and two blocks to the side, a fourth plot five
  blocks off, a wet plot beside them; with `on_sneak tell holder.do-soak-2`, a sneak: the first three are as wet as
  farmland gets, the fourth is dry, the item rests, and farmland was announced as wet three times.
- **R19-2** The holder's game was shown at least three splashes and was told nothing.
- **R19-3** A second item with the same act and a sneak, with nothing dry within two blocks: the item does not rest,
  the plot five blocks off is still dry, and nothing more was announced.
- **R19-4** With a plugin that lets no farmland get wet: every plot stays dry, nothing was announced as wet and no
  splash was shown. (The act is paid for; the evidence says so. A known limit, see the document.)
- **R19-5** With `obtuseloot.verb.soak` taken away: every plot stays dry and the item does not rest.
- **R19-6** With `on_entity_inspect tell target.do-dye-red`, a white sheep is clicked: it is red, the item rests,
  one dyeing was announced, as the game announces a sheep dyed by this player by hand, and the holder was told
  nothing.
- **R19-7** A second item with the same act, the red sheep clicked: it is red, the item does not rest, nothing more
  was announced.
- **R19-8** A cow is clicked, and a white sheep that is shorn: the sheep is white, the item does not rest, nothing
  was announced.
- **R19-9** With `do-dye-lime`: a tamed wolf of the other player's is clicked, and its collar is red as before, the
  item does not rest and nothing was announced; a tamed wolf of the holder's own is clicked, and its collar is lime,
  the item rests, and one dyeing was announced as the game announces a collar dyed by hand.
- **R19-10** With a plugin that lets nothing be dyed: the sheep stays white, and the one dyeing that was announced
  was called off. (Paid for, as R19-4.)
- **R19-11** With `obtuseloot.verb.dye` taken away: the sheep stays white, the item does not rest, nothing was
  announced.
- **R19-12** The holder has a place of their own to wake at, at block 2. With `on_block_inspect tell
  holder.do-camp-5`, a click on the floor at block 20.5: the item rests, both players' games were shown campfire
  smoke, the holder was told nothing, and their own place to wake is what it was.
- **R19-13** Over the next six and a half seconds the holder's game is shown two to five more wisps of that smoke
  and the other player's, two blocks from the camp, none.
- **R19-14** The holder dies fourteen blocks off: they wake at 20.5 with full health, and their own place to wake is
  what it was.
- **R19-15** They die again: they wake at their own place.
- **R19-16** A camp is made, and a plugin has its own place for the dead at block 10.5, said last: the holder dies
  and wakes at 10.5. That plugin falls silent and they die again: they wake at the camp.
- **R19-17** A camp is made, and a cobweb is put where its holder would stand: they die and wake at their own place.
  The cobweb is taken away and they die again: they wake at the camp.
- **R19-18** With a cobweb where the holder stands, a click: the item does not rest and no smoke is shown. With
  `on_sneak tell holder.do-camp-5` and a sneak: the same. They die and wake at their own place.
- **R19-19** With `obtuseloot.verb.camp` taken away, a click: the item does not rest; they die and wake at their own
  place.
- **R19-20** (added with a fix, see below) A camp is made, and a plugin has its own place for the dead at block
  10.5, said at the ordinary priority, before this plugin is heard: the holder dies and wakes at 10.5. That plugin
  falls silent and they die again: they wake at the camp.
- **R19-21** (added with a fix) A camp is made; the holder's game stays on the death screen and a plugin does the
  respawning a tick after the death: they wake at the camp with full health, and the server gave that respawn the
  reason `PLUGIN`.
- **R19-22** (added with a fix) In adventure mode, a click: the item does not rest and no smoke is shown. In survival
  mode the same click makes the camp. In adventure mode again they die: they wake at their own place. In survival
  mode they die again: they wake at the camp.
- **G15** (beside WorldGuard or GriefPrevention, in the `guards` run) Dry farmland two blocks from the holder, and a
  sneak with `on_sneak tell holder.do-soak-2`. On guarded ground: the plot is dry and the item does not rest.
  Outside: the plot is wet and the item rests. The holder is told nothing either way, by anybody.
- **G16** A white sheep in the guarded ground, clicked from just outside it with `on_entity_inspect tell
  target.do-dye-red`: the sheep is white and the item does not rest. Both guards cancel a stranger's click on a farm
  animal themselves, so it is the guard and not the plugin that refuses here, and the check does not count who said
  what. Outside: the sheep is red, the item rests, and the holder is told nothing.
- **G17** A click with `on_block_inspect tell holder.do-camp-5`. Standing on guarded ground: the item does not rest,
  no smoke is shown, and the holder is told once. Outside: the item rests, smoke is shown and they are told nothing.

What these do not show: a camp's time running out and a camp ending when its holder leaves (unit tests only: the
shortest camp lasts five minutes); a camp on a fence or a wall, and the refusal of one among kelp (the test players
only stand on the floor); anything beside a real spawn, jail or arena plugin, or beside an anticheat; how any of it
looks on a real screen.

### 2026-12-28: the first runs

Two reviews had been made and their fixes were in before anything of round 19 was run on a server, so the first
run of R19-1 to R19-19 and G15 to G17 is on the build after both reviews. The build as it was before any review is
kept, and is where the three checks added with the fixes (R19-20 to R19-22) are run first.

- **Control on the build before the review fixes** (`play-yaml-r19-control-1-camp-checks-on-the-build-before-the-review-fixes`,
  the camp scenario alone): 9 of 12. R19-12 to R19-19 pass there. R19-20, R19-21 and R19-22 fail, as they have to:
  the holder woke at their camp though another plugin had named its place first (20.5 where 10.5 was named, and the
  camp was gone at the next death); whoever a plugin respawned woke at their own place and not at the camp; and a
  click in adventure mode made a camp, which a death in adventure mode was then woken at.
- **First run on the build after both reviews** (`play-yaml-r19-first-run-on-the-build-after-two-reviews`, the three
  scenarios): 22 of 23 and 8 of 8 after a restart. R19-21 failed, and the mistake was the script's: the holder had
  woken at the camp (20.5, full health, the respawn's reason `PLUGIN`), but the check also counted the death by the
  health the player's game is told of. The server tells of health once a tick, and by then the stand-in plugin has
  respawned them, so no game is ever told of this death. Corrected with a dated comment in the script: that the
  death took place is shown by the reason the server gives the respawn, which it gives only for somebody dead, and
  by where they stand. Nothing in the plugin was changed for it. (The control above was made with the check as
  first written; R19-21 failed there by where the holder woke as well.)
- **With R19-21 corrected:** the control again (`play-yaml-r19-control-2-…`): 9 of 12, the same three failing, R19-21
  now only by where the holder woke (2.5, their own place). The build after both reviews
  (`play-yaml-r19-second-run-of-the-camp-checks-with-R19-21-corrected`): 12 of 12 and 8 of 8 after a restart.
- **Beside WorldGuard** (`play-yaml-companions-r19-first-run-beside-WorldGuard`): 7 of 7. G16 on guarded ground:
  the sheep stayed white, nothing was spent, and it was WorldGuard that spoke ("Hey! Sorry, but you can't use that
  here."), as the check's description says it would be. G17 on guarded ground: the plugin's own line, once.
- **Beside GriefPrevention:** the first try (`play-yaml-companions-r19-void-run-beside-GriefPrevention-without-the-scenario-that-makes-the-claim`)
  is void, by a mistake in how I started it: the run was limited to the three new scenarios, and the claim is made
  by the scenario `guards-found`, which was left out. There was no guarded ground, all three acts were done on
  it, and GriefPrevention itself said so ("Other players can build here, too. Consider creating a land claim").
  Kept as it is. Run again with `guards-found`
  (`play-yaml-companions-r19-first-run-beside-GriefPrevention-with-its-claim`): 10 of 10. G16 on the claim: the
  sheep stayed white, nothing was spent, and GriefPrevention spoke ("That belongs to OLBeta.").

Whoever runs single scenarios beside GriefPrevention has to include `guards-found`.

### 2026-12-29: the whole kit on the final build of round 19

One build (after the second review; the same one the runs above were made on), nothing running beside it.

| Run | Result |
|---|---|
| play, files | 421 of 421, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | 421 of 421, restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 421 of 421, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 51 of 51, restart 8 of 8 |
| guards beside GriefPrevention | 55 of 55, restart 8 of 8 |

The 421 are the 399 of round 18 and R19-1 to R19-22; the guards runs gained G15 to G17, two checks each.
`C3:entities`, which failed once on SQLite in round 18's whole run and was kept as a finding, passed in all three
runs this time. That is one more pass and says nothing new about its cause.

## Round 20 (R20-1 to R20-21, G18 and G19; added 2026-12-29, before their first run)

Three new acts: `peal` (the bells near the holder ring), `rest` (sleeplessness is taken off the holder) and `perch`
(asked for by a click; the holder sits where they stand until they sneak, are hurt or the time is up). They do not
exist on the jar from before, so R20-1 to R20-21 have no control run on it.

The probe now lists each ringing of a bell that the game announced, and by whom, and each time somebody was put on
a display, refused ones marked; counts the block displays in the world, which is every seat of the plugin's there
is; tells how long a player has gone without sleep and can set it (`awake`); and tells how high a player's seat is.
It stands in for two other plugins: one that lets no bell be rung (`unrung`) and one that lets nobody be seated on a
display (`unseated`).

A review read these checks before their first run and found G18 unable to pass as written: the hand it holds the
ability to clicked the top of the bell, and the game rings a bell only from a side it swings toward. G18 now clicks
such a side. The same review found that the ability's own question about a bell made GriefPrevention write its
refusal to the holder, so G18 also holds that nobody says anything; that WorldGuard has a player off any seat in a
region where they may neither build nor interact, which is G19; that R20-19 claimed a line no code says; that R20-2
asserted only the holder's own sight; and that no check rang a bell that swings already, which is R20-21. A second
review found G19 as first written proved one case only, a stranger on plain stone, and the question behind it the
wrong one; G19 was widened with the fix. All of it was put right before the first run, so no run of the faulty
checks exists.

- **R20-1** Bells on the floor two blocks from the holder on two sides and four blocks off, a fourth seven blocks
  off; with `on_sneak tell holder.do-peal-4`, a sneak: the game announced the first three as rung by the holder and
  not the fourth, and the item rests.
- **R20-2** The holder's game and that of the other player four blocks off were shown notes, and the holder was
  told nothing.
- **R20-3** The only bell seven blocks off: the item does not rest and no ringing was announced.
- **R20-4** With a plugin that lets no bell be rung: three ringings were announced and all called off, and no note
  was shown. (The act is paid for; the evidence says so. A known limit, see the document.)
- **R20-5** With `obtuseloot.verb.peal` taken away: nothing was announced and the item does not rest.
- **R20-21** One bell in reach, rung by the holder's hand from a side it swings toward, and a sneak within the
  fifty ticks it swings: the hand's ringing is the only one announced and the item does not rest.
- **R20-6** The holder has been awake for 80,000 ticks; with `on_sneak tell holder.do-rest-1`, a sneak: the count
  is 56,000 and what has passed since, and the item rests.
- **R20-7** The holder's game was shown white ash and told nothing.
- **R20-8** Awake for 30,000 ticks, with `do-rest-3`: the count is what has passed since, not less than none.
- **R20-9** Awake for 20,000 ticks: the count is 20,000 and what has passed since, and the item does not rest.
- **R20-10** With `obtuseloot.verb.rest` taken away: the count is 80,000 and what has passed since, and the item
  does not rest.
- **R20-11** With `on_block_inspect tell holder.do-perch-30`, the holder clicks the floor: they are on a block
  display whose place is the floor's top where they stood, the item rests, one seat is in the world and one
  seating of the holder was announced. (How high the server has them while seated is in the evidence.)
- **R20-12** The holder's game and that of the other player two blocks off were shown a puff, and the holder was
  told nothing.
- **R20-13** Still seated a second and a half later; then a sneak: on nothing, where they stood, on the floor's
  top, and no seat is left in the world.
- **R20-14** Seated, then hurt by one point: on their feet on the floor's top within half a second, no seat left.
- **R20-15** Seated: still seated after 26 seconds, on their feet after 33, no seat left. (The seat lasts 600
  ticks; on a server far below twenty ticks a second this check can fail for that reason alone.)
- **R20-16** Seated, then moved ten blocks off by the probe as another plugin would: on nothing, there, no seat
  left.
- **R20-17** Seated, then killed: awake again on nothing, no seat left.
- **R20-18** With a plugin that lets nobody be seated on a display: on nothing, no seat in the world, the one
  seating announced was called off, and no puff was shown. (The act is paid for; the evidence says so.)
- **R20-19** The holder sneaks and clicks: on nothing, no seat, the item does not rest, no seating was announced
  and nothing was said.
- **R20-20** With `obtuseloot.verb.perch` taken away: on nothing, no seat, and the item does not rest.
- **G18** (guards) A bell stands two blocks from the stranger, on guarded ground and then outside it. The stranger
  first clicks it by hand; then, once it hangs still, sneaks with `on_sneak tell holder.do-peal-4`. On guarded
  ground the ability rings the bell if the hand did and not otherwise, is paid for only if it rang, and nobody,
  the guard included, says anything after the sneak. Outside, the hand rings it, the ability rings it, and the item
  rests. What a guard makes of a stranger's hand on a bell is the guard's to say, so the check holds the ability
  to the hand and not to a fixed answer.
- **G19** (guards) The stranger stands on guarded ground and clicks with `on_block_inspect tell
  holder.do-perch-30`. Beside WorldGuard: on nothing, no seat, no seating announced, the item does not rest, and
  the plugin's one line for a refused click is said and nothing else. Beside GriefPrevention, which has no rule
  about sitting: seated, the item rests and nothing is said. Outside the guarded ground, beside either: seated.
  Beside WorldGuard four more, which hold the plugin to WorldGuard's own rule (may build, or riding or interacting
  allowed, and neither denied): the stranger is seated in the kit's second region, which allows interacting; seated
  in the first while it is flagged `ride allow`; the member is refused there while it is flagged `ride deny`; and
  the member is seated there once the flag is gone. The flag is set through the console and taken off again.
  Five more were added on 2026-12-29 after a third review, when G19 had run once (below): the stranger stands one
  block outside the region and their click lands inside it, and sits (the place of the seat is what is asked
  about); with `worldguard.region.bypass.world` the stranger sits on guarded ground; with
  `obtuseloot.protection.bypass` the plugin asks nobody, so WorldGuard calls the seating off itself: not seated,
  the seating announced as refused, WorldGuard's own line in chat and none from the plugin, and the item rests,
  which is the limit the documents state; with both taken back the stranger is refused again as at first; and
  beside GriefPrevention the stranger sits on a note block in the claim, a block GriefPrevention keeps from a
  stranger's hand. WorldGuard keeps its answer about who passes for two seconds, so each grant waits out that time.

### 2026-12-29: the first runs

Two reviews had been made and their fixes were in before anything of round 20 was run on a server, so the first
run of R20-1 to R20-21, G18 and G19 is on the build after both. The builds as they were before any review and after
the first review only are kept, and the guard checks were run on them too. No rule asked for that, since the checks
were written before their first run; it shows that they fail where the faults were.

- **First run on the build after two reviews** (`play-yaml-r20-first-run-of-the-three-new-acts`, the three new
  scenarios): 22 of 22 and 8 of 8 after a restart.
- **Beside WorldGuard** (`play-yaml-companions-r20-first-run-beside-WorldGuard`): 11 of 11. G18: on guarded ground
  the hand does not ring the bell and neither does the ability, nothing is paid and nobody says anything; outside,
  both ring it. G19: the stranger refused on guarded ground by the plugin's one line, nothing in chat, nothing paid
  and no seating announced; seated outside, in the region that allows interacting, and in the first region while
  it is flagged `ride allow`; the member refused while it is flagged `ride deny`, seated once the flag is gone.
- **Beside GriefPrevention** (`play-yaml-companions-r20-first-run-beside-GriefPrevention`): 8 of 8. G18 as beside
  WorldGuard, and GriefPrevention writes nothing; G19: seated in the claim as outside it.
- **The same checks on the build before any review** (`…-r20-control-beside-WorldGuard-on-the-build-before-any-review-fix`):
  9 of 11. `G19:refused-perch` and `G19:not-even-a-member-sits-where-the-region-denies-riding` fail, both the same
  way: the seat was begun and paid for, the seating was called off, and "Hey! Sorry, but you can't ride that here."
  stood in chat. Beside GriefPrevention on that build
  (`…-r20-control-beside-GriefPrevention-on-the-build-before-any-review-fix`): 7 of 8; G18 fails because
  GriefPrevention wrote "You don't have OLBeta's permission to use that." for the bell the ability left alone.
- **On the build after the first review only**
  (`…-r20-control-beside-WorldGuard-on-the-build-after-the-first-review-only`): 9 of 11.
  `G19:a-stranger-sits-where-the-region-allows-riding` fails (refused by the plugin where WorldGuard allows it) and
  the member under `ride deny` fails as on the first build (seat begun, paid, called off in WorldGuard's words):
  the two directions in which the second review found the first fix wrong. Beside GriefPrevention on that build:
  8 of 8, since nothing in G19 as it then was stood on a block GriefPrevention keeps from a hand.

### 2026-12-29: after the third review (G19 widened by five)

The five cases in G19's entry above were added after G19 had run, so each is owed a run on a build before the
fix on which it fails. One has such a build; the others cannot fail on any build that exists, and I say so
instead of calling them proven:

- **`G19:perch-on-a-block-the-claim-keeps-from-a-hand`, control on the build after the first review only**
  (`…-r20-control-of-the-note-block-check-beside-GriefPrevention-on-the-build-after-the-first-review-only`): fails,
  8 of 9. No seat, nothing paid, the plugin's line above the hotbar and GriefPrevention's "You don't have OLBeta's
  permission to build here." in chat: the ground under the stranger was put to GriefPrevention as a click.
- **The stranger just outside, the stranger WorldGuard lets pass, and the refusal once the passes are taken
  back** pass on every build there is: none of the three faults found made the plugin ask about the clicked block,
  ignore WorldGuard's pass, or keep an answer too long. They hold the code to that from here on and show nothing
  about a fault that existed.
- **The stranger this plugin lets pass** is no check of a fix. It shows a limit the documents state: nobody is
  asked, WorldGuard calls the seating off in its own words, and the act has been paid for.
- **On the build after the third review:** beside GriefPrevention
  (`play-yaml-companions-r20-second-run-beside-GriefPrevention-after-the-third-review`) 9 of 9; beside WorldGuard
  (`play-yaml-companions-r20-second-run-beside-WorldGuard-after-the-third-review`) 15 of 15; the three new
  scenarios again (`play-yaml-r20-second-run-of-the-three-new-acts-after-the-third-review`) 22 of 22 and 8 of 8
  after a restart.

Not run on a server: a world with WorldGuard's regions switched off, a place where WorldGuard denies entry, and
WorldGuard's watch on moving switched off. What the plugin asks there is held by a unit test against stand-ins
with WorldGuard's names (`ServerWardensTest.worldGuardIsAskedAboutASeatAsItsOwnListenersAskAboutOne`); what
WorldGuard itself does there was read in its code.

### 2026-12-29: the whole play run outgrew its time limit (a limit of the kit, corrected)

The first whole play run on round 20's final build, on files, was cut off by the kit's own limit: the client is
given the limit less twenty seconds, 2,380, and was stopped there with 435 checks passed, none failed and seven not
reached (`play-yaml-r20-whole-kit-cut-off-by-the-forty-minute-limit-435-passed-none-failed`). Round 19's whole
run had taken 2,308 seconds, so the three new scenarios were bound to go over; I should have measured before
starting. The limit for a play run is 3,000 seconds from here on (`run.sh`, with a dated comment). Nothing in the
plugin and no expectation was changed. I stopped the run on SQLite that had started a minute before
(`play-sqlite-r20-stopped-by-me-a-minute-in-to-raise-the-time-limit`), since it would have been cut off the same
way, and started the whole kit again; the results below are of that second start. Storage on files had passed in
between and was not run again.

### 2026-12-29: the whole kit on the final build of round 20

One build (after the third review; the same one the second runs above were made on), nothing running beside it,
with the play run's limit at 3,000 seconds. The whole play run on files took 2,429 seconds.

| Run | Result |
|---|---|
| play, files | 442 of 442, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | 442 of 442, restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 442 of 442, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 63 of 63, restart 8 of 8 |
| guards beside GriefPrevention | 60 of 60, restart 8 of 8 |

The 442 are the 421 of round 19 and R20-1 to R20-21. The guards runs gained G18 (two checks) and G19 (ten beside
WorldGuard, three beside GriefPrevention). Nothing failed anywhere, and no line of the plugin's in any server log
was one the kit does not expect.

## Round 21 (R21-1 to R21-9, R21-10 to R21-15, R21-20 to R21-24 and G20; added 2026-12-29, before their first run)

Three new acts: `keep` (a young creature the holder clicks is kept young, or grows on again), `stash` (asked for by
a click; the holder's own ender chest opens where they stand) and `trail` (the way the holder came is marked behind
them with lights only they are shown). They do not exist on the jar from before, so these checks have no control
run on it.

The probe can now make a young creature and one that is kept young already (`baby`, `kept` on `mob`), make one
that is not pinned to the world (`loose`; every other creature it makes is pinned), set how many ticks a creature is
from grown (`age`), and tells of each creature whether it is young, whether it is kept so, how far it is from grown,
and whether the world may still let go of it. A hoglin it makes does not turn into a zoglin. It lists each use of the game's golden dandelion that the game announced
(`PlayerToggleEntityAgeLockEvent`: kind, to which state, by whom), refused ones marked, and stands in for a plugin
that lets nothing be kept young (`unkept`). It tells what lies in each player's ender chest and empties it at every
`case`. The test players now note where each `dust` and `end_rod` light they are shown is (`motes`).

| check | what it holds |
| --- | --- |
| R21-1 | a calf the world could let go of, clicked with the item, is kept young, the world no longer lets go of it, the game's announcement names calf, state and holder, the item rests, the keeping is shown, nobody is told anything |
| R21-2 | two seconds from grown and kept young, the calf is still young, and as far from grown, three and a half seconds later |
| R21-3 | touched again by another item it grows on (announced) from the beginning of its youth, as with the flower; and set two seconds from grown it grows up |
| R21-4 | a grown cow, a young villager, a young zombie, and (by an item that only lets grow) a calf that grows already: nothing changes, nothing is announced, nothing is spent |
| R21-5 | a calf kept young already is left by an item that only keeps young |
| R21-6 | where another plugin calls the announcement off, the calf (one the world could let go of) grows as before, the world may still let go of it, and nothing is shown |
| R21-7 | whoever is denied `obtuseloot.verb.keep` keeps nothing young and pays nothing |
| R21-8 | a tadpole and a young hoglin are kept young, each announced as the game announces it |
| R21-9 | the ability's item in one hand and the game's golden dandelion in the other, both hands' clicks sent together: the game uses the flower and the calf is kept young, and the ability does not let it grow again a tick later nor cost anything |
| R21-10 | a click with the item opens the holder's ender chest before them alone; the item rests and the opening is shown |
| R21-11 | what is laid in the open screen lies in the holder's own ender chest once it is closed, and nowhere else |
| R21-12 | the same act in an ability that answers a sneak opens nothing and costs nothing |
| R21-13 | a click on a chest opens the chest, and the ender chest neither opens over it nor costs anything |
| R21-14 | where another plugin lets the holder open nothing, nothing opens, no screen is sent and nothing is shown to have opened |
| R21-15 | whoever is denied `obtuseloot.verb.stash` gets no ender chest and pays nothing |
| R21-20 | boots that mark the way: after sixteen blocks walked the holder was shown at least six pale lights and a brighter one, and the player beside the way none |
| R21-21 | every pale light lies on the line walked at a third of a block over the ground, none within two blocks of where the holder stands, and the line begins where they set out |
| R21-22 | the boots taken off, no light more |
| R21-23 | one set off by a sneak is paid for, marks the way, and marks nothing after its holder died |
| R21-24 | whoever is denied `obtuseloot.verb.trail` has no way marked and pays nothing |
| G20 | beside a guard: a calf in guarded ground clicked by a stranger with the item goes on growing, nothing is spent and nothing announced; outside, the calf is kept young and nobody is told anything; and the stranger's own ender chest opens in the guarded ground as anywhere |

What these cannot show: what any of it looks like on a screen (the test players have none); a trail in the saddle,
in a boat or through a fall, one beside a worn one, and one that runs out by its time (unit tests only: the
shortest lasts thirty seconds); a trail over a change of world or a teleport (the teleport by a unit test, the
change of world by no check at all). As with G16, both guards call off a stranger's click on a farm animal
themselves, so inside guarded ground the ability is never asked for and G20 does not hold the plugin's own question
about the calf: unit tests do.

A review read these checks before their first run. It found R21-6 unable to pass and half of R21-1 unable to fail:
the probe pinned every creature it made to the world, so "the world may still let go of it" was false for every
calf and "no longer lets go of it" true for every one. The calves of those two checks are now made `loose`, and
R21-1 first reads that the world could let go of its calf. It found nothing beside R21-6 and R21-14 that showed the
light they say is not shown is seen at all when the act is done: R21-1 and R21-10 now hold that it is. It found
G20's first part read as if it held the plugin's question, which it does not (above). The same review found the
plugin left out what the flower does besides the flag (youth begun again, no second use for two seconds), and that
the documents were wrong about hoglins, axolotls and tadpoles: R21-3 now holds the youth begun again, R21-4 has a young zombie, and R21-8 and R21-9 were added with the
fixes. All of it was put right before the first run, so no run of the faulty checks exists.

### 2026-12-29: the first runs

Three reviews had been made and their fixes were in before anything of round 21 was run on a server, so the first
run of every check above is on the build after all three. No control on an earlier build was run: the checks were
written before their first run, and the faults the reviews found were put right in code no server had run.

- **First run** (`play-yaml-r21-first-run-of-the-three-new-acts`, the three new scenarios): 21 of 21 and 8 of 8
  after a restart. R21-6 and R21-14 passed with the act paid for, which is the limit they are there to show: a
  keeping or an opening that another plugin calls off when the game announces it has been paid for by then.
- **Beside WorldGuard** (`play-yaml-companions-r21-first-run-beside-WorldGuard`, `guards-found` and
  `guards-keep`): 6 of 6. G20: the stranger's click on the calf in guarded ground kept nothing young, cost nothing
  and announced nothing, with "Hey! Sorry, but you can't use that here." in chat from WorldGuard; outside, the calf
  was kept, announced, and nobody was told anything; the stranger's own ender chest opened in the guarded ground.
- **Beside GriefPrevention** (`play-yaml-companions-r21-first-run-beside-GriefPrevention`): 7 of 7. G20 the same,
  with GriefPrevention's "That belongs to OLBeta." for the calf.

### 2026-12-29: the whole kit on the final build of round 21

One build (after the third review; the same one the first runs above were made on), nothing running beside it.
Between the first and the last file of the play run on files lie 2,566 seconds (round 20's run: 2,481 by the same
measure), against a limit of 3,000: two or three more rounds of checks will need the limit raised again or the run
split.

| Run | Result |
|---|---|
| play, files | 462 of 462, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | 462 of 462, restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 462 of 462, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 66 of 66, restart 8 of 8 |
| guards beside GriefPrevention | 63 of 63, restart 8 of 8 |

The 462 are the 442 of round 20 and the twenty checks R21-1 to R21-9, R21-10 to R21-15 and R21-20 to R21-24. The
guards runs gained G20 (three checks each). Nothing failed anywhere.

## Round 22 (R22-1 and R22-2; added 2026-12-29, before their first run)

No new act. The evolution test world was read against the plugin act by act (`docs/open-ended-evolution.md`), and two
small faults of the plugin itself came to light on the way: both acts were paid for at a moment at which the game lets
them do nothing. These checks hold their fixes, and each was run on the build before its fix as a control, where it
has to fail.

| check | what it holds |
| --- | --- |
| R22-1 | a ride on one's own shot (`hitch`) asked for by an ability that answers the shot's landing: the shot lands, nobody gets on it at any of 25 looks, the holder is where they stood, and the item does not rest |
| R22-2 | a hang in the air (`hold`) at a crouch: on the ground nothing happens and the item does not rest; three blocks up the same crouch hangs the holder at flying speed 0, the item rests, and after its two seconds they no longer fly |

What these cannot show: what a player's own game does with a hang begun on the ground. That it ends such a flight at
once is known from the game's rules and from the plugin's own handling of it (`Stage.onStopFlying`), not seen: the test client
goes on flying until it says otherwise, which is why the control's holder "flies" on the ground.

### 2026-12-29: the first runs

- **R22-1, first run: a mistake of the script.** It failed on the build with the fix and on the one before: the other
  test player stood in the line of the shot, which struck them and never landed (`play-yaml-r22-first-run-landing-shot`,
  `play-yaml-r22-control-on-round-21`). The shooter was moved to where nobody is in the way, with a dated note in the script.
- **R22-1, second run:** on round 21's build it fails as it must: the shot landed, the item rested and the holder stood
  where they had (`play-yaml-r22-second-control-on-round-21`). With the fix it passes, 2 of 2
  (`play-yaml-r22-second-run-landing-shot`).
- **R22-2, first run:** on the build with only the first fix it fails as it must: the item rested after a crouch on the
  ground (`play-yaml-r22-control-hold-before-its-fix`). With the fix it passes, with R22-1 beside it 3 of 3
  (`play-yaml-r22-hold-after-its-fix`).
- The earlier checks of a ride (R12-1, R12-2, R12-6) passed on the build with the first fix.

### 2026-12-29: the whole kit on the final build of round 22

One build, nothing running beside it. Between the first and the last file of the play run on files lie 2,552 seconds
(round 21's run: 2,566 by the same measure), against a limit of 3,000.

| Run | Result |
|---|---|
| play, files | 464 of 464, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | 464 of 464, restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 464 of 464, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 66 of 66, restart 8 of 8 |
| guards beside GriefPrevention | 63 of 63, restart 8 of 8 |

The 464 are the 462 of round 21 and R22-1 and R22-2. Nothing failed anywhere.

## Round 23 (R23-1 to R23-8, R23-10 to R23-30 and G21; added 2026-12-29, before their first run)

Three acts, `court`, `skiff` and `pose` (`docs/abilities-that-act.md`), and one fault of the hand-made Pack Order. The
play run's limit is 3,600 seconds from here on (it was 3,000): these checks add about a minute and a half to a run of
2,552, and a run that is only slower is no failure of the plugin. Three reviews read them before their first run and
found some that could not fail and two that could not pass; the table is what they hold since then (R23-29, the
changes the third review led to in R23-11 and R23-27, and R23-8 and R23-30, which the fourth led to, ran before anybody
else had read them; a fifth has read them since). As a control they
are also run on the build before the reviews (R23-11, R23-14, R23-19, R23-27, R23-28 and `refused-skiff` beside
GriefPrevention have to fail there, and R23-4), and R23-17 and R23-28 on `main` at `8000715`, where both have to fail.

| check | what it holds |
| --- | --- |
| R23-1 | a click on a cow with an item that courts two: both are in the mood for 600 ticks, announced as the game announces an animal fed by that player, hearts and leaves are shown, nothing is said, the item rests |
| R23-2 | the two, left to themselves, have one calf; the holder is who bred them, and both rest from it |
| R23-3 | a cow that has just had young, clicked again: not in the mood, nothing announced, the item does not rest; another in its place that has had none is put in the mood by the same item |
| R23-4 | a calf, a villager, a zombie, a polar bear, a wild wolf, the holder's own wolf that is hurt and their own that stands (the click tells it to sit) are left and nothing is spent; the same item then puts their own wolf in the mood that is well and gets up for the click |
| R23-5 | one cow with a calf and a sheep beside it: an item that needs two does and spends nothing, one that needs one does it |
| R23-6 | another plugin calls the mood off: the cow is not in the mood and nothing is shown, and the item has paid |
| R23-7 | whoever is denied `obtuseloot.verb.court` puts nothing in the mood and pays nothing |
| R23-8 | added after a fourth review: the fellow of a cow is guarded by a plugin that listens only for a hand at a spot on it. An item that needs two does and spends nothing; with nobody guarding it, both are in the mood. Has to fail on `26f080b` |
| R23-10 | a crouch on dry land, and one three blocks down in a pool, in the water: no boat, nothing spent |
| R23-11 | a crouch while swimming at the top: while it is held, for 0.9 seconds, there is no boat and the item rests, and the holder sinks three blocks and a half, as their game would have them; within about 0.6 seconds of letting go they are in a cherry boat at the top of the water that the world will not keep, announced as set down in water by them, and are in it still 0.9 seconds later; a splash is shown, nothing is said |
| R23-12 | the holder steers it two blocks and back as their game would; the other player strikes it eight times (the server hears at least six) and it is there, with its holder and no boat item on the ground |
| R23-13 | the next crouch: the holder is out, the boat is gone, no boat item, and they were in one boat in all |
| R23-14 | another plugin has no boat set down, or lets nobody get in, each by itself: that plugin was heard, nobody is in a boat, none is left there, nothing is shown, and the item has paid |
| R23-15 | a holder who dies on their raft leaves none behind |
| R23-16 | whoever is denied `obtuseloot.verb.skiff`, in the water, has no boat and pays nothing |
| R23-17 | Pack Order where another plugin lets no pet sit. The second wolf decides nothing for itself until that plugin has stopped objecting; from then on it is not sitting at any of six looks, and with nobody objecting it sits. Has to fail on `main` at `8000715` |
| R23-18 | whoever is out of the water when they let go of the crouch has no boat, nor when they swim again |
| R23-19 | a boat with the plugin's mark that it did not just make is gone within 0.4 seconds; one without the mark stays |
| R23-27 | the holder steers their boat into a portal to the End: they are there and in no boat, and there is no boat in any world, then or once they are back |
| R23-28 | an old act: a look from elsewhere that a crouch asked for is still on after 0.9 seconds of crouching and after letting go, and the next crouch ends it. Has to fail on `main` at `8000715` |
| R23-29 | what a server leaves behind that was killed while somebody hung in the air is written on a player (they may fly, at no speed, and the plugin's note of how it was before): once they have left and come back they fly as before and the note is gone. Has to fail on the build after the second review (`99c6ace`, before it was put right) |
| R23-20 | a click on the ground: two stands within four blocks have the item's pose and arms, one seven blocks off has not; shown, nothing said, the item rests |
| R23-21 | looked at every 40 ms, the turn goes one way and is seen between its two ends |
| R23-22 | a second click with the same pose: each stands as it did before (one of them had its head bowed), the arms lent are gone, nothing of the plugin's is left on them |
| R23-23 | a second item's pose over the first, one stand's head turned by somebody in between; taken off again, one stands as before either and the other as it was turned |
| R23-24 | a stand that was given a stick meanwhile keeps its arms and the stick; the other loses the arms it was lent |
| R23-25 | a hidden stand, a marker and one that cannot be hurt are left and nothing is spent; in adventure mode an ordinary one is left too, and in survival mode the same click poses it |
| R23-26 | whoever is denied `obtuseloot.verb.pose` poses none and pays nothing |
| R23-30 | added after a fourth review: of two stands within reach one is guarded by the event alone, with no guard there that is asked directly: it is left, and the other strikes the pose. Has to fail on `b6a7d7d`, where every stand was refused |
| G21 | from just outside the guarded ground, with a click on ground nobody guards: a stand inside is left, nothing is spent and the holder is told once; with another outside, that one strikes the pose and the one inside does not. A cow outside whose only fellow is inside: neither is in the mood and nothing is spent; the fellow brought outside, both are. A stranger who swims in a pool in the guarded ground: no boat, nothing spent, nothing said; in a pool before it the same item gives them one |

The pool is set into the test lane for these checks, with a floor and walls of its own, and taken out again after them. The test player says where they
are, as a game does; that a player's own game swims up to the surface and steers a boat is not shown by any of this.

### 2026-12-29: the first runs

- **Controls on `main` at `8000715`** (`play-yaml-r23-control-main`): R23-17 and R23-28 fail, as they have to.
- **Controls on the build before the reviews** (`play-yaml-r23-control-first`, and `-first2` once the script went on
  without a boat): R23-4, R23-11, R23-14, R23-19, R23-27 and R23-28 fail, as they have to, and with them R23-12 and
  R23-15, which need somebody who stays in the boat: on that build one comes while they still crouch, and they are out
  of it at once. (R23-13 passed there; see below.) R23-27 fails there for the same reason, so it is no control of what a
  portal leaves behind; R23-19 is. Beside GriefPrevention `refused-skiff` fails, as it has to
  (`play-yaml-companions-r23-gp-first`).
- **Control on the build after the second review** (`99c6ace`, `play-yaml-r23-control-second`): R23-29 fails, as it
  has to, and R23-11.
- **The build after the third review** (`b6a7d7d`, `play-yaml-r23-new`): 21 of 28. Two faults of the plugin, both put
  right since. **Every armor stand was refused** (R23-20 to R23-25; so it was on the builds before). **R2** heard a fault
  in the server's log after R23-27 (which itself passed): a boat that is taken through a portal was removed while the
  server was still moving it.
- **With both put right** (`play-yaml-r23-new2`): 28 of 28, and 8 of 8 after a restart.
- **Beside the guards** (`play-yaml-companions-r23-wg-first-run`, `…-gp-first-run`): everything of G21 but
  `outside-skiff`, a mistake of the check: it asked whether the stranger was in the water once they sat in the boat.
  It asks before the boat comes now, and both runs were made again: 9 of 9 beside WorldGuard, 10 of 10 beside
  GriefPrevention.

Two corrections of the script after its first run, both of 2026-12-29: the one above, and that the boat scenario goes
on where nobody is in a boat, so that the checks after R23-11 are made on a build with that fault.

### 2026-12-30: after a fourth review (of the corrections only)

It read what the third review and the first runs had led to. For the checks: R23-13 passed on a build where
nobody had stayed in the boat, since it did not ask whether they were in one until then; it asks now. And two were added, each for a
question that is put by event alone: R23-8 and R23-30.

- **Controls:** R23-8 fails on `26f080b` (`play-yaml-r23-control-fourth-review`, the only one of nine there), R23-30 on
  `b6a7d7d` with every other pose (`play-yaml-r23-control-pose-refused`), R23-13 on the build before the reviews
  (`play-yaml-r23-control-first3`).
- **The build after it** (`play-yaml-r23-new3`): 30 of 30, and 8 of 8 after a restart.

### 2026-12-30: two mistakes of the scripts, found by the first whole run

The first whole run on YAML had 491 of 493 (`play-yaml-r23-final-1798592230`), and was stopped during the next to
correct what had failed. Neither was the plugin's:

- **R23-25:** the armour stand of R13-11 was still in the lane, and was posed. The stands made for the checks were taken
  away by the objects they had been made as, and one is another object once its chunk was unloaded and loaded again. They
  are looked for in the world now. With both players away for forty seconds before the scenario, R23-25 failed the same
  way before the correction (`play-yaml-r23-control-stand-left`) and passes after it (`play-yaml-r23-corrected-lane`).
- **M1, "own":** it had passed in the 82 earlier runs whose logs are kept. At noon the sun wears a zombie's helmet now
  and then, and a zombie puts on an identical one that is less worn; if the sun is first, its own helmet ends up as
  something it picked up, which is no artifact. With a helmet that is worn from the start the check failed the same way
  (`play-yaml-r23-control-lane-and-sun`). The zombie of the check does not burn now. In the game this can happen, and the
  helmet stays an ordinary one then.

### 2026-12-30: the whole kit on the final build of round 23

One build, nothing running beside it but a reader of the code during the run on MySQL. Between the first and the last
file of the play run on files lie 2,700 seconds (round 22's run: 2,552 by the same measure), against a limit of 3,600.

| Run | Result |
|---|---|
| play, files | 493 of 493, restart 8 of 8 |
| storage, files | passed |
| play, SQLite | 493 of 493, restart 8 of 8 |
| storage, SQLite | passed |
| play, MySQL | 493 of 493, restart 8 of 8 |
| storage, MySQL | passed |
| guards beside WorldGuard | 72 of 72, restart 8 of 8 |
| guards beside GriefPrevention | 69 of 69, restart 8 of 8 |

The 493 are the 464 of round 22 and the 29 of this one (there is no R23-9). Nothing failed in these runs. A fifth
review, of what the fourth had led to and of the two corrections above, found no fault in the plugin and three places
where the documents said something untrue or left something out; they are put right.

## Round 24 (R24-1 to R24-6 and R24-9 to R24-32; added 2026-12-30, before their first run)

Three acts, `ghost`, `model` and `ruins` (`docs/abilities-that-act.md`), each made of the game's display entities. The
probe lists every display in the world: what it shows, where, how it is shaped, whether the world would keep it, and
which players may see it (`images`), and how tall each was when it came into the world (`births`). Whether a player's
game was told of one, and how often that something about it has changed, is read from what that game was sent.

| check | what it holds |
| --- | --- |
| R24-1 | whoever has stood still since they put the item on: a crouch sends no ghost and nothing is spent |
| R24-2 | after ten blocks along the lane a crouch sends the holder's head, which the world would not keep, from where they set out to where they are, never backward and at the height of their eyes; then it is gone. The item rests, and nothing is said |
| R24-3 | it takes between 28 and 60 ticks from the first look at it to the last, for a way that took forty; the holder's game was told of it and that it is gone, the other player's, beside the way, was never told; at least eight wisps are shown to the holder between x 1 and 8, which the rings at its start and end do not reach, and none to the other |
| R24-4 | whoever was put twenty-five blocks further by the server has no way there: no ghost, nothing spent |
| R24-5 | a holder who dies while it is on its way: it is gone within 0.3 seconds |
| R24-6 | whoever is denied `obtuseloot.verb.ghost` has none and pays nothing |
| R24-9 | (added after the first review) the holder stands still: for 1.2 seconds neither game is told anything more of the small head, which it was told of before |
| R24-10 | a click on the ground: pieces that the world would not keep, all beside one place 1.9 blocks before the holder and 0.7 above their feet, turned as the world is; together they cover 1.6 by 1.6 blocks, none is taller than that; the item rests, nothing is said |
| R24-11 | a gold wall three blocks high and two columns long is one piece of gold on it, in its place, three twentieths of a block higher than the lane's stone |
| R24-12 | every piece came into the world lying flat, and two seconds later every one stands |
| R24-13 | one head of the holder's stands in the middle, 0.18 blocks big; they walk four blocks and it is a fifth of a block further |
| R24-14 | the other player's game has every piece and the head; from when the holder is hidden from that player it has none of them, and the holder's has all |
| R24-15 | between 9.5 and 13.5 seconds after the click nothing of a ten-second model is left, for either game |
| R24-16 | with a wall where it would stand there is none and nothing is spent; the wall away, the same click sets one up. Without the grass the lane hangs 124 blocks above the ground: the model is 1.6 blocks tall and no more. The holder walks nineteen blocks off, and it is gone long before its minute |
| R24-17 | whoever is denied `obtuseloot.verb.model` has none and pays nothing |
| R24-18 | (added after the first review) a wall one block thick right before the holder, who clicks on it, with the place behind it free: there is no model, and nothing is spent |
| R24-19 | (added after the first review) a slab on a block of diamond is one column of planks, and a carpet on a block of emerald one of wool, each in its place and at its height; neither diamond nor emerald is on the model. (Added after the second:) powder snow over a hole is snow, as high as it lies; a fence joined on all four sides is planks and no post. (Added after the third:) a trapdoor level with the top of its block is a block high, and water in a barrier is water |
| R24-20 | nothing broken: a crouch shows nothing and spends nothing |
| R24-21 | the holder breaks dirt, a pillar that lies on its side and a poppy, the other player another block of dirt: shown are the dirt and the pillar the holder broke, where they stood, lying as it lay, half as big and in the middle of their place; the item rests, nothing is said |
| R24-22 | the other player may not see them and was not told of them |
| R24-23 | a block of another kind is set in one place: that image goes and the other stays; with the second it is over |
| R24-24 | TNT beside a wall, with the holder eight blocks off: the images are of the wall and of the floor under it, at least one of each, no two in one place, each where there is air now |
| R24-25 | the holder dies: the images are gone. Come back, with another such item, they are shown the same number again |
| R24-26 | a blast made by nothing, at a glass wall where the cobblestone stood: glass is shown and no cobblestone |
| R24-27 | whoever is denied `obtuseloot.verb.ruins` breaks a block and is shown nothing, and pays nothing |
| R24-28 | (added after the first review) the holder leaves the server while two images stand: they are gone; come back, with both places still empty, nothing is shown and nothing is spent |
| R24-29 | (added after the first review) the holder is put twenty-six blocks off: the images are gone |
| R24-30 | (added after a look at natural land) the ground is a block higher from the next block on, and the holder clicks on it: the model stands a tenth of a block above that ground |
| R24-31 | (added after the second review) a room two blocks high with a carpet: the model stands 0.7 above the holder's feet, as anywhere |
| R24-32 | (added after the third review) half slabs hang over the place, a block above the holder's feet: there is no model, and nothing is spent |

Before any of these had run, a reader found that some would have failed with a right plugin, and they were corrected:
the blast's images were counted with those of the blocks broken before it, which are remembered (the holder now leaves
the server between the two, which is R24-28), the images of R24-25 still stood in the two checks after it (the holder
is now put out of their reach, R24-29), and the pieces of R24-12 had to be caught in the two ticks they lie flat.

For the model, grass is laid about the lane as high as it, and taken away again. What a blast took is set back after it.
That a display is drawn as its numbers say, that a head looks ahead and that any of it is good to look at is not shown
by any of this. No model is asked for in the Nether.

### 2026-12-30: the first runs

- **The build after the first review** (`a00e504`, `play-yaml` kept as `r24-first-run-fix1`): 27 of 27 on their first
  run, and 8 of 8 after a restart.
- **Control on the build before it** (`72ef35b`, `r24-control-first`): R24-2, R24-3, R24-9, R24-18 and R24-19 fail, as
  they have to. The server asked Mojang for a skin there four times and logged a fault each time, for which the kit
  fails a run by itself; on the later builds it does not ask. R24-28 and R24-29 pass there: they hold what the documents
  had left out, and no fault.
- **Control on the build after the first review** (`r24-control-fix1`): R24-30 fails, as it has to. **The build after
  it** (`eb0e351`, `r24-second-run-fix2`): 28 of 28.
- **Control on that build** (`r24-control-fix2`): R24-19 with what was added to it, and R24-31, fail, as they have to.
  **The build after the second review** (`515d580`, `r24-third-run-fix3`): 29 of 29, and 8 of 8 after a restart.
- **Control on that build** (`r24-control-fix3`): R24-19 with what the third review added to it, and R24-32, fail, as
  they have to. **The build after the third review** (`de12f18`, `r24-fourth-run-fix4`): 30 of 30, and 8 of 8 after a
  restart.

Outside the kit's own checks, a copy of it with a natural world asked for models at six places and three reaches each
(`look24-…`). That is how R24-30 was found. The models were drawn from the server's data with the game's textures to
see whether they can be read: hills, trees, shores and the holder's place can.

### 2026-12-30: the whole kit on the final build of round 24, and three corrections to the script

One build of the plugin (`de12f18`) in all of these. Checks from earlier rounds failed in three of the runs, each time by
a mistake of the script or for want of a quiet world, and nothing in the plugin was changed for them. The runs they
failed in were made again.

| Run | First time | Again |
|---|---|---|
| play, files | 522 of 523 (R16-26), restart 8 of 8 | 523 of 523, restart 8 of 8 |
| storage, files | passed | |
| play, SQLite | 523 of 523, restart 8 of 8 | |
| storage, SQLite | passed | |
| play, MySQL | 522 of 523 (R23-3), restart 8 of 8 | 519 of 523 (R17-15, 39, 40, 49), restart 8 of 8; then 523 of 523, restart 8 of 8 |
| storage, MySQL | passed | |
| guards beside WorldGuard | 72 of 72, restart 8 of 8 | |
| guards beside GriefPrevention | 69 of 69, restart 8 of 8 | |

The 523 are the 493 of round 23 and the 30 of this one. The first two corrections were in both second runs, the third
only in the last one on MySQL.

- **R16-26, a look where no wall is:** the item did not rest, so nothing had begun, but the holder's game was told of one
  changed block in that second, and the check counted every block of the world. It did not write down which, so what it
  was is not known. Blocks do change by themselves there: in the second run on MySQL three did, 120 blocks below the
  lane (grass that became dirt, a fire, and its end), and four in the third (grass that became dirt). The check counts
  the blocks within sixteen of the holder now, where this window reaches six, and prints what else there was. It had been
  widened to the whole world in round 16.
- **R23-3, a cow that has just had young:** the plugin did as it should, but the cow stood 0.53 blocks from where the
  script had set it, and the check allows half a block. Its calf was left beside it, and who stands in another's place is
  pushed out of it. Tried three times each with that scenario alone: the calf left beside it, the cow was pushed 0.44
  blocks every time (`r24-calf-left-beside-…`); the calf taken away, it stood where it was set (`r24-calf-taken-away-…`).
  The calf is taken away now, before the click.
- **R17-15, R17-39, R17-40 and R17-49, who is heard and who is not:** a wandering trader and its llamas had come to the
  lane, as they do in any world, and walked about beside the sculk and the warden. The run wrote down what the warden was
  offered to hear: a llama's steps first, and the holder's hurt a second and a half later, when a warden that has just
  heard something hears nothing for two seconds. For the three with a sensor the run did not write down whose steps they
  were. With a trader and two llamas put there on purpose (`r24-with-a-trader-put-there-…`) R17-40 failed in one of two
  tries and all passed in the other; with none, all 32 of that scenario passed. The probe now sees to it that no trader,
  patrol or phantom comes by itself, and that the weather does not turn.
- From this round on the kit writes which blocks far off the lane the first player's game was told of
  (`elsewhere-play.json`). No check reads it.

## Round 25 (R25-1 to R25-3 and an addition to S3; added 2026-12-31)

An item born to a parent may now get, as a new ability, one that was of use to somebody around there. So the plugin has to
know what is in use around a place, and to know it after a restart.

- S3, added: the uses of the 40 items' abilities are on record, and are identical after the restart.
- S3, corrected before that first run: **since 2026-12-22 the storage runs have compared no local reproductive evidence.**
  The probe handed its 40 items' outcomes over as reports. From that day on (`c50b818`) a report counts only when its
  holder goes on to deal with what it named, and these named nothing, so there was nothing on record before the restart
  and nothing after it (`evidenceLines: 0` in the saved results). "Identical" was true and said nothing. The rest of S3
  was compared, and the play runs did compare such evidence over their restart (571 lines in the last one on files).
  The probe now puts the uses on record as the plugin does once they count, and fails when nothing is.
- R25-1. An ability that tells where a poppy is leads its holder to the poppy. Before they pick it the ability is not on
  record as being in use there; afterwards it is.
- R25-2. After the restart it still is. (Only where R25-1 was run.)
- What these two show is the record that a birth draws from. That a birth does draw from it is too rare to wait for here
  and is left to the unit test `whatServedOneItemMayComeUpInTheOffspringOfAnother`.
- R25-3, added after a review of the plugin (`6115c0a`) and first run on it as a control, where it must fail. One item
  marks an ore. An item of the second player has two abilities that answer the same click: the first tells where the mark
  is, the second marks the ore anew. When its holder then mines the ore, the item that had left the mark they were told of
  is on record as having been of use. Two of the script's own mistakes were put right after its first run, on both builds:
  the way is told from the holder and not from the block, and an item's second ability answers the same click only when the
  first has charges of its own, because otherwise the whole item rests (`play-yaml-r25-3-…`).

**Other checks stood here first and were replaced the same day,** before the plugin they belonged to was ever merged. A
birth was also to lose and alter first what had been of no use to the parent's holder, for which the plugin noted which
*part* of an evolved ability had been of use. Three checks (then R25-1 to R25-3) and a line of S3 asked for that. On that
plugin (`22b65cb`) they passed on files and on SQLite, R25-1 on files only after the script had been put right (it set the
poppy and then called for the clean slate, which takes everything off the platform). The rule was taken out again because
it costs too much variety (`docs/open-ended-evolution.md`, the twenty-second registered run), and with it went what these
checks looked at.

## Round 26: crouching out of a view nobody asked for (2026-12-31)

The owner decided that this counts against the ability that began the view. Written before its first run; run first as a
control on a build without it, where it must fail.

- R26-1. At a crouch an item tells where a poppy is and shows it from there for four seconds. The first view is looked
  through to its end and the poppy is picked: the ability is on record as being in use there. The second view is crouched
  out of: the holder is back in the game, and the ability, refused as often as it was of use, is no longer on record.
- R26-2. How an occasion goes is watched for five seconds in the game, and a spectator is not in it. The same crouch is
  answered twice, by a deed that leaves the holder where they are and by a view of four seconds, and the plugin's own
  list of what it is watching is read (new request `watched`). Seven seconds after the crouch the first is over and the
  second is not; some seconds later neither is watched any more. Written before its first run; run first as a control
  on the build with the crouch rule alone, where it must fail.
- R26-3. Whatever strikes the body left behind fetches its owner back and strikes them. That happens in the game, so it
  counts: the plugin's own list still counts from the full health the player had at the crouch, not from what the blow
  left. Added after a review found that it was taken for part of the absence; run first as a control on the build
  before the fix. (Corrected 2026-12-31 after its first runs: it compared the health lost with the player's health
  some time later, when a blow of one point had healed. The control failed on that
  reading too; on this one it reads 19 of 20, so the blow does cost health.)

## Round 30: what a reading of all the code found (R30-1 to R30-4; added 2027-01-02, before their first run)

Run first as a control on the build before the fixes, where all four must fail.

- R30-1. An ability that answers a hurt does not answer the speed of a potion, and does answer slowness, which costs no
  health.
- R30-2. While a player looks on from elsewhere, something teleports them and another plugin refuses it. They go on
  looking, and are back where they stood when they crouch out.
- R30-3. Another plugin revives a dying player as late as it may (at the highest priority; R14-20 does it earlier).
  Their items still answer afterwards.
- R30-4. A setting that only a restart applies is changed and the settings are reloaded twice: both reloads name it.
  With the file put back a third reload names nothing.
