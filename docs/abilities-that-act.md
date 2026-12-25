# Abilities that act

The owner requires at least 50 base abilities that work on a server, none of them a plain bonus to armor or damage
(`skills/obtuseloot/references/decisions.md`, 2026-12-23). Before that day 10 worked. These 45 were added. What each does for
a player is in `commands and permissions.md`; this page is for whoever changes or tunes them.

## How they are built

- One registration in `AbilityRegistry.deeds` owns an ability's id, name, player text, input, effect and default numbers.
  Removing the registration removes the ability.
- The effects are in `obtuseloot.abilities.effects`: `Wards` (what happens to the holder), `Strikes` (blows and kills),
  `Harvests` (breaking, eating, breeding), `Gestures` (right-clicks on creatures and blocks), `Moves` (sneaking, treading,
  being noticed) and `AttributeBonus` (worn).
- `ReactionAbilityListener` hands ten game events to them at once, because some change the event: `ON_HURT`, `ON_NOTICED`,
  `ON_STRIKE`, `ON_SLAY`, `ON_BLOCK_BREAK`, `ON_PROJECTILE_LAND`, `ON_EAT`, `ON_BREED`, `ON_SNEAK`, `ON_TREAD`. Right-clicks
  arrive one tick after the click through `NonCombatAbilityListener`, as before.
- An ability acts only when there is something to do and counts as used only then. One that finds nothing to do costs no
  recovery.
- An ability whose recovery is 0 neither makes the item's other abilities wait nor waits for them. All others share the
  item's one recovery, as the owner chose.
- Changes to blocks ask other plugins first: Kindle, Nurture and Sapling Promise as a block placed by the player, Kindle also
  as an ignition and Nurture as bone meal.
- Nothing is written into another player's inventory, and an artifact never changes hands. Drops are moved, not remade, so
  the game's pickup and the plugin's own handling of monster gear still apply.
- Nobody learns of a hidden player (spectator, invisible, vanished) through Companion's Pace, Town Crier or Shared Meal.

## What evolution may build from them

"At least 50 possible base abilities with more through emergent open ended evolution" (owner). A sense, the one kind of
ability that mutation rewrites, could until now only tell its holder of things. Now a part of a sense may also **do** what
a base ability does. Players read such an ability as, for example, "Campfire Kindle Reflex", with the line "Hold it and
right-click a block: the nearest campfire with not lit within 6 blocks of you (where it is, uses Kindle on it if it can)."

- Seven abilities lend what they do (`Lendable`), each with a reach (`Sense.Reach`):
  - **to the holder:** Night Eyes. This is the only kind an item does by itself, for example while its holder travels.
  - **to the creature that was clicked:** Shepherd's Call, Soothing Hand, Mender's Touch. Only a sense that answers a
    right-click on a creature can carry one.
  - **to a block the sense finds when its holder clicks something:** Kindle, Nurture, Stoke. The block must be in a loaded
    chunk and in the holder's sight. A mark, the remembered place and what is found from them are nothing one can do
    something to.
  The others either answer one moment of the game (a fall, a blow, a kill), which a sense has no part in, or are worn.
- **By itself an item does nothing to the world.** Whatever changes a block or a creature needs the holder's click. Other
  plugins are asked as for the base ability: the click itself for what was clicked, and for any other block a block placed
  by the player (Kindle also an ignition, Nurture also bone meal). So nothing is asked of a protection plugin, and nobody
  is told "you can't build here", while a holder merely walks past.
- **A line only learns what its parents can do.** Mutation offers an act only from the abilities the parent item carried
  (`AbilityRegistry.skills`), and only at a place and for an input where it can happen. Nothing is added to a draw, no act
  is preferred, and whether such a part stays is up to who gets to be a parent.
- The same permission as the base ability (`obtuseloot.ability.<its id>`) is needed. A catalog without the ability lends it
  no longer; the part then does nothing, costs nothing, reads "an ability this server no longer has" and is dropped at the
  next birth.
- The line says "if it can" because the base ability decides: Kindle does nothing to a cow or to a fire that burns.
- **A spectator's items do nothing at all:** they tell nothing, do nothing and earn nothing (`MeasuredUtilityEffect`).
- **One firing does one thing:** the first part that has something to do. Each act is weighed against the world as it is,
  and two at once could spend the same health or food twice.
- **Cost:** the base ability's recovery in ticks is added to the sense's, on the item's one shared recovery, whatever a
  part of a sense is set to cost. A sense that can act always waits for the shared recovery. A part that finds nothing to
  do costs nothing, like every other part.
- **Credit:** what the holder asked for with a click counts at once. What an item does to its
  holder by itself is told like anything else a sense tells and earns nothing by itself.
  Since 2026-12-25 the base abilities are counted the same way: one that answers a happening by itself (a blow, a
  harvest, a fall) earns nothing unless it names something its holder then goes on with. See "What counts, measured"
  in `docs/open-ended-evolution.md`.

## Settings

Each has `abilities.utility.<key>.base-output` and `.recovery-ticks` in `config.yml`; absent keys mean the defaults below.
Genes scale both together where the last column names one. An output of 0 turns a worn ability off.

| Ability | Key | Output means | Output | Recovery (ticks) | Gene |
| --- | --- | --- | --- | --- | --- |
| Feather Landing | `feather-landing` | points of fall damage taken off | 6 | 200 | kinetic |
| Soft Wings | `soft-wings` | points of crash damage taken off | 8 | 200 | kinetic |
| Hardy Skin | `hardy-skin` | points of cactus, bush, hot floor and frost damage taken off | 2 | 0 | survival |
| Deep Breath | `deep-breath` | points of drowning damage taken off; a third of the air returns | 4 | 600 | survival |
| Quench | `quench` | points of burning damage taken off; the fire goes out | 2 | 200 | survival |
| Second Wind | `second-wind` | seconds of speed | 5 | 400 | kinetic |
| Smoke Veil | `smoke-veil` | seconds in which creatures cannot find the holder again | 3 | 400 | chaos |
| Clean Blood | `clean-blood` | unused | 1 | 300 | stability |
| Shield Shove | `shield-shove` | strength of the shove | 1.5 | 60 | kinetic |
| Marking Strike | `marking-strike` | seconds of glowing | 8 | 100 | precision |
| Staggering Blow | `staggering-blow` | seconds of slowness | 3 | 100 | kinetic |
| Grapple Strike | `grapple-strike` | strength of the pull | 1.5 | 60 | kinetic |
| Guardian Strike | `guardian-strike` | reach in tens of blocks | 1 | 100 | resonance |
| Reaper's Reach | `reapers-reach` | unused | 1 | 0 | none |
| Arrow Recall | `arrow-recall` | reach in units of 8 blocks | 4 | 40 | precision |
| Magnet Hands | `magnet-hands` | unused | 1 | 0 | none |
| Smelter's Touch | `smelters-touch` | unused | 1 | 0 | precision |
| Sapling Promise | `sapling-promise` | unused | 1 | 20 | survival |
| Shared Meal | `shared-meal` | food points given | 2 | 100 | resonance |
| Nursery | `nursery` | tenths of the growing time taken off | 3 | 100 | survival |
| Shepherd's Call | `shepherds-call` | reach: 4 blocks plus 2 for each | 4 | 100 | resonance |
| Soothing Hand | `soothing-hand` | unused | 1 | 200 | resonance |
| Mender's Touch | `menders-touch` | most health points given | 4 | 100 | resonance |
| Open Hand | `open-hand` | unused | 1 | 20 | none |
| Pack Order | `pack-order` | reach: 8 blocks plus 2 for each | 2 | 40 | resonance |
| Kindle | `kindle` | unused | 1 | 60 | stability |
| Nurture | `nurture` | unused | 1 | 40 | survival |
| Twin Doors | `twin-doors` | unused | 1 | 0 | none |
| Town Crier | `town-crier` | reach in units of 8 blocks | 3 | 200 | resonance |
| Stoke | `stoke` | seconds of cooking skipped | 3 | 100 | stability |
| Glide Burst | `glide-burst` | unused | 1.5 | 100 | kinetic |
| Slide | `slide` | strength of the push | 1.5 | 60 | kinetic |
| Night Eyes | `night-eyes` | seconds of night vision | 45 | 200 | precision |
| Light Step | `light-step` | unused | 1 | 0 | none |
| Averted Gaze | `averted-gaze` | unused | 1 | 0 | none |
| Unhaunted | `unhaunted` | unused | 1 | 0 | none |
| Hive Friend | `hive-friend` | unused | 1 | 0 | none |
| Companion's Pace | `companions-pace` | seconds of speed for the others | 30 | 200 | resonance |
| Sure Step | `sure-step` | added step height in blocks | 0.5 | none | none |
| Tide Runner | `tide-runner` | added water movement efficiency | 0.33 | none | none |
| Long Reach | `long-reach` | added block reach in blocks | 1 | none | none |
| Soft Tread | `soft-tread` | added sneaking speed | 0.15 | none | none |
| Deep Lungs | `deep-lungs` | added oxygen bonus | 1 | none | none |
| Diver's Pick | `divers-pick` | added mining speed under water | 0.4 | none | none |
| Mire Walker | `mire-walker` | added movement efficiency | 0.5 | none | none |

## What was checked where

`server-tests/release-readiness` (D1 to D35) runs 41 of the 45 with two protocol players on Purpur 26.2. Arrow Recall,
Shield Shove, Averted Gaze and Hive Friend are covered by unit tests only (`DeedsTest`), because the test players cannot
yet shoot or raise a shield; the last two are the same code as Unhaunted. Clean Blood is the other way round: its unit
test would need the game's registry of effects, so only the server checks it.

## Known limits

- The seven worn abilities are plain additions to an attribute, like Fleetfoot. None touches armor or damage. Whether the
  owner's rule against plain bonuses covers them is the owner's call.
- A new ability is still drawn evenly from everything an item can use, so with 54 entries to draw from a sense, the one kind
  that evolution can rewrite, is drawn about one time in 54 instead of one in 10.
- Only seven abilities lend what they do. A sense cannot yet take over what answers a blow, a fall or a kill.
- A sense that uses a borrowed act on a block reaches as far as the sense finds things (up to 10 blocks for each step of
  its search, never by a mark), where the base ability needs the holder's own reach. It still needs sight of the block and
  leave to build there.
- A hidden player who is not a spectator (a vanish plugin) and uses an item on someone is named to them, as with the base
  ability: Mender's Touch tells the one it heals who did it.
- Hardy Skin answers every tick while its holder stands on a hot floor, because damage that was refused gives no moment of
  safety. Each answer is cheap, but it is twenty a second.
- Shepherd's Call needs no permission from whoever guards the animals. It does what wheat in the hand does.
- Shepherd's Call makes coming to the caller one of the animal's goals (`DeedServer.summon`) for as long as the farthest
  needs to walk there, about half a second a block and two seconds over, at most twelve seconds. One that has arrived
  stays and looks at the caller until then, and so do those that were beside the caller from the start. (Until
  2026-12-25 the call lasted three seconds whatever the distance, which is not enough from the far end of its reach, and
  an animal that had arrived strolled off at once. On the server kit that stopped another cow once: two animals that meet
  head-on in one line push against each other and neither gets by.) The goal ranks ahead of
  wandering and behind sitting, breeding and, for most animals, panic. A pet that sits is not called. Checked with cows
  only; animals whose behaviour the game does not build from goals (goats, camels, frogs) are given the same path every
  half second and were not tried. Before, it set a path and was meant to set it again every half second; a mistake in the
  plugin's tick delay made all of those happen at once, so in 4 of 8 runs of the whole server kit a cow that began to
  stroll on the way did not come. The delay is fixed as well.
