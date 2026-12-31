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
  Since 2026-12-31 that is also so for what it does to its holder on a click the game had a use of its own for (it fed a
  cow, opened a door), a leap over the cow included: that click asked for the cow to be fed. What is done to the clicked
  thing itself still counts at once (`Sense.Report.asked`), and so does what an ability made by hand does on its click.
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
loosed lets go and sneaks again to do so, as with a view. A shot that is landing takes nobody along (since 2026-12-29):
the game tells of a landing before the shot counts as landed, so until then a ride asked for at that moment was paid
for, begun and over within a tick (R22-1). The fall that follows a ride never hurts, and the shot they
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
a glide that reaches one of them is over. That is not the ground: whoever only passes through, as through a waterfall
high up, has the fall beyond it spared like any fall a glide lets go into. The glide is the game's own: the server
folds the glide of whoever has no wings every tick and asks first, and for as long as the item has it the answer is
no. So whatever the game does for a player on wings is the game's to do here too: how they steer, what a rocket in the
hand does, and what a wall at speed or a hard landing costs. None of that was tried. When the time is up in the air
the holder is let go of, and that fall does not hurt, also when something throws them a little on the way down, and
also when they look from elsewhere on the way down: a view puts them back into the fall it took them out of, spared as
it was. Whoever glides already, on wings or otherwise, rides, swims, flies, sleeps or is a spectator cannot begin one,
nor can whoever hangs in the air, rides a shot or looks from elsewhere on an item's account; and whoever glides by an
item is not hung in the air by another (`hold`) nor taken out of the glide to look from elsewhere (`view`, `follow`).
Nor is whoever stands on the ground hung in the air (since 2026-12-29): the game ends a flight on the ground at once,
so until then the act was paid for there and held nobody. It takes a jump, or being in the air already (R22-2).
Each of these is asked again at the moment it would begin, since an ability that does two things is weighed before
either has begun. It costs 200, and 20 for each second. Nobody is asked: the holder moves themselves, and whoever
guards a place stops a glider at its edge as they stop anybody walking. It is marked for an anticheat three seconds
ahead, again every second while it lasts and once more when it ends, so a glide that ends early is not marked for its
whole dial.

Whoever leaves the server in the air with a fall before them that was to be spared would come back into a fall
nothing spares: one who glides, one a glide let go of and who is not yet down, one thrown up by a spring that still
waits, and one thrown, ridden or let go of by anything else of the plugin's. So what was to be spared is written on
them as they go, as a number of blocks and how much longer, and so with whoever is up there when the plugin stops.
When they are back, or the plugin runs again, it is read, taken off them, and the fall is spared by the plugin itself
as it would have been: once, up to that many blocks, for the time it had left. The server keeps how far a player has fallen so far and gives it
back to them when they return, so the whole fall is counted, what lay behind them when they left and what lies below.
Leaving makes no fall harmless that staying would not have. A throw of two blocks spares a fall of a few; whoever is
carried over an edge by it has a longer fall before them than was ever spared, pays it if they stay, and pays it if
they leave. After a glide or with a spring that waits any fall is spared, and otherwise what the throw, ride or dive
spared. Nothing is measured and nothing is given to the player: no effect is on them when they are back, and one they
had, as of a potion, is as they left it. The spring itself is not kept; its last throw would have come down unhurt,
and so does this.

A spared fall ends at the landing, and it ends without one the first time they are seen down, standing on something
with no fall behind them, so what was kept for the return spares no later fall. Left alone it runs out after twenty seconds, counted only
while they move: every tick the server finds them exactly where they were, the end is put off by one. Two kinds of
player hang in the air without moving, and both have the fall still before them. One whose connection has gone silent
stays where the server last heard of them for about half a minute before it lets them go, and only then are they
written on. One who is back has to be shown the world again before their game begins to fall. So no new time is
given for coming back, and leaving and returning keeps no spared fall alive: what is written is the time that was
left. One who glides by an item or has a spring that waits is written on as if let go of at that moment, any fall for
twenty seconds. Nobody is written on who is down. The server's word that a player stands is not enough for that: it
also takes them for standing from a step it tries for them each tick, with a speed of its own that grows while their
game says nothing, so that in the last blocks of a fall, or hanging up to four blocks over a ledge, they read as
standing. So there must be no fall behind them as well, and the world is asked whether anything is under their feet. Water high up, as a waterfall, and whatever is climbed end nothing; whoever comes out of them in
the air has the fall still spared for the rest of its time, and whoever holds still on a ladder or sits in a boat at
rest keeps it for as long as they do. What is written stays on a player only if the plugin is switched off while the
server runs on and they join meanwhile; it is then read at their first join with the plugin running, and comes to
nothing unless they are in the air at that moment.

(This is the sixth way it was done. The first five handed the game's slow fall to whoever left. A first version gave
a full minute of it to anyone who left in a glide, a block off the ground included, which a second review found. The
second gave it to anyone with any spared fall, however short, over any drop, and left the fall so far in place for
whoever was within three blocks of the ground, who then paid all of it on return; a third review found both. The
third measured the way down along one line through the middle of the feet, so one who would land on a rim was
measured down the shaft beside it, and it left the rest of the slow fall on whoever had landed; a fourth review found
those. The fourth took the slow fall back in any water or on anything climbed, a waterfall high up included, after
which the rest of the fall was paid; it measured with the body of the size an item had given, which they do not come
back with; and it told its slow fall from others by how it was made, which the plugin's own kept and timed effects
share and a potion's takes on when it is joined with it. A fifth review found those. The fifth told it by how long it
had left and wrote down what it had replaced, and a sixth review found four more ways for that to go wrong beside
other effects: one that arrived during the way down was taken away with it, a hand-out another plugin refused was
written down all the same, and a second hand-out took the first for a potion. The game's effect is shared with
everybody who gives it, and every way of telling one's own part of it from the rest had a hole. The plugin spares
falls itself wherever a player stays; it now does the same for one who comes back, and touches no effect. As first
built, that gave a minute to whoever came back and wrote no time down, so leaving again and again kept a spared fall
alive; it let a spared fall run out after twenty seconds on a player whose dead connection the server had not yet
given up on, so nothing was written; and it asked only whether they stood. A seventh review found those. With no
fall behind them added, one whose game was silent a few blocks over a ledge still read as down after some seconds,
and lost what was spared; an eighth review found that.)

Seen on a server (R13-1 to R13-3, R13-12, R13-14 to R13-20, R13-24, R13-25, R13-28, R13-31 to R13-33, R13-35, R13-36, R13-38 to R13-40): crouching on the ground did nothing and cost nothing;
twelve blocks up, a player without wings was gliding at every reading for the four seconds on the dial and no longer
(over 4.1 seconds after the crouch), and the fall of twelve blocks from there cost nothing; a glide that reached the
ground was over there; an item that glides at a jump did; boots that hang their holder in the air at the same crouch
did not end the glide and were not spent; a glide that came down into one block of water eight blocks up was over
there and the fall beyond cost nothing, where on the build before it cost 3 health; a bow whose shot shows the view
from its highest point left a glider gliding and was not spent, where on the build before the glider became a
spectator and the glide was gone; a holder who left the server twelve blocks up in a glide was back there in the
air, not gliding and with no effect on them, and came down unhurt, where on the first build the same return cost 9
health; water put where they were did not end that; one who left two blocks up came down unhurt as well, and a fall
of eight blocks a second after that landing cost its 5 health, so what was kept had been spent; one who left at the
top of a spring's throw, eight blocks up, came back and down unhurt; one thrown two blocks up from twenty blocks above
the ground who left there paid the fall on return (17) as they would have had they stayed; one let go of by a glide
twelve blocks up who left two and a half blocks above the ground came back and landed unhurt (R13-24, R13-25); one
thrown six blocks up from the rim of a hole who left at the top came back and landed on the rim unhurt (R13-28); one
made three blocks tall by a worn item who left in a glide came back and down unhurt (R13-32); one with a potion's
slow fall of seven seconds left who left in a glide had it when they were back and after the landing, never changed
(R13-33); and one who came back twelve blocks up and did not begin to fall for 22 seconds still came down unhurt
(R13-36). On the build before, which handed out the slow fall, each of those returns had the effect on them, the
potion's was replaced for the way down, and the late return cost 9 health. One let go of by a glide twelve blocks up
who hung exactly there for 22 seconds and only then left came back and down unhurt, where on the build before that
cost 9 health; and one who drifted sideways there for 14 seconds, left, came back and drifted for 14 more paid the
fall (9), where on the build before it cost nothing (R13-38, R13-39). One let go of twelve blocks up whose game then
said nothing for six seconds, with a block three blocks under their feet, came down the twelve blocks unhurt once the
block was gone, where on the build before that cost 9 health (R13-40). Not seen: how it
steers and feels in a player's own game (the test client has no body and stays where it is); a glide refused in water
or on a ladder, and a view that begins during a spared fall (the first by unit tests only, the second not tested).

**bounce** (Springheel, boots, on a jump). The holder's next 1 to 5 landings that would hurt throw them back up
instead, by six tenths of the fall and never more than 12 blocks, within a minute; then the spring is gone. The last
throw comes down unhurt as well, since nothing would catch that fall. Whoever crouches as they land means to stay
down, as on a block of slime, and does, unhurt; the spring is then spent whole. A fall that was spared already (the
one after a throw, a dive, a ride or a glide let go of) is no hard landing and spends nothing, and neither is a fall
another plugin refuses, as a guard does where landings are not to hurt: the spring has the last word on a landing and
takes only what everybody else let through. A ward is not looked at for a landing a spring waits for, so one that
softens a fall is neither spent on it nor spoken of. The spring's minute does not run while its holder looks from
elsewhere (`view`, `follow`): they can land nowhere meanwhile and are put back into the fall they left. (The first build let the ward answer first; the second put the
spring ahead of everybody, which spent it where a guard would have refused the fall. A second review found that.) A
spring that is there and no emptier has nothing to gain, and then nothing is spent. It costs 100, and 40 for each
landing. Nothing but the holder is touched, so nobody is asked. Each throw is one speed set once, as every throw here
is.

A speed upward can look like a jump to the server. It takes for a jump whatever leaves the ground it last saw a player
on, and a player thrown up leaves the ground. Mostly it sees none: it moves the player by the speed itself in the tick
it sends it and has them in the air from then on. It sees one when the player's own game says it stands after that and
before it says it rose, which it may until the speed has reached it. So the first jump the server sees after a speed
with a way up in it was sent, for as long as a message takes there and back (four ticks and what the server has
measured of the connection, never more than two seconds), may be that speed and no jump: once, and no ability answers
it. A spring that winds at a jump does not wind itself again at each bounce. After that time the player is on their
way up and has landed nowhere, so a jump seen later is one they made after coming down, however soon after the
landing. This is counted from when a speed is sent and not from when it is set: a speed another plugin refuses is not
sent, and is asked about again every tick until one is let through.

It holds for every speed sent to a player, since all of them lift a player the same way: a throw of the plugin's, the
knock of a blow, the push of an explosion or of a mace brought down from a fall. Three of these do not go the usual way. For a blow dealt by a player the
server asks about the speed from before the blow and sends the one the blow left, and it keeps the struck player on
its own ground, so that their first step up is always seen as a jump. So after such a blow, if the speed asked about
is still the one the struck player had when the blow was asked about, what is on them counts, and if somebody changed
it, the changed one, which is what is sent then: a knock a plugin took the rise out of lifts nobody. Whether it was
changed is told by the player's own speed at the blow and not by what an earlier listener left of the question, so it
does not matter in what order plugins are asked; that speed is kept for every player struck in a tick, since a plugin
can strike others from inside a blow. An explosion's push is sent with the explosion and nobody is asked about a
speed; it counts when the push is made. A mace's smash sends two speeds the same way: whoever stands near what it
strikes is pushed away and upward, and its wielder is sent their own speed with a hair of a rise in it (0.01), by
which their game leaves the ground if it has come down by then. Both count when they are made. No other push by a
thing counts. Those that come with a hurt are asked about as a speed then; those that come with none are sent to
nobody's own game, as when a perched dragon's wings push whoever is near in every tick and the server tells only the
others. So a push counts only if whoever pushes brought a mace down in that same tick.

Within that time a jump of the player's own is still told by its first step. A jump always takes them the same way
up in its first tick (0.42 of a block, more with a jump boost, as the game works it out for them), and a speed takes
them as far as it is large. So a first step of exactly a jump's, after a speed that was plainly another, is a jump
and is answered: one who was hurt on the way up from a jump is sent what speed they had, a little of it still
upward, while their game is in the air and leaves no ground by it; on a slow connection they are down and jump again
within the time allowed. Honey halves a jump. Which block the game takes for the one a player stands on, where they
stand over two, is its own business; so where honey is among what is under them, a first step of either kind is a
jump's. Where the step tells nothing it is taken for the speed, once: after a speed as large as a jump, for a jump made pressed against the edge of a slab or a stair
(where the game steps up in place of the jump's own rise), and for one made right after a move too small for the
server to note (less than a sixteenth of a block). (The second build ignored any jump within eight ticks of any throw, which swallowed
a real jump right after a slide. The third took the first jump within two seconds of a throw off the ground for the
throw; since mostly no jump is seen for a throw, that swallowed the jump a player made after coming down, as a fourth
review found and a server test then showed. It also knew nothing of a throw in the air or of one refused, which a
third review found. The fourth looked only at the speed the server asks about, and so missed every blow dealt by a
player, and it took any jump in the time allowed for the speed; a fifth review found both. The fifth then counted
what was on the player even where another plugin had changed what is sent, and left honey out; a sixth found those.
The sixth told a changed speed by what the first listener saw of it, which another plugin asked earlier can have
changed already, and looked for honey only under the middle of the feet; a seventh found those. The seventh kept one
blow in mind at a time and knew nothing of a mace's smash; an eighth found those. The mace was first met by counting
every upward push by a thing, the dragon's among them, which no game is sent; a ninth found that.)

Seen on a server (R13-4, R13-5, R13-13, R13-19, R13-21 to R13-23, R13-26, R13-29, R13-30, R13-34, R13-37, R13-41 to R13-43): with no item a fall of eight blocks cost 5 health;
with a spring of two it cost nothing and set a speed of 0.89 blocks a tick straight up (what carries a body 4.8
blocks), the next fall, of six, set 0.76 (3.6 blocks) and a fall of five blocks after that cost nothing, and a third
fall of eight cost 5 again; a holder who crouched was not thrown and not hurt, and their next fall cost 5; a jump with
the spring full took no charge; with Feather Landing in the hand the spring took a fall of eight blocks, the ward said
nothing, and softened the next fall as fresh (7 to 1), where on the first build the ward spoke at the spring's
landing; with the test's own plugin refusing the player's falls the landing set no speed and the spring threw at full
strength at the next one, where on the build before it was spent on the refused fall; a holder whose game stood
still after a landing's throw, rose by it when it arrived, came down and jumped a second after the throw showed flames
for that jump, from an item that shows them at every jump, where on the build before that jump showed none (the
server had seen no jump for the throw and took this one for it); a holder whose game said it stood and then that it
rose, right after the second throw had reached it, showed none for that and did at the jump after; one thrown upward
half a block off the ground, whose game then said it had landed and left the ground again, showed none for that and
did at the jump after; one who stood and was struck by the other player, whose game then rose by the knock it was
sent (0.36), showed none for that and did at the jump after, where on the build before the knock showed them; one
thrown up and hurt on the way, whose game then said it stood and jumped at once, showed them for that jump, where on
the build before it showed none (R13-23, R13-26, R13-29, R13-30); one struck by a sprinting player while the test's
own plugin took the rise out of every speed sent to them was sent none upward and showed flames at the jump right
after, where on the build before that jump showed none; and the same throw, hurt and jump as before on honey, with
the halved first step, showed them, where on the build before it showed none (R13-34, R13-37); one who stood two
blocks from a cow the other player brought a mace down on was sent a speed of 0.62 upward, and their game, saying it
stood and then rose by that, showed no flames and did at the jump after; and one who brought a mace down themselves
was sent 0.01 upward, and their game, down by then and leaving the ground by that hair, showed none and did at the
jump after, where on the build before each of the two showed them (R13-41, R13-42); and one whom the test's own
plugin gave the server's push by a cow, 0.2 upward for six ticks as a perched dragon's wing does, was sent no speed,
and their jump meanwhile, with a first step of half a block, showed flames, where on the build before it showed none
(R13-43). Not seen: a real player's game after a throw, on a
good connection or a slow one (the test client has no body and was made to say what such a game would; how long a
slow connection is given is in unit tests only); the knock of a creature's blow and the push of an explosion; a
plugin that strikes a second player from inside a blow (nothing here does); a jump right after a slide, a spring kept
through a view, and a speed another plugin refuses (unit tests only).

**flare** (Signal Arrow, whatever shoots, where a shot comes down). One of the game's fireworks bursts above the
holder or where the thing is: five shapes, sixteen colours for the burst and sixteen for what it fades to, plain,
with a trail, twinkling or both. Shape and colours are dials, so kin burst alike and an heir differs by one of them.
It is for show only and costs nothing. The server never bursts it. A server's burst hurts whatever is alive within
five blocks, breaks an armour stand, wakes sleepers before anybody is asked, is heard by sculk, and a firework that
begins inside a block strikes it as a shot does; a first version refused the hurt and still did the rest, which a
review found. Now the firework is made, shown to whoever may know the holder is there, told to burst in their games
and taken away, all within one tick: it does not fly, strikes nothing, makes no sound of launching, and nothing on
the server knows there was a burst. A spot inside a block goes up to three blocks higher for room. Nobody learns of a
hidden player from it. The game shows a firework to nobody further from it than 64 blocks, measured level, unless a
server has set that otherwise; that goes for the holder too, so a shot that comes down further off bursts for whoever
is near it and not for them. No oftener than every two seconds for one holder, counted only when there is somebody to
show it to. Seen on a server (R13-6 to R13-11): one star, red fading to yellow with a trail, over the holder, there
for no tick and never burst by the server; both players' games were told of the firework and then to burst it; the
holder, another player three blocks off, a cow and an armour stand two blocks off were left as they were; another
item burst as a lime creeper face; a bow's burst appeared where its arrow struck; an invisible holder's burst reached
their own game only. Not seen: how it looks and sounds; that a player's own game shows a burst for a firework it was
told of and told to burst in the same moment (the game's code reads as if it does; no graphical client was used);
and the 64 blocks (read from the server's code, not tried).

## Another weight, slick ground, longer arms and sight that reddens (2026-12-27)

Four more plain acts. The first three change one of the game's own measures of a body, which the game keeps for every
creature and tells every game that sees it; nobody is moved by the plugin, and whoever is changed moves and clicks as
their own game expects. They are kept by a class of their own (`Measures`), tested without a server. A change does not
jump: it eases there and back in a little over half a second. It is over at once when its body dies, leaves or changes
world and when the plugin stops, and nothing of it is saved with a body. A death that another plugin calls off, as an
arena does, ends nothing: whoever lives on keeps what they had. A player who rides a creature whose weight or hold on
the ground is changed is marked as moved as if it were done to them, since a ridden creature is moved by its rider's
own game.

**weight** (Moonstep, leggings, on crouching). The holder, or a creature they met, weighs a quarter, a third, half,
twice or three times what it did, for 3 to 20 seconds. Lighter, they jump higher and come down slowly; heavier, they
barely leave the ground. Whoever weighs less comes down unhurt for as long as that lasts, as under the game's own slow
falling. When the weight is back the fall begins anew: how far they fell while light no longer counts, and what is
still below them counts as any fall does. One change of weight at a time for one body; a second is not begun and costs
nothing. It is never worn, and it rests longer than it lasts however long it is made to last (five seconds and a
second for every second): a weight that never ends would be a plain bonus to jumping. A player is marked as moved for
as long as it lasts and three seconds more. Whoever leaves the server lighter, or is lighter when the plugin stops,
would have come down unhurt for as long as that had left: so much is kept for them as a spared fall, the way a
glider's is. It is as far as they would have come down in that time had they stayed, by the game's own arithmetic from
how fast they were coming down when they went, and no further: leaving makes no fall harmless that staying would not
have. Seen on a server (R14-1 to R14-5, R14-17): a quarter of their weight on the server and in both players' games,
in steps; a ten-block fall while light cost nothing; hanging ten blocks up when the weight came back, the server's
count of their fall went from ten to none and the ten blocks below cost the seven that ten blocks cost anybody; a
struck cow was light for its five seconds and itself again; whoever left the server or died lighter came back their
own weight; one who left twelve blocks up with most of twenty seconds left came back twelve blocks up and fell them
unhurt, where the build before took nine health (R14-18); the rider of a pig struck lighter was marked, where the
build before marked nobody (R14-21); one whose death the test's own plugin called off was still a quarter of their
weight (R14-20); and one who left fifty-five blocks up with four seconds of lightness left, in which a body that light
comes down some forty, fell the fifty-five for what they cost anybody, where the build before spared all of it
(R14-24). Not seen: how it feels (the test client has no body).

**slide** (Black Ice, a weapon, on a blow). Any ground is as slick as ice, slime or blue ice under the holder or a
creature they met, for 3 to 20 seconds. A creature that is knocked back keeps sliding; a player has to steer as on a
frozen lake. One at a time for one body, never worn, resting longer than it lasts as a weight does (three seconds and
a second for every second), and a player is marked as for a weight. The measure is new in this version of the game. A
player whose older game reaches the server through a bridge such as ViaBackwards is never told of it, and since a
player's own game moves them, slick ground under themselves does nothing they can feel; under a creature it works for
everybody, because the server moves creatures. Seen on a server (R14-6, R14-7): a struck cow's hold on the ground a
twentieth of its own and its own again after six seconds, and from the same blow it slid 0.6 blocks further than a cow
struck with a plain sword; the holder's own hold at half for its five seconds, theirs alone. Not seen: that a game of
this version is told (read from the server, which sends that measure to games; the test games are of the version
before), and how it feels.

**reach** (Longarm, a chestplate, while worn). The holder's hands reach blocks 1 to 8 blocks further off, for 5 to 120
seconds or for as long as the item is worn. It is for blocks only: nothing can be struck from further away. A reach
that runs out and one that is worn do not add up; the longer has its way, and one that would be no longer than what is
worn is not begun. This is the same measure the hand-made Long Reach adds one block to, and the two do add up: Long
Reach is a fixed ability, this one is inherited, and an heir can differ in how far and how long. The player is marked
for two seconds at each change, as for a change of size, and not while it is simply worn: the game's own rule for what
a player may click reads the same measure. Seen on a server (R14-8 to R14-11): 7.5 where it was 4.5, for the holder
alone; a lever 7.5 blocks from their eyes answered only while the chestplate was worn and one 9.5 blocks off never; a
sneak that lent six over a worn three gave 10.5 for its five seconds and 7.5 after, and one that would have lent two
was not begun.

**tint** (Wary Eye, a helmet, while worn in the dark). The edges of the holder's own sight redden, faintly, clearly or
deeply, for 3 to 60 seconds or while the item is worn. It does nothing else, which is the point: with a condition it
is a sense. Wary Eye reddens where no light falls; an heir may redden at low health, at night, in a certain biome or
when hungry. It is the red the game itself draws near the world's border. The holder alone is shown a border that lies
exactly where the world's own lies, with a warning distance large enough to reach them, so nothing about where the
world ends changes for them. If another plugin shows that player a border of its own, nothing is begun and nothing is
spent, and one that comes meanwhile is left alone: ours is over and is not put back over it. A world's border on the
move is the game's to show: how fast it comes, and the red that warns of it, is told only to players who have no
border of their own. So while the world's border grows, shrinks or shifts, and for two seconds after, the holder is
shown the world's own and no tint; then the tint is back, coming as it first came. One asked for meanwhile is not
begun and costs nothing, however long the border moves. One that runs out and is no deeper than what a worn item keeps
already is not begun and costs nothing either. It comes and goes over a little more than half a second. Seen on a
server (R14-12 to R14-17): by night a border for the holder alone, of the world's size and at its place, giving three
tenths of red where they stood, in twelve rising steps and back in twelve; eight tenths for the deep one; a border the
test's own plugin showed them was left alone both before and during; a faint one asked for under a worn deep one was
not begun and the item did not rest (R14-19); while the world's border shrank the holder was shown the world's, and
ours again once it stood (R14-22); one asked for under a border that kept moving was not begun and the item did not
rest, where the build before took its cost and showed nothing (R14-23). Not seen: how it looks, and whether a game on
its fastest graphics draws it (no graphical client was used).

Rain for one's own eyes was built as a sky is and left out. A game that believes it rains lets a trident with Riptide
launch its holder where the server sees no rain: free flight wherever they stand, and a movement no anticheat was told
of.

## A dot on one's own locator bar, and walls one sees through (2026-12-28)

Two more plain acts, both of the kind that shows something to the holder alone and changes nothing else. Each is done
with a thing the game itself has: the locator bar above the hotbar, and the server's leave to tell one game that a
block looks different. Nothing has to be downloaded.

**beacon** (Hunter's Bearing, on striking a creature). A thing the item found, or a creature its holder met, is on the
holder's own locator bar for 10 to 120 seconds: the bar points the way to it, and goes with a creature wherever it
goes. The dot has one of eight colors, which runs in the family, and the game's second shape for a dot, so it is not
taken for a player. Nobody else's bar shows it. One at a time: a new one takes the place of the one before, and what
the bar shows already (the same creature, or a place within two blocks) is not put on it again and costs nothing. It
is over when its time is up, when the creature dies, and at once when the holder dies, leaves or changes world and
when the plugin stops. Where the world shows no locator bar (the game rule), or the holder's own reach for it is
nothing, nothing is begun and nothing is spent. Nothing is done to the thing or the creature, so nobody is asked.

A player is on it only for as long as the game itself would show them on a bar. Whoever crouches, is unseen, wears a
head or a carved pumpkin, looks on as a spectator or is hidden from the holder by another plugin is on no bar the
game keeps, and is on none of ours: the mark is over in the tick after, and is not begun while they hide. An unseen
creature is not marked either. This is the plugin's rule everywhere that nobody learns from an item where somebody is
who hid.

How it is done: a marker stands for the thing. It is an armor stand that nobody sees or hears, that cannot be
touched, pushed or hurt, that no stopped server keeps, and of which only the holder's game is told. It is as small as
the game makes anything (a sixteenth), so a holder who looks on as a spectator, to whom unseen things are faint, sees
a speck; and nothing can be put on it, by a hand or by a dispenser. The game shows on a player's bar only what that
player's game may see, so nobody else's bar has it, whoever joins later included. It is told to tick whatever the
server's setting for armor stands is: one that never lived a tick is joined to nobody's bar. It begins to show two
ticks after it is made, for the same reason.

The marker stands in the thing while the world is awake there and the holder is within 384 blocks of it. A thing
lives only where the world is awake (near enough to some player for creatures to move), one that does not live is on
nobody's bar, and a dot shows from 512 blocks at most. So when the holder has gone farther from the thing than that,
or the world sleeps there, the marker stands on the straight way back to it, sixteen blocks from the holder, and goes
along with them: the bar shows the way all the same, for the whole time paid for. It never stands in the holder's own
place, where it would point nowhere; where the ground about the holder is not there yet (the first moment after a
long journey), it stays where it stood, or is made a moment later, and the mark is not over. A marker the world
went to sleep about is put out of the world and made anew near the holder, so none is left to wake later. A followed
creature that is where the world sleeps stays on the bar where it was last known, and is followed again when the
world wakes about it. Hunter's Bearing puts a struck creature on the bar for a minute, in red; an heir may put there
what its line finds, or whoever struck its wearer.

**window** (Thin Walls, a helmet, on crouching). The holder does not see the walls before them, 3 to 12 blocks deep,
for 3 to 20 seconds: they look through them. Wide, one block to every side of where they look ("Window"), or narrow,
the line's own blocks ("Peephole"); which, runs in the family. With a place it found, the walls behind that thing,
from its middle onward as the holder sees it, and the thing itself stays what it is. It opens away from the holder,
a block deeper each tick, and closes back toward them. One at a time; a second is not begun and costs nothing, and
neither is one where there is no wall.

Shown only. Every block is what it was, for everyone and for every purpose but the look of it: the holder walks
against it and stands on it as before, and nobody else sees anything. So nobody is asked. What the holder's game is
shown in a wall's place is the game's own unseen block (the barrier): it stands exactly as a wall stands, and no game
can break it. That last is the reason for it. The first build showed glass, and a game that believes in glass breaks
it in half a second whatever is really there, which is what an anticheat's check for fast breaking looks for. A game
that believes in a barrier never breaks sooner than the server lets it. The moment the holder begins to break a block
of a window, every block is itself again and they break it as what it is; a block they are already breaking when a
window opens stays what it is.

Only a block that would be walked on and against exactly as the unseen block is seen through: one that lets no light
by, fills its whole space, is no slicker than stone, and keeps nothing inside. A chest, a furnace, packed ice and
soul sand stay what they are. And only one that is open on some side. A block with wall on every side of it, lava
counting as wall, is one that a server which hides ore (Paper's anti-xray) may have told no game the truth of, and
taking a window back says what is really in each block; so those are left alone. A double slab closes a side as
stone does, though a slab is no wall by its kind. The holder sees through the open face of a wall into whatever
hollow is behind; a wall more than two blocks thick stays solid in its middle. What was
no wall any more when its turn came (something opened it meanwhile) is left alone too. It is over at once when the
holder dies, leaves or changes world and when the plugin stops.

**For whoever runs the server.** Paper's ore hiding by neighbours (engine mode 1) is not undone and nothing looks
odd. Two settings are a reason to turn this act off, by denying `obtuseloot.verb.window` (in one world, if only one
is so set): Paper's engine modes 2 and 3, and any plugin that hides ore by line of sight. In modes 2 and 3 the server
tells every game of false ore in the blocks one layer under every surface. Nothing true is told by a window, but its
holder sees that false ore through it and digs for what is not there. A plugin that hides ore which is open to a cave
until the player could see it is undone for the blocks of one window: they are open on some side, so they are of the
window, and taking it back says what they are. The plugin cannot know of either setting. Not tried beside either.

Behind a found thing and not before it: an item finds only what its holder could see, so nothing stands between the
two. The first build opened the walls between the holder and the thing, and on a server a thing inside a wall was not
found at all (R16-27, first run); the act was changed before it was merged.

Both acts were reviewed twice before they were merged, and changed where the reviews were right. After the first:
the marker left standing where the world only slept, the mark that ended a few chunks from its thing, the hidden
player still on the bar, the true blocks told past a server's ore hiding, the block already being broken, the line
that ran through a thing's foot, and glass over what had become air. After the second: a thing too far to show from
where it is though the world is awake there, a dot in its holder's own place, a mark given up when no marker could
be made for a moment, the double slab, and a late break of another block forgetting the one being broken.

Seen on a server (R16-1 to R16-16 and R16-20 to R16-32, thirty checks; each one that was new or changed after a
review was first run on the build from before its fix and failed there, twelve after the first review and two after
the second). The dot: a clicked cow was on
the holder's bar and the other player's game was told nothing of it, nor was that player's game when they left and
came back; the marker stood where the cow stood, was invisible, a marker, not kept, ticking, a sixteenth of its size,
with all eight of its slots closed; the holder's game was told the color (176, 46, 38 for red) and the shape; the cow
set four blocks off, the marker stood there within the next snapshot; the same cow again changed nothing and the item
did not rest; a pig took the cow's place and the holder's game was told that the first was gone; ten seconds on it
was gone by itself; with the locator bar off nothing stood there and the item did not rest; after the holder's death
nothing stood there; a gold block found six blocks off was on the bar in blue. With both players a thousand blocks
from that block, each their own way, a marker of the holder's stood sixteen blocks from them on the straight way back
(another body than the first, which the world had put to sleep), their game was told of it, and back at the block one
marker stood in the block and no other anywhere. With the other player left beside the block, so that the world
stayed awake there, and the holder a thousand blocks off, the marker stood sixteen blocks from the holder all the
same. The other player, clicked, was on the holder's bar; when they
crouched nothing stood there, and clicked again while crouching nothing was begun and the item did not rest.

The walls: of a stone wall four thick, three high and three wide with a furnace, packed ice and soul sand in it, the
holder's game was shown the unseen block in 30 stone blocks and in no other, about 50 milliseconds apart from the
nearest layer to the farthest; the three stone blocks with wall on every side stayed stone; the other player's game
was shown nothing; the blocks in the world were what they were, and no barrier stood among them; five seconds on the
holder's game was shown stone again in all 30, the farthest first; beginning to break one of them showed stone again
in all 30 at once and broke nothing; a second window while one was open showed nothing and the item did not rest;
looking where no wall was showed nothing and the item did not rest; behind a gold block in the face of the wall, 29
blocks of the wall at its own height and none of the floor, and not the gold block; a peephole showed exactly the
block in the face of the wall and the one in its back; with a double slab over one of the walled-in blocks, that
block stayed stone; with the holder already breaking a block of the wall, the
window opened in 29 and left that one alone; after the holder's death their game was shown stone again in all 30.

Not seen: how either looks on a real screen (no graphical client was used), and anything beside an anticheat or a
server that hides ore; the reasoning for both is from the game's and Paper's own code.

## A higher step, a hush, and a bench wherever one stands (2026-12-28)

Three more plain acts, each done with something the game itself has: its measure for how high a body steps, its
question to each thing that listens whether it may hear, and its own screens for the benches. Nothing has to be
downloaded.

**stride** (Goat Path, boots, on a jump). The body walks up ledges one to three blocks high for 5 to 60 seconds, as
anybody walks up a slab. It is the game's own measure for the height of a step, raised by the ledge less half a
block, eased in and out as the other measures are, and only the plugin's own change to it is ever taken away. It is
timed only. A body that strides already is not given another and nothing is spent. It is over at the body's death,
when a player leaves, and when the plugin stops.

While its holder crouches, their step is their own, at once and for as long as they crouch, and the stride eases back
in when they stand. The game holds a crouching player back from an edge only as far down as they could step up
again, so a stride of three blocks would let somebody who crouches to be safe walk off a ledge three blocks high.
The plugin looks every tick and goes by what the player's game asked for, so a plugin that calls the crouch off does
not leave the high step. What is left is the way there and back: the holder's own game moves them before the server
has heard of the crouch and before the answer has come, which on a slow connection is a good part of a second. In
that time a crouching holder at a ledge can still walk off it. Nothing on the server's side closes that: the answer
leaves in the tick in which the crouch arrives, and a stride that is never there while crouching would need the
holder's game to do it. A crouch during a stride is not its end and is sounded and shown to nobody: only its
beginning and its end are.

A stride may go to a creature the holder meets (a struck cow steps higher for a while), with the leave of whoever
guards the creature. It is refused, and costs nothing, for whatever the game itself counts among the enemies of
players (zombies, skeletons, creepers and the rest), for what such a one rides or carries (the horse under a
skeleton, the chicken under a small zombie), and for any creature that is after a player at that moment. A wall
keeps out what would hurt whoever lives behind it, and no guard of a place is asked where a creature walks
afterwards. A blow is the usual occasion for it, and a wolf, a bee or an iron golem turns on whoever struck it only
after the blow, when the stride is already its own. So a creature that takes a player for its mark while it strides
strides no more from that moment: the step eases back and is sounded as at its end, and what the item rested for is
spent. A cow that follows the wheat in somebody's hand is after nobody and keeps its stride, though the game
announces that the same way. (What kind of creature may turn on somebody cannot be asked of the game beforehand. The first try at this
refused every creature the game gives a measure of the harm it does, and the first run on a server showed a cow
refused: Purpur gives cows that measure, and a chicken the same goal to strike back as a wolf.) A goat that picks
a player to ram while it strides loses the stride too. One that had already picked when it was given the stride
keeps it: the goat keeps its mark where the plugin cannot ask.

And it is done to no player but its holder. Whoever is given a higher step by somebody else did not ask for it, and
may be the one crouching at a ledge. The holder is never refused their own, whatever they carry or ride.

**hush** (Held Breath, boots or leggings, on a sneak). For 5 to 120 seconds, or for as long as it is worn, sculk
sensors, calibrated sensors, shriekers and wardens do not hear what the holder does. The holder's steps, falls,
blows taken, doors and chests are not heard; nor is what they shoot, what they let fall, what falls out of a block
they break, or the mount they ride; nor does a sensor or a shrieker feel them, their mount or what they dropped step
on it, which the game tells sculk of by another way than hearing.

How it is done: for each thing that could hear a sound the game asks, after it has decided that it could, whether it
may (`BlockReceiveGameEvent`). The plugin answers no when whoever made the sound is hushed and the listener is one of
the three blocks of sculk or a warden, which hears from its head. Nothing else is touched: the sound happens, other
players hear it, other plugins are told of it as always, an allay still hears its note block, a sculk catalyst still
feeds on a death, and the game's own advancements count what they count. (The first build called the game's telling
off before anybody had it. That is the same to sculk and wrong to everything else; it was changed after the first
review.)

What it is not: a warden also smells and feels, and a hushed player who walks into one is found. Other players hear
the holder as always. And sculk still hears what the game does not put down to anybody: a button the holder pressed
springing back, a pressure plate coming up after they stepped off it, a chest falling shut when the last one looking
into it has gone, the hurt of a creature they struck (which the game puts down to the creature), and TNT they lit
going off. The game's question names the listener and whoever made the sound, and for these it names nobody. The
plugin does not guess from how near the holder stands. The holder's own sculk doors and traps do not hear them either while it lasts, and a warden
cannot be led away with a snowball by somebody it cannot hear, because the snowball is theirs. A thing the holder
dropped is heard again when the hush is over, if it still moves.

A timed hush runs on when the holder changes world, and when a death is called off by another plugin (a totem of
some plugin's own, an arena). It is over at a real death and when the holder leaves. A worn one is there again after
the holder comes back to life. Both its beginning and its end are sounded and shown, so the holder knows when they
can be heard again. One at a time: a second hush while one runs, or while a worn item keeps one up, is not begun and
costs nothing.

**bench** (Journeyman's Bench, tools, on a click on a block). One of the game's benches opens before the holder
wherever they stand: a workbench, a stonecutter, a loom, a cartography table, a grindstone or a smithing table.
Which one runs in the family. It is the game's own screen, so everything about it is the game's: what is laid on it
comes back to the holder's pockets when it is closed, and it goes along with the holder while they walk. The anvil,
the enchanting table and the ender chest are left out: an anvil wears out and an enchanting table wants its
bookshelves, so a free one of either is a plain bonus, and an ender chest is storage.

A grindstone gives back experience where it was opened, not where the holder stands. So a grindstone opened this way
stays there: when the holder is more than six blocks from that place, or in another world, it closes.

Only on a click. A screen that opens by itself in a fight covers what its holder needs to see, so this act is the
first with a reach of its own, `Reach.ASKED`: it is done when its holder asked for it with a click on a block or a
creature, and on no other occasion. Evolution may put it in any ability; on a sneak, a jump, a blow or a wearing it
reads as nothing and is taken out when the ability settles. And only on a click the game had no use for. The click
that opens a door, throws a lever, tills, strips a log, places a torch from the other hand, eats or draws a bow did
what its holder meant by it, and asks the item for nothing. The plugin looks a tick after the click. No bench opens
when the block has a use of its own; nor after a click after which the block, or the block before the face that was
clicked, is another than it was; nor after one after which either hand holds something else, fewer or more worn than
before, is being used, or has cast a fishing rod; nor after a click on one's own wolf, cat or parrot, which sits or
stands for it; nor after one that tied or untied a lead, on a creature, a boat or a fence post, which the game says
itself; nor after one on an item frame, which turns what it holds, or after which the clicked thing is gone.

"A use of its own" is the game's own list, and that list is wide: beside doors, levers and chests it has fences,
iron doors, cauldrons, composters, bells, signs, campfires, pumpkins and TNT, which answer only some clicks. A click
on any of them opens no bench. The game's own way round a block that answers is the plugin's too: whoever crouches
with something in a hand clicks with what they hold and not on the block, so a crouching click on a chest opens the
bench and leaves the chest shut.

Bows, crossbows, tridents, spears and shields are not offered a bench, neither as a first ability nor by
inheritance, because the game takes every one of their clicks to draw, load, aim or raise them. What a parent of
another kind had of it is, in such a child, a plain reading of the holder, as that of any act is which cannot stand
where a child has it. A shield raised in the other hand takes the click as well: no bench opens while it is up.

What the look a tick later cannot tell, and so opens a bench beside what the click did: a book and quill or a
written book opened, a bundle emptied, anything used up in creative mode (where nothing is used up), a bow, a
spyglass or a horn let go within the same tick, and a click sent in the last moment of a tick whose look comes
before the game has acted on it. None of them loses anything; a screen opens that was not meant.

Whether the bench opened is decided by what is open afterwards, because the game opens the holder's own pockets in
its place when another plugin refuses the screen (a plugin that tags fighters, for one). Then nothing is shown or
sounded as if it had opened. The item rests all the same: whether a screen will be let open cannot be asked without
opening it. A grindstone that is still open when the plugin stops is closed, since nothing would close it afterwards.

One ability does one of these three at a time. A body has one step, a player one hush and one screen, so a second
`stride`, `hush` or `bench` in the same ability, for the same body, is left undone and costs nothing
(`Surroundings.single`, which both the server and the test world answer from the same line of code). The first
build paid for both and did one.

A new part of an ability is never a bare reading of its holder. When the act drawn for it cannot stand on the
occasion drawn for it (a bench on a jump) and what is left reads nothing but the holder, it is turned to something
the ability can read around them, and settled again, so that no act is named where it cannot be done. That holds
for a founder's first ability and for every part an item gains later. Before, about one first ability in 150 for a
pickaxe told its holder nothing they did not know. A birth is left as it was: an inherited act that cannot stand in
the child becomes a plain reading where it stood, as it always did.

Each has a permission of its own (`obtuseloot.verb.stride`, `obtuseloot.verb.hush`, `obtuseloot.verb.bench`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_stride`, `verb_hush`, `verb_bench`).

All three were reviewed four times before they were merged, each review reading the fixes of the one before, and
changed where the reviews were right. After the first review
(eleven things): a bench opened over a lever that was thrown and a torch that was placed; a screen another plugin
refused was shown and sounded as opened; a grindstone carried anywhere gave its experience there; two benches in one
ability cost two and opened one; a stride let a crouching holder walk off a ledge; a stride could be given to what
hunts players; a hush called the game's telling off for every plugin and every listener, and not only for sculk;
what the holder let fall, and their mount on a sensor, were heard; a timed hush ended at a death another plugin
called off; a founder's first ability could tell its holder nothing; and the test world never did the new reach.
After the second (fifteen things): the test world's "one at a time" was never true there; the turn outward of a
first ability could leave an act where it cannot be done, and changed what items with a found-thing ability begin
with; bows, crossbows, tridents, spears and shields were offered a bench no click of theirs could open; a rod cast,
a creature seated or leashed and an item frame turned were not seen as uses of the click; every block the game
lists as answering clicks closed the bench off, with no way round; the tests would have passed with the rule taken
out; each click copied an item's data four times; a grindstone stayed open over a stopped plugin; a crouch while a
stride eased out kept a raised step until it had eased out, up to twelve ticks; the time in which a crouching
holder's own game still has the high step was given as a tick and is the way to the server and back, and a crouch
another plugin called off kept the high step; a stride could be put on another player; every crouch
during a stride was sounded as its end and its beginning; the mount under a hostile rider, and a creature after a
player, could be given one; a warden smaller than usual was not found; and what sculk still hears was not written
down. The last is written down above and not changed; the rest is changed. After the third, which read those fixes
(ten things): the click that seats one's own pet still opened a bench, because the pose that was compared is not
there yet a tick later; the turn outward had been put into every birth and so changed what every act that cannot
stand in a child becomes, and what every later draw of such a birth gives, though no bench was in it; a lead tied to
a fence post or to another creature, taken off a boat, or a knot taken down was not seen; a wolf, a bee or a golem
that was after nobody when struck was given the stride and kept it when it turned on whoever struck it; the
holder was refused their own stride while carrying or riding an enemy; a worn reach that came back after a world change was no longer
shown; an answer to the crouch "in the moment the game tells of it" had been added that reaches the holder's game
no sooner than the look every tick does, and was described as if it did; and several of the fixes were held by no
check. All of it is changed; the added answer is taken out again. After the fourth, one reviewer reading those
fixes (three things): the new end of a stride when its creature turns on a player also took it from a cow that only
follows the wheat in somebody's hand, which the game announces the same way; nothing held the fix for leads to the
click, so it could have been taken out with every check passing; and the design said the game tells nobody of a
goat's ram, which it does. The first is changed, the second has a check on a server now, the third is corrected
above.

Seen on a server (R17-1 to R17-5, R17-10 to R17-16, R17-20 to R17-26, R17-30 to R17-45 and R17-47 to R17-54,
forty-three checks; each one added after a review was first run on the build from before its fixes, and each check
of a fix failed there: ten after the first review, four after the second, four after the third, two after the
fourth). The stride: after a sneak the holder's
step was 2.1 blocks where it was 0.6, their own game was told of it on the way and never downward, it was said ahead
as a change of moving, and the other player's step was what it was; six seconds on it was 0.6 again with nothing of
the plugin's left on it; after leaving and coming back the step was the holder's own; a struck cow stepped 1.1 and
then 0.6 again; crouching, the holder stepped 0.6 at the next look and a second and a half later, and 2.1 standing
again; with the crouch called off by another plugin, the same; a struck zombie and a struck player stepped 0.6,
were hurt, and the item did not rest; a struck wolf that then turned on the holder stepped 0.6 again within two
seconds, and a cow given the stride while it was shown wheat still stepped higher two and a half seconds on; through three crouches the other player's game was sent no sound of the stride.

The hush: a sensor three blocks off was active when the holder was hurt, and stayed at rest when they were hurt
while hushed; both players' games were sent the sound of its beginning; the other player being hurt, and the holder
after it had run out, were heard; a sensor in the floor stayed at rest under a hushed walk; a worn hush lasted past
the time its dial names and ended with the boots taken off; a stick the holder dropped was heard, and one dropped
while hushed was not and lay on the ground; while a hushed holder was hurt nobody called off any of the game's own
tellings; a warden ten blocks off was offered the sound of the holder's hurt at its head and was angry at them, and
with a hush begun the same sound was offered, called off, and its anger was nothing; the same two for a warden at
half its size, which hears from above its own head.

The bench: a click on a block opened a loom before the holder and nothing before the other player; a workbench went
ten blocks with the holder with three sticks on it, which were in their pockets when it was closed and none on the
ground; the same act on a sneak opened nothing and cost nothing; a chest that was clicked opened and no bench did;
crouching, the same click opened the bench and left the chest shut; with the permission denied nothing opened; a
lever was thrown and no bench opened; a torch from the other hand was placed and none opened, and where no torch
could go one did; a rod in the other hand was cast and none opened; a clicked cow opened one, and the holder's own
wolf, clicked, sat down and none opened; a crouched click on a fence post with a lead in the other hand tied the
holder's cow to the post and none opened; with every screen refused none was shown or
sounded and the item rested; a grindstone was open five blocks on and closed ten blocks on; an ability naming two
benches opened the first and rested as one that names one.

Not seen: how any of it looks or sounds on a real screen (no graphical client was used), and anything beside an
anticheat. What is said above about the moment between a crouch and the server's answer, and about the clicks the
look a tick later cannot tell apart, is from the game's own code and was not measured.

## A view from further back, a creature's health read, and fires put out (2026-12-28)

Three more plain acts, each done with something the game itself has: its measure of where a player's view from
behind stands, its bars at the top of the screen, and the fires it lets anybody beat out by hand. Nothing has to be
downloaded.

Two others were written first and taken out again before they were built: an outline seen through walls, and crops
that grow at a touch. Both are already there as hand-made abilities (Marking Strike, Nurture), and a second way to
the same thing is not variety.

**vantage** (Crow's Nest, helmet, worn). The holder's view from behind stands 2 to 12 blocks further back, for 10 to
120 seconds or for as long as the item is worn. It is the game's own measure for that view (four blocks, unless
something changed it), added to and eased in and out as the other measures are, and only the plugin's own change to
it is ever taken away. Only the holder's own game makes anything of it, and only while they look at themselves from
behind or from the front: seen from their own eyes nothing changes, and nobody else sees any difference in it
(its beginning and its end are sounded and shown as any act's are). The game
keeps the view out of walls as it always does. Of two that want it further back the further has its way, a nearer
one than what stands already is not begun and costs nothing, and one that runs out leaves what is worn. An ability
that names it twice sets the first and pays for one. It is over at the holder's death, when they change world (what
is worn comes again in the new one), when they leave, and when the plugin stops. Nothing moves, so no other plugin
is told to expect a move.

**gauge** (Farrier's Eye, on a blow). The health of a creature the holder met stands as a bar at the top of the
holder's screen for 5 to 60 seconds, under the creature's name as the holder's own game has it in their language.
It has ten notches, is green above half, yellow above a fifth and red below, and follows the creature's health down
and up. When the creature dies the bar empties, stands a second and a half and goes; it also goes when its time is
up, when the creature is more than 48 blocks off or in another world, when the world puts the creature away, when
the creature hides, and when the holder dies, changes world or leaves. One at a time: another creature takes the
bar over, the creature it stands for already is not read again, which would be paid for and change nothing, and an
ability that names it twice shows the first and pays for one.

Only the holder is shown it and nothing is done to the creature, so nobody is asked, after a blow or after a click.
It is never another player's health: how a player fares is theirs to tell, and many servers forbid the tools that
show it. It is not given for an armor stand, for the dragon or the wither (the game gives those a bar of their own),
or for anything the holder is to learn nothing of: a creature they may not see, or one that is unseen. It shows the
share of full health and no numbers, and it does not show what a golden apple adds on top. It stands beside the
plugin's own line at the top of the screen and beside any other plugin's bars; the game stacks them.

**douse** (Cold Hearth, on being hurt). The fires burning in the open within 2 to 6 blocks of the holder go out: the
game's fire and soul fire, on the ground and on walls, the nearest first and no more than 24 at once. Nothing that
is kept: no campfire, candle, lantern or furnace, no lava, and nothing that burns on a creature or on the holder.
Each fire is asked about as a block the holder would break by hand, and one they may not break burns on. It is not
asked about as a block they would change, which is the question for everything else an ability does to a block: a
fire "placed" is a fire lit, and guards answer that by rules about lighting fires (`docs/protection.md`). A holder
in adventure mode puts out nothing, as their hand would not. Where nothing burns within reach, or nothing the
holder may break, nothing is done and nothing is spent, so an ability that answers every blow costs only when there
was a fire. Each fire leaves a puff of smoke, and the act is sounded and
shown once.

It is the first act that changes blocks. What it takes away is only what anybody takes away with a hand, and it
looks only at ground that is already there: it never makes the world fetch any. A burning forest is not one act's
work; 24 fires and the item's rest see to that.

Each has a permission of its own (`obtuseloot.verb.vantage`, `obtuseloot.verb.gauge`, `obtuseloot.verb.douse`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_vantage`, `verb_gauge`, `verb_douse`).

### Seen on a server

Seventeen checks (R18-1 to R18-14, G11 twice and G12) on Purpur 26.2 with two protocol players; the kit's README
has each with its evidence.

- **Vantage.** Worn, the holder's view from behind stood at 8 blocks where it stood at 4, their own game was told
  of the change seven times on the way there and never downward, and the other player's stayed at 4. A further one
  begun by a sneak stood at 14 for its time and left the worn 8; a nearer one was not begun and cost nothing; taken
  off, the view stood at 4.
- **Gauge.** A struck cow of ten health: the holder's game was shown one bar under the cow's name with ten notches,
  full and green with the blow, at six tenths a tick later; struck again, the same bar stood at two tenths and red;
  ten seconds after the first blow it went. The other player's game was told of no bar at all. A cow of one health
  died of the blow: its bar appeared, was emptied at once, and went a second and a half later.
- **Douse.** Fire on netherrack two and three blocks off and soul fire two blocks to the side were air after a
  sneak; fire five blocks off burned on and a lit campfire stayed lit. A second try with nothing in reach cost
  nothing.
- **Beside WorldGuard and beside GriefPrevention.** A fire on guarded ground burned on, nothing was spent and the
  holder was told nothing; outside, it went out. With WorldGuard's `lighter` flag denied for the whole world, and
  with GriefPrevention forbidding fires lit near other players and the other player beside the fire, it went out
  all the same and the holder was told nothing.
- **After the second review.** Two fires were asked about as two blocks broken and never as a placement, and no
  watching plugin saw a break. In adventure mode the fire burned on and nothing was spent; back in survival it went
  out. An ability naming a view of 12 blocks and then one of 2 set the view 12 further back; one naming a bar for
  20 seconds and then for 5 still showed it after seven.

Not seen: how any of it looks on a real screen (no graphical client was used), that a bar stands for no player, no
hidden creature and none farther off than 48 blocks (unit tests only), and anything beside an anticheat.

### What the reviews found

**The first** read the round before it was compiled and found six things, none of them about what the acts do: a
name used twice in one class, two values a test could not reach, three test expectations that took a dial out of
its range for its nearest value where the grammar takes its first, a live check that could never be true, another
that waited for a line the plugin sends only after a click, and one sentence here about the game that was wrong.

**The second** read the compiled round against the game's own code and the two claim plugins, and found five:

1. **Douse asked whether the holder may light a fire.** It asked about each fire as every other act asks about a
   block it changes, as the block placed where it is. For a fire that is the question about lighting one.
   GriefPrevention, as it ships for worlds without fights between players, refuses a fire lit within three blocks
   of another player and says so in red in the holder's chat, once for each fire and again at every hurt;
   WorldGuard answers by its `lighter` flag, so a region with `lighter deny` kept its owner's douse from working
   and one with `lighter allow` let a stranger's work. A block that is only taken away is now asked about as
   broken (`docs/protection.md`).
2. **Vantage and gauge named twice in one ability were paid for twice** and the second alone was had. They say
   now what stride, hush and bench say, that a body has one at a time. Weight, slick ground and a longer reach,
   from round 14, had the same gap and are closed with them, and douse too, whose second would find the fires out.
3. **Douse worked for a holder in adventure mode,** whose hand breaks nothing. The rule now holds for every act
   that changes a block or takes one away.
4. **The test world let douse be done** where the plugin never would (`docs/open-ended-evolution.md`).
5. This document left out that a vantage that runs out ends when its holder changes world.

Each of the first three has checks that fail on the build before the fixes and pass after (R18-11 to R18-14, and
G12 beside each claim plugin; the kit's README has the table).

**The third** read those fixes and found five more:

1. **The adventure rule stopped two acts that change no block.** It stood where every question about building
   passes, and a likeness set down (lure) and loose things drawn in (gather) ask that question only to learn whose
   ground it is. In adventure mode the likeness was refused, and gather was paid for and begun and then drew
   nothing. The question about building has three forms now: whose ground it is, a block changed as a hand would
   change it, and a block taken away. The game's rule for a hand holds for the last two only.
2. **Beside GriefPrevention, where it lets nobody build outside a claim, each fire still wrote a red line** to
   the holder, since the direct question looked only at claims and the event that followed got GriefPrevention's
   refusal for unclaimed ground with its message. GriefPrevention's own silent question about a break is asked now.
3. **A question about a break is acted on by plugins that do something at every block broken** before it is taken
   back. Nothing is changed for that; it is written down under the known limits and in `docs/protection.md`.
4. The check beside GriefPrevention depended on a setting kept outside the repository. It sets it itself now.
5. One sentence in `docs/open-ended-evolution.md` about the test world was wrong.

The first two have checks that fail on the build before these fixes (R18-15, G13).

**The fourth** read that answer, found no fault in what it does, and four smaller things:

1. No test told which form of the question about building an act asks, so an act put on the wrong form would have
   passed every test. The tests' stand-in for the guards answers the forms by different names now.
2. The check for unclaimed ground (G13) would have passed if the douse was never tried. It now reads what was
   asked and tries again once building is free.
3. Left over from before this round: a question about building got the same red line from GriefPrevention on
   unclaimed ground where it requires claims, and a likeness for a hurt holder got it at every hurt.
   GriefPrevention's own silent question about a placement is asked now, as for a break (G14, which fails on the
   build before).
4. The list of questions in the code and the table in `docs/protection.md` still named one question for every
   change of a block. Both name the three forms, and Gentle Harvest, which was safe only by its own check for
   survival mode, asks the form for a block changed.

### Set by me, for the owner to change

- Vantage only ever sets the view further back, never nearer. A nearer view would be a second act.
- Gauge reads creatures only, never players, and nobody is asked. A server that wants it for players too would need
  the owner's word and the leave of whoever guards the place.
- Gauge reads from no farther than 48 blocks, and an emptied bar stands a second and a half.
- Douse puts out at most 24 fires at once, and leaves campfires, candles and lava alone.
- The costs: vantage 60 ticks and one for every second, gauge 40 and one for every second, douse 100 and twenty for
  every block of reach.

### Known limits

- Vantage does nothing for a holder who plays from their own eyes, and the plugin cannot know which view a player
  has chosen. The item says "your view from behind".
- A view from further back sees a little more around corners, as the game's own view from behind already does.
  A server that minds can refuse `obtuseloot.verb.vantage`.
- A fire put out by douse is not announced as a block broken by the holder, which is how the game announces a
  fire beaten out by hand. So a plugin that keeps a record of who changed which block does not record these fires.
  Whoever guards the ground is asked about each, and with `protection.ask-by-events` on that question is the event
  of a hand breaking the fire, taken back once it is answered. A plugin that acts on such events before they are
  taken back hears up to 24 of them in one tick; an anticheat that counts blocks broken in a tick from those events
  could take that for a cheat, and a plugin that does something with the tool in hand at every block a player
  breaks does it for each fire (`docs/protection.md` has one such case, read in WorldGuard's code). Not tried
  beside any anticheat or any such plugin. `protection.ask-by-events: [use, tend, harm]` leaves
  questions about blocks to the direct hooks.
- A douse that was refused says nothing unless a click asked for it: the plugin tells a holder that they may not
  do something only in answer to a click.
- Gauge shows the creature's health as the server has it. A plugin that gives creatures health of its own kind, kept
  somewhere else, is not read.

## Farmland watered, a creature dyed, and a camp to wake at (2026-12-28)

Three more plain acts, each done with something the game itself has: the wetness of its farmland, the dye its
sheep and its pets' collars take, and its own question of where somebody wakes after they die. Nothing has to be
downloaded. Each was first held against the 41 hand-made abilities and the 39 acts there were, and none of them
does any of this.

**soak** (Dew Step, boots, as the holder goes about). Dry farmland within 1 to 4 blocks of the holder is watered:
every plot that is not as wet as it gets, the nearest first and no more than 24 at once, from two blocks below
where the holder stands to one above. Each plot is asked about as a block the holder would change by
hand, and one they may not touch stays dry; a holder in adventure mode waters nothing. Each plot is then announced as
the game announces farmland that got wet, and a plugin that would not have it wet is obeyed. Where nothing is dry
within reach, or nothing the holder may touch, nothing is done and nothing is spent, so an ability that answers
every look around costs only where there was a dry field. The ground dries again as any farmland does that has no
water near: the act stands in for a pond for a while, not for good. Each plot splashes, and the act is sounded and
shown once. It looks only at ground that is already there and never makes the world fetch any.

**dye** (Shepherd's Mark, a tool, on a click). A creature the holder met takes one of the game's sixteen colours
where a hand with dye could give it one: a sheep's wool, unless it is shorn, and the collar of a wolf or a cat that
is the holder's own. Nothing else takes a colour, and what has that colour already is left alone and costs nothing.
Whoever guards the creature is asked as for a helping hand, except after a blow the game let pass; so in somebody
else's pen a click dyes nothing, and nobody's pet but the holder's is ever dyed. It is announced as the game
announces a creature dyed by hand, and a plugin that would not have it dyed is obeyed. The colour is one of the
things an ability inherits and that changes by mutation, so a family of items may come to mark its flocks its own
way. No dye is used up and none is needed.

**camp** (Wayfarer's Rest, on a click). The holder makes camp where they stand. Should they die within 5 to 60
minutes, they wake there and not where the game would have put them, once. A camp that is not used is over when its
time is up; a new camp takes the place of the old. Nothing of the player's own is changed: their bed and their
anchor are what they were, and an anchor keeps the charge it would have spent, because the game itself spends it
only where its own place is kept.

It is only ever made when asked for by a click, since where somebody wakes is theirs to choose: an ability that
answers a blow or a step and names it does nothing and costs nothing, and an item whose every click the game takes
(a bow, a crossbow, a trident, a spear, a shield) neither begins with it nor inherits it. It is made only where the
holder stands on the ground on their own feet, in a place somebody can wake at unharmed: room for a body, ground
under it, and nothing there that burns, drowns, stings or holds fast. It is asked about as something the holder
would set down there by hand, as a bed is, though it changes no block: so none is pitched on ground that is
somebody else's, and none in adventure mode.

When they die the place is looked at again: a camp whose ground has gone, or has become no place to wake at, is
not woken at, and stays for its time in case it mends. The camp stands in for the game's own place and for no
other. A plugin that has its own place for the dead (a jail, an arena, a spawn) is obeyed whenever it speaks: if
it spoke before this plugin was heard, the camp is not put over its choice, and if it speaks after, it has the last
word. Either way the camp is not used up. Whoever dies in adventure mode wakes where the game says, their camp
kept: there the server decides what is set down where. A respawn that a plugin carries out for somebody dead (one
that skips the death screen) is a waking like any other; leaving the End is not.

Its holder sees a wisp of smoke at the camp from up to 48 blocks off, and nobody else does; making it, waking at it
and its running out are sounded and shown as any act's are. It ends when its holder leaves the server and when the
plugin stops.

Each has a permission of its own (`obtuseloot.verb.soak`, `obtuseloot.verb.dye`, `obtuseloot.verb.camp`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_soak`, `verb_dye`, `verb_camp`).

### Set by me, for the owner to change

- Soak waters at most 24 plots at once, reaches no further than 4 blocks, and wets a plot fully.
- Dye colours sheep and the holder's own wolves and cats, and nobody else's pets even where their guard would allow
  it.
- A camp lasts 5 to 60 minutes, is used once, and ends when its holder leaves the server.
- A camp is asked about as something set down by hand. A bed asks less of a guard: whoever may use a bed in a
  claim may sleep there.
- **A camp never overrules another plugin's place for the dead.** The cost: beside a plugin that names a place at
  every death (a spawn plugin that sends everybody to the spawn or to a home does), no camp is ever woken at, and
  the ability does nothing there but show its smoke. The other way round, a camp would take players out of arenas
  and jails whose plugins speak early. Which a server wants is the owner's to say; it is one condition in one
  listener.
- No camp is made or woken at in adventure mode.
- The costs: soak 60 ticks and twenty for every block of reach, dye 40, camp 200 and ten for every minute.

### Known limits

- A watering or a dyeing that another plugin calls off when it is announced has been paid for by then: the act is
  weighed before it is announced, and announcing it earlier would announce what might not happen. WorldGuard's
  `moisture-change` flag is such a case (read in its code, not tried).
- The test world of the evolution runs has no farmland and no wool, so soak and dye are not done there. A camp is
  made there on a click by whoever stands on the ground, and paid for, and earns nothing: where the dead wake is
  not part of that world ([open-ended evolution](open-ended-evolution.md)).
- A plugin that makes up a respawn event for somebody who is dead, only to read where they would wake, and then
  respawns them, uses the camp up with the made-up event; they then wake where the game says. No plugin is known
  to me that does this. An event made up for somebody alive uses nothing up.
- Where the holder's own bed is gone, the game tells them so when they wake, also when they wake at a camp.
- Not tried beside any plugin that sets where the dead wake (a spawn plugin, a jail, an arena) other than the
  kit's own stand-ins, one that speaks before this plugin is heard and one that speaks after. A plugin that speaks
  at the very first priority and was started before this one is taken for the game's own place.
- Nobody is asked about the waking itself except through this plugin's own question (`ArtifactActEvent`): no guard
  has a rule for where the dead wake. Somebody who pitched a camp in a claim they were trusted in, and lost that
  trust within the hour, wakes there once more, as they would at a bed they had slept in.
- A camp on a fence or a wall, one on farmland or a path beside water (allowed: the water stands lower than the
  feet), and the refusal of one on a sea bed among kelp, were worked out from the game's code and are not seen on
  a server: the test players only ever stand on the floor.
- A camp's time running out, and a camp ending when its holder leaves, are covered by unit tests only: the shortest
  camp lasts five minutes.

### Seen on a server

On Purpur 26.2 with two protocol players, on the build after both reviews (the kit's README has each check and
each run):

- **Watering:** three dry plots within two blocks became as wet as farmland gets, a fourth five blocks off stayed
  dry, the game's own announcement of wet farmland went out three times, splashes were shown and nothing was said.
  Nothing dry in reach: nothing spent. A plugin that lets no farmland get wet: every plot stayed dry.
- **Dyeing:** a white sheep clicked became red, announced as the game announces a sheep dyed by hand; a red one
  clicked again, a cow and a shorn sheep cost nothing; somebody else's wolf kept its collar and the holder's own
  took the colour; a plugin that lets nothing be dyed was obeyed.
- **A camp:** made by a click, smoke shown to both players at the making and to the holder alone afterwards; the
  holder died fourteen blocks off and woke at the camp with full health, their own place to wake untouched; died
  again and woke at their own place. A plugin with its own place for the dead was obeyed whether it spoke after
  this plugin or before it, and the camp was there for the next death. A cobweb where the holder would stand: not
  woken at, and woken at once it was gone. Respawned by a plugin: woke at the camp. In adventure mode: no camp
  made, none woken at, and the camp was there for the next death in survival mode.
- **Beside WorldGuard and beside GriefPrevention,** on ground that is somebody else's: no plot watered, no sheep
  dyed, no camp made, nothing spent. For the sheep it was the guard that refused the click and spoke; for the camp
  the plugin said its one line; a sneak that waters nothing says nothing.
- The three checks added with the first review's fixes each failed on the build before them.

Not seen on a server: a camp's time running out and its end when the holder leaves (unit tests), a camp on a fence,
on farmland beside water or among kelp (the game's code), a real screen, an anticheat, any real spawn, jail or
arena plugin.

### What the reviews found

Two reviews, each by somebody who had not written the code: the first of the whole round, by two readers, before
anything had been run on a server; the second of the fixes, by one.

The first found fifteen things. Those that changed what a player meets:

- **A respawn that a plugin carries out for somebody dead was not taken for a death,** so a camp was not woken at
  beside a plugin that skips the death screen. Shown in the server's code; now R19-21.
- **A camp overruled a plugin that had chosen its place earlier** (an arena, a jail), since it spoke late and
  looked at nothing. Now it stands in for the game's own place only; R19-20.
- **A camp could be pitched in adventure mode,** where the server decides what is set down. Now it is asked about
  as something set down by hand, and nobody who dies in adventure mode is woken at one; R19-22.
- **"Wayfarer's Rest" could be the first ability of a bow, a crossbow, a trident, a spear or a shield,** which can
  never ask for it. Shown by a draw. No starting ability with an act that is only asked for is drawn for such an
  item any more, whichever act it is; a unit test that fails on the code before.
- Kelp and seagrass were not counted as water; a body's full width was not looked at for what burns or drowns;
  nobody could camp on top of a fence or a wall.
- The test world left a camp undone for a reason that was not true (see open-ended evolution).
- The item's line had two colons. It reads "makes camp where you stand for 20 min, where you wake once should
  you die".
- Three live checks could not have passed as written, and were put right before they were first run (the kit's
  README has which).

The second found four, all small: an event that a plugin makes up for somebody alive would have used the camp up
(now only the dead are answered); no camp could be made on farmland or a path within a third of a block of water
beside it, though the feet stand above that water (now water counts where it stands higher than the feet); the
test world made and charged a camp for somebody in the air, where the plugin refuses (now it refuses too); and one
sentence here contradicted the other document.

What both read and found sound: a respawn anchor keeps its charge when a camp is woken at; the player is the same
after waking; leaving the End is left alone; leaving the server during a respawn leaves nothing behind; a death
another plugin calls off keeps the camp; a camp in a world or chunk that is not loaded is handled; ordinary ground
of every shape tried by hand (slabs, stairs, farmland, paths, soul sand, carpets, snow, beds, chests, scaffolding,
a corridor one block wide, a ceiling two blocks up) is a place to camp; watering follows the server's own way of
wetting farmland and dyeing its way of dyeing by hand, and nothing a hand can dye is left out; nothing is changed
before an act is committed.

## Bells rung, sleeplessness taken off, and a seat where one stands (2026-12-29)

Three more plain acts, each done with something the game itself has: its bells, its count of how long somebody has
gone without sleep, and its way of seating a player on something. Nothing has to be downloaded. Each was first held
against the 41 hand-made abilities and the 42 acts there were, and none of them does any of this.

**peal** (Tocsin, armour or a shield, when something takes notice of the holder). The bells within 4 to 16 blocks
of the holder ring: every bell that hangs still, the nearest first and no more than eight at once. Each is asked
about as a block the holder would use, as a hand rings a bell by a click, and one they may not use hangs still.
Each is rung the game's own way and by the holder, so everything a bell does follows: it is heard as far as a bell
is, villagers who hear it take cover, raiders near it are shown, and a plugin that would not have it rung is
obeyed. Where no bell hangs still within reach, or none the holder may use, nothing is done and nothing is spent;
so an ability that answers every creature that turns on its holder costs only beside a bell. A bell that swings
already is being rung and is left alone. It looks only at ground that is already there and never makes the world
fetch any.

**rest** (Nightcap, when the holder eats). Sleeplessness is taken off the holder: the game's count of how long
they have gone without sleep is put back by one to three nights, never to below none. It is that count which
brings phantoms after three nights awake (as the game ships; a server can set how many), and by which phantoms
already about choose whom to dive at: so they come later or not at all. Nothing in the game reads it but what has
to do with phantoms.
Whoever has been awake for less than a day has nothing taken off them and pays nothing. No time passes, nobody
else's night is touched, and no bed is involved: where the holder wakes is what it was.

**perch** (Wayside Seat, on a click). The holder sits down where they stand. They get up by sneaking, as off any
seat in the game; they are on their feet at once when something hurts them; and it lasts 30 seconds to 5 minutes at
most. It is only ever done when asked for by a click: nobody is sat down by a blow or a step in the middle of what
they were doing, and an item whose every click the game takes (a bow, a crossbow, a trident, a spear, a shield)
neither begins with it nor inherits it. It is done only for somebody who stands upright on the ground on their own
feet, in no water, and is not sneaking: a sneak would have them up again at once, and seated they are six tenths of
a block lower, which would put the eyes of somebody crawling under a ceiling into it and might put the eyes of
somebody standing in water under it.

The seat is the plugin's own: a thing of the game's that shows nothing, cannot be hit, is never saved and is gone
the moment its sitter is off it, whether they got up, were hurt, died, were taken elsewhere, left the server, or
the plugin stopped. They rise where they sat. Where the game or another plugin will not have them seated, nobody
sits and nothing is left behind. Sitting down and getting up are sounded and shown to those near, as any act is.

A guard that has a rule of its own for a player who gets onto something is asked that rule first, about the place
where the seat will be. WorldGuard has two: it has a player off anything they get onto where they may not build
and neither riding nor interacting is allowed, and off it wherever either is denied; and it counts getting onto
something as a move to where that is, so it has them off it where they may not enter. Either way it tells them so
in chat. Where a world's regions are switched off it guards nothing, and whoever it lets pass everything passes.
Asked first, in that order, no seat is begun where it would refuse, nothing is paid, and the holder is told once by
this plugin as for any refused click. GriefPrevention has no rule about sitting; it is not asked, and in a claim somebody sits as
anywhere. Nobody is asked by a made-up click: sitting down is no click on anything.

Each has a permission of its own (`obtuseloot.verb.peal`, `obtuseloot.verb.rest`, `obtuseloot.verb.perch`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_peal`, `verb_rest`, `verb_perch`).

### Set by me, for the owner to change

- Peal rings at most eight bells at once and reaches no further than 16 blocks, through walls as sound does.
- Peal asks about a bell as a block used. A guard that lets strangers ring bells lets the ability ring them, and
  one that does not, does not.
- Rest takes off one to three nights, and nothing from somebody awake for less than a day. On a server that wants
  its players hunted by phantoms the permission takes the act away.
- A seat lasts 30 seconds to 5 minutes, and ends at the first hurt of any kind.
- A seat is asked about with WorldGuard's own two rules for getting onto something (may build, ride or interact
  there; may enter there) and with no other question; beside any other guard nobody is asked.
- A bell in a GriefPrevention claim is rung with the trust for chests, which is GriefPrevention's own rule for a
  hand on a bell. The claim is asked directly, so nothing is written to the holder when it says no.
- The costs: peal 60 ticks and five for every block of reach, rest 100 and a hundred for every night, perch 40 and
  one for every second it may last.

### Known limits

- A ringing or a seating that another plugin calls off when the game announces it has been paid for by then, as a
  watering is: the act is weighed before it is announced.
- The test world of the evolution runs has no bell and nobody there goes without sleep, so peal and rest are not
  done there. A seat is taken there on a click by whoever stands on the ground, and paid for, and earns nothing
  ([open-ended evolution](open-ended-evolution.md)).
- While seated the player is, to the server, a little below where they stood, as on any seat of the game's. A
  server that stops without warning while somebody sits has them saved there; they are in no block that can
  smother them, and stand up out of it.
- What a seated player looks like on a real screen is not seen by me: the test players have no screen.
- A server that turned GriefPrevention's guarding of containers off lets anybody ring a bell by hand; the ability
  still asks for the trust there, as it does for a chest.
- That a seat is refused while the holder's eyes are elsewhere (a view from a shot or a creature) is covered by no
  check: the unit tests have no stage, and the test players are not sat down while they look through something.
- A crawling holder and one standing in water are refused by a rule read from the game's code and held by a unit
  test's stand-in; neither was tried on a server.

### Seen on a server

On Purpur 26.2 with two protocol players, on the build after the third review (the kit's README has each check and
each run):

- **Bells:** three bells within reach rang, announced as rung by the holder, and one further off hung still; notes
  were shown to both players and nothing was said. No bell in reach: nothing spent. A bell that swung already was
  left alone and cost nothing. A plugin that lets no bell be rung: none rang, nothing was shown, and the act had
  been paid for (the limit above).
- **Sleeplessness:** a holder awake for over three days had one night taken off; one given more nights than they
  had been awake had the count put to none and not below; one awake for less than a day kept it and paid nothing.
- **A seat:** a click sat the holder down six tenths of a block lower on a seat of the plugin's own, shown to both
  players and not told. A sneak, a hurt and the end of its time each had them on their feet where they sat, with
  no seat left; taken elsewhere or dead, no seat was left behind either. A plugin that will not have them seated:
  nobody sat, nothing was left, and the act had been paid for. Sneaking when asked: not sat down, nothing paid.
- **Whoever is denied one of the three permissions** rings nothing, keeps their sleeplessness, and is not sat down.
- **Beside WorldGuard:** on guarded ground the hand rings no bell and neither does the ability, with nothing paid
  and nothing said. A stranger is refused a seat there by the plugin's one line with nothing in chat; sits outside,
  just outside though their click lands inside, where the region allows interacting, and where it allows riding;
  a member is refused where the region denies riding and sits once it does not. Whoever WorldGuard lets pass
  everything sits. Whoever this plugin lets pass is not asked about, and WorldGuard has them off the seat in its
  own words, paid for (the limit below).
- **Beside GriefPrevention:** the bell as beside WorldGuard, and GriefPrevention writes nothing. A stranger sits in
  somebody's claim as outside it, also on a block the claim keeps from a stranger's hand.
- The guard checks fail on the two earlier builds where the first and the second review found the faults, and the
  note-block check fails on the build it was written against.

The whole kit on that build: 442 of 442 on files, SQLite and MySQL, 63 of 63 beside WorldGuard, 60 of 60 beside
GriefPrevention.

### What the reviews found

Two reviewers read the round before anything was run on a server, one against the game's and the guards' code and
one against this plugin's rules, its tests and its checks. Eleven findings, two of them the same.

- **A seat taken in a WorldGuard region was paid for and then refused, with WorldGuard's line in chat.** WorldGuard
  has a player off anything they get onto in a region where they may neither build nor interact; as first written
  the seat asked nobody. My first fix asked about the ground underfoot as a block used; the second review, below,
  showed that to be the wrong question.
- **A bell in a GriefPrevention claim: the refusal was written to the holder in chat, for every bell and at every
  try.** The question went to GriefPrevention as a made-up click, and it answers a click on a bell it will not have
  rung by telling the player. For an ability that answers a creature taking notice, in a claim with bells, that is
  a line of chat for each bell each time. The claim is now asked directly for the trust GriefPrevention itself
  wants for a bell, which says nothing. The same change closes a gap for a server that has turned the made-up
  clicks off: there a bell in somebody else's claim would have rung.
- **Somebody crawling under a ceiling, sat down, had their eyes in it; somebody standing head-out in water might
  have had theirs under it.** A seated player is six tenths of a block lower and upright. Only somebody who stands
  upright and in no water is sat down now.
- **The puff for sitting down was drawn under the floor,** because the place was read after the player was seated.
  It is read before.
- **The guard check for bells could not pass:** the hand it measures the ability against clicked the top of the
  bell, which rings no bell. It clicks a side the bell swings toward now, and also holds that nobody says anything.
- Three smaller ones about the checks (a comment that claimed a line no code says, a check named for two players
  that looked at one, and nothing that rang a bell which swings already), a comment that had come between another
  method and its description, and a list of documents and counts the round had not reached yet. All put right.

A second reviewer then read the fixes, and found the first of them wrong in both directions. Asked as a block
used, the ground went to WorldGuard as a question about that block, which it answers by the block's own flag: a
region that denies riding, a holder on a trapdoor in a region that allows using things, a region that begins at
the feet, all let the question through and then had the holder off the seat, paid for and told in chat as before.
And the same question went on to GriefPrevention as a made-up click, which GriefPrevention answers by its rules for
clicks: on a pumpkin, a cauldron, a bed, a beehive and two dozen other blocks in somebody else's claim it refused
the seat and wrote its own line, though it has no rule about sitting at all. A seat now has a question of its own
(`Ask.sit`): WorldGuard is asked what its own listener asks, about the seat's place, and nobody else is
asked anything. The guard check for the seat was widened to match: a stranger refused on guarded ground, seated
where the region allows interacting or riding, and a member refused where it denies riding.

A third reviewer read that question against WorldGuard's code, line by line, and found it wrong in one place and
short in another:

- **In a world whose regions are switched off, every seat was refused.** WorldGuard's listener looks first whether
  the world has regions at all and does nothing where it has none; the question I had written did not look, and
  what it asked answers no in such a world. An ordinary player could not have sat down anywhere in a resource or
  minigame world on a server that runs WorldGuard. The plugin now looks first, as the listener does.
- **WorldGuard has a second rule for getting onto something, which was not asked:** its entry flag. A player who
  stands where they may not enter (the flag was set while they were inside, or they woke there) and may build or
  ride there would have had the seat begun, paid for, and called off by WorldGuard in its own words. It is asked
  now, unless WorldGuard's watch on moving is switched off, in which case WorldGuard does not apply it either.
- **Nothing ran the question in a unit test.** The test used hand-written stand-ins for the hook and never the
  reflection behind it. It runs now, against stand-ins with WorldGuard's names and shapes in the test tree: what is
  asked, in which order, about which place, and each answer. The act's own test now holds the place asked about to
  where the holder stands.
- **A failure while the seat was asked about took WorldGuard away for every other question too.** Now that one
  question is given up, the log says so once, and blocks and creatures are asked about as before. A WorldGuard that
  has not what the question needs is named when the server starts.
- The guard check gained five cases after it had run: a stranger one block outside the region, whose click lands
  inside it, sits; whoever WorldGuard lets pass everything sits on guarded ground; whoever this plugin lets pass is
  refused by WorldGuard in its own words and has paid (the limit below, shown); a stranger refused again once both
  passes are taken back; and beside GriefPrevention a stranger sits on a note block in somebody's claim, which is
  one of the blocks it keeps from a stranger's hand.

Left as limits, above and below: the refusal while the holder's eyes are elsewhere is covered by no check, and the
two new refusals (crawling, in water) are held by a unit test's stand-in only.

- What WorldGuard does in a world with its regions off, where it will not have somebody enter, and with its watch
  on moving off was read in its code and is held by the unit test's stand-ins. No server run has a world set up
  like that. The same goes for a region that begins at the feet or ends under them: the unit tests hold the place
  asked about, no server run does.
- Whoever WorldGuard takes for another plugin's made-up player passes with WorldGuard and is asked like anybody
  here. No such player clicks with an item.

- A holder whom this plugin lets pass every guard (`obtuseloot.protection.bypass`) but WorldGuard does not, and a
  server that has turned the direct questions off (`protection.hooks`), are not asked about: there WorldGuard has
  them off the seat itself, paid for and with its line. The same holds for a WorldGuard so old or so new that its
  rule cannot be asked the way 7.0.19's is.
- The question to WorldGuard reaches into more of its code than the plugin's other questions do. If a later
  WorldGuard changes those parts, or the question fails while it is asked, seats are no longer asked about, the log
  says so, and nothing else is lost.

## A creature kept young, the ender chest anywhere, and the way back (2026-12-29)

Three more plain acts, each done with something the game itself has: what its golden dandelion does to a young
creature, the ender chest every player owns, and small lights shown to one player alone. Nothing has to be
downloaded. Each was first held against the 41 hand-made abilities and the 45 acts there were, and none of them
does any of this.

**keep** (Springkeeper, a tool, on a click on a creature). A young creature the holder clicks is kept young: it
stops growing, as when the game's golden dandelion is used on it. One that is kept young already grows on again.
Either way its youth begins again, as with the flower: one let grow has the whole of its growing before it. An
ability can also be of one way only: it only keeps young (Lasting Youth), or it only lets grow (Growing Season). It
is done only where the flower in a hand would do it: for a young creature of a kind the game lets be kept young,
tadpoles, young hoglins and young sulfur cubes among them; so not for a grown one, not for a villager or a skeleton
or zombie horse (which the game itself excepts), not for a young zombie, piglin or zoglin (to which the flower does
nothing), and never for a player. Like the flower, it is not used on a creature twice within two seconds, whoever
used it first: so a flower in the holder's other hand at the same click is used by the game and not undone by the
ability a moment later. Where nothing would be done, nothing is spent.

The creature is asked about as one the holder tends, like a hand that feeds it, and somebody else's herd in a
guarded place is left as it is. A click never reaches somebody else's tamed creature at all. In an evolved ability
the same act can answer a blow; a blow that landed was let through by whoever guards the place, and nobody is asked
again. It is then announced exactly as the game announces its flower used by a player
(`PlayerToggleEntityAgeLockEvent`), with a copy of what the holder has in their main hand in the flower's place,
and a plugin that calls it off is obeyed: nothing changes and nothing is shown. As the game does for a creature its
flower keeps young, the world no longer lets go of it when nobody is near. No flower is made, needed or used up.

**stash** (Deep Pockets, on a click). The holder's own ender chest opens before them wherever they stand. It is
the game's own chest and the game's own screen: what is in it is theirs, what they put in or take out is in or out
of their ender chest, and closing it is all it takes. Like a bench, it only ever opens when asked for by a click
(a screen that opens by itself takes the game out of somebody's hands), never over another screen, and an item
whose every click the game takes neither begins with it nor inherits it. A click on something that opens a screen of its own opens that. No block is
touched and nobody's ground is used, so no guard is asked; a plugin that will not have the screen opened is
obeyed, and then nothing is shown to have opened.

**trail** (Ariadne's Thread, boots, for as long as they are worn; or for 30 seconds to 5 minutes when an
ability sets it off). The way the holder came is marked behind them with small lights that only they are shown: a
pale one for every two blocks or so of the last 16 to 128 blocks, and one brighter light that runs along them from
the holder back to where they came from, again and again, so the line can be told from its direction. The two
lights nearest the holder are left out, so nothing glows under their feet, and none is shown from further off than
32 blocks. Walking, riding and boating leave lights where the holder was; a jump leaves none in mid-air, and a
long fall or flight leaves one every eight blocks so the line is not broken. Whoever went faster than a walk has
their lights further apart and so more of the way marked.

Nothing in the world is changed and nobody else sees anything of the way itself, so nobody is asked. The
beginning and the end are sounded and shown to those near, as any act is; one that ends with its holder's death or
their leaving ends without a word. A death wipes the way: the lights begin again from where the holder is next, for
boots still worn, and one that was to run out is over. A death another plugin calls off changes nothing. Another
world, or being taken more than 64 blocks at once (a teleport), wipes the way too, and whatever marks it goes on
from there. Leaving the server ends it. Of two worn items that mark the way, the longer has its way; and while an
item keeps so much marked, marking as much or less for a time is not done and costs nothing. A longer one for a
time is done: the way is marked further back until it runs out.

Each has a permission of its own (`obtuseloot.verb.keep`, `obtuseloot.verb.stash`, `obtuseloot.verb.trail`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_keep`, `verb_stash`, `verb_trail`).

### Set by me, for the owner to change

- Keep needs no golden dandelion and uses none up: the ability stands in for the flower.
- Keep is asked about as tending. A guard that lets strangers feed animals lets the ability keep one young, and one
  that does not, does not.
- Keep does all the flower does to a creature (kept or let go, youth begun again, the world's hold on it) and
  shows its own lights for it, not the flower's.
- Keep can answer a blow in an evolved ability, and then nobody is asked, as for every act a blow sets off.
- The ender chest opens only on a click, and the rest after it is long (ten seconds), since it is a chest carried
  everywhere. A server whose ender chests are meant to be reached only at a block takes the act away with its
  permission.
- A trail marks 16 to 128 blocks, a light for every two; it is shown from no further than 32 blocks; a timed one
  lasts 30 seconds to 5 minutes.
- A trail is shown to its holder alone.
- The costs: keep 40 ticks, stash 200, trail 100 and one for every second it may last.

### Known limits

- A keeping-young or a screen that another plugin calls off when the game announces it has been paid for by then,
  as a watering or a refused bench is: the act is weighed before it is announced.
- The announcement carries a copy of whatever the holder has in their main hand as the item used, and names the
  main hand, though the ability's item may be in the other hand or worn. A plugin that reads the item to learn
  whether a golden dandelion was used sees that item there: the ability's own, another, or none.
- The game's own two-second wait after its flower cannot be set by a plugin. The ability keeps to it after any use,
  its own included; the game's flower, used by hand within two seconds after the ability, is not held back.
- That a young sulfur cube is kept as the flower keeps it, and a young piglin or zoglin left, is read from the
  game's code; no check has one.
- The test world of the evolution runs has nothing young, so keep is not done there. The ender chest is opened
  there on a click and the way is marked, each paid for, and neither earns anything
  ([open-ended evolution](open-ended-evolution.md)).
- What the lights of a trail look like on a real screen is not seen by me: the test players have no screen. They
  are told where each light is, and that is what the checks read.
- Lights are shown again every half second for as long as the trail lasts: up to 64 small packets each time for
  the longest trail, to its holder only.
- The way is not kept over a death, a change of world, a teleport of more than 64 blocks, leaving, or a restart of
  the server.
- The brighter light takes the place of the pale one where it is, and moves on by two lights every half second
  among those near enough to be shown.
- A light that runs out and a sky of one's own were, until this round, ended by a death another plugin then called
  off. The review of this round found the trail written the same way; all three now end only with a death that
  takes place or with another world.
- A swimmer or somebody climbing is in the air as far as the trail knows, and leaves a light only every eight
  blocks.

### What the reviews found

Two reviewers read the round before anything of it had run on a server: one the plugin's code against the game's,
one the server checks and these documents against the code. A third then read what the fixes changed.

- **A trail for a time beside boots that keep at least as much marked was paid for and changed nothing.** The act
  refused only while another timed one ran. It now also refuses while an item keeps as much or more marked; a
  longer one is done. Held by a unit test.
- **A death another plugin calls off wiped the trail**, as it ended a light that runs out and a sky of one's own
  since rounds 9 and 11: all three were ended where every death is first heard of, called off later or not. They
  now end only with a death that takes place or with another world; a trail's lights in another world wipe
  themselves. Held by unit tests for all three.
- **The brighter light was missing most of the time on a long trail**: it ran on along lights too far off to be
  shown. It now runs among those that are shown. Held by a unit test.
- **Keep did less than the flower**: it set the flag and the world's hold and left out that the creature's youth
  begins again and that the game takes no second use for two seconds. With the game's flower in the other hand at
  the same click, the game kept the calf young and the ability let it grow again a tick later, the flower spent
  for nothing. Both are now done as the game does them; R21-3 and R21-9 hold them on a server.
- **The announcement carried the holder's real item**, which a listener could have changed in their hand. It
  carries a copy, as the game's does.
- **What is kept young was described wrongly and one kind too many was kept.** Young hoglins and axolotls were
  kept all along (they are animals to the server), and tadpoles could have been and now are. R21-8 holds the
  tadpole and the hoglin.
- **A fix made on a reviewer's word was wrong, and the next review caught it.** The second reviewer of the first
  pass read that the flower does nothing to a young sulfur cube, and I left sulfur cubes out without reading it
  myself. The game reaches the flower for them through the kind they descend from: it does keep one young. They
  are kept again, as in the first state.
- **The refusal beside worn boots compared blocks where the way is counted in lights**, so a timed trail one block
  longer than the boots keep was still paid for and added no light. It compares lights. Held by a unit test.
- **One server check could not pass and half of another could not fail** (the probe pinned every creature to the
  world), two "nothing is shown" checks had nothing beside them showing the light is ever seen, and the guard check
  read as if it held the plugin's own question. All were put right before the first run
  ([the kit's README](../server-tests/release-readiness/README.md)).
- Said and not changed: a teleport inside one world joined two places nobody walked between (now wiped beyond 64
  blocks at once); what the document left out about blows, tamed creatures and which hand the announcement names
  (now said above).

### Seen on a server

On Purpur 26.2 with two protocol players, on the build after the third review (the kit's README has each check and
each run). Every check of this round was written, and read by a review, before its first run, and all passed at
that first run:

- **Kept young:** a calf the world could still let go of, clicked with the item, was young, kept young and held by
  the world, announced as the game announces its flower, with a halo of wax shown and nothing said. One set two
  seconds from grown was as far from grown three and a half seconds later. Touched again it grew on from the
  beginning of its youth and, its age run down, grew up. A grown cow, a young villager, a young zombie and (with an item that only lets grow) a calf that grows already
  were left, with nothing spent and no window opened. A tadpole and a young hoglin were kept as the flower keeps
  them. With the game's own flower in the other hand at the same click, the game kept the calf, the flower was
  spent once, and the ability did not undo it.
- **The ender chest:** a click opened the holder's own ender chest before them alone, with a ring shown and nothing
  said; sticks laid in it lay in their ender chest afterwards and in nobody else's. It never opened by itself, and
  a chest that was clicked opened as a chest with no ender chest over it.
- **The way back:** boots that mark the way showed their holder, after sixteen blocks walked, pale lights along the
  line walked a third of a block over the ground and a brighter one running along them, none within two blocks of
  their feet, and showed the player beside the way none. The boots taken off, no light more. One set off by a sneak
  was paid for, marked the way, and marked nothing after its holder died.
- **A plugin that will not have it:** the calf went on growing and nothing was shown; nothing opened, no screen was
  sent and nothing was shown. Both had been paid for (the limit above).
- **Whoever is denied one of the three permissions** keeps nothing young, gets no ender chest and has no way
  marked, and pays nothing.
- **Beside WorldGuard and beside GriefPrevention:** a stranger's click on a calf in guarded ground kept nothing
  young, cost nothing and announced nothing, and the guard said its own line; outside it the calf was kept. The
  stranger's own ender chest opened in the guarded ground, as an ender chest placed there would for them.

The whole kit on that build: 462 of 462 on files, SQLite and MySQL, storage passed on all three, 66 of 66 beside
WorldGuard and 63 of 63 beside GriefPrevention; the unit tier (1,309 run) and the slow tier (56 run) with no
failure.

Not seen anywhere: what any of it looks like on a real screen; a trail in the saddle, in a boat, through a fall or
across worlds; a trail that runs out by its time (unit tests hold these, but for the change of world).

## An animal in the mood, a boat where one swims, and armor stands that strike a pose (2026-12-29)

Three more plain acts, each done with something the game itself has: what the right food does to a grown animal,
its boats, and the armor stands players put up. Nothing has to be downloaded. Each was first held against the 41
hand-made abilities and the 48 acts there were. That took one idea out before it was finished: the holder's pets
sitting down and getting up together, which the hand-made Pack Order already does (what looking at it brought to
light is below).

**court** (Matchmaker, a tool, on a click on a creature). A grown animal the holder clicks is put in the mood to
breed, as if they had fed it; or it and the nearest other of its kind within 8 blocks. What follows is the game's:
two in the mood find each other, have young, and rest as after any breeding, and the holder is who bred them. It is
done only where the right food in a hand would do it: for a grown animal that is ready, so not for a young one, one
that has bred lately or one that is in the mood already; not for a tamed one that is hurt, or a wild one of a kind
that is tamed (food heals the one and tames the other); not for an ocelot that does not trust, a turtle with an
egg, an armadillo that hides, a panda that is frightened or lies on its back, or a horse that carries somebody.
Nor for a wolf that sits where it was told to, which finds no partner; and a click tells one's own to sit or to get
up, so one that sits gets up for the click and is put in the mood, and one that stands sits down and is not. (Of two
cats one may sit, since the other goes to it.) Never for a mule, a parrot, a polar bear and the
others that have no young, for a villager, or for a monster. An ability that needs two does nothing where there is
no other. Where nothing would be done, nothing is spent.

The animal is asked about as one the holder tends, like a hand that feeds it, and so is the other one, each by
itself. In an evolved ability the same act can answer a blow; the creature struck is then not asked about again,
and the other one is all the same. Each is then announced exactly as the game announces an animal that was fed
(`EntityEnterLoveModeEvent`), and a plugin that calls that off is obeyed: that animal is left and nothing is shown.
No food is needed or used up.

**skiff** (Nutshell, on a sneak). A boat is under the holder where they swim: a cherry one, or whatever wood the
line has come to. It is the game's own boat and is steered as any boat is, so nothing about how the holder moves is
the plugin's. It was no item before and is none after. When they are out of it, however they came to be, it is
gone, also where they went through a portal in it. It cannot be broken, so nobody takes a boat out of it. Others
may get in beside the holder as into any boat, and are in the water when the holder leaves.

It is done only for somebody who swims at the top of open water. Whoever has ground under their feet, whoever's
feet are not in one of the three highest blocks of the water, and whoever has no room there for a boat and
themselves in it gets none, and nothing is spent. Nobody can sit in a boat and crouch: the game has them out of it at
once. So the boat comes when they let go of the crouch that asked for it, at the top of the water. In water a crouch
is also the way down, a fifth of a block with every tick, so it comes also for somebody whose feet are up to ten
blocks further down by then; whoever is deeper, or out of the water, has none, and the ability has been used.

To the guards the boat is one the holder sets down and gets into (`Ask.launch`, [protection](protection.md)): they
are asked when the ability is weighed and again when the boat comes, since a swimmer drifts. The boat is then
announced as the game announces one that is set down (`EntityPlaceEvent`), and the getting in by the game itself. A
plugin that calls off either is obeyed: no boat is left behind.

**pose** (Living Statues, on a click on a block). The armor stands within 2 to 8 blocks of the holder, eight of
them at most, strike a pose, all the same one, and turn into it within half a second before everybody's eyes. The
pose is the ability's own. Head, body, each arm and the legs are a dial each, with eight or ten places, next to
each other where the poses are alike. A line hands its pose down, and a birth that turns one dial moves one limb, nearly
always by a little (each arm and the legs have one step that is a long way): so kin stand alike, and two lines stand the less alike the longer they have been apart. There are 51,200
poses. The item says its pose as five numbers, so that two can be compared.

Where all of them have the pose already, each stands again as it did before any ability's pose was on it. What it
stood like is kept with the stand and survives a restart of the server; if somebody has arranged it since, that is
what it goes back to. A stand without arms is given arms, or half the pose could not be seen; they are taken back
with the pose, unless it has been given something to hold.

It is done only when asked for by a click, and only to stands a hand would be let at. Hidden ones, markers and those
that cannot be hurt are somebody's machinery and are left, as is any that another plugin has marked as a figure of
its own; whoever plays in adventure mode poses none. Guards take a hand on an armor stand for building there, so
each stand is asked about by itself with a question of its own (`Ask.arrange`,
[protection](protection.md)): one that is refused stands as it stood and the others strike the pose.

Each has a permission of its own (`obtuseloot.verb.court`, `obtuseloot.verb.skiff`, `obtuseloot.verb.pose`), which
everybody has unless it is taken away, and a rest that a server may set (`verb_court`, `verb_skiff`, `verb_pose`).

**Pack Order,** a hand-made ability from before this round, had a fault that came to light when "muster" was held
against it. The server gives a pet the order to sit even if another plugin will not have it sit
(`EntityToggleSitEvent`). Such a pet did not sit, and yet followed its owner no more, until it was told again; and
if the other plugin objected only for a moment, it sat down after all. Now a pet that does not do as it was told is told to do as it does, and goes on following.

### Set by me, for the owner to change

- Court needs no food and uses none up: the ability stands in for it, at a rest of ten seconds, or fifteen for two. The
  game's own five minutes between two breedings hold for every animal, so a herd grows no faster than by hand; it
  grows without wheat.
- Court is asked about as tending. A guard that lets strangers feed animals lets the ability do it.
- A boat of one's own is never kept, never an item, and gone when its holder is out of it, passengers or not.
- The boat's wood is what is inherited and changes nothing but its looks; bamboo is a raft.
- A pose is asked for by a click only, reaches at most 8 blocks and at most eight stands, and all of them strike the
  same one.
- A stand that has no arms is given them for as long as the pose lasts.
- The boat comes at the end of the crouch that asks for it, and from up to ten blocks down.
- The costs: court 200 ticks for one and 300 for two, skiff 100, pose 40 and five for every block it reaches.

### Known limits

- A mood or a seat that another plugin calls off when the game announces it has been paid for by then, as with the
  acts before: the act is weighed before it is announced.
- Goats, pandas and whatever else has rules of its own for its young keep them: they are put in the mood, and what
  comes of it is the game's to say (a panda wants bamboo nearby).
- A click on a tamed horse gets the player onto it, and that is all such a click does: a horse is put in the mood
  only by an evolved ability that answers something else.
- On Purpur a server may set how long a player waits between two breedings of a kind
  (`animal-breeding-cooldown-seconds`). Nothing outside the server's own code can ask about that wait. A birth that
  comes of this act begins it, as any does; while it runs, two that are put in the mood have no young, and the item
  has paid. The setting is off unless somebody turns it on.
- A boat that is moved to another world in any way is gone, and whoever was in it goes on without.
- A hoglin can be bred by hand and is left by this act, since it is a monster to the server.
- A boat in a current, on a bubble column or under a waterfall does what any boat does there.
- A stand whose chunk is unloaded, or a server that is killed, in the half second in which it turns leaves it
  between two poses, and that is then what it goes back to. A server that is stopped finishes the turn first.
- A plugin that guards armor stands only by the change of what they hold (`PlayerArmorStandManipulateEvent`) is not
  asked: nothing in a stand's hands changes. A click on the stand is what is asked about.
- The test world of the evolution runs has no animals to breed, no water and no armor stands, so none of the three
  is done there ([open-ended evolution](open-ended-evolution.md)).
- What any of it looks like on a real screen is not seen by me.

### What was found before anything ran

- **Armor stands were refused everywhere.** The pose first asked about a stand as about a creature tended. That
  question refuses every armor stand by itself, before anybody is asked, because it is no creature: the act would
  have done nothing on any server. The ability's unit test answers that question itself and passed. I found it while
  reading the guards' code for the documents. A stand now has a question of its own, held by a unit test that runs
  the real one.

### What the reviews found

Two reviews read the round before anything ran on a server, one the code against the game's, one the checks and the
documents. What they said about the game was read again in the server's own code before anything was changed.

- **The boat was gone a tick after it came.** The server tells of a crouch before it marks the player as crouching.
  The act looked at that mark to see whether a crouch asked for the boat, found none, and the game had the holder
  out of the boat at its next tick. The unit test set the mark first, as no server does, and passed. The boat now
  comes when the crouch is let go of. What had kept crouching holders in their boat, by calling off the game's
  getting out, is gone; it would also have held on to somebody another plugin was sending elsewhere.
- **The same fault was in an act from round 6b.** A look from elsewhere (`view`) that a crouch asked for was over a
  tick later, by that very crouch. None of the abilities to start from asks for one by a crouch, but evolved ones can.
  It now takes its holder for crouching until a tick has looked. The ride on a shot reads the mark the same way
  without the fault, since no crouch begins one; but it kept a crouching rider on the shot when another plugin sent
  them elsewhere, and no longer does.
- **A portal left a boat behind.** The game makes a boat anew in the other world after its passengers have arrived
  there, and by then the plugin had let go of the first. A boat with the plugin's mark that the plugin is not just
  making is now taken away at once.
- **Setting a boat down was nobody's business.** The guards were asked about the seat only. WorldGuard has a flag for
  setting down vehicles, GriefPrevention wants the trust for things that hold things, and the game announces a boat
  that is set down. All three are now heard.
- **A click on one's own dog** told it to sit and put it in the mood in one go, for nothing. A frightened panda was
  put in the mood, which no food does.
- **There was too little room asked for:** a boat could come where the holder's head was then in the ceiling.
- Which others are nearest, and how many are taken at most, was decided in the one class no unit test reaches; it is
  decided where they do reach now.
- **Checks that could not fail, or not pass.** The check of Pack Order would have passed on the build with the fault;
  the one of the wolves clicked the other player's, whose pets a click does nothing to, and healed the hurt one by
  taming it; others did not make sure that the holder was in the water, or that the item had paid. They were
  corrected before their first run.
- The documents gave court half the rest it has.

A third review read what came of the first two, and found that one repair had broken something that worked. All of it
was read again in the code before it was changed.

- **A player who hung in the air when the server was killed would not have been let down.** `hold` writes on the
  player how they flew before, and gives it back when they are next seen. The repair of the ride on a shot added a
  method of the same name that takes a player, and Java chose that one for the old call from then on. Nothing would
  have said so: no test and no check of the kit covered it. The method has another name now, and the kit has a check
  (R23-29) that fails on the build with the fault.
- **Holding the crouch would have cost the boat.** A swimmer who holds it for more than two thirds of a second is
  too far down for the first question, which was asked again unchanged. The test player did not sink; it does now, as
  a player's game has it.
- The boat of the portal check would have passed over the portal, a twenty-fifth of a block above it.
- Sitting cats were left like sitting wolves, though the game pairs them where one stands.
- The documents had the wait between breedings on Purpur wrong, and a rule for boats at the world's spawn that the
  game does not have. That rule is gone from the plugin as well.

### What the first runs on a server found

- **Armor stands were still refused everywhere.** The question of their own was put to other plugins as two events, a
  hand at a spot on the stand and a hand on it. The server keeps one list of listeners for both, so the plugin's own
  listener, which reads the answer and takes the question back, was called twice for the first: the second time it
  found the question taken back and read that as a no. The unit test called each method by hand, once, and passed. One
  event is asked now, which every listener to either hears, and the test calls listeners as the server does.
- **A boat taken through a portal was removed while the server was still moving it.** The rider arrives first, and the
  plugin let go of the boat at that moment; the server then went on with a boat that was gone. No boat was left
  behind, but the server's log had a fault each time. The boat goes a tick later now.

A fourth review read these corrections, and those of the third review, which nobody had read yet. It found no serious
fault, and this:

- **A guard that listens only for a hand at a spot on a creature was not asked.** Every click on a creature is that to
  the server, and this plugin asked about a hand on it, which such a guard does not hear. So it has been for every
  act that tends a creature since claims are obeyed; I know of no plugin that listens only that way. The question is
  now the event a click is, which every listener to either hears (R23-8).
- If another plugin takes the boat away while the game moves it to another world, the game goes on with a new one all
  the same, and taking that one away would have logged a fault. It is taken away without one.

### Seen on a server

On Purpur 26.2 with two protocol players (the kit's README has each check and each run). Every check was written
before its first run, and most were read by a review before it as well (not R23-29, nor what the third review had
changed in R23-11 and R23-27, nor the two the fourth led to). What failed at first is above. Then all passed:

- **In the mood:** a cow clicked with the item, and the nearest other, were in the mood as if that player had fed
  them, with hearts and leaves shown and nothing said; left alone they had one calf, and the holder was who bred
  them. One that had just bred, a calf, a villager, a zombie, a polar bear, a wild wolf, a hurt one of the holder's
  own and one that stood were left with nothing spent. Their own wolf that sat got up for the click and was put in the
  mood.
- **The boat:** a swimmer who held the crouch for 0.9 seconds, three and a half blocks down by then, was in a cherry
  boat at the top of the water once they let go, and stayed in it. They steered it; eight blows of another player did
  nothing to it; the next crouch had them out and it was gone. Whoever died in a raft left none. Steered into a portal,
  its holder was in the End, in no boat, and there was none in either world.
- **The pose:** two stands within reach turned into the item's pose by and by, and one out of reach did not. A
  second click had each stand as it did before. One that somebody had turned in between went back to that, and one
  that was given a stick kept it and its arms. Hidden ones, markers and those not to be hurt were left.
- **A plugin that will not have it:** no mood; no boat, whether the setting down or the getting in was refused. Both had
  been paid for (the limit above).
- **Whoever is denied one of the three permissions** gets none of it and pays nothing.
- **Beside WorldGuard and beside GriefPrevention:** a stranger could pose no stand, court no cow with a fellow in the
  guarded ground, and got no boat in a pool there; nothing was spent. Outside, all three were done, and of two stands
  only the one outside struck the pose.
- **Pack Order:** a pet that another plugin would not have sit was left with no order, and sat where nobody objected.

The whole kit on that build: 493 of 493 on files, SQLite and MySQL, storage passed on all three, 72 of 72 beside
WorldGuard and 69 of 69 beside GriefPrevention; the unit tier (1,325 run) and the slow tier (56 run) with no
failure. The first whole run had two failures, both mistakes of the checks, which the kit's README tells of.

## A ghost of one's own way, the land as a model, and what stood here (2026-12-30)

Three acts that show something, made of the game's own displays: blocks and heads that nobody can touch, hit or stand
on. Nothing has to be downloaded and nothing in the world changes. Each was first held against the 57 hand-made
abilities and the 51 acts there were. The nearest are the way back (recall), which takes the holder along it, the
marked way (trail), which is lights on the ground from now on, and the likeness (lure), which is a body creatures go
for. None shows the holder's own past, the land, or what is no longer there.

**ghost** (Pacemaker, boots, on a sneak). The holder's own head, faintly outlined, sets out from where they were 20
seconds ago (5 to 30 in what evolves) and goes the way they went, as fast as they went it, looking where they looked.
A wisp hangs where it passed. Only the holder sees it. It ends where they were when it was asked for. A race against
oneself, a look at a jump one has just made, or the way through a cave gone over again.

There has to have been a way: one that led four blocks from where it began, so that crouching, jumping or shuffling on
one spot is none, and none where the holder was put somewhere, by a pearl, a portal or anybody's hand (further than 16
blocks in a fifth of a second). Standing still at either end is left out, as is whatever lies further than 48 blocks
from where they are, and the time in which an item had them look from
elsewhere. While one ghost is on its way no other sets out. Where there is no way, nothing is spent. The way is kept
only for those who have such an ability on.

**model** (World in Miniature, on a click on a block, never unasked). The land within 32 blocks of the holder (16 to
64) stands before them as a small model, a block and a half wide and as high as a table, for 20 seconds (10 to 60). It
rises from the middle outward and sinks again. Whoever is near sees it, and on it the holder's own small head, which
goes where they go and looks where they look. North on it is north. It has 16 columns each way, each of the topmost
block there, and the heights keep their proportion unless a tower would make the model taller than it is wide. The
game cannot show water or lava this way, so blue ice and magma stand for them; what lies under snow is snow.

It shows what a bird would see and only land the server has awake. A slab, stairs, a wall, a fence, a door or a carpet
on top is shown as a whole block of what it is made of, and never what it lies on, nor what is under powder snow. Left
out are plants (but not leaves, bamboo, cactus and azaleas), cobwebs, rails, torches, pots, heads and other small
things, much as the game's own map of heights leaves them out, and barriers, which nobody sees. Where the ground before
the holder is a block higher than theirs, it stands on that. It is not set up where a wall stands before the holder,
however thin, nor in the Nether, where the top of the land is the ceiling. It is taken away when the holder is 16 blocks
off.

**ruins** (Mason's Memory, a tool, on a click on a block). The blocks the holder broke, and those a blast took within 32
blocks of them, show themselves where they stood, half as big, for 30 seconds (10 to 60) and within 8 blocks (3 to 12):
the wall a creeper opened, or the pillar one took down and wants back, in the kinds it was made of and turned as it was.
Only the holder sees them. Where a block is set there again, whichever it is, its image goes with a chime; when all are,
it is over. They are left behind when the holder is 24 blocks from where they asked.

The last 256 blocks are remembered, for ten minutes, until the holder leaves the server; a death makes nobody forget.
Only what is solid counts: no flowers, torches or water. No more than 48 are shown at once, the nearest. Where nothing
is missing, nothing is spent.

The ring and the sound with which each begins and ends are for everybody within 32 blocks who may see the holder, as
with the other acts. Only what is shown between is for some eyes and not for others.

All three end when the holder dies, leaves or goes to another world, and when the plugin stops; none is saved with
the world, so a server that is killed leaves none. Each has a permission of its own (`obtuseloot.verb.ghost`,
`obtuseloot.verb.model`, `obtuseloot.verb.ruins`), which everybody has unless it is taken away, and a rest that a server
may set (`verb_ghost`, `verb_model`, `verb_ruins`). No guard is asked: nothing in the world is changed.

### Set by me, for the owner to change

- The ghost is a head and no body. A body would have to be a creature of a kind, and that opens doors: it weighs
  down pressure plates and trips wires.
- The ghost and what stood here are for the holder's eyes alone; the model is for whoever is near.
- A model is only ever asked for by a click, since it stands right before the holder's face.
- The most displays all models and images on a server may be made of together: 2,048. Beyond that none is set up, and
  nothing is spent.
- The costs: ghost 60 ticks and five for every second it goes back, model 100 and five for every second it stands,
  ruins 60 and two for every second.

### Known limits

- A model shows a column by its topmost block and by that block's kind alone: no slopes, no half blocks (stairs are
  planks or bricks as high as a block; what has no whole block of its own, such as a lantern or a sign, is stone), and
  between two columns up to eight blocks of land are not shown.
- A picture that has begun goes on to its end though the item is put away or given to somebody else, at most a minute.
- Under a barrier roof the land is looked for 128 blocks down and no further. If there is none, there is no model, and
  nothing is spent.
- Land that is not awake is left out: at 64 blocks on a server with a short view the edges may be missing.
- A block that a piston, an enderman, fire or another plugin took away is not remembered, nor is one another player
  broke.
- A chest is shown closed and without what was in it. Which chest it was, and what it held, the plugin does not know.
- The holder's head wears the skin the server knows. For a player it has none for (a server that does not ask Mojang)
  the game shows one of its own, and nobody is asked for it.
- The holder's head on the model stands at the edge once they are off the land it shows.
- What any of it looks like on a real screen is not seen by me. That the heads look ahead and stand at the height of the
  eyes is read in the game's own drawing code, not seen.

### What the reviews and a look at natural land found

Two reviews read the round before any of its checks ran, one the code against the game's, one the checks and the
documents. Two more readers, one after the other, read what came of them. What they said of the game was read again in its own code, or tried
on the server, before anything was changed.

- **A model gave away what lay under things.** Under a slab or a chest the first full block was shown: diamonds under a
  slab floor were diamonds on the model. After that was put right, powder snow over a pit still showed the pit's floor,
  because the game's own map of heights leaves powder snow out. One rule decides now what hides what is under it; all
  32,366 states of the game's blocks were put through a copy of it, and none the game counts as the top is missed but
  the barrier, which is left out on purpose.
- **A model stood behind a thin wall** the holder was right in front of, where only whoever was on the other side saw
  it. The whole way to its place is looked at now.
- **The small head on the model jerked.** Told twice where to go, a game makes the last move once more, twice a second
  for as long as the holder stood still. It is told only what is new.
- **A crouch counted as a way.** A few crouches or jumps on one spot made four blocks, and a head bobbed there. The way
  is measured by the feet now, and by how far it led.
- **What was broken in a world that is gone** (a dungeon made for one visit) would have failed every use for the next
  ten minutes, and whatever else that click was for.
- **Every head asked Mojang for a skin** if the holder had none, with a fault in the log when nobody answered. The first
  run on natural land showed it, and the reader of the checks found it at the same time.
- **Uphill there was no model.** One step of ground before the holder refused it, which on natural land is everywhere.
  No check had it, since the kit's land is flat; it was found by asking for models at six places of a natural world. It
  stands on the step now, and a carpet or a slab is no step.
- Walls and fences joined on all four sides were thin posts on the model; barriers were columns of nothing; and the far
  end of a ghost's way was not drawn for whoever has their game show things only near by.
- What let a model stand over a carpet let it stand in a half slab that hung low over its place as well. The last reader
  found that, before the whole kit had run.
- **Three checks could not have passed with a right plugin,** and two might have failed now and then. They were corrected
  before their first run.

### Seen on a server

On Purpur 26.2 with two protocol players (the kit's README has each check and each run). Every check was written
before its first run. All 27 there were by then passed the first time; three more came from the look at natural land and
the later readers. Eight checks fail on the builds before what they stand for was put right.

- **The ghost:** after ten blocks along the lane a crouch sent the holder's head the same way in 42 ticks, for a walk of
  forty, at the height of their eyes and never backward, with wisps behind it. The other player's game was told of
  neither. There was none for whoever had stood still or had been put there by the server, and it was gone with its
  holder's life.
- **The model:** the lane, the grass about it and a gold wall stood before the holder in their places and at their
  heights, in thirteen pieces that covered a block and six tenths each way. They came flat and rose. The holder's head on it
  went where they went. Both players' games had it, until the holder was hidden from the other one. It was gone after
  its ten seconds, and when the holder walked off. A cliff of 124 blocks was as tall as the model is wide.
- **What stood here:** the dirt and the pillar the holder had broken showed themselves where they had stood, the pillar
  on its side as it had lain; not the flower, and not what the other player broke. Each went when something stood there
  again. After a blast of TNT, and one that nothing had made, the images were of the blocks it took, and a death made
  nobody forget.
- **Whoever is denied one of the three permissions** gets none of it and pays nothing.

The whole kit was run on the final build: on files, SQLite and MySQL, and beside WorldGuard and GriefPrevention. Checks of
earlier rounds failed in three of those runs, by mistakes of the script and because a wandering trader came by (the kit's
README tells of each). With that corrected the runs were made again, and all 523 checks have passed in one run on files,
in one on SQLite and in one on MySQL.

## What was checked where

`server-tests/release-readiness` (D1 to D35) runs 41 of the 45 with two protocol players on Purpur 26.2. Arrow Recall,
Shield Shove, Averted Gaze and Hive Friend are covered by unit tests only (`DeedsTest`), because the test players cannot
yet shoot or raise a shield; the last two are the same code as Unhaunted. Clean Blood is the other way round: its unit
test would need the game's registry of effects, so only the server checks it.

## Known limits

- The seven worn abilities are plain additions to an attribute, like Fleetfoot. None touches armor or damage. Whether the
  owner's rule against plain bonuses covers them is the owner's call.
- A new ability is still drawn evenly from everything an item can use, so with 54 entries to draw from a sense, the one kind
  that evolution can rewrite, is drawn about one time in 54 instead of one in 10. (Since 2026-12-31 the starting abilities
  and, at a birth, the evolved abilities that were of use near by are in the draw too, so evolved ones come up more often.)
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
