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
| Returned Fire | `returned-fire` | share of its speed the shot goes back with, at most 1.5 | 1.0 | 80 | precise |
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
| Ground Slam | `ground-slam` | speed of the dive in blocks a tick, at most 2.5 and never above `motion.max-speed` | 1.5 | 100 | kinetic |
| Wall Kick | `wall-kick` | strength of the kick: 0.3 of it off the wall and 0.4 of it up, each at most 0.9 blocks a tick | 1.5 | 60 | kinetic |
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

## More verbs and abilities (2026-12-25)

Nine more plain acts for evolved abilities. What they set going is kept in `Bonds`, which begins and ends with `Stage`:
it is not restarted by `/ol reload`, and everything it keeps up ends by itself, when the holder leaves, dies or changes
worlds, and when the plugin stops. Each has a starting ability with a name of its own. The name stays for as long as the
ability is exactly as it was made; once a line has changed any part of it, it is named after what it does like the rest.

**carry** (Shepherd's Shoulders, tools, on a click at a creature). The creature rides on the holder's shoulders for 5 to
60 seconds and is then set down on their right, or where they stand if there is no room. It is set down early when the
holder sneaks, is hurt, dies, leaves or changes worlds. Asks *tend* before lifting, and again once a second whenever the
holder has moved on to another block: where the creature may not be tended it is set down. Not another player, not a
boss, nothing wider than one block or taller than two. Known limit: the game does not save a passenger on its own, so a
server that stops without warning while a creature is carried, after its chunk was saved in that time, loses the
creature. An orderly stop sets it down first.

**ride** (Borrowed Legs, spears, on a click at a creature). The holder mounts the creature for 5 to 60 seconds. Four
times a second it is sent, by its own way of walking, to a point six blocks along the holder's gaze. Sneaking gets the
holder off as it does from any mount; the time running out, death, leaving and another world do too. Asks *tend*. Mobs
only: no other player, no boss. Known limits: a saddled horse goes by the rider's keys as it always does; a creature
that wants to attack its rider can; and after a server that stopped without warning the holder is still mounted, as
they would be on a horse, and gets off by sneaking.

**tether** (Drover's Line, anything held, on a click at a creature). For 3 to 30 seconds a line of particles joins the
holder and the creature, and whenever it is farther off than 3 to 10 blocks it is given a small speed toward the holder,
four times a second. Asks *tend* for an animal and *harm* for anything else, and nobody after a blow. Never another
player. The line ends when its time is up, when either is gone, or when the creature is 24 blocks past the line's
length. One line to a holder.

**lure** (Shed Skin, armour and shields, when hurt with health below 8). A likeness of the holder, the one `view` leaves
behind, stands where they stood (or at the place aimed at) for 2 to 20 seconds. Every creature within 16 blocks that is
after the holder is set after the likeness instead, at once and again every half second; each is asked about once
(*harm*), and one the holder may not turn stays after them. A creature looks for the nearest player at moments of its
own, and one that was drawn could find the holder that way and be after them for a few ticks until the next half
second (seen once in a whole server run, 2026-12-27); now such a finding is itself turned to the likeness for as long
as it stands. What strikes the likeness does no harm to anybody. It is put
only where the holder may build (*build* is asked for the place) and never on a pressure plate or a tripwire, because
what it stands on feels it. It goes with a puff. It is not saved, so a stopped server leaves none. Seen on a server (N7-4b, N7-4c): a zombie stayed after the
likeness for the three seconds it was watched, and one made to find the holder again was after the likeness still.
Not checked: kinds of creature other than a zombie.

**recall** (Second Thoughts, boots and leggings, when hurt with health below 6). Takes the holder back to where they
stood 3 to 15 seconds ago, by the same teleport `put` uses, with a trail between the two places. Asks *enter* for the
place, and does nothing where they would not fit now. Where a player stood is noted once a second, sixteen places at
most, only for players who have an ability with this act on, and forgotten on leaving, on death, in another world and
after each use. So it cannot be used again, or right after putting the item on, before that many seconds have passed.

**guide** (Falconer's Arrow, whatever shoots, on shooting). For 1 to 5 seconds the shot turns toward a point 48 blocks
along the holder's gaze, by at most 2 to 10 degrees a tick and at the speed it has, leaving a trail. It ends when the
time is up or the shot has landed. Nobody is asked: the shot is the holder's, and what it hits is hit as by any shot.

**gather** (Gravity Well, whatever shoots, where a shot lands). For 2 to 10 seconds loose items and experience orbs
within 2 to 8 blocks drift to the place, at most 64 at a time. Asks *use* for the place before it begins and *build* for each
block a thing lies in before that thing is moved: it reaches through walls, so what lies where the holder may not
build stays, and a harvest or dropped belongings cannot be drawn out of somebody else's claim from its edge. Nothing is
picked up: the holder still has to walk there, and the game's own rules for picking up apply.

**lantern** (Lantern Bearer, helmets, while worn; or for 10 to 120 seconds). A block of light of level 7 to 15 is shown
at the holder's head, to them and to players within 32 blocks, whenever that block is air, and what is really there is
shown again as they move on. Nothing in the world changes, so nobody is asked, no creature spawns differently and a
stopped server has nothing to undo. Kept while worn it begins when the item goes on and ends when it comes off. Not
checked without a player's game: that the light is drawn, and how it looks while running.

**strew** (Bloomwalk, boots, while walking about). Only for show, so it costs nothing: one of eight small plants is
shown on soil within two blocks of the place for three seconds, to players within 32 blocks, and then what is really
there is shown again. Nothing is planted. At most four patches to a holder at a time.

Two more hand-made abilities came with them:

**Returned Fire** (`combat.returned_fire`, when a blow is blocked). An arrow or a trident that the holder's raised shield
stops is sent back the way it came, one tick after the game has turned it about, as fast as it came (the gene decides
the share, at most one and a half times), with a ring of sparks and the sound of the shield. Nobody is asked: whoever
shot struck first, the shot is still theirs, and what it hits on its way back is hit as by any shot, with every guard
the game and other plugins have for that. Checked by unit tests only: that the shot is still there a tick after the
shield stopped it, and that it flies back rather than drops, has to be seen on a server.

**Ground Slam** (`mobility.ground_slam`, on sneaking). Sneaking while falling from three blocks or more sends the holder
straight down, by one speed set once through `Thrown` like every other throw, with a ring of cloud. The landing that
follows does not hurt them, however far they fell. When they stand again, every creature within three blocks is tossed
up a little, with a ring of dust and a thud. Each creature is asked about by itself (*harm*, so another player only
where fights are allowed), and one the holder may not harm stays where it is. The dive itself asks nobody and is what
the recovery is paid for. One who does not land within ten seconds, in water or in the void, slams nothing. Not while
gliding, flying, swimming or riding. Checked by unit tests only: when the player's game reports that they stand again
is the game's own word, and has to be seen on a server together with an anticheat.

**Wall Kick** (`mobility.wall_kick`, on sneaking; added 2026-12-26). Sneaking in the air within 0.45 of a block of a
wall, at the height of the feet or the body, kicks the holder off it: level away from the wall (from a corner, away
from both), and up, by one speed set once through `Thrown` like every other throw, with a puff of cloud and the sound
of a step on stone. The fall so far is forgotten, so a kick late in a long drop saves the holder from it. Nobody is
asked: it moves only the holder and changes nothing. Not on the ground, gliding, flying, swimming or riding. Whether
the holder is in the air is what their own game says, as for every jump. Three seconds of recovery keep it from being
a ladder.

**A shot belongs to what loosed it** (2026-12-26). When a shot is loosed the plugin notes what its shooter had in
each place, and the shot's highest point, its landing and its hit are answered only by an item that was there then and
is there still. Before this a landing was answered by whatever the shooter held at that moment: seen on a server, an
arrow from one bow, landing after its shooter had taken up another, set off the other bow's landing ability at a place
nobody aimed it and left it recovering when its own arrow came down. A shot from before the plugin was watching (a
restart with arrows in the air) is answered by what is held, as before.

**A thrown trident is its own shot** (2026-12-27). It has left the hand by the time it reaches its highest point,
lands or strikes, and it is still the thing that does so. So the trident itself answers for those from where it
flies, though it is in no hand: what it does to its target is done there, what it does to its holder is done to the
thrower, and the recovery and whatever else it remembers are on it when it is picked up again. Before this nothing a
trident carried for its flight could ever answer, though a trident could be born with such an ability and its text
promised it. Only the item the shot is made of answers so; an arrow is not its bow. Seen on a server (R10-1 to R10-3
in the release-readiness kit): a trident's landing gathered what lay about, one hung at its highest point, one
tossed up the cow it struck, and the one picked up again was the same item with the recovery it had.

**A click the game used is the game's** (2026-12-26). A right-click on a creature that opened a window (a trade, a
mount's packs, a chest in a boat) or put the player on the creature's back asks nothing of the item in hand. Seen on a
server before this: a trade with a wandering trader, made with a line in hand, opened the trade and tied the trader,
which was then dragged after the holder. Decided by me as what a click means; the owner's to overturn.

## Eyes that go along, a sky of one's own, and how the holder stands (2026-12-27)

Two more plain acts and one more thing an ability can read about its holder.

**follow** (Hawk's Eye, whatever shoots, on a shot loosed while sneaking; any item, on a click at a creature). The
holder's eyes go with a shot of their own or with a creature they met, for 2 to 20 seconds at most, and then glide back
into their body. With a shot they fly a block and a half behind it and a little above, looking the way it flies; with
a creature they look over its shoulder, where it looks. It is `view` with eyes that move: the holder looks on as a
spectator through something only they see, a likeness stands where their body was, and sneaking ends it. It is over
early, after three quarters of a second where the thing came to rest, when the shot lands or is gone, when the creature
dies, or when either is farther from the body than a view may be (96 blocks). Never another player's eyes. Nothing is
done to what is followed, so nobody is asked. Seen on a server (R11-1, R11-2): the eyes were within 8 blocks of the
flying arrow in 50 readings of 50, 68 blocks up at its highest, and the holder was back where they stood about seven
seconds after loosing; over a cow's shoulder they were at its head and the cow was unhurt; a click at the other player did
nothing. Not seen: how any of it looks in a player's own game.

**sky** (Noonday Helm, helmets, while worn at night; or for 10 to 120 seconds). The holder alone is shown the sky as at
noon, dusk, midnight or dawn. The sun does not jump: it slides there the short way round, half a day in a second, and
slides back to where the world has it before the sky is the world's own again. Only shown: the world's time is what it
was, for everybody else and for everything that grows, sleeps, burns or spawns by it, so nobody is asked. Of two worn
items that want a sky, the one put on last has its way; a sky that runs out goes before what is worn. A sky that some
other plugin already shows the player (a personal time) is theirs to keep: nothing is asked for while it stands, and
what an item keeps up waits. It ends in another world, on death and on leaving. Seen on a server (R11-3, R11-4): the
wearer's game was told the clock hour by hour from midnight to noon in steps of 600 while the other player's game went
on hearing the world's time, and back again when the helmet came off; one asked for by sneaking ran out after its ten
seconds.

**stance** (a reading of the holder, beside health, food, weather, time, light, biome and height). How they hold
themselves: gliding, swimming, sneaking, sprinting or standing, the first that applies. With it an ability can be one
its holder asks for by how they stand: Hawk's Eye sends the eyes along only with a shot loosed crouching. Evolution
finds conditions on it as on the others.

**A sneak held from before does not end a view** (2026-12-27). A spectator leaves what they look through by sneaking,
and the game asks on every tick whether the key is down. So a view that began while the holder was crouching ended
before it could be seen (control R11-5 on the jar from before: back in their body at once). Now the sneak they were
holding is not taken for a wish to leave: letting go and sneaking again is.

**A trident that comes back waits for its owner's eyes** (2026-12-27). The game drops a thrown trident where it is, as
an item, the moment it wants to come back and finds its owner looking on as a spectator (read in the server's own
code, and seen: control R11-6 on the jar from before, the trident lay where it landed and never came back). Since a
thrown trident answers for its own landing, an ability could do exactly that to its own item. Now, while its owner's
eyes are away, a trident they threw flies, strikes and lies as one without the enchantment would, and comes back when
they do. A view does not begin while one is already flying back, and ends at once should one that waits fall out of
the world. What is changed is the thrown trident alone, never the item; the game reads it from the item again whenever
the trident is loaded, so a stopped server leaves nothing changed. Seen on a server (R11-6): it stayed in the ground
while its owner looked on and was in the hand again within half a second of their return.

## A ride on one's own shot, a creature's nature, and a tune that runs in the family (2026-12-27)

Three more plain acts.

**hitch** (Parting Shot, whatever shoots, on a shot loosed with less than 8 health). The holder goes along with a shot
of their own, sitting on it, for 2 to 20 seconds at most or until it lands. They are set down where their body last
fitted, a moment before the shot struck; sneaking gets them off sooner, and whoever was crouching already when they
loosed lets go and sneaks again to do so, as with a view. The fall that follows a ride never hurts, and the shot they
rode never strikes them: on the first runs a rider who got off in mid-air was hit by their own arrow at once (R12-2,
3 damage), which is how that was found. A rocket from a crossbow is a shot as well and carries its holder straight and
fast; the burst of one that carries a star hurts everybody near it but them (R12-6; on the jar from before it cost
the rider 5.65 health, and Parting Shot answers a shot loosed with less than 8). A hook on a line is no ride. It
costs 200, and 20 for each second. Guards are asked as for a pearl: about the shot's place when it is joined from
farther than 4 blocks off and every half second along the way, and wherever the ride ends the holder arrives there as
by a thrown pearl; where a pearl would not have been let in they are back where they got on. Seen on a server (R12-1,
R12-2, G9): on an arrow loosed almost straight up the holder was some 65 blocks above the lane at the highest, in
survival throughout, and came down more than 30 blocks along with full health at every reading; getting off more than
60 blocks up cost nothing either; a ride into another player's GriefPrevention claim ended where it began. Not seen: how a ride looks and feels
in a player's own game, and whether that game's own fall after it is spared as the test client's reported fall was.

**mimic** (Borrowed Nature, any item, on a click at a creature). The holder takes after the creature for 5 to 60
seconds: one effect that is the creature's nature. A dolphin lends its grace; fish, squid, turtles, axolotls,
guardians, the drowned, tadpoles and nautiluses their breath under water; a glow squid its glow; bats, cats, foxes and
spiders their eyes in the dark; hens, parrots, bees, allays and phantoms their slow fall; rabbits, frogs, goats and
slimes their leap; horses, wolves and ocelots their speed; striders, blazes and magma cubes their ease in fire; a
shulker its lift. Every other creature lends nothing, and then nothing is spent. The table holds only what moves a
body, lets it see or breathe, or shows it; nothing that makes a blow harder, softer or quicker (so no haste, which
also quickens the arm), and never anything from a player. Nothing is done to the creature, so nobody is asked. Seen on a server (R12-3): a hen lent slow falling and was
left with its health and no effect, the other player got nothing; a cow and the other player lent nothing and the item
did not rest.

**tune** (Family Air, any item, on a kill). Five notes of the item's own, a note every four ticks, in one of nine
voices of the game's note block, for whoever is near and can see the holder, with a note rising where each is played.
The five notes are five dials over a ten-note scale without half steps, so whatever a birth does to a tune it stays
one: an heir sounds like its parent with one note moved a step or two, or in another voice. It costs nothing and does nothing else.
It is the one act whose whole point is that kin can be told by ear. Seen on a server (R12-4, R12-5): both players'
games were told the same five pitches in order in one voice, 800 ms from first to last, and another item played
another tune in another voice. Not seen: how it sounds.

**A refused blink hands out no pearl** (2026-12-27). `put`, `swap` and now the end of a ride arrive "as a pearl would",
so that ground closed to pearls is closed to them. GriefPrevention, when it refuses a pearl, puts one into the player's
inventory to give back the one thrown (read in its own code, and seen: control G8 on the jar from before, one pearl in
hand after one refused blink). None was thrown, so each refusal was a free ender pearl. Now a pearl that appears
during a refused arrival is taken again. Seen on a server (G8): no pearl, and the holder where they stood.

## A glide without wings, landings that throw back up, and a burst in the family's colours (2026-12-27)

Three more plain acts. What the first two set going is kept by a class of its own (`Aloft`), which is tested without a
server, as `Bonds` is.

**soar** (Open Arms, a chestplate, on crouching). The holder glides as on wings they do not have, for 2 to 20 seconds
and no longer than to the ground. It begins in the air, or at a jump; standing on the ground there is nothing to glide
from, and then nothing is spent. Nor does it begin in water, in lava or on a ladder, where the game glides nobody, and
a glide that reaches one of them is over. The glide is the game's own: the server folds the glide of whoever has no
wings every tick and asks first, and for as long as the item has it the answer is no. So whatever the game does for a
player on wings is the game's to do here too: how they steer, what a rocket in the hand does, and what a wall at speed
or a hard landing costs. None of that was tried. When the time is up in the air the holder is let go of, and that fall
does not hurt, also when something throws them a little on the way down. Whoever glides already, on wings or
otherwise, rides, swims, flies, sleeps or is a spectator cannot begin one, nor can whoever hangs in the air, rides a
shot or looks from elsewhere on an item's account; and whoever glides by an item is not hung in the air by another
(`hold`) at the same crouch. It costs 200, and 20 for each second. Nobody is asked: the holder moves themselves, and
whoever guards a place stops a glider at its edge as they stop anybody walking. It is marked for an anticheat three
seconds ahead, again every second while it lasts and once more when it ends, so a glide that ends early is not marked
for its whole dial. Whoever leaves the server in the air on a glide's account, gliding or let go of and not yet down,
would come back into a fall nothing spares: they take the game's slow fall with them for a minute, which runs out by
itself, and so does whoever is up there when the plugin stops. Seen on a server (R13-1 to R13-3, R13-12, R13-14,
R13-15): crouching on the ground did nothing and cost nothing; twelve blocks up, a player without wings was gliding at
every reading for the four seconds on the dial and no longer (over 4.1 seconds after the crouch), and the fall of
twelve blocks from there cost nothing; a glide that reached the ground was over there; an item that glides at a jump
did; boots that hang their holder in the air at the same crouch did not end the glide and were not spent; a holder who
left the server twelve blocks up in a glide was back there with slow falling and came down unhurt, where on the jar
from before the same return cost 9 health. Not seen: how it steers and feels in a player's own game (the test client
has no body and stays where it is), and a glide refused in water or on a ladder (unit tests only).

**bounce** (Springheel, boots, on a jump). The holder's next 1 to 5 landings that would hurt throw them back up
instead, by six tenths of the fall and never more than 12 blocks, within a minute; then the spring is gone. The last
throw comes down unhurt as well, since nothing would catch that fall. Whoever crouches as they land means to stay
down, as on a block of slime, and does, unhurt; the spring is then spent whole. A fall that was spared already (the
one after a throw, a dive, a ride or a glide let go of) is no hard landing and spends nothing. The spring answers
before any ward does, so a ward that only lessens a fall is not spent on a landing the spring takes whole. A spring
that is there and no emptier has nothing to gain, and then nothing is spent. It costs 100, and 40 for each landing.
Nothing but the holder is touched, so nobody is asked. Each throw is one speed set once, as every throw here is.
A throw off the ground looks like a jump to the server a moment later; no ability answers that as a jump any more,
for this throw or any other of the plugin's (within eight ticks of the throw), so a spring that winds at a jump does
not wind itself again at each bounce. Seen on a server (R13-4, R13-5, R13-13): with no item a fall of eight blocks
cost 5 health; with a spring of two it cost nothing and set a speed of 0.89 blocks a tick straight up (what carries a
body 4.8 blocks), the next fall, of six, set 0.76 (3.6 blocks) and a fall of five blocks after that cost nothing, and
a third fall of eight cost 5 again; a holder who crouched was not thrown and not hurt, and their next fall cost 5; a
jump with the spring full took no charge. Not seen: whether a player's own game follows the throw as the test client
was made to, and that a bounce is not taken for a jump (the test client makes no move the server could take for one).

**flare** (Signal Arrow, whatever shoots, where a shot comes down). One of the game's fireworks bursts above the
holder or where the thing is: five shapes, sixteen colours for the burst and sixteen for what it fades to, plain,
with a trail, twinkling or both. Shape and colours are dials, so kin burst alike and an heir differs by one of them.
It is for show only and costs nothing. The server never bursts it. A server's burst hurts whatever is alive within
five blocks, breaks an armour stand, wakes sleepers before anybody is asked, is heard by sculk, and a firework that
begins inside a block strikes it as a shot does; a first version refused the hurt and still did the rest, which a
review found. Now the firework is made, shown to whoever may know the holder is there, told to burst in their games
and taken away, all within one tick: it does not fly, strikes nothing, makes no sound of launching, and nothing on
the server knows there was a burst. A spot inside a block goes up to three blocks higher for room. Nobody learns of a
hidden player from it. No oftener than every two seconds for one holder. Seen on a server (R13-6 to R13-11): one
star, red fading to yellow with a trail, over the holder, there for no tick and never burst by the server; both
players' games were told of the firework and then to burst it; the holder, another player three blocks off, a cow and
an armour stand two blocks off were left as they were; another item burst as a lime creeper face; a bow's burst
appeared where its arrow struck; an invisible holder's burst reached their own game only. Not seen: how it looks and
sounds, and that a player's own game shows a burst for a firework it was told of and told to burst in the same
moment (the game's code reads as if it does; no graphical client was used).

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
