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
| `obtuseloot.verb.<name>` | everyone | Turns off one act of evolved abilities when denied, for example `obtuseloot.verb.push`: see [the acts](#acts-of-evolved-abilities) |
| `obtuseloot.admin` | operators | |
| `obtuseloot.edit` | operators | Both name pools |
| `obtuseloot.edit.prefixes`, `obtuseloot.edit.suffixes` | operators | One name pool |
| `obtuseloot.command.*` | operators | One permission for each command above |
| `obtuseloot.debug` | nobody | Everything under `/ol debug`, operators included. The console can always use it |
| `obtuseloot.protection.bypass` | nobody | Abilities act without asking any claim or region plugin, operators included: [guide](docs/protection.md) |

Denying an ability also works on operators. A change takes effect within a second.

Ability ids:

| Ability | Id | What it does |
| --- | --- | --- |
| Fleetfoot | `mobility.fleetfoot` | Walk faster while it is equipped. |
| Double Jump | `mobility.double_jump` | Press jump in mid-air to jump again. Off unless the server turns it on. |
| Material Insight | `precision.material_insight` | Hold it and right-click a block to read its details. |
| Footprint Memory | `mobility.footprint_memory` | Hold it, sneak and right-click: the top of a block marks a return point, the side points the way back. |
| Gentle Harvest | `survival.gentle_harvest` | Harvest a fully grown crop and it replants itself with one of its seeds. |
| Weather Omen | `survival.weather_omen` | Tells you the weather as you travel. |
| Herd Instinct | `survival.herd_instinct` | Hold it and right-click an animal to read its condition. |
| Witness Imprint | `social.witness_imprint` | Tells you who shares your chunk. |
| Redstone Sympathy | `engineering.redstone_sympathy` | Hold it and right-click a redstone part to read its state. |
| Sense | `perception.sense` | Every sense, such as Wheat Sense, and everything else evolution builds: denying it turns all of that off. A sense that uses another ability, such as Campfire Kindle Reflex, needs that ability's permission for it as well. |
| Feather Landing | `survival.feather_landing` | A hard fall hurts less. |
| Soft Wings | `mobility.soft_wings` | Flying into a wall hurts less. |
| Hardy Skin | `survival.hardy_skin` | Cactus, berry bushes, hot floors and frost do not hurt you. |
| Deep Breath | `survival.deep_breath` | When you start to drown, you get one more breath. |
| Quench | `survival.quench` | Fire on you goes out once you are out of the flames. |
| Second Wind | `survival.second_wind` | A blow that leaves you weak lets you run faster for a moment. |
| Smoke Veil | `stealth.smoke_veil` | A blow that leaves you weak makes the creatures hunting you lose sight of you. |
| Clean Blood | `survival.clean_blood` | Now and then you shake off poison, wither and other afflictions as they set in. |
| Shield Shove | `combat.shield_shove` | Whoever strikes your raised shield is thrown back. |
| Returned Fire | `combat.returned_fire` | A shot your raised shield stops flies back the way it came. |
| Marking Strike | `combat.marking_strike` | A creature you strike glows through walls for a while. |
| Staggering Blow | `combat.staggering_blow` | Your first blow slows a creature that was not after you. |
| Grapple Strike | `combat.grapple_strike` | Strike while sneaking to pull a creature toward you. |
| Guardian Strike | `support.guardian_strike` | Strike a creature that is after another player and all that hunt them turn on you. |
| Reaper's Reach | `gathering.reapers_reach` | What you slay from afar drops its loot at your feet. |
| Arrow Recall | `precision.arrow_recall` | An arrow that hits nothing but a block comes back to you. |
| Magnet Hands | `gathering.magnet_hands` | What a block drops when you break it comes to you. |
| Smelter's Touch | `engineering.smelters_touch` | Raw iron, gold and copper drop smelted. |
| Sapling Promise | `survival.sapling_promise` | Fell the foot of a tree and one of your saplings is planted in its place. |
| Shared Meal | `social.shared_meal` | When you eat, a hungry player beside you is fed as well. |
| Nursery | `survival.nursery` | Animals you breed grow up sooner. |
| Shepherd's Call | `social.shepherds_call` | Hold it and right-click a farm animal to call the others of its kind to you. |
| Soothing Hand | `social.soothing_hand` | Hold it and right-click an angry wolf, bee or zombified piglin to calm it. |
| Mender's Touch | `support.menders_touch` | Hold it and right-click a hurt player or your own pet to give them some of your health. |
| Open Hand | `social.open_hand` | Hold it, sneak and right-click a player to hand them one of what your other hand holds. |
| Pack Order | `social.pack_order` | Hold it and tell one of your pets to sit or stand: your others nearby do the same. |
| Kindle | `survival.kindle` | Hold it and right-click an unlit campfire or candle to light it. |
| Nurture | `survival.nurture` | Hold it, sneak and right-click a growing crop: it grows one stage and you grow a little hungrier. |
| Twin Doors | `engineering.twin_doors` | Hold it and open or close one wing of a double door: the other wing follows. |
| Town Crier | `social.town_crier` | Hold it and ring a bell: players nearby are told who rang it and where. |
| Stoke | `engineering.stoke` | Hold it and right-click a burning furnace to hurry what is cooking. |
| Glide Burst | `mobility.glide_burst` | Sneak while gliding to be thrown forward. |
| Slide | `mobility.slide` | Sneak while sprinting to slide forward. |
| Ground Slam | `mobility.ground_slam` | Sneak while falling three blocks or more to dive: the landing spares you and tosses up what is near. |
| Wall Kick | `mobility.wall_kick` | Sneak in the air beside a wall to kick off it, away and up. |
| Night Eyes | `sensing.night_eyes` | Sneak in the dark to see for a while. |
| Light Step | `survival.light_step` | You do not trample farmland. |
| Averted Gaze | `stealth.averted_gaze` | Endermen do not mind you looking at them. |
| Unhaunted | `survival.unhaunted` | Phantoms leave you alone. |
| Hive Friend | `social.hive_friend` | Bees do not turn on you for being near their hive. |
| Companion's Pace | `support.companions_pace` | Players who come near you walk faster for a while. |
| Sure Step | `mobility.sure_step` | Walk up full blocks without jumping while it is equipped. |
| Tide Runner | `mobility.tide_runner` | Move faster through water while it is equipped. |
| Long Reach | `engineering.long_reach` | Reach blocks one block farther away while it is equipped. |
| Soft Tread | `stealth.soft_tread` | Sneak faster while it is equipped. |
| Deep Lungs | `survival.deep_lungs` | Hold your breath longer while it is equipped. |
| Diver's Pick | `gathering.divers_pick` | Mine faster under water while it is equipped. |
| Mire Walker | `mobility.mire_walker` | Soul sand, honey and other clinging ground slow you less while it is equipped. |

None of them adds armor or damage. An ability counts as used only when it changed something or the holder acted on what it told.

## Acts of evolved abilities

Abilities that lines of artifacts build themselves are put together from these 54 acts. Denying `obtuseloot.verb.<name>` takes
an act away from a player in every ability that uses it: that part then does nothing and costs nothing.

| Name | What it does |
| --- | --- |
| `push` | Throw the holder up, ahead, toward or away from something, or over it |
| `toss` | Throw a creature or the holder's shot up, away or toward the holder |
| `hold` | Hold the holder, a creature or a shot still in the air |
| `view` | Look out from elsewhere for a while |
| `size` | Make somebody smaller or larger |
| `put` | Take the holder to where something is |
| `swap` | Swap places with a creature |
| `show` | Show particles |
| `sound` | Play a sound |
| `give` | Give a status effect |
| `carry` | Lift a creature onto the holder's shoulders |
| `ride` | Ride a creature where the holder looks |
| `tether` | Keep a creature within some blocks of the holder |
| `lure` | Leave a likeness that draws creatures away |
| `recall` | Go back to where the holder stood seconds ago |
| `guide` | Bend a shot toward where the holder looks |
| `gather` | Draw loose things in |
| `lantern` | Keep a light about the holder |
| `strew` | Show flowers on the ground for a few seconds |
| `follow` | Send the holder's eyes along with a shot or a creature |
| `sky` | Another time of day, for the holder's eyes alone |
| `hitch` | Ride along on one's own shot |
| `mimic` | Take after a creature for a while |
| `tune` | Play a tune that runs in the family |
| `soar` | Glide without wings |
| `bounce` | Be thrown back up unhurt by hard landings |
| `flare` | A harmless firework burst in the family's colours |
| `weight` | Be lighter or heavier |
| `slide` | Make the ground slick as ice under somebody |
| `reach` | Reach blocks farther off |
| `tint` | Redden the edges of the holder's sight |
| `beacon` | Put something on the holder's locator bar |
| `window` | See through the walls before one or behind something found |
| `stride` | Walk up higher ledges |
| `hush` | Keep sculk and wardens from hearing the holder |
| `bench` | Open a workbench or the like anywhere |
| `vantage` | Set the view from behind further back |
| `gauge` | Show a creature's health as a bar |
| `douse` | Put out fires near by |
| `soak` | Water farmland |
| `dye` | Dye a sheep or a pet's collar |
| `camp` | Wake where the camp was made after a death |
| `peal` | Ring the bells near by |
| `rest` | Take one to three sleepless nights off the holder |
| `perch` | Sit down where one stands |
| `keep` | Keep a young creature young, or let it grow again |
| `stash` | Open one's ender chest anywhere |
| `trail` | Mark the way one came, for one's own eyes |
| `court` | Put an animal, or it and another, in the mood to breed |
| `skiff` | A boat under whoever swims |
| `pose` | Have armor stands strike the item's pose |
| `ghost` | A ghost that walks one's last steps, for one's own eyes |
| `model` | Show the land around as a small model |
| `ruins` | Show lost blocks where they stood |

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
| `debug protection` | Show which claim plugins are asked directly and what was excused for an anticheat: [guide](docs/protection.md) |
| `debug save`, `debug reload` | Save a player; the same as `/ol reload` |
| `debug rep`, `seed`, `archetype set`, `path set`, `instability clear`, `reset` | Change stored values |
| `debug evolve`, `drift`, `awaken`, `fuse` | Run one step of the engine |
| `debug simulate …` | Play through hits, kills, movement and other events without a fight |

## Placeholders

With PlaceholderAPI: `%obtuseloot_equipped_count%`, `%obtuseloot_integration_<plugin>%` and
`%obtuseloot_<slot>_<field>%`.

- Slots: `mainhand`, `offhand`, `head`, `chest`, `legs`, `feet`
- Fields: `present`, `name`, `rarity`, `traits`, `abilities`, `passives`, `ready`, `recovery`, `charges`, `awakened`, `converged`,
  `generation`, `reputation`, `evolution`, `lineage`, `seed`, `key`: [what each gives](docs/plugin-compatibility.md)
