# Protection: what abilities ask before they act, and how they move players

An artifact's ability can light a fire, call animals, throw a creature or carry its holder somewhere. On a server with
claims that ground may be somebody's, and on a server with an anticheat a player who is thrown looks like a cheater.
This page says what the plugin does about both, what a server can change, and what has not been checked.

In short:

- Before an ability acts on a block, a creature, another player or the place it takes its holder to, it asks whatever
  guards that ground. When the answer is no, the ability does nothing and costs nothing.
- A player is only ever moved in ways the game itself has: one speed set once, a teleport, the ability to fly, the game's
  own size and effects. Each such movement is remembered for a short while, and an anticheat's complaint about a player
  the plugin has just moved can be taken back.

## The five questions

Every act is one of five kinds. An ability picks the kind that fits what it does, so every guard is asked in the same
way whatever the ability is.

| Question | Asked before | Asked as |
|---|---|---|
| build | a block is changed, lit, grown or placed; also asked, to learn whose ground it is, by two acts that change none (a likeness set down, loose things drawn in) | a block placed by hand |
| build, as a break | a block is taken away and nothing put in its place (a fire put out) | a block broken by hand |
| use | a block is worked as a hand would: a door, a furnace | a right click on the block with an empty hand |
| tend | a creature is called, calmed or helped | a right click on the creature |
| harm | a creature or a player is moved, held, weakened, resized or carried off against its will | a blow of no damage |
| enter | the holder arrives somewhere otherwise than on foot | the teleport itself, which follows |

## Who is asked, in this order

The first refusal is the answer. Nobody later in the list is asked.

1. **The plain rules of the game**, which need no plugin. Nothing is done against another player where the world has
   PvP off, or against one who is invulnerable or in creative or spectator mode, and nothing at all to a player the
   holder cannot see. Nothing is done to what is not really a creature: an armour stand, a display, a marker, a mannequin, a figure another plugin put there
   (anything marked `NPC`), or anything invulnerable. Nothing is built or used inside the server's spawn protection by
   somebody who is not an operator. No block is changed or taken away by a holder in adventure mode, in which the
   game lets a hand place and break nothing (2026-12-28). That is douse, soak, Kindle, Nurture and whatever else lights,
   grows, wets, sets down or takes away a block, and a camp, which is asked about as something set down. A door or a lever is still used there, and the two acts that ask about
   building only to learn whose ground it is and change none of it, a likeness set down (lure) and loose things
   drawn in (gather), work there as anywhere.
2. **The plugin's own event**, `obtuseloot.protection.ArtifactActEvent`. See [below](#for-other-plugins).
3. **Claim plugins that are asked directly**, when they are installed: WorldGuard, GriefPrevention and GriefDefender.
4. **The event of the same thing done by hand**, which is how every other claim or region plugin is asked: a
   `BlockPlaceEvent`, a `PlayerInteractEvent`, a `PlayerInteractAtEntityEvent` or an `EntityDamageByEntityEvent` of no
   damage. Whoever cancels it refuses. A block that is taken away and not replaced is asked about as a
   `BlockBreakEvent` instead (below).

**A block taken away is another question than a block put there** (2026-12-28). *Build* asks about the block as if
it were placed where it is, which is right for whatever an ability changes or sets down. For a fire that an ability
puts out it is the wrong question: a fire placed is a fire lit, and guards have rules of their own for that
(GriefPrevention refuses a fire lit near another player and tells the player so in chat; WorldGuard answers by its
`lighter` flag). So a block that is only taken away is asked about as broken by the holder's hand: WorldGuard with
`testBlockBreak`, GriefDefender with `canBreak` alone, GriefPrevention with its own `allowBreak` (which also answers
for ground nobody claimed in a world where it lets nobody build outside a claim, and tells the player nothing; a
version without it is asked for the trust to build), everybody else by a `BlockBreakEvent` that is taken back like
the other questions. The plugin's own event still says `BUILD`.
Only douse asks this way so far. A review found the first form before it was merged.

**What the bypass and the two settings do not overrule.** A few abilities raise an event of the game itself for what
they do, so that loggers and guards see it as they would see a player doing it by hand: Nurture raises the bone-meal
event, Kindle the ignition event. A guard answers that event for itself, whatever this gate was told. A player who
is to act everywhere needs the guard's own bypass too. Seen on a server beside WorldGuard and GriefPrevention with
Nurture; Kindle follows the same pattern and was not run.

**When a guard is asked by event it may speak to the player itself** ("That belongs to ...", "Hey! Sorry, but you
can't use that here."), beside this plugin's line. Asked directly, the guards say nothing.

A player with the permission `obtuseloot.protection.bypass` is held to step 1 only. Nobody has it by default,
operators included.

An answer is remembered for the rest of the tick, so an ability that looks at the same thing twice asks once.

Step 4 has no event for *enter*. The teleport that follows is called with the cause `ENDER_PEARL`, which is the
question claim plugins already answer for a thrown pearl. If it is refused the holder stays where they are, but by then
the ability has been used.

A guard that gives the pearl back when it refuses (GriefPrevention does) gives back one that was never thrown. An ender
pearl that appears in the holder's inventory during a refused arrival is taken again (2026-12-27; before, each refused
blink beside GriefPrevention was a free pearl).

### The questions are taken back

Nothing was placed, clicked or struck when one of the events of step 4 is called. So that plugins that only watch do
not log a block, pay for it or start a fight, the plugin cancels its own question as the last listener, once everybody
has answered. That reaches a watching plugin when all of these hold:

- it watches at the last priority (`MONITOR`), where plugins that log or reward normally watch,
- it ignores cancelled events, as they normally do, and
- it registered its listeners after ObtuseLoot. `plugin.yml` asks the server to load ObtuseLoot before CoreProtect,
  mcMMO, Jobs, CombatLogX, PvPManager, DeluxeCombat, LogBlock and Prism for this reason.

A plugin that acts on these events at an earlier priority, one that was loaded before ObtuseLoot, and one that looks
at cancelled events too still see the question as if it had happened. If that causes trouble on your server, turn
`protection.ask-by-events` off and rely on the direct hooks and the plugin's own event.

## Which act asks what

Base abilities:

| Ability | What it does | Question |
|---|---|---|
| Gentle Harvest | replants what was harvested | build, then the real placement as an event of its own |
| Sapling Promise | plants a sapling where a log was broken | build, then the real placement as an event of its own |
| Kindle | lights a campfire or candle | build, then `BlockIgniteEvent` |
| Nurture | grows a crop one stage | build, then `BlockFertilizeEvent` |
| Twin Doors | moves the other wing of a double door | use, for the other wing |
| Stoke | hurries a furnace | none for the furnace that was clicked; use for any other |
| Shepherd's Call | calls animals of the clicked kind | tend, for each animal that would come; one that is refused stays |
| Soothing Hand | calms an angry animal | tend |
| Mender's Touch, Open Hand, Shared Meal, Companion's Pace, Town Crier | help or tell another player | none: they only help or inform |
| Pack Order, Nursery | act on the holder's own pets and the young they bred | none |
| Marking Strike, Staggering Blow, Grapple Strike, Shield Shove | follow a blow | none: the blow itself went through the game and through every guard |
| Ground Slam | tosses up each creature near where its holder lands | harm, for each; the dive itself asks nobody |
| Returned Fire | sends back a shot the shield stopped | none: whoever shot struck first, and what the shot hits on its way back is the game's own hit |
| Guardian Strike, Smoke Veil, Averted Gaze, Unhaunted, Hive Friend | change whom a creature is after | none: they concern the holder alone |
| Magnet Hands, Reaper's Reach, Arrow Recall, Smelter's Touch | move or change drops that are the holder's | none |
| Light Step and the wards against damage | change the event that set them off | none |

The plain acts of evolved abilities:

| Act | Done to | Question |
|---|---|---|
| toss, hold, size | a creature the holder met | harm, unless a blow between the two set the ability off |
| give | a creature the holder met | tend for an effect the game counts as good, harm for any other; none after a blow |
| swap | a creature the holder met, and the holder | harm for the creature unless a blow set it off; enter for the holder, always |
| put | the holder | enter |
| push, view, show, sound | the holder, or nothing at all | none |
| carry, ride | a creature the holder met | tend, unless a blow set the ability off; a carried creature is asked for again, once a second, wherever its bearer has moved on to |
| tether | a creature the holder met | tend for an animal, harm for anything else; none after a blow |
| lure | the place the likeness stands, and each creature that is after the holder | build, for the place (never on a pressure plate or a tripwire); harm, once for each creature, while the likeness stands |
| recall | the holder | enter, for where they stood |
| gather | loose items and experience | use for the place; build, once for each block a thing lies in (it reaches through walls, so it takes nothing from ground where the holder may not build) |
| guide, lantern, strew | a shot of the holder's own; blocks that are shown and never set | none |
| follow, sky | the holder's eyes, which go with a shot or a creature and do nothing to it; a sky shown to the holder alone | none |
| hitch | the holder, who goes along with a shot of their own | enter: for the shot's place when it is joined from farther than 4 blocks off, and every half second along the way; where the ride ends they arrive as by a pearl, or are back where they got on |
| mimic, tune | the holder, who takes after a creature that is left as it was; notes anybody near hears | none |
| soar, bounce | the holder, who glides by their own steering or is thrown back up where they landed | none: whoever guards a place stops a glider at its edge as they stop anybody walking, and a fall a guard refuses is no landing for a spring and spends none |
| flare | nothing: a burst shown in players' games that never takes place on the server | none |
| weight, slide | the holder, or a creature the holder met | harm for a creature, unless a blow between the two set the ability off; none for the holder |
| reach, tint | the holder: how far their hands reach, and what their own game draws at the edges of their sight | none for the act: every click a longer reach makes possible is asked about as any click is |
| beacon, window | nothing in the world: a marker of which only the holder's game is told, on their own locator bar; walls the holder alone does not see, which stay what they are | none: nothing is done to the thing, the creature or the blocks, and a block of a window is broken, or not, as the block it is |
| stride | the holder, or a creature the holder met: how high it steps for a while | harm for a creature, unless a blow between the two set the ability off; none for the holder. Never done to what the game counts among the enemies of players, to what such a one rides or carries, to a creature that is after a player, or to any player but the holder, whoever would allow it; taken back from a creature that turns on a player while it lasts |
| hush, bench | nothing in the world: the game is answered no when it asks whether sculk or a warden may hear the holder; one of the game's own bench screens opens before the holder | none. A hush stops nothing of anybody else's but their sculk from hearing the holder. A bench is asked of every plugin as the game asks of any screen (`InventoryOpenEvent`), and one that is refused is not shown |
| vantage, gauge | nothing in the world: where the holder's own view from behind stands; a bar at the top of the holder's own screen for the health of a creature they met | none: nothing is done to the creature, and only the holder is shown anything. Never another player's health, and nothing of a creature the holder may not see |
| douse | fires burning in the open near the holder, which go out | build, asked as a block broken (above), for every fire by itself: one the holder may not break burns on, and where none may be broken nothing is done or spent |
| soak | farmland within reach of the holder that is not as wet as it gets | build, as a block changed by hand, once for each plot; it is then announced as the game announces farmland that got wet (`MoistureChangeEvent`), and a plugin that calls that off is obeyed (WorldGuard's `moisture-change` flag does) |
| dye | a sheep the holder met, or a wolf or a cat of the holder's own | tend, unless a blow set the ability off; it is then announced as the game announces a creature dyed by hand (`EntityDyeEvent`, for a sheep `SheepDyeWoolEvent`), and a plugin that calls that off is obeyed. Both guards tried cancel a stranger's click on a farm animal in guarded ground themselves, and then no ability is asked for at all |
| peal | bells within reach of the holder that hang still, which ring | use, once for each bell: one the holder may not use hangs still, and where none may be used nothing is done or spent. Each is then rung the game's own way (`BellRingEvent`), and a plugin that calls that off is obeyed. Beside GriefPrevention the claim is asked directly for the trust for chests, which is its own rule for a hand on a bell, so its refusal is not written to the holder |
| rest | the holder: the game's count of how long they have gone without sleep | nobody: nothing in the world is changed |
| perch | the holder, who sits where they stand on a seat of the plugin's own | a question of its own (`Ask.sit`), put only to a guard that has a rule for a player who gets onto something, and put as that rule: WorldGuard, asked as its own two listeners for it ask (nothing where the world's regions are off; whoever it lets pass everything passes; else may build there, or riding or interacting allowed, and neither denied; and, unless its watch on moving is off, may enter there). Without it WorldGuard has the player off the seat and says so in chat; asked first, no seat is begun. A WorldGuard that cannot be asked this is named in the log and is still asked about everything else. GriefPrevention has no such rule and is not asked. No made-up click is sent to anybody and this plugin's own event is not raised. The seating itself is the game's (`EntityMountEvent`), and a plugin that calls it off is obeyed |
| keep | a young creature the holder met, which is kept young or grows on again | tend, unless a blow set the ability off; it is then announced as the game announces its golden dandelion used by hand (`PlayerToggleEntityAgeLockEvent`), and a plugin that calls that off is obeyed |
| stash | the holder: their own ender chest opens before them | nobody: it is their own chest and no block is touched. A plugin that will not have the screen opened (`InventoryOpenEvent`) is obeyed |
| trail | the holder: lights along the way they came, shown to them alone | nobody: nothing in the world is changed |
| court | a grown animal the holder met, and the nearest other of its kind | tend for each, unless a blow set the ability off, which holds for the one that was struck and not for the other; each is then announced as the game announces an animal that was fed (`EntityEnterLoveModeEvent`), and a plugin that calls that off is obeyed |
| skiff | the holder, who is in a boat of the plugin's own where they swim | a question of its own (`Ask.launch`) about the place where they swim, when the ability is weighed and again when the boat comes: the seat's (as for perch), and whether the player may set a boat down there. For the second WorldGuard is asked what its listener for things set down asks (may they build there, or does the flag `vehicle-place` allow it), GriefPrevention for the trust a boat in the hand needs in a claim (`/containertrust`), any other that is asked directly whether a block may be changed there. (The game's protection of the world's spawn has no rule for boats, and so none is added.) The boat is then announced as the game announces one that is set down (`EntityPlaceEvent`), and getting in is the game's (`EntityMountEvent`, `VehicleEnterEvent`): a plugin that calls off either is obeyed, and no boat is left |
| pose | the armor stands within reach of the holder, whose limbs turn | a question of its own (`Ask.arrange`), once for each stand: one that is refused stands as it stood, and where all are, nothing is done or spent. A stand is no creature and no block, and the guards read take a hand on one for building there: WorldGuard is asked its own question about a hand on that stand, GriefPrevention what its listener for that asks (may this player build there, as for an item frame), any other that is asked directly whether a block may be changed there. This plugin's event carries both the stand and the block it stands in, as `BUILD`. By event it is asked as a hand at a spot on it (`PlayerInteractAtEntityEvent`), which the server also gives to whoever listens to a hand on anything (`PlayerInteractEntityEvent`). Refused without asking anybody: in adventure mode, under spawn protection, a stand that cannot be hurt or that another plugin has marked as its figure |
| ghost, model, ruins | nothing in the world: a head that goes the holder's last way again, the land around as a small model, small images of blocks the holder broke or a blast took | nobody: nothing in the world is changed. The model shows the top of the land that is awake around them, as anyone on a hill would see it, and nothing under it: what a slab, a carpet or powder snow lies on is not shown. Plants one walks through, cobwebs, rails and torches hide nothing from it |
| camp | the holder: where they wake, once, should they die before its time is up | build, as a block changed by hand, for the place where they stand when it is made, though no block is changed: no camp on ground that is somebody else's, and none in adventure mode. The waking itself is put to `ArtifactActEvent` as an arrival (enter) and to nobody else, since no guard has a rule for where the dead wake. A plugin that chose its own place for the dead, before or after, is obeyed, and the camp is kept |
| any act on the holder or on a shot of their own | | none |

"A blow between the two" is one the holder struck, was struck by or blocked, or a shot of theirs that landed. A click is
no such leave, and neither is anything else that sets an ability off. Separately from all of this, a click never lets
an evolved ability do anything to another player or to somebody else's pet.

An evolved ability that borrows what a base ability does asks as that base ability asks.

### When the answer is no

The ability has not been used. No recovery starts, no charge is spent, and nothing is recorded for the item to learn
from: it is neither a success nor a failure. If the player asked for it with a click, one short line above the hotbar
says that the item may not do that here. An ability that goes off by itself says nothing.

An evolved ability made of several parts does the parts it may and leaves the rest out. Only when nothing at all was
done does it count as not used.

Abilities that answer an event which can still be refused, such as a blow, a broken block or a creature noticing the
holder, wait until the event is settled before they do anything to the world. The ones that change the event itself
(less damage, a refused effect, soil that is not trampled, ore that drops smelted) act earlier, while it can still be
changed.

## Settings

In `config.yml`:

| Key | Default | Meaning |
|---|---|---|
| `protection.hooks` | `true` | Ask WorldGuard, GriefPrevention and GriefDefender directly when they are installed |
| `protection.ask-by-events` | `true` | Ask everybody else by the event of the same thing done by hand. `true`, `false`, or a list of kinds: `build`, `use`, `tend`, `harm` |
| `motion.max-speed` | `3.0` | The fastest an ability may throw a player, in blocks a tick. Anything stronger is cut down to it |
| `anticheat.excuse-own-movement` | `true` | Take back an anticheat's complaint about a player the plugin has just moved |
| `anticheat.flag-events` | Vulcan's `VulcanFlagEvent` and `VulcanSetbackEvent` | The events by which anticheats announce a complaint, by class name. Needs a restart |

All but the last are read again by `/ol reload`.

Permission: `obtuseloot.protection.bypass`, default nobody. See above.

`/ol debug protection` shows which claim plugins are asked directly, the settings above, and for each named anticheat
event whether it is listened to and how many complaints were taken back since the server started.

## For other plugins

A plugin that guards something the game's own events do not tell of can listen to the plugin's own event:

```java
@EventHandler(ignoreCancelled = true)
public void onArtifactAct(obtuseloot.protection.ArtifactActEvent event) {
    if (event.getKind() == ArtifactActEvent.Kind.HARM && arena.contains(event.getPlace()) && !arena.fighting(event.getActor()))
        event.setCancelled(true);
}
```

It is called on the server thread before anything has changed, once for each question. `getActor()` is the player
whose artifact is about to act, `getKind()` one of `BUILD`, `USE`, `TEND`, `HARM`, `ENTER`, and `getBlock()`,
`getEntity()` and `getPlace()` say what it is about; `getPlace()` is never null. Cancelling it refuses the act. It may
be called for an act that then does not happen because somebody asked later refuses.

It is not called for a player with the bypass permission, nor for acts that ask nothing.

## The claim plugins asked directly, and their limits

Both are found once, when the plugin starts, by looking for the methods named below. Neither is needed to build or run
the plugin. If one is installed but has another shape, one warning names it at start and it is left to the events. If
a call fails later, one warning names it and it is not asked directly again until the next start. No such failure
reaches an ability.

**WorldGuard** is asked through `WorldGuardPlugin.createProtectionQuery()`: `testBlockPlace` for build
(`testBlockBreak` for a block that is only taken away), `testBlockInteract` for use, `testEntityInteract` for tend and `testEntityDamage` for harm. It has no such question for
arriving somewhere, so its `entry` and teleport flags are not asked here; they apply to the teleport itself as far as
WorldGuard applies them to any teleport.

**GriefPrevention** is asked its own two questions about a block, `allowBuild` and `allowBreak`, which give the
reason for a refusal and tell the player nothing (2026-12-28). They answer for a claim by the trust to build, and
also for ground nobody claimed in a world where GriefPrevention lets nobody build outside a claim; before, that
refusal came only from the event in step 4, with GriefPrevention's line in the holder's chat at every try. A
version without them is asked for the claim at the place and the trust to build. For the rest it is asked for the
claim and the trust the act needs: container trust for using something that holds things, container trust to tend
or harm a creature that is not hostile. Doors, gates, buttons and levers are not answered here: each follows a setting of GriefPrevention's own
(as it ships, anybody may open a wooden door in a claim), so they get GriefPrevention's own answer in step 4. With
`protection.ask-by-events` off nobody is asked about those. It is not asked about hostile creatures, which it lets anyone
fight inside a claim, nor about other players, whom its rules for fights and sieges are about and not its claims. Those
rules are asked in step 4, by the blow of no damage.

**GriefDefender** is asked the questions its API has for this (`User.canBreak`, `canPlace`, `canUseBlock`,
`canInteractWithEntity`, `canHurtEntity`): changing a block as breaking and placing both; a block that holds things
with the trust for containers, any other block as a right click with the trust for doors and buttons; a creature
with the trust for containers; whom one may hurt, players included, as GriefDefender says. Written on 2026-12-26
from the API that GriefDefender 3.1.10's jar declares.

Run beside GriefDefender 3.1.10 on a sandbox (2026-12-26, a helper session on the owner's machine, the plugin built
from `320ee01`, with a claim made by a second player and an actor with no trust in it):

| | In the wilderness | In another's claim | The claim's owner in it |
|---|---|---|---|
| build (wheat, a log) | allowed | refused | allowed |
| use (stairs, chest, lever) | allowed | refused | allowed (chest) |
| harm (cow, villager, the owner) | allowed | refused | allowed (cow) |
| tend (villager, cow) | allowed | **allowed** | |

**Tending is not refused there, and that is GriefDefender's own default:** `canInteractWithEntity` with the trust
for containers answered yes for a stranger. Checked without this plugin on a 26.2 server, GriefDefender 3.1.10 as it
configures itself: in another player's claim a stranger could open a villager's trades, feed a cow and leash it, and
could not hit the cow. So an ability that tends (feeds, calms, calls, carries, leads) works on another's animals in a
GriefDefender claim exactly where a player's own hand would. A server that has set GriefDefender's flags to forbid
that was not tried. Nothing was sent to the actor on any refusal. Still not confirmed: which
of the two switches of `canUseBlock` means a right click (taken to be the second).

**GriefDefender 3.1.10 on a 26.3 server throws in its own listeners** (`NoSuchMethodError` in its
`NMSUtil.getActiveItem`), on a player joining as on any event, whether or not the player holds anything. A listener
that throws leaves its event as it was, so there a question by event is answered "allowed" by default: where the
answer rests on the event alone, a claim plugin that fails in its listener protects nothing. On a 26.2 server its listeners
do not throw; the error belongs to that 26.3 build. So beside that pair every
question by event prints a stack trace of GriefDefender's to the console, and its listener decides nothing; only the
direct hook above gets an answer from it. That is between GriefDefender and the server version. To keep the console
quiet there, set `protection.ask-by-events: false` and rely on the hook, at the cost that other plugins are no longer
asked by event.

**What a question by event sets off in other plugins.** A question by event is a real event that is taken back at
the end, and a plugin that acts on such events may act on the question first. Seen on 2026-12-26 on a sandbox
server with ordinary settings (a helper session ran it on a copy of a real plugin set and reported what happened):

| Question | Plugin | What happened | What is done about it |
|---|---|---|---|
| use, about a stair | GSit 3.9.0 | the player was sat down and the click cancelled, which read as a refusal | the seat is taken for what it is: nobody before refused. The player is stood up again and the answer is yes. Seen on the sandbox after the change: seated and up again within the tick, no seat a tick later; the player sees GSit's line about getting up, and whether onlookers see the seat for a moment is not known. The same is done since round 23 where a plugin seats whoever clicks a creature or an armor stand (tend, and the poses); no plugin was seen doing that, and whoever is seated on it may find themselves beside it once they are stood up. In all of these, a plugin that refuses the click only after the seating plugin has acted is not heard; none is known that does |
| build, about a log | AuraSkills 2.4.2 | the log was marked as placed by a player, so felling it would give no experience. AuraSkills marks the block of every placement event, taken back or not | a mark that was not there before the question is taken off again, through AuraSkills' own region manager (not part of its published API, which cannot remove a mark). Seen on the sandbox after the change: the log is not marked. If a later version names it otherwise, one warning says so and the mark stays |
| harm, about another player | PvPToggle 3.0.3 | the question was refused and the actor was told that PvP is off | nothing: that is the guard's own answer |
| break, about a fire | WorldGuard 7.0.19, read in its code and not run | with its setting `protection.item-durability: false` (not as it ships) WorldGuard mends the item in the main hand of whoever breaks any block, and it does so for the question too: a douse beside a fire the holder may break mends what they hold | nothing. Known, and for the owner to weigh: any plugin that does something with the tool in hand at every block a player breaks does it at this question, before it is taken back. `protection.ask-by-events: [use, tend, harm]` asks no block question by event |
| use, about a sign, chest, lever, trapdoor | all of the below | nothing | |
| tend and harm, about a cow or a villager | all of the below | nothing | |
| tend, about a Shopkeepers shop | Shopkeepers 2.28.1 | no question was asked: its shopkeepers cannot be hurt, and such a creature is left alone | |

Beside it ran CMI 9.8.10.4, GriefDefender 3.1.10, SignShop 5.2.2, VillagerMarket 1.13.3 and Vulcan 2.9.7.26. Not
tried: a real SignShop sign, a VillagerMarket shop, CMI's command signs.

With `protection.ask-by-events: [harm]` the same run fired no placement and no click event at all: nobody was
seated, nothing was marked, and PvPToggle still refused a blow at a player and told them so.

`protection.ask-by-events` takes `true`, `false` or a list of the kinds of act to ask about by event: `build`,
`use`, `tend`, `harm`. Where the only claim plugin is one that is asked directly, `[harm]` keeps PvP plugins asked
and sets nothing else off. A plugin without a direct hook is not asked about what is left out. A hook that stops
working turns every question by event back on by itself.

Every other claim or region plugin is asked by events only. What that cannot cover:

- A plugin that decides by something other than these four events, such as a movement check for entering a region, is
  not asked about build, use, tend or harm.
- A plugin that refuses by undoing what happened afterwards, instead of cancelling the event, cannot refuse.
- A plugin that reacts to a click or a blow as such, for instance by opening a menu on a right click or tagging two
  players as fighting, may react to the question, as said [above](#the-questions-are-taken-back).
- The blow of no damage is called with the holder as attacker and the cause `ENTITY_ATTACK`. A plugin that refuses
  blows only above some damage lets it pass.

## How players are moved

An anticheat follows what the server tells a player's game. The plugin keeps to what an anticheat can follow:

- **A throw** (push, toss, Slide, Ground Slam, Wall Kick, Grapple Strike, Shield Shove, the double jump) is one speed set once, the way a blow
  knocks a player back. It is never faster than `motion.max-speed`, and the same player is not thrown again in that
  tick or the next: a second throw then simply does not happen.
- **Being carried** (put, swap, recall, the end of a view) is a teleport.
- **Riding** (ride) is the game's own mounting, and so is a creature on a player's shoulders (carry). The rider is
  marked for as long as the ride lasts, the bearer for a second when the creature gets on and off. A tethered creature
  is thrown, never its holder.
- **Hanging in the air** (hold, on the holder) uses the ability to fly: the player is made to fly at no speed and
  cannot stop flying until the hold ends, when what they could do before is given back. It is also given back when they
  leave, die, change world or game mode, and when the plugin stops; it is written on the player, so that after a crash
  it is given back when they next join. Creatures and shots are held as before, by taking their weight away.
- **A view** from somewhere else uses spectator mode, as before.
- **Size and effects** are the game's own attribute and potion effects.
- **Weight, hold on the ground and reach** (weight, slide, reach) are the game's own attributes too, which a player's
  game is told of as it is told of a potion.
- **A higher step** (stride) is the game's own attribute for it, as the worn kind is, and is not marked: a player's
  game is told of it before it counts, and the game itself moves the player up the ledge. While they crouch it is
  their own step, by what their own game asked for, also where another plugin calls the crouch off.

Each of these marks the player as moved by the plugin for a while: a throw until they should be down again and two
seconds more, a teleport for one second, a hold or a view for its length and a little more, a change of size for two
seconds, another weight or slick ground for its length and three seconds more (and with them whoever rides a
creature it is done to), a change of reach for two seconds.
Speed, step height and reach that an ability gives for as long as its item is worn are attributes and are not marked
while they are simply worn: they never end, and an anticheat that knows the game's attributes reads them as it reads
a potion.

### Anticheats

Some anticheats announce each complaint as a Bukkit event that can be cancelled. For every class named in
`anticheat.flag-events` that exists on the server, is such an event and names its player through `getPlayer()` (the
server's player, or the anticheat's own record of one with a `getUniqueId()`), the plugin listens first of all and
cancels the complaint when it is about a player it has marked as moved. Nothing else is ever cancelled. One line in the
log at start says for each name whether it is listened to, not installed, or not an event of that shape. Complaints may
arrive from a thread of the anticheat's own; the plugin reads nothing but its own marks there.

An anticheat that punishes without announcing, or announces in a way of its own, cannot be told anything this way.
For those, the remaining tools are the anticheat's own exemptions and turning off the abilities that move players, by
denying `obtuseloot.verb.<name>` or `obtuseloot.ability.<id>` (see [commands and permissions](../commands%20and%20permissions.md)).

A longer reach is the one change here that an anticheat may complain about long after it began: a click at a block
eight blocks off, a minute after the item was put on. The plugin does not keep such a player marked. A mark takes
back every complaint about a player, and one that lasts for as long as an item is worn would be a standing excuse for
whoever wears it. An anticheat that reads the game's own reach for a player has nothing to complain about. For one
that does not, deny `obtuseloot.verb.reach` (and `obtuseloot.ability.engineering.long_reach` for Long Reach, which
adds to the same measure), or exempt block reach in the anticheat. Not tried beside any anticheat.

## If you run Vulcan

Beside Vulcan 2.9.7.26 on a test server (Purpur 26.2, 2026-12-26, a helper session on the owner's machine, the
plugin built from `6105053`) the plugin reports both of Vulcan's events as listening, and **complaints raised during
an announced move were taken back.** The move was the vault spear's throw; right after it a test client rose in a
way no player can.

| | Complaints by Vulcan | Taken back | Pulled back |
|---|---|---|---|
| a second player with no ability, same rise | 6 or 7 | none | only with Vulcan's set-backs switched on |
| the holder, right after the throw | 1 (2 with set-backs on) | all | no, with set-backs on or off |
| the holder, six seconds later | 6 or 7 | none | only with Vulcan's set-backs switched on |

A complaint that was taken back did not count against the player afterwards, and with the complaint taken back
Vulcan announced no pull-back at all. Limits of what was seen: one announced move (not the boots that push up, and not
Wall Kick, Ground Slam, Slide or the double jump, which go through the same announcement but were never run beside
Vulcan), one kind of impossible movement, a protocol client and not a real one. During the announced time Vulcan raised only one
of its checks where it otherwise raises several; that is taken to be Vulcan's own allowance after a push, which is a
guess. What follows was read from a copy of Vulcan 2.9.7.26.

- `me.frep.vulcan.api.event.VulcanFlagEvent` exists there, can be cancelled and has `getPlayer()`. So does
  `me.frep.vulcan.api.event.VulcanSetbackEvent`, by which Vulcan pulls a player back; both are in the list as it
  ships. Vulcan raises these events off the server thread; the bridge reads only what is safe to read from there.
  Start the server and read the log: it should say
  `Anticheat flag event me.frep.vulcan.api.event.VulcanFlagEvent: listening`. If it says `not installed` while Vulcan
  runs, the class has another name in your version: correct it in `anticheat.flag-events` and restart. If it says it
  does not name a player or cannot be cancelled, taking complaints back does not work with that version.
- Vulcan's documentation says its API has to be switched on in Vulcan's own configuration (`enable-api`). Without
  that, no complaint is announced and there is nothing to take back.
- Whether a cancelled complaint also stops Vulcan from pulling the player back to where they were is not known. If
  players are pulled back during a throw or a hold although `/ol debug protection` counts excused complaints, that is
  the reason, and the anticheat's own exemptions are the remedy.
- Vulcan's configuration is reported to have a setting for how long a player is left alone after another plugin set
  their speed (`max-velocity-ticks`) and one for after they were allowed to fly (`flight-cooldown`). Whether these
  apply to speed and flight set through the server's API as this plugin does has not been confirmed.
- To find out what your Vulcan makes of each ability, try them with a second account while watching Vulcan's alerts,
  with `anticheat.excuse-own-movement` off, so that you see every complaint. The throws and the hold are the ones to
  watch.

## Not verified

- **Claim plugins:** beside WorldGuard 7.0.19 and GriefPrevention 16.18.7, each as it ships, the abilities were run on a test server with test clients (`server-tests/release-readiness`, the
  guards scenarios). Beside GriefDefender 3.1.10 the questions were asked once on a sandbox (above), not the abilities one by one. Other claim plugins, which are asked by events, were not run.
- **Anticheats:** one throw was run beside Vulcan 2.9.7.26 (above). No other movement was run beside it, and no other anticheat at all.
- How a held player looks to their own game, and whether any anticheat accepts flying at no speed without complaint,
  has not been seen on a real client.
- Whether the plugins named in `plugin.yml` under `loadbefore` all ignore cancelled events where it matters was not
  checked plugin by plugin.
