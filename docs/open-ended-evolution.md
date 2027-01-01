# Open-ended evolution

Owner request, 2026-12-22: "work on making sure we have a true proper open ended evolution going on".

## What was wrong

Measured on `73702fb` with the generated-utility experiment (4,352 births per arm) and by reading the live path:

- **Abilities were not inherited.** A child copied its parent's genes, but its abilities were drawn again from its own
  seed. Parent and child shared abilities as often as two unrelated items (0.234 against 0.232).
- **The space was closed.** Eight selectable abilities give 28 pairs and 56 triples. Every pair that could appear had
  appeared after two generations. Trigger and mechanic mutations were rolled and then discarded.
- **Reports counted as successes whether or not anyone used them.** Telling a player four facts scored four, so
  selection could not tell a useful report from an ignored one.
- **The open-endedness test could not fail.** `OpenEndednessTestRunner` printed fixed sentences, and its world has no
  births, so nothing in it could be selected.

## What changes

1. **Abilities are inherited.** A child starts with its parent's abilities. Each may be replaced, dropped or
   duplicated, and a new one may appear. The chance per part is the parent's own mutation amplitude
   (`GenomeMutationEngine.amplitude`), so the mutation rate is itself inherited. Changing genes during an item's life no
   longer re-draws its abilities.
2. **Senses.** A new catalog entry, `perception.sense`, is not one ability but a small inherited program: an input, any
   number of conditions and any number of readings. A reading names a place through a chain of steps ("the nearest fully
   grown wheat", "the block under the one clicked") and one of its properties. Lists and chains grow and shrink by
   mutation and have no fixed length. Longer programs need longer recovery: one second per part.
3. **Words come from play.** Block and creature names, their states and the values in conditions are taken from what the
   holder of the parent item really acted on, not from a list in the plugin.
4. **Being acted on is what counts.** A report earns reproductive credit only when its holder then clicks, breaks, hits
   or walks to something it named, within 30 seconds. Physical effects such as replanting count as before.
5. **No diversity aid takes part.** Descendants never go through the procedural generator. Nothing is boosted, capped
   or balanced by variety.

A sense only reports what its holder can see. It never edits the world.

## Expectations registered before the first run

The closed-loop world in `OpenEndedEvolutionTest` uses the production senses, mutation, inheritance pool and birth code.
Only the terrain, the players and item loss are modeled. Items are lost at random, never because of a score.

Arms, with the same seeds: **selection** (production), **neutral** (same births and mutations, parent drawn evenly from
the living items in reach) and **redrawn** (abilities drawn again at birth, as before this change). Worlds: **steady**
(players' needs never change from outside) and **changing** (one need is replaced at intervals).

| Criterion | Measured as | Passes when |
| --- | --- | --- |
| 1. Survives without aids | Effective number of distinct abilities in use (exponential of Shannon entropy) | The last third keeps at least 75% of the middle third |
| 2. Lineages are born and die | Families founded by a changed ability that reach five members, and their extinctions | Both occur in every third of the run |
| 3. Niches beyond the fixed list | Kinds of thing that senses were acted on for, held by two or more living items | Kinds never occupied before still appear in the last third |
| 4. Driven by outcomes | Acted-on reports per item, and abilities whose accumulated use exceeds the neutral arm's 95th percentile | Both higher than neutral in the last third |
| Open-ended | New abilities passing that threshold per unit of time | The last third keeps at least half of the middle third's rate, also when the run is twice as long |

I expect the redrawn arm to fail 1 to 4, the changing world to pass, and the steady world to slow down once its needs are
served. A steady world that slows down is a property of that world and will be reported, not tuned away.

### Settled after trial runs, before the registered run

The table above is unchanged since it was written. Trial runs on seeds 1 to 3 (up to 12,000 turns) exposed faults, which
were fixed before the registered run. Those seeds are not used again; the registered seeds are 101 to 106.

- **Many new senses could never speak.** They read a clicked block while travelling, a remembered place that nothing
  had remembered, or put words in order. New parts now ask only about what their input can offer.
- **A repeated click earned credit.** Naming the block just clicked would have been the easiest way to breed. Clicking a
  thing again no longer counts for a report asked for on that same thing; breaking or hitting it does.
- **Founders had no words.** They now learn from what players near their birthplace did lately.
- **The modeled items died after about three uses.** A hand-written good sense earned half a credit in its life, so there
  was nothing to select on. Items now live 300 turns (ten minutes) on average, and each player wears the six slots the
  plugin reads. The harsher lifetimes and slower regrowth stay as a third world, **sparse**, and are reported as well.
- **A code review and a real server found more faults.** Side steps and player targets saw through walls; a punch, or
  standing on a remembered place, earned credit; an item that changed hands credited the wrong player; flowers were never
  seen, because they stand off the middle of their block; travel right after a teleport was missed.
- **Worlds measured side by side influenced each other** through a list the founder generator keeps for the whole process.
  They now run one after another with a clean list, and the same seed replays the same history.

Added before the registered run:

- A fourth arm, **unaided**: as selection, but founders draw their two abilities evenly instead of through the generator
  with its diversity aids. Criterion 1 asks for this ablation. Descendants use no aid in any arm.
- Returning to a remembered place is not modeled and earns nothing there, though it does on a server.
- "Passes" means: true for the mean of the six seeds and for at least five of the six single seeds. The verdict is computed
  by `OpenEndedness.judge`, not written by hand.
- Runs of 12,000 turns (about 40 item lifetimes) in all three worlds, and of 24,000 turns in the steady and changing ones.

    ./scripts/run-open-endedness-test.sh            # every world, well over half an hour on four cores
    ./scripts/run-open-endedness-test.sh changing   # one world

## Results

Registered run of 2026-12-22 on the code of `c50b818`, seeds 101 to 106, once. A cell says in how many of six seeds the
criterion held; bold means failed.

| Arm | World, turns | 1. Diversity | 2. Lineages | 3. Niches | 4. Outcomes | Open-ended |
| --- | --- | --- | --- | --- | --- | --- |
| selection | steady, 12,000 | 6 | 5 | 6 | 6 | 6 |
| selection | steady, 24,000 | 6 | 6 | 6 | 6 | 6 |
| selection | changing, 12,000 | 6 | 5 | 6 | **4** | 6 |
| selection | changing, 24,000 | **4** | 6 | 6 | 6 | 6 |
| selection | sparse, 12,000 | 6 | 6 | 6 | **4** | 6 |
| unaided | steady, 12,000 | 6 | 6 | 6 | 5 | 6 |
| unaided | steady, 24,000 | 6 | 6 | 6 | 6 | 6 |
| unaided | changing, 12,000 | 6 | **4** | 5 | 5 | 6 |
| unaided | changing, 24,000 | **4** | 6 | 6 | 5 | 6 |
| unaided | sparse, 12,000 | 6 | 6 | 6 | 6 | 6 |
| redrawn (before this change) | steady, 24,000 | 6 | **0** | **1** | **0** | **1** |
| redrawn (before this change) | changing, 24,000 | 6 | **0** | **3** | **0** | **4** |

By the registered rule the steady world passed and the changing and sparse worlds did not. I expected the opposite: the
changing world to pass and the steady one to slow down.

**This does not show open-ended evolution, not even in the steady world.** The registered rows turned out to be weaker than
they look; see the next section. What the data supports: selection on acted-on reports keeps producing new abilities that
work, far more than chance does, mostly new ways to find the few things players want most. That is continuing adaptation in
a bounded space.

Last third of the longest runs, mean of six seeds:

| | selection | unaided | neutral | redrawn |
| --- | --- | --- | --- | --- |
| Acted-on reports in an item's life (300 turns), steady | 0.64 | 0.50 | 0.01 | 0.00 |
| The same, changing | 0.27 | 0.25 | 0.00 | 0.00 |
| Niches occupied at a time, steady | 5.3 | 5.2 | 0.9 | 0.1 |
| The same, changing | 3.9 | 4.2 | 0.2 | 0.1 |
| Different abilities in even use, steady | 45.3 | 36.1 | 20.1 | 6.6 |
| The same, changing | 29.6 | 42.6 | 24.3 | 8.3 |

### What a review of the result found (2026-12-23)

Three independent reviews reran the frozen build. Their extra runs used other seeds or continued the registered ones, were
not registered, and serve as explanations only.

**The measurement**

- Random breeding also passes criteria 1, 2 and "Open-ended" in every world, and 3 in the steady one. Only criterion 4
  separates selection from chance. "Open-ended" cannot fail for random breeding, because the threshold is that arm's own
  95th percentile.
- "Useful" means carried a lot, not acted on. In the long steady runs 48% of selection's useful abilities never earned a
  report. Counting only those with at least five acted-on reports, selection makes 9.25 per 1,000 turns and chance 0.25.
- Many new abilities differ without telling a player anything different; raw counts overstate novelty about 2.4 times. The
  lead over chance remains in all six seeds.
- Niches run out. The steady world has 64 kinds of thing. Continued to 96,000 turns, three seeds had filled 48 to 53 of them
  and new ones came ever more slowly. Program size levels off at 8 to 10 parts with and without selection.
- Success converges: four kinds, about one per site, take 95 to 98% of all credit.
- The arms do not have the same births, as written above. Random breeding starts from 4 founders, selection from hundreds.

**Why the other worlds failed**

- **Gentle Harvest crowds out the senses.** It earns credit for every crop without its holder choosing anything, while a
  sense must be acted on. On six other seeds, taking that credit away nearly tripled the acted-on reports in the changing
  world. The model makes it worse than it is: up to six worn copies are paid for one crop, a server pays one. This is the
  likely reason in one failed seed and part of it in a second.
- The other failures are, as far as the records tell: a niche lost when a need was replaced, one near tie, a new family
  taking over, and one fall from an unusual peak that missed the line by 0.744 to 0.75.

**What a real server does differently**

- Far fewer births. Generated chests, vaults, trial spawners, enchanting tables and, since 2026-12-23, monsters' own gear make
  artifacts. At an assumed two per player and hour, the births of the short run take five players about 1,160 hours. The
  assumption is older than the monster drops; near a mob farm, births depend on how much of its gear players pick up.
- Players choose what to wear, and old items stay. The model puts every newborn item on at once.
- Evidence runs out after 24,000 ticks even while nobody is online, so a quiet server forgets every parent.
- Only one of several identical worn abilities acts, and at most two travel abilities per chunk crossing.
- Evidence under open sky never serves a chest under a roof.

## Second round

### What changes in the plugin

1. **A new item is meant for one kind of thing its holder deals with.** Each kind counts the same, however often it was
   done, and the parent is one that was of use for that kind. Before, a holder's thousand broken stones decided nearly every
   birth, and Gentle Harvest, which earns credit on every crop, crowded out everything else.
2. **Only the measured benefit counts.** The hand-written weights (deliberate 1.2, automatic 0.9, outcome types 0.7 to 1.2,
   penalties for repeats and failures) no longer take part in who becomes a parent.
3. **Evidence does not grow old while nobody plays.** The game clock of the ecosystem stands still on an empty server.

The three make no use of niches, quotas or targets. The pull request of the first round was not merged before this.

### What changes in the model

The first model was too kind to evolution. In the corrected one the first round's mechanism does little: over 6,000 turns
(three seeds) items led their holders to 0 to 0.2 things per 1,000 player turns, the same as with random breeding. Over
24,000 turns (one seed) it reached 1.4 against 0.2.

- Players also break common blocks around them, whether or not an item names them, so reports earn credit by coincidence.
- One crop pays one Gentle Harvest. One of several identical abilities acts. Two items answer a chunk crossing.
- Random breeding starts with as many founders as the selection it is compared with.
- The model knows why a player went somewhere. **Only trips that an item caused are counted below.** The plugin cannot know
  that; it credits coincidences too, in the model as on a server.
- Two new worlds have the size and pace of a small server: **village**, five players who each put two found items an hour to
  use, and **village10**, the same with ten. A need is replaced every hour of play.

### Expectations registered before the run (2026-12-23)

Seeds 301 to 306, once. Steady, changing and sparse run for 48,000 turns, the villages for 200,000 (111 hours of play). Every
run is judged at half its length and at its full length, on its middle and last third.

| Criterion | Lasts, on the mean of the seeds | Beats random breeding and redrawn abilities, in the mean and in five of six seeds |
| --- | --- | --- |
| 1. Diversity lasts | Effective number of abilities that caused trips: last third at least 75% of the middle one | The same number |
| 2. Lineages are born and die | | Families of abilities that work and reach five carriers are born and lost in both thirds, and more are born |
| 3. New niches | Effective number of kinds of thing reached: at least 75% | The same number; where needs change, also kinds that arrived in the same third |
| 4. Driven by outcomes | | Trips caused, and wants met |
| 5. It does not run dry | New abilities that work, and those with a use no earlier one had, per 1,000 turns: at least 75% each | Both |

An ability works once it caused five trips. Its use is the set of kinds it had led to by then.

- **A kind of world counts as open-ended** when selection passes all five rows at both lengths, and row 1 also passes without
  the diversity aids that act on founders (unaided).
- **The table is tested on itself:** random breeding compared with the random breeding of another seed must fail it.
- **I expect:** changing passes. Steady fails row 5 at full length, because its 64 kinds of thing run out. Sparse may fail
  row 4, where items change what players get by about one percent. Village fails rows 2 and 3, because too few items are
  born. Village10 passes row 4 and not all of the others.

Tried on seeds 201 to 247 before this was written, and left out because it did not help or helped only sometimes: keeping
some reports silent as a control, crediting only the first item that told of a thing, crediting only what lies beyond the
holder's reach, and having an item forget an ability that was never acted on.

### What happened to that run

The villages were finished, and no village counts as open-ended. The other worlds were **stopped by us while the first four
of their 18 jobs were running, with no result from any of them,** because a review showed that the table above cannot test what it
is meant to test. They were not run again under these criteria.

| 200,000 turns, seeds 301 to 306 | village | village10 |
| --- | --- | --- |
| Trips led, per 1,000 player turns (random breeding) | 0.43 (0.01), better in 3 of 6 seeds | 2.98 (0.08), better in 6 of 6 seeds |
| Rows passed | 1 | 2, 3 and 4; diversity and new abilities did not last |

**The review, the main points:**

- **A system that never evolves passed all five rows.** It has one program, "the nearest X", and only X changes. The rows
  asked for new abilities and new sets of kinds, and the world supplies those for ever.
- An ability that names whatever stands beside the player found "a use no earlier one had" almost every time.
- Diversity was compared between arms with a few trips and arms with thousands, and more trips alone show more of it.
- The founders of random breeding were mostly bred by selection after all.
- In the plugin, abilities about moving and returning to places could hardly spread, a holder could go back and forth to one
  chest for unlimited credit, and `/ol debug ecosystem health` showed chances that births no longer use.

## Third round

### Two reviews, and what can be tested

The first draft of this round's table counted new **designs** and had one closed system that must fail it, the **tracker**
(every item tells where the nearest thing of one kind is, and only the kind changes). A second review built better closed
systems, and those passed all five rows. It also found that 71% (steady) and 90% (changing) of all credit was coincidence,
mostly for naming common blocks. The next draft asked whether a ceiling on size would cost the plugin anything. A third review
showed that this proves only that growth was of use once: a system that grew and then stopped passes, and the checks that
were to catch it failed by construction.

So the table now keeps two questions apart:

- **Rows 1 to 4 are the owner's four conditions,** the acceptance standard. Closed systems can meet them too. They say that
  evolution is real, lasting and driven by use, not that it grows without end.
- **Row 5 asks whether growth goes on.** The plugin is compared with itself: the arm **frozen** is the plugin for a third of
  the run and may from then on never exceed the largest sizes that have worked until then. Only growth that goes on and is of
  use beats it. And the abilities in use must gain working parts from the middle to the last third.

A **way** is what an ability listens to and every step from there to the thing, without names, values and distances, which the
world supplies, and without conditions and mixtures. New ways are reported, but no row depends on them: they come more and more
slowly in every arm, and whether they "last" was close to a coin flip.

For comparison there are the tracker, a **kit** (six good ways to find things made by hand, up to four in one ability; only the
choice and the things change) and **small**, the plugin with at most two readings, two steps in each, one condition and three
abilities in an item. A birth that exceeds a ceiling is repeated until it fits.

### Why size did not pay, and what changes in the plugin

With change 1 below alone, the plugin led no more often than with a ceiling (an earlier form of small): 11.3 trips against 10.3
(steady) and 3.4 against 3.5 (changing). The kit led 17.9 and 12.2. Looking into evolved items showed why, and each change was measured by one number only, **how often items
lead players**, never by diversity:

| Trips led per 1,000 player turns, last third of 48,000 turns, seeds 221 to 226 | steady | changing |
| --- | --- | --- |
| Before | 8.1 | 3.2 |
| 1. What a sense finds is always told with the way to it. "Wheat, age 7" helped nobody | 11.3 | 3.4 |
| 2. A birth changes one thing on average, not half a thing, and no new sense tells its holder how they are doing | 12.0 | 5.2 |
| 3. Only what is told costs recovery. A silent part used to slow down the working ones, so every new part did harm. And no new sense tells what is right beside its holder | **15.4** | **7.4** |

In a trial that differed only in how parts are copied (15.2 and 7.2 trips) the plugin led more often than with a ceiling (small,
12.2 and 5.6) in 6 of 6 seeds in both worlds: longer lists of things to tell pay, now that silent parts are free. The kit still
leads more often than the plugin, also in the living world (4.4 against 1.4). Earlier in this round came:

4. **A birth changes about as much, however much there is to change.** Every part had its own chance to change, about 9%. So
   the more parts an ability had, the surer it was to break at birth, and nothing complex could last. Living things show the
   same pattern (Drake's rule).
5. **Items leave marks for each other.** A block that a sense remembers now bears a mark, and any sense can look for marks on
   a kind of block as it looks for the block itself, from up to 60 blocks away. When somebody finds a thing by a mark, both
   items did something for them and both can father new ones. So there are niches that the world does not contain and
   evolution makes: leaving marks is of use only where others read them, and the other way round. A mark says what it is on
   and where, never who left it. It stays as long as its block, also over a restart. (In the first trials it faded after 20
   minutes; the owner rejected that.)
6. **Moving and returning to places are kinds of thing everybody deals with,** and being of use for one thing many times
   within the window counts once.

Nothing here rewards new designs, diversity or marks as such.

**Tried and left out, because items led players no more often:** crediting only what lay out of reach, only the first item that
told of a thing or only the next thing of its kind (the changing world got worse); two parents; copies of a part that look for
something else.

### What changes in the model

- Marks work through the plugin's own code. A player who is told of a mark on what they want goes there, and may find it gone
  or not ripe.
- The founders of random breeding are now true founders.
- A new world, **living**: three times as wide, and what players want depends on the hour, the weather and their hunger, and on
  what they just did. In the other worlds every want comes out of nowhere, so knowing the circumstances is worth nothing.

### Criteria fixed on 2026-12-23; the run waits

**One run** of 96,000 turns with seeds 501 to 512, which nobody has used, in three worlds: changing, living and steady.
Nothing in the criteria is changed afterwards, and the run is not repeated to get another result.

**It had not been run when this was written** (it was run later; see "The registered run" below). On the same day the owner required at least 50 base abilities (see `decisions.md`). With five times as
many abilities to draw from, births change, so the run has to measure that plugin and not this one. Its commit is named here
when it starts.

Everything is measured per third of the run, on trips an item **led**: the player had not noticed the thing, was told where it
is, went there and used it. "Lasts" means that the last third reaches 75% of the middle third, on the mean of the 12 seeds.
"Beats" means that the difference in the last third, taken seed by seed, is on average more than twice its standard error.
Random breeding and redrawing abilities at every birth are the two controls. The changes above were chosen by trips led on
seeds 221 to 226; new seeds make this a fair confirmation of them.

| Row | Passes when |
| --- | --- |
| 1. Diversity lasts | The effective number of abilities in 100 random trips lasts, is at least 2, and without the selection aids is at least 75% of what it is with them |
| 2. Lineages are born and die | Families (five carriers of a working ability) are born and lost in the middle and last third, and more are born than in both controls |
| 3. New niches | The effective number of kinds in 100 trips lasts and more kinds are served than in both controls. Where wants change, also more of the kinds that arrived in the same third |
| 4. Driven by outcomes | Trips led and wants met beat both controls |
| 5. Growth goes on | The working parts per ability in the last third beat those in the middle third, and trips led beat the frozen arm |

**What follows from it:**

- The owner's four conditions **hold in the model** when rows 1 to 4 pass with the aids, and row 1 passes without them, in both
  worlds where wants change (changing and living). Steady is reported; a world without change may run dry.
- The plugin may be called **growing without end** in a world only if row 5 passes there too, and none of small, tracker and kit
  still grows there. Otherwise the text says: it keeps adapting and does not keep growing.

**I expect:** rows 1 to 4 pass in changing and steady. Living may fail row 3 or 4, because items lead players rarely there.
Row 5 fails in all three worlds: what players can want is limited, so at some size more parts stop being of use. No finite run
can prove evolution without end; this one can only fail to see it stop.

    FIRST_SEED=501 SEEDS=12 ./scripts/run-open-endedness-test.sh             # the registered run, some hours
    TURNS=3000 ./scripts/run-open-endedness-test.sh changing                 # a quick look, about a minute
    TURNS=200000 ./scripts/run-open-endedness-test.sh village,village10      # small servers

### What changed before the run, with the criteria untouched (2026-12-23)

The rows, the seeds, the length and the worlds above stay as they were fixed. What is measured changed, as announced:

- **The plugin has 55 working abilities, 54 by default** (`docs/abilities-that-act.md`). A new ability is still drawn evenly
  from all an item can use, so a sense is drawn about one time in 54 where it was one in 10.
- **A sense may do what a base ability does**, if a parent carried that ability, and only where that ability could act
  itself: by itself only on its holder, on a creature only when the holder clicked it, on a block only on a click. One
  firing does one thing and costs what the base ability costs on top. Nothing favours such parts.
- **The model world knows two of those abilities**, because it has something they act on: Nurture brings a crop one stage
  on, Kindle lights what is unlit. A player who holds one of them goes to a thing they want that is not ready and uses it
  there; that counts like any other use. Every other ability that acts finds nothing to act on in the model, so it does
  nothing, costs nothing and earns nothing. Before, any ability answered by a click was counted as if it had told something.
- A sense that acts counts at once, as in the plugin, because the holder's click asked for it.
- Beside the judged numbers each run now prints how often base abilities were used on purpose, how often a sense used a
  borrowed one, and how many births carried a sense that acts. None of that is judged.

**Trial run with this plugin** (at `2ad83ba`; changing world, 24,000 turns, seeds 301 to 303; none of the registered seeds): rows 1 to 4
passed with and without the aids, row 5 failed in both. Trips led 5.31 with the aids and 7.15 without, against 0.10 with
random breeding and 6.97 for the plugin that may not grow further. Of the last 500 births 482 to 493 carried a sense. Base
abilities were used on purpose 10 to 1,097 times in a run. **No sense used a borrowed act in any run**, and none of the
last 500 births under selection carried a sense that acts (of all 23,000 births in a run, 0 to 88 did). So in this model
evolution makes new senses all the time and no new acts. A likely reason, not tested: a borrowed act needs the holder's
click, costs the base ability's recovery on top of the sense's own, and the modeled players click only on what they
already stand at, where the base ability does the same for less. Whether players on a server use such items differently
the model cannot say.

After that trial a second review narrowed where a sense may carry a borrowed act (`f1dc499`): never at a mark or the
remembered place, a creature's act only in a sense that answers a click on a creature. No trial was run with that.

### The registered run (2026-12-23)

**Started on the plugin at `f1dc499`**, with the criteria, seeds, length and worlds above. A background command on the
machine that runs it may take two hours at most, so the run is made in six pieces, each world with seeds 501 to 506 and
with seeds 507 to 512, and the twelve seeds of the three worlds are judged together from the numbers the pieces wrote
(`ROWS=`). The result is written here when all six pieces are done, whatever it is.

**The first piece stopped with an error and was started again.** In the changing world, seed 504, a sense carried out a
borrowed act on a thing and in the same telling sent its holder towards that thing, for the first time in any run. The
model carried out the act and only then worked out how the sense had pointed there; by then the fire burned, the sense no longer found it as unlit, and the model had no
answer (`ModeledWorld.form`). A mistake in the measuring model, not in the plugin and not in a criterion. It now carries
out the act last, after everything the sense told has been read. Runs in which that does not happen come out the
same, and the repeated run counts no trip as led by an act. The stopped piece wrote no numbers and no verdict; what its other five seeds printed beside the judged
numbers (how often abilities were used) was seen and is not used. The plugin measured is still the one at `f1dc499`; the
corrected model is in the commit after `3e157d7`. So seeds 501 to 506 of the changing world are run twice, and only the
second counts.

**Result.** All six pieces ran to the end (13:36 to 17:53 UTC) with the corrected model at `4c6f91c`, and the verdict was
computed from their numbers together. The numbers and the computed tables are kept in
`docs/data/open-ended-evolution/registered-2026-12-23/`; `ROWS=` on that directory computes the tables again. A pair
"x, then y" is the mean of the twelve seeds in the middle third and then in the last third; the other figures are from
the last third, and "±" is the standard error of the difference taken seed by seed.

| | changing, aids | changing, unaided | living, aids | living, unaided | steady, aids | steady, unaided |
| --- | --- | --- | --- | --- | --- | --- |
| 1. Diversity lasts | passed: 88.0, then 89.0 | passed: 88.5, then 89.5 | passed: 77.4, then 76.3 | passed: 75.6, then 74.6 | passed: 91.7, then 92.2 | passed: 90.3, then 90.6 |
| 2. Lineages are born and die | passed: born 223.8, then 215.5 | passed: 228.2, then 222.4 | passed: 83.7, then 82.6 | passed: 81.3, then 89.4 | passed: 316.3, then 334.8 | passed: 328.6, then 337.8 |
| 3. New niches | passed: 106.9 kinds served, controls 11.3 and 10.8 | passed: 102.8 | passed: 31.8, controls 0.8 and 2.9 | passed: 29.8 | passed: 62.2, controls 24.3 and 21.0 | passed: 61.8 |
| 4. Driven by outcomes | passed: trips led 7.05, controls 0.14 and 0.12 | passed: 7.38 | passed: 1.54, controls 0.02 and 0.04 | passed: 1.62 | passed: 16.96, controls 0.29 and 0.18 | passed: 16.02 |
| 5. Growth goes on | **failed**: parts 2.87, then 2.79; trips led 7.05 against frozen 7.09 | **failed**: parts 2.80, then 2.76; 7.38 against 7.09, difference 0.29 ± 0.36 | **failed**: parts 2.54, then 2.75; trips led 1.54 against frozen 1.64 | **failed**: parts 2.55, then 2.57; 1.62 against 1.64 | passed: parts 3.73, then 3.98; trips led 16.96 against frozen 16.16, difference 0.80 ± 0.31 | **failed**: parts 3.65, then 4.01; 16.02 against 16.16 |

| For comparison | changing | living | steady |
| --- | --- | --- | --- |
| Random breeding and redrawn: rows 1 to 4 passed | none | none | none; redrawn passed row 1 |
| Small, tracker, kit: still grow | no | no | no |
| Frozen: still gains working parts | no | no | **yes**: 3.58, then 3.84 |
| Trips led by the kit made by hand | 13.30 | 4.46 | 19.50 |

**What follows, by the rule fixed above:**

- **The owner's four conditions hold in the model.** Rows 1 to 4 pass with the aids and row 1 passes without them in both
  worlds where wants change. They also pass in the steady world, and rows 2 to 4 pass without the aids everywhere.
- **In the changing and the living world the plugin keeps adapting and does not keep growing.** Row 5 fails there with and
  without the aids. In the changing world abilities gain no working parts. In the living world with the aids they do, by
  a hair (0.21 ± 0.10, and the frozen arm loses 0.13 ± 0.08), but that leads no more trips than the frozen arm does.
- **In the steady world row 5 passes with the aids**, and none of small, tracker and kit still grows there, so the rule
  fixed before the run allows the words "growing without end" for that world, with the aids on.

**A recommendation made after seeing the result, not part of the rule:** do not rest a claim on that one pass. Without
the aids the row fails there, on trips led (-0.14 ± 0.42). The pass is one difference of 2.6 standard errors (0.80 ±
0.31) among six comparisons with the frozen arm, and the other five show nothing. The gain in working parts does not by
itself show further growth, because the frozen arm, which may not exceed the sizes reached in the first third, gains as
much (0.26 ± 0.06 against 0.25 ± 0.03); only the trips led separate the two. And it is the world in which nothing a
player wants ever changes. New ways come more slowly in the last third in every arm and world, as before; that tells
the arms apart nowhere. Whether to use the words is the owner's call.

**Against what was expected:** rows 1 to 4 passed in changing and steady, as expected. Living passed rows 3 and 4, which
was in doubt. Row 5 was expected to fail in all three worlds and passed in one of six cases, the steady world with the aids.

**What the run also shows, outside the criteria:**

- **Evolution has not found what a kit made by hand finds.** Six good ways to find things, built by hand, lead about
  twice as many trips in the changing world (13.30 against 7.05), three times as many in the living one and somewhat more
  in the steady one.
- **Borrowed acts were hardly taken up.** With the aids, of the last 500 births of each of the twelve runs, 6,000 in all,
  24 (changing), 41 (living) and 27 (steady) carried a sense that acts, nearly all of them in one or two seeds; without
  the aids 0, 62 and 4. Senses used a borrowed act 18, 0 and 32 times in a whole world's
  twelve runs, each time in a single seed, and no trip that counts was led by one. The model rewards finding things and
  has little a borrowed act is good for, so this says nothing about what such abilities are worth to players. It does
  say that "more abilities through evolution" has so far meant new senses, not new combinations of what base abilities do.
- Base abilities were used on purpose 6,760 (changing), 508 (living) and 6,686 (steady) times with the aids.
- All of this is a model. On a real server the one open finding stays E5: only part of the offspring keep the parent's sense.

### On a real server

Purpur 26.2 build 2633 with YAML, SQLite and MySQL, two test players, with the changes 1 to 3 above: **86 of 87 checks on each,
and 7 of 7 after the restart.** (On YAML two more failed because the script counted a carrot that a zombie dropped; with that
corrected they pass.) The one failure is E5 on all three, see below: 8, 5 and 2 of 20 offspring keep the parent's sense, and not
all of the twenty descend from that item.

Before those changes: 81 of 84 checks passed on each. Two of the three failures were a test player who never finished digging; repeated with the ore really broken, both
pass on all three. One player's item marked a diamond ore, the other's led its holder there from 22 blocks away, and both items
became possible parents.

**E5 still fails in the full kit** (6, 7 and 8 of 20 offspring keep the sense, more than 10 expected; it was 0 to 3). There
players also harvested wheat nearby within the window, and that artifact fathers the others. In the runs of the sense
scenarios alone, without that harvest, E5 passes on all three.

## Fourth round

### What the owner asked for

After the registered run the owner was asked whether that was enough for an alpha. The answer (2026-12-23, `decisions.md`):
no. Both growth (row 5) and the gap to the hand-made kit are to be worked on first. So this round asks two things: why
evolution led players less often than the kit, and why growth stopped.

### What was not the cause

All numbers in this section are trips led per 1,000 player turns in the last third of 48,000 turns on development seed 221,
one run each, so differences of about one trip are noise. They were measured with a tool that also counts what happens in a
run (`ModeledWorldLook`). Its counting reads every worn sense once more, and such a reading can clear a mark whose block is
gone, so a run of the tool is not to the digit the run the experiment makes. The trials were compared with each other under
the same tool; what counts for the plugin is the experiment below. The plugin as registered led 8.8 (changing), 17.4 (steady) and 2.0
(living); the kit 14.8 and 23.0 in the first two.

| Tried on the plugin | changing | steady | living |
| --- | --- | --- | --- |
| Only trips an item really led count for breeding (the model knows; no server could) | 8.8 | 20.3 | 0.4 |
| A birth changes 0.3, 2 or 4 things instead of one | 5.5, 8.5, 8.0 | –, 17.8, 15.9 | |
| Changes fall on the readings no holder followed | 8.8 | 17.8 | 2.5 |
| A reading is as likely gained as lost, with the kinds of change as they were | 6.6 | | |
| A new reading reaches as far as its parent's readings | 6.0 | | |
| Every search reaches the full ten blocks (set by hand, to see what reach is worth) | 10.5 | | |
| Abilities that are no senses never answer, so they never make the item recover | 8.6 | | |
| A sense with nothing to tell does not use up one of the two answers to a scan | 7.4 | | |

Credit by coincidence looked like the cause at first: in the plugin's arm 76% (changing), 54% (steady) and 94% (living) of all
credit went to an item that had named something its holder used anyway. But when only real leading counted, evolution got no
better where wants change, and in the living world it collapsed, because so few items ever lead there that almost none could
father anything. The credit rule stays as it is.

| Tried on the kit | changing | steady |
| --- | --- | --- |
| Parents drawn evenly | 4.7 | |
| Reach drawn between 2 and 10 as the plugin draws it, not always 10 | 11.6 | 20.2 |
| Listening to any input, not only to travelling | 14.3 | |
| Up to twelve ways, not four | 19.7 | |

So the kit needs selection as much as the plugin does, its full reach is worth about three trips, and it would do better still
if it could grow.

### The cause: how a sense varied

What sets the kit apart is how it varies. A child of a kit item gains a whole way, loses one or has one replaced. A child of a
plugin item had every part changed with the same small chance: the input, every condition, every reading, and inside each
reading its origin, its property and every step. Two things followed.

- **Most changes were small edits inside a reading, and those mostly break it.** A reading that leads players names the
  right kind of thing, from the holder, far enough. Almost any edit to one of those makes it name something else.
- **The longer a sense, the surer it shrank.** Every reading could be lost, but only the sense as a whole could gain one.
  With one change per birth shared among all parts, a sense of eight readings gained one a third as often as a sense of two
  and lost one a little more often. Without selection a sense settled at about two readings, and selection had to hold every
  further one against that pull.

With the kit's way of varying, at 0.6 changes per sense and birth and with nothing else changed (new readings are still
drawn as the plugin draws them, reach included), the plugin led 16.8 (changing), 29.3 (steady) and 6.5 (living): about twice
as often as before and more often than the kit. How often such a change happens matters little once it is about one per
sense and birth: 12.8, 16.8, 18.3, 19.3 and 19.8 trips in the changing world for 0.3, 0.6, 1, 2 and 4 changes.

### What changes in the plugin

1. **A change to a sense is first of all a whole reading.** One time in four a reading comes, one time in four one goes, one
   time in four one is replaced by a fresh one. The fourth time the change is finer, each of these as likely as the others: a
   detail of one reading (where it starts, what it asks, one step of the way), what the sense listens to, or a condition that
   comes, goes or is altered. (Since 2026-12-24 a reading that comes or takes another's place is as often a copy turned
   to something else as it is fresh; see below.) One kind of change is gone: asking something else about a place already
   looked at. A
   change that cannot be made is drawn again: a sense with one reading cannot lose it, and one without conditions has none
   to lose or alter.
2. **A sense of two or more readings is as likely to grow as to shrink. One of a single reading can only grow.** So there
   is no pull back to short senses any more, and no cap, floor or size to aim at. It also means that length drifts upward
   even with nothing selecting: at most by about the square root of the number of births (about 14 readings after 500), and
   less where new readings repeat old ones. A reading that is never told costs nothing, so nothing opposes that drift.
   Length alone is therefore no sign of growth that is of use. Row 5 does not count length: it asks for parts that work and
   for the frozen arm to be beaten.
3. **How many changes a birth brings is as it was: one on average for all that an item holds,** shared among its abilities
   and the parts of its senses by how much each holds, more or less by the parent's genes (between 0.22 and 1.78 changes).
   About four births in ten bring none, and the child is then a copy of its parent. For some hours in this round one
   change was drawn for each sense at each birth instead; "With the controls, on the development seeds" below says what
   that did and why it was taken back. The single runs in this section and the next were made with that earlier count.
4. **The server reads the blocks once.** Senses now hold ten and more readings, and each used to read the blocks around its
   holder for itself. Now everything that asks about the blocks around one spot within one tick shares one reading of
   them, and what is found is checked against the world again before it is told. A longer sense still costs more than a
   short one: each reading goes through what was read and looks along rays to what it found, and creatures and marks are
   searched anew each time. This was not measured on a server.
5. **A long sense is told in short on its item.** An item's text has room for a few lines. A sense that looks at more than
   three places names the first three kinds of thing and says how many more there are; `/ol info` lists them all.

Not changed: what earns credit, how parents are chosen, what a told part costs, and the model. (The model gained code that
counts what happens in a run and three switches for the kit. With the switches off a run writes the same file byte for byte
as before; checked on one short run.) Nothing here rewards size, new designs or diversity.

**Tried and left out:** everything in the two tables above.

**What came of it.** With finer changes one time in four the plugin led about as often as with none (16.2 and 29.0 against
16.8 and 29.3). As built, with the parent's genes deciding how many changes a birth brings, it led 14.4 (changing), 28.6
(steady) and 7.1 (living) on seed 221, and 14.9 in the changing world on seed 223, where it had led 7.3. That is level
with the kit in the changing world and more often than the kit in the other two, on these seeds and with this tool. A sense
then held 10 to 13 readings, was 4.

### One line above the hotbar (awaits the owner's word)

**What was wrong.** With the changes above a sense told four and more things at once in a quarter to a half of its
messages. What an item says by itself is shown in the line above the hotbar. That line does not wrap: at the usual
interface size a screen shows about 80 characters of it, and a longer line runs off both edges, so a player sees neither
its beginning nor its end. The item would have earned credit for things nobody could read, and the model's players, who
read everything, would have shown growth that a server cannot have.

**The rule proposed** (`Sense.LINE`, 80 characters with the sense's name):

- A sense that speaks by itself goes through its readings in their order and tells what fits. At the first that finds no
  room the line is closed: that reading and all after it are not told, cost nothing, earn nothing and are not searched for.
  The first thing is always told.
- What a sense does (a borrowed act, remembering a place) it does whether or not there is room to say so. Another plugin
  may already have been asked whether the campfire may be lit.
- A sense that answers a click is told in chat, which wraps, and is not limited.
- A new reading comes at a random place in the sense, the first as likely as the last, as its place now decides whether it
  is told. The name of a sense follows its first reading, so offspring more often bear another name than their parent.
- The model's players get the same line, because the model runs the same code.

**This is a bound set by hand, and it trades away some emergence.** What one message can tell no longer grows past one
line. What can still grow: which things stand first, under which conditions a sense speaks, and how many senses an item
wears and what they listen to. The project's rule for such bounds is to say so and ask the owner first, so this part is a
separate commit and is not merged until the owner has decided.

**What it costs,** on seed 221 with the tool described above:

| Trips led per 1,000 player turns | changing | steady | living |
| --- | --- | --- | --- |
| Plugin, no bound on the line | 14.4 | 28.6 | 7.1 |
| Plugin, one line | 9.5 | 15.9 | 3.2 |
| Kit, no bound on the line | 14.8 | 23.0 | about 4.4 |
| Kit, one line | 10.3 | | |

Everybody leads a third to a half less often, the kit as well. Nine messages in ten now tell of one thing, the rest of two.
Senses still hold 8 to 10 readings, of which the later speak when the earlier find nothing, and items wear 1.7 to 1.8
senses that listen to different things. In the changing world the plugin and the kit are level within the noise of one run.

### With the controls, on the development seeds (2026-12-23)

Rows 1 to 5 as registered, seeds 221 to 226, 48,000 turns, all eight arms, on the state with the one line (`947859f`).
These are development seeds, so this is a check before a registered run and not one itself. Last third:

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed, plugin with the aids | 5 | 2 and 5 | 5 |
| Rows failed, plugin without the aids | 5 | 5 | 2 and 5 |
| Trips led: plugin with the aids | 9.39 | 13.30 | 2.31 |
| Trips led: plugin without the aids | 8.78 | 13.67 | 2.28 |
| Trips led: kit | 9.71 | 15.16 | 2.91 |
| Trips led: frozen (no further change after the first third) | 8.84 | 13.71 | 2.44 |
| Plugin with the aids less kit, seed by seed | -0.32 ± 0.48 | -1.86 ± 0.26 | -0.61 ± 0.20 |
| Plugin without the aids less kit, seed by seed | -0.93 ± 0.35 | -1.48 ± 0.43 | -0.64 ± 0.19 |
| Families born, plugin with the aids | 20.2 | 28.5 | 13.5 |
| Families born, kit | 108 | 104 | 65 |

Three things follow, none of them good news.

1. **Under the one line the plugin is still behind the kit** in the steady and the living world, and without the aids in
   the changing world too. With the aids in the changing world the two are level within the error.
2. **Growth does not go on** (row 5) in any world: the plugin does not beat its frozen copy, and abilities in use have no
   more working parts in the last third than in the middle one.
3. **Lines of descent nearly vanished, which is a fault of this round.** Row 2 failed in two of six cases, and where it
   passed the count was a tenth of what it had been: in the registered run of the third round 219 (changing), 340 (steady)
   and 85 (living) families were born in a last third twice as long. In one seed of the steady world none was born at all.
   A family is an ability that works and has five carriers at once, so it needs children that have a sense just as the
   parent had it. This round drew one change for each sense at each birth, where a birth had brought one change for the
   whole item, and items now wear nearly two senses of eight to ten readings: hardly any child was a copy. Without copies
   there are no lines of descent, only a cloud in which no two items carry the same ability, and selection has nothing
   that it can keep.

**Corrected:** how many changes a birth brings is drawn as before this round: one on average for all that an item holds,
shared among its senses by how much each holds (`AbilityInheritance.rate`, `SenseMutation.mutate`). About four births in ten
bring no change at all. What a change is stays as this round made it. A change that cannot be made (the only reading would
go, a condition would go where there is none) is drawn again, so that a short sense changes as often as a long one.

**After the correction, without the line** (`da0fb9f` with the line out of reach, in a copy that was never pushed; same
seeds, turns and arms):

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed, plugin with the aids | 5 | 5 | 5 |
| Rows failed, plugin without the aids | 5 | 5 | 5 |
| Trips led: plugin with the aids | 11.26 | 21.96 | 3.35 |
| Trips led: plugin without the aids | 11.80 | 21.39 | 3.17 |
| Trips led: kit | 13.30 | 19.79 | 4.41 |
| Trips led: frozen | 10.98 | 21.41 | 3.05 |
| Plugin with the aids less kit, seed by seed | -2.03 ± 0.44 | +2.17 ± 0.45 | -1.06 ± 0.18 |
| Plugin without the aids less kit, seed by seed | -1.50 ± 0.38 | +1.59 ± 0.41 | -1.24 ± 0.25 |
| Plugin with the aids less frozen, seed by seed | +0.28 ± 0.36 | +0.55 ± 0.32 | +0.30 ± 0.34 |
| Families born, plugin with the aids | 96 | 123 | 58 |
| Working parts per ability, middle third, then last | 3.15, 3.18 | 4.01, 4.29 | 2.79, 2.65 |
| Trips led by thirds, plugin with the aids | 8.0, 11.6, 11.3 | 11.7, 19.8, 22.0 | 2.1, 3.7, 3.4 |
| Trips led by thirds, kit | 12.6, 13.2, 13.3 | 17.3, 19.7, 19.8 | 5.0, 4.8, 4.4 |

- **Lines of descent are back,** and rows 1 to 4 pass in all six cases.
- **Without the line the plugin is ahead of the kit in the steady world and behind it where wants change.** The single
  runs above, which had the plugin level with the kit or ahead of it in all three worlds, were made with one change for
  each sense. The corrected count brings fewer changes to each sense, and the trials above had shown that fewer changes
  lead more rarely in the changing world. So lines of descent and the speed of adapting pull against each other here.
- **Growth does not go on by row 5 in any world.** In the steady world abilities in use do gain working parts, but the
  frozen copy keeps up: what had worked by the end of the first third was already as large as what pays later. In the
  other two worlds the plugin levels off by the middle third, below the kit.

### New readings as copies turned to something else (2026-12-24)

**Why.** A fresh reading is drawn part by part. Its reach is anything from 2 to 10 blocks (so it was when this was written; since
later the same day a new search starts at 10, see "New readings look as far as a sense can"), and reach is worth much: the
kit with reaches drawn that way led 11.6 times where it leads 14.8 (table under "What was not the cause"). What a fresh
reading asks is drawn anew too, and some of that a thing it finds cannot answer, and then nothing is told. So whatever a
line of items had found out about how to look, how far, by which steps and for which state of a thing, it had to find out
again for every new thing, and where wants change that is what it is always doing. Every new way of the kit says where its
thing is, at full reach.

(This paragraph first said that only one fresh reading in seven can lead a player at all. That was wrong: whatever a sense
finds is told with the way to it, whatever else was asked. The commit message of `605992c` repeats the mistake.)

**What changes.** A reading that comes or takes another's place is as often fresh as it is a copy turned to something else
that the line's holders acted on: a copy of any reading of the sense when one comes, of the one that is replaced otherwise.
The way there, the reach and what is asked stay. Nothing comes from a list: the copy is of what the item's own line
carries, and the other half of new readings is still drawn from nothing. A new reading that the sense already has is
drawn again.

**Measured** on the six development seeds, 48,000 turns, last third, plugin arms only, one step added to the last. Trips
led with the aids / without them; in brackets the plugin less the kit, seed by seed.

| Without the line | changing | steady | living |
| --- | --- | --- | --- |
| Corrected count | 11.26 / 11.80 (-2.03 ± 0.44 / -1.50 ± 0.38) | 21.96 / 21.39 (+2.17 ± 0.45 / +1.59 ± 0.41) | 3.35 / 3.17 (-1.06 ± 0.18 / -1.24 ± 0.25) |
| A reading that comes is as often a copy | 12.51 / 12.71 (-0.79 ± 0.50 / -0.58 ± 0.61) | 22.93 / 23.14 (+3.14 ± 0.42 / +3.35 ± 0.39) | 4.08 / 3.63 (-0.33 ± 0.27 / -0.77 ± 0.20) |
| And one that takes another's place | 12.72 / 13.16 (-0.58 ± 0.44 / -0.14 ± 0.62) | 23.41 / 23.06 (+3.62 ± 0.34 / +3.27 ± 0.36) | 3.74 / 3.60 (-0.67 ± 0.23 / -0.80 ± 0.15) |
| Kit | 13.30 | 19.79 | 4.41 |

| With the one line | changing | steady | living |
| --- | --- | --- | --- |
| Corrected count | 8.77 / 8.95 (-0.94 ± 0.43 / -0.76 ± 0.37) | 14.17 / 14.33 (-0.98 ± 0.28 / -0.82 ± 0.60) | 2.16 / 1.90 (-0.75 ± 0.19 / -1.01 ± 0.15) |
| A reading that comes is as often a copy | 8.90 / 9.21 (-0.81 ± 0.44 / -0.50 ± 0.44) | 14.31 / 14.88 (-0.85 ± 0.52 / -0.28 ± 0.51) | 2.07 / 2.34 (-0.85 ± 0.19 / -0.58 ± 0.14) |
| And one that takes another's place | 9.88 / 9.12 (+0.17 ± 0.51 / -0.59 ± 0.52) | 14.83 / 14.63 (-0.33 ± 0.53 / -0.53 ± 0.58) | 2.50 / 2.46 (-0.42 ± 0.23 / -0.45 ± 0.20) |
| Kit | 9.71 | 15.16 | 2.91 |

Copies for readings that come led more often in all six cases without the line, each time by about twice the error or
more, and in five of six with it, there mostly within the error. Copies for replacements added little without the line
and most with it and the aids, where what stands first is what is told. Both are in the code. With both, **under the one
line the plugin is level with the kit in the changing and the steady world within the error, and about a sixth behind it
in the living world, which is about twice the error. Without the line it is level in the changing world, ahead in the
steady one and about a sixth behind in the living one.** Families born stayed as they were (about 100 to 150
in the first two worlds, about 50 in the living one).

**One change for each sense, with copies kept (tried, not in the code).** The count of changes was drawn around one for each
sense, so that about four children in ten still have a sense as the parent had it, instead of one for the whole item.

| Trips led with the aids / without | changing | steady | living |
| --- | --- | --- | --- |
| Without the line | 14.01 / 13.91 (+0.71 ± 0.32 / +0.62 ± 0.44) | 23.73 / 23.31 (+3.94 ± 0.17 / +3.51 ± 0.36) | 4.87 / 4.35 (+0.47 ± 0.16 / -0.06 ± 0.33) |
| With the one line | 9.50 / 9.17 (-0.21 ± 0.48 / -0.54 ± 0.41) | 14.88 / 14.93 (-0.28 ± 0.47 / -0.23 ± 0.44) | 2.68 / 2.51 (-0.23 ± 0.21 / -0.41 ± 0.25) |
| Families born, without the line / with it | 54 and 73 / 41 and 66 | 34 and 55 / 69 and 82 | 24 and 36 / 23 and 35 |

Without the line it leads clearly more often where wants change and puts the plugin level with the kit or ahead of it in
all three worlds. With the one line it makes no difference that these seeds can show. In both it halves the families born
or more, though none of the 72 runs had fewer than 18 in its last third. So whether it is worth taking depends on the
owner's decision about the line, and it waits for that.

**What these numbers are not.** They are plugin arms run alone on development seeds; the kit's numbers are those of the
full runs above (for the one line, of the run on `947859f`). The steps were measured with a variant that drew another kind
of change when a new reading repeated an old one, which made senses shrink a little more often than grow; the code as
committed draws another reading instead.

### With the controls, on the committed code (2026-12-24)

The whole experiment, all eight arms, on `605992c` with the one line: the six development seeds 221 to 226, 48,000 turns,
judged by the experiment's own rule. These are development seeds, so this is no registered result.

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed, with the aids / without | 5 / none | 5 / 5 | 5 / 5 |
| Trips led, with the aids / without | 9.59 / 10.03 | 15.32 / 15.37 | 2.82 / 2.32 |
| Kit | 9.74 | 14.72 | 2.97 |
| Plugin less kit, seed by seed | -0.15 ± 0.28 / +0.29 ± 0.42 | +0.60 ± 0.38 / +0.65 ± 0.54 | -0.16 ± 0.16 / -0.66 ± 0.18 |
| Without further growth (frozen) | 8.98 | 15.48 | 2.55 |
| Plugin less frozen | +0.61 ± 0.44 / +1.05 ± 0.49 | -0.16 ± 0.34 / -0.11 ± 0.47 | +0.26 ± 0.15 / -0.23 ± 0.18 |
| Working parts, middle third, then last | 2.73, 2.76 / 2.60, 2.76 | 3.04, 3.21 / 3.29, 3.36 | 2.48, 2.61 / 2.75, 2.62 |
| Families born in the last third | 133 / 117 | 148 / 161 | 58 / 53 |
| Random and redrawn arms, trips led | 0.33, 0.11 | 0.55, 0.17 | 0.06, 0.04 |

**Rows 1 to 4 pass in all six cases.** Lines of descent are born and lost at the rate they were before the round (the
faulty count had left 14 to 29).

**Against the kit.** As the plugin runs on a server, with the aids, it is level with the hand-made kit in all three worlds
within the error. Without the aids it is level in the changing and the steady world and still behind in the living one, by
0.66 of 2.97, which is more than three times the error. The kit itself was not changed between this run and the one on
`947859f`, where it led 9.71, 15.16 and 2.91: the same seeds draw differently once shared code changes, and that alone
moved one arm by 0.44. Differences of that size between runs of different code are not findings.

**Growth (row 5) fails in five of six cases** and passes once, in the changing world without the aids, barely (1.05 against
twice 0.49). What it shows about the row is this. The arm that is forbidden to grow past what had worked in its first
third "still grows" by the row's own measure in two worlds, and it leads as often as the plugin in the steady and the
living world. Under one line about three things can be told, and abilities in use have about three working parts from the
middle third on. So in this state there is nothing larger left to grow into that a holder could be told, the frozen arm's
ceiling binds nothing, and the row cannot tell "stopped growing" from "grew early to what one line holds". The row stands
as registered; what follows from it is the owner's to decide.

### One line at a time (2026-12-24, part of the proposal that awaits the owner)

**What was wrong.** Checking the model against the server turned up a second way in which a holder was told things they
never saw. When several worn items answer the same event, each sends its own line above the hotbar in the same tick, and
there a new line takes the place of the one before. A test player with two such items got "Poppy Sense: poppy 4 blocks
south-east" and "Biome Sense: biome plains" one after the other at one chunk crossing (server check E11 on `605992c`); a
person sees the second only. Both items were charged their recovery and both could earn credit. The model let its players
read every line, as it had let them read past the edge of the screen.

**The rule.** The line belongs to the holder and not to the sense: what the worn items tell at the same moment shares
the 80 characters, joined by " · ". The first to speak has the whole line, as before. A later one gets what is left, and
there even its first thing must fit; what finds no room is not told, costs nothing and earns nothing, and that item stays
ready for the next event. What a sense does it does all the same. Clicks are told in chat and are not touched. No item
is put before another by this: they speak in the order they always did, hands first.

**On a server** (checks E11 and E12, added before their first run, YAML, two test players): two lines that fit arrive
as one, "Poppy Sense: poppy 4 blocks south-east · Biome Sense: biome plains"; a second that does not fit is not sent, and
its item tells it at the next crossing once the first item is gone. The whole kit on this code: **129 of 130 checks,
and 7 of 7 after the restart;** the one failure is E5 as before. Quick tier 1,052 tests, no failures.

**In the model,** six development seeds, 48,000 turns, last third, the plugin's two arms and the kit only:

| Trips led per 1,000 player turns | changing | steady | living |
| --- | --- | --- | --- |
| A line each (`605992c`): plugin with the aids / without | 9.59 / 10.03 | 15.32 / 15.37 | 2.82 / 2.32 |
| A line each: kit | 9.74 | 14.72 | 2.97 |
| One line: plugin with the aids / without | 7.37 / 7.57 | 11.46 / 12.03 | 1.45 / 1.60 |
| One line: kit | 7.08 | 10.38 | 1.80 |
| One line: plugin less kit, seed by seed | +0.30 ± 0.13 / +0.49 ± 0.25 | +1.07 ± 0.40 / +1.65 ± 0.52 | -0.35 ± 0.16 / -0.20 ± 0.25 |
| One line: families born in the last third | 113 / 108 | 141 / 163 | 33 / 38 |
| One line: working parts, middle third, then last | 2.70, 2.72 / 2.58, 2.78 | 2.93, 3.21 / 3.13, 3.48 | 2.30, 2.55 / 2.50, 2.48 |

Everybody leads about a quarter less often in the first two worlds and a third to a half less often in the living one,
the kit as well. By about that much the numbers of the earlier runs in this document were too high for a server: they
counted lines that were sent and overwritten. Against the kit the plugin is now ahead in the changing and the steady
world, by two to three times the error, and behind in the living world with the aids by about twice the error (0.35 of
1.80) and within the error without them. The kit's hand-made lines are all long; what evolution finds is shorter where
that pays.

**What it leaves as it was.** Hands speak first, as they always did, so what is worn on the body now speaks when the
hands leave room or repeat themselves (a line told in the last half minute is not told again and takes no room). And only
the same tick shares the line: a line sent half a second after another still takes its place. How long a line is to stand
before the next may come would be one more number set by hand, so that is left alone.

**With the controls** (the same seeds, all eight arms, judged by the experiment's own rule; the plugin's first arm came out
the same to the digit in both runs that made it):

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed, with the aids / without | 5 / none | 5 / 5 | 5 / 5 |
| Without further growth (frozen) | 7.00 | 12.19 | 1.46 |
| Plugin less frozen | +0.37 ± 0.23 / +0.57 ± 0.28 | -0.73 ± 0.34 / -0.16 ± 0.40 | -0.01 ± 0.20 / +0.14 ± 0.26 |
| Random and redrawn arms, trips led | 0.38, 0.12 | 0.65, 0.18 | 0.06, 0.03 |

Rows 1 to 4 pass in all six cases. Row 5 fails in five and passes in the changing world without the aids, as on the state
before. In the steady world the arm that may not grow past its first third leads **more** often than the plugin with the
aids, by twice the error, and has more working parts (3.57 against 3.21): senses there hold many readings that speak only
when the others find nothing, and on a shared line what they say takes room. So past a point more size is no longer just
useless here but costs something. That is one world and twice the error on six seeds, so it is noted and nothing is
changed for it.

**What this is not.** Development seeds, so no registered result. In the living world the families born fall to 33 and 38
in the last third (no run under 20). Like the one line itself, this is a bound set by hand on what can be told at once,
and it goes to the owner with it.

### On a real server, fourth round

Purpur 26.2 build 2633 with YAML, two test players, on the state with the one line (`947859f`): **126 of 127 checks, and 7
of 7 after the restart.** The one failure is E5 as before: not all of the twenty offspring descend from the item in
question, because a harvest nearby made another artifact a parent too. 6 of the 20 keep the parent's sense, about the third
that the new way of varying gives for a sense of one reading. SQLite and MySQL were not run on this state, and the server's
time per tick was not measured.

The same again on `605992c`, with the copies of readings (2026-12-24): **126 of 127 checks, and 7 of 7 after the restart;**
E5 as before, with 5 of the 20 offspring keeping the parent's sense. Quick tier 1,050 tests, slow tier 56, no failures.

### The fourth registered run: fixed before it starts (2026-12-24)

**One run** of 96,000 turns with seeds 601 to 612, which nobody has used, in the changing, the living and the steady world,
made in pieces of six seeds. It measures the plugin and the model of `172a6af`: the state with the one line and the shared
line, which the owner has not decided on. It is made on that state so that the decision about an alpha can rest on a
registered result. Should the owner decide against the line, this run says nothing about the plugin that ships, and that
state gets a run of its own on other seeds.

**The five rows, and what follows from them, are those fixed for the third round** ("Criteria fixed on 2026-12-23"), word
for word, with "lasts" and "beats" as defined there.

**Added before the run, for the owner's second requirement** (2026-12-23: not behind the hand-made kit). In a world the
plugin is **not behind the kit** when trips led in the last third, plugin with the aids less kit, taken seed by seed, are
on average not below zero by more than twice their standard error. It is **ahead** when they are above zero by more than
twice that error. The same without the aids is reported and decides nothing.

**I expect:** rows 1 to 4 pass in all three worlds, with the aids and without. Row 5 fails in all three with the aids;
without them it may pass in the changing world, as it did twice on the development seeds. Against the kit: ahead in the
changing and the steady world; in the living world behind by about a fifth, which twelve seeds may or may not put beyond
twice the error.

Nothing in this is changed afterwards, and the run is not repeated to get another result.

    TURNS=96000 SEEDS=6 FIRST_SEED=601 ./scripts/run-open-endedness-test.sh changing   # then living, steady; then FIRST_SEED=607
    ROWS=directory-with-the-six-files ./scripts/run-open-endedness-test.sh              # the verdict

### The fourth registered run (2026-12-24)

Made once, as fixed above: 96,000 turns, seeds 601 to 612, three worlds, plugin and model of `172a6af`, in six pieces of
six seeds, none of which stopped or was made twice. The numbers and the computed verdict are in
`docs/data/open-ended-evolution/registered-2026-12-24/`. Trips led are per 1,000 player turns in the last third; where two
numbers stand, the first is with the selection aids and the second without.

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed | 5 / 5 | 5 / 5 | 5 / 5 |
| Trips led | 7.39 / 7.39 | 12.16 / 12.30 | 1.53 / 1.50 |
| Hand-made kit | 7.00 | 10.29 | 1.81 |
| Plugin less kit, seed by seed | +0.39 ± 0.19 / +0.39 ± 0.21 | +1.87 ± 0.24 / +2.01 ± 0.31 | -0.28 ± 0.09 / -0.31 ± 0.14 |
| By the rule, with the aids | ahead, by 2.01 times the error; 10 of 12 seeds | ahead; 12 of 12 seeds | **behind**; 3 of 12 seeds ahead |
| Without further growth (frozen) | 7.37 | 11.92 | 1.45 |
| Plugin less frozen | +0.02 ± 0.14 / +0.02 ± 0.18 | +0.24 ± 0.19 / +0.37 ± 0.37 | +0.08 ± 0.07 / +0.05 ± 0.09 |
| Working parts, middle third, then last | 2.65, 2.70 / 2.77, 2.81 | 3.40, 3.71 / 3.39, 3.50 | 2.51, 2.59 / 2.51, 2.49 |
| Families born in the last third | 222 / 241 | 353 / 337 | 82 / 71 |
| Random and redrawn arms, trips led | 0.33, 0.13 | 0.76, 0.19 | 0.08, 0.04 |

**What follows, by the rules fixed before the run:**

- **Rows 1 to 4 pass in all three worlds, with the aids and without.** Diversity lasts, lineages are born and die, new
  niches, survival driven by outcomes. The owner's four conditions hold in the model, for the second registered run in a
  row and on a state in which a player is told only what a screen can show.
- **Row 5 fails in all six cases.** No world may be called growing without end. For all three the text is: it keeps
  adapting and does not keep growing. In the steady world with the aids the working parts do rise (3.40 to 3.71, four
  times the error), but the arm that may not grow past its first third rises too and leads about as often, so growth past
  what was reached early buys nothing that can be measured.
- **Against the hand-made kit:** ahead in the changing world, though only just (2.01 times the error), clearly ahead in the
  steady world, and **behind in the living world** by 0.28 of 1.81, about a sixth, at three times the error. The owner's
  second requirement, not behind the kit, is met in two worlds of three.

**Against what was expected:** rows 1 to 4 as expected. Row 5 as expected with the aids; without them it did not pass in
the changing world, where it had passed twice on the development seeds. The kit as expected, and the living world's gap
is beyond twice the error. One thing the development seeds had shown did not come back: in the steady world the arm that
may not grow did not lead more often than the plugin (11.92 against 12.16). Nothing had been changed for it.

**How the worlds ran over time** (trips led in the first, middle and last third, with the aids): changing 6.28, 7.25, 7.39,
kit 7.01, 6.99, 7.00; steady 8.70, 11.46, 12.16, kit 9.49, 10.09, 10.29; living 1.32, 1.54, 1.53, kit 2.00, 1.91, 1.81. The
kit starts ahead everywhere, because its first items already point to things at full reach. Evolution passes it within
the first third to half of the run where items lead often, and has not caught up where they lead rarely.

**Limits, as before:** this is a model and not a server. The selection aids are on in the plugin. The state measured holds
the one line and the shared line, which the owner has not decided on; without them a server credits items for words
nobody saw, and this run says nothing about that state. On a server the open finding E5 stays.

### Why evolution stayed behind the kit in the living world (2026-12-24)

Looked into after the registered run, on the development seeds (221 to 226, 48,000 turns, trips led per 1,000 player
turns in the last third). Nothing here changes the registered result above.

**The kit's lead there was its reach.** Every sense of the kit sees ten blocks, the farthest a sense can. Given the mixed
reach that evolution's new readings started with (two to ten blocks, by chance), the kit leads 1.21 trips where the plugin
leads 1.45. In that world things lie three times as far apart, so reach decides how often a sense finds what its holder
wants.

**Evolution did not lengthen reach, because most credit says nothing about reach.** After 48,000 turns the readings there
still had a mean reach of about six blocks, which is what chance gave them. In one run looked at closely (seed 221, one
run, no spread), the items a player wore earned 21.9 credits per 1,000 turns: 2.3 for a trip an item led and 18.8, or 86
in 100, for a common thing the holder used in passing. Of the latter, 94 in 100 were for something within arm's reach
when it was last told. (In the changing world: 8.8 and 12.7 of 23.6.) Most of what a sense is paid for is naming the block
at its holder's feet, and that pays the same whether the sense sees two blocks or ten.

**What that costs.** The model can leave out credit for things used in passing; no server can, because it does not know
what a player wants. Without it the plugin leads 2.83 trips there instead of 1.45 (1.17, 2.16, 2.83 by thirds), and the
kit 3.87 instead of 1.80. So that credit is why both lead so rarely there. It is not why the plugin was behind: the kit
gains more from leaving it out than the plugin does, and its lead grows from 0.35 to 1.04. What it explains is why
selection could not find reach.

**Rules for credit that a server could apply were tried, and none is adopted.**

| On the development seeds | living: plugin | living: kit | changing: plugin | steady: plugin |
| --- | --- | --- | --- | --- |
| As committed | 1.45 | 1.80 | 7.37 | 11.46 |
| Nothing for a thing that was within reach when it was told | 1.30 | 2.26 | | |
| That, and only when the holder went there about as fast as one walks | 0.85 | 2.61 | | |
| A led trip counts as many blocks as the holder came since the latest telling | 1.90 | 2.22 | 6.31 | 10.99 |
| The same from the first telling, built into the plugin with tests | 1.47 | | 6.55 | |

Under the first two rules the kit does better the stricter the rule, and evolution worse (the first step is within its
error, -0.15 ± 0.18; the second is not, -0.60 ± 0.21). The kit needs no search and gains from cleaner credit. Evolution
loses the feedback it feeds on, and it finds what coincidence is left: under the first rule it seems to have bred senses
for marks on common things, which are seen from far off and then used in passing. Counting by distance since the latest
telling moves credit from near things to far ones: in the living world evolution then leads more often (+0.46 ± 0.14), in
the changing world less often (-1.06 ± 0.37), in the steady world the same within the error (-0.47 ± 0.54). In the form
that could be built into the plugin the gain in the living world is gone (+0.02 ± 0.11) and the loss in the changing world
is not (-0.82 ± 0.38). None of the four led more often in every world, so all were taken out again. A measure that can tell being led from coincidence for certain needs a control: withholding some of what items
would say and seeing whether their holders act anyway. That costs players messages, so it is the owner's to decide, and it
is not built.

### New readings look as far as a sense can (2026-12-24)

**What changes.** A search that is new, in a founder or in a reading that comes to an offspring, starts at ten blocks,
the farthest a sense can see (a search for marks reaches six times as far, so sixty). Until now it started anywhere from
two to ten. A copy keeps its parent's reach, and offspring still change reach two blocks at a time
(`SenseMutation.range`, test `aNewSearchLooksAsFarAsASenseCanAndOffspringChangeThatTwoBlocksAtATime`).

**In effect reach is now set by hand, not evolved.** A change of reach is rare, of the order of one change in several
hundred, and from ten it can only go down. In the runs looked at afterwards (seed 221; living at 48,000 and 96,000 turns, changing at 96,000)
every reading that searches still saw ten blocks at the end. Reach costs recovery where a reading tells something, three
parts at ten blocks instead of two at six, so a line could gain by shortening it; a search inside a condition costs the
item nothing whatever its reach. Before this change reach varied with every new reading, and selection made nothing of
it in the two worlds looked at: one reading in ten had the full reach after 48,000 turns, as many as chance gives.

**Senses that act reach as far.** A sense that lights, feeds or stokes what it finds does so at the place its search
found, so a new one now acts ten blocks away as a rule, where before that was the longest case. Sight and permission
are checked as before.

**Why this and not something finer.** By the measure agreed for changes to how senses vary, trips led on the development
seeds: living 1.45 to 2.39 (+0.95 ± 0.22), changing 7.37 to 8.57 (+1.20 ± 0.22), steady 11.46 to 13.45 (+1.99 ± 0.32).
Without the aids: 1.60 to 2.36, 7.57 to 9.12 and 12.03 to 13.50.

**What it is and is not.** It is a starting point set by hand, the same one the hand-made kit has. Evolution did not find
long reach in the living world; it was given it, because there the credit is too coarse to find it. What evolution still
does by itself is everything else: what to look for, in what state, from where, in how many readings, and whether to give
reach up again.

**On the server** a block search reads the cube around its holder once a tick for all readings and all items, widened to
the longest reach asked for, and each reading then goes through what was read: 9,261 blocks at ten, 3,237 on average
before. See "What a search costs on a server" below for the measurement.

### With the controls, new readings at full reach (2026-12-24)

The whole experiment, all eight arms, on `a738f85`: the six development seeds 221 to 226, 48,000 turns, judged by the
experiment's own rule. These are development seeds, so this is no registered result. Data and verdict:
`docs/data/open-ended-evolution/development-2026-12-24-full-reach/`.

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed, with the aids / without | 5 / 5 | 5 / 5 | 5 / 5 |
| Trips led, with the aids / without | 8.57 / 9.12 | 13.45 / 13.50 | 2.39 / 2.36 |
| Kit | 6.88 | 10.20 | 2.08 |
| Plugin less kit, seed by seed | +1.69 ± 0.32 / +2.25 ± 0.39 | +3.25 ± 0.27 / +3.29 ± 0.56 | +0.31 ± 0.12 / +0.27 ± 0.22 |
| Without further growth (frozen) | 9.01 | 13.56 | 2.47 |
| Plugin less frozen | -0.44 ± 0.16 / +0.11 ± 0.42 | -0.11 ± 0.30 / -0.07 ± 0.55 | -0.07 ± 0.22 / -0.11 ± 0.15 |
| Working parts, middle third, then last | 2.51, 2.45 / 2.64, 2.65 | 3.21, 3.29 / 3.06, 3.16 | 2.71, 2.40 / 2.46, 2.40 |
| Families born in the last third | 122 / 140 | 158 / 159 | 50 / 57 |
| Random and redrawn arms, trips led | 0.46, 0.16 | 0.82, 0.25 | 0.09, 0.07 |

**Rows 1 to 4 pass in all six cases.**

**Against the kit** the plugin is clearly ahead in the changing and the steady world. In the living world it is ahead by
the letter of the rule fixed for the fourth registered run with the aids (+0.31 ± 0.12), and not behind without them, but
that says less than it seems. The kit was not changed, yet its own figure in the living world is 2.08 here and was 1.80 on
the commit before (changing 6.88 from 7.08, steady 10.20 from 10.38): the birth code now draws one random number fewer for
each new search, and every arm takes another course on the same seed. Taken seed by seed the kit is "ahead" of its own
earlier run by 0.28 ± 0.09. So a lead of 0.31 on six seeds is the size of what another draw of the same kit gives. What
the development seeds show for the living world is that the plugin is no longer behind. The 0.59 in the note sent with
`a738f85` compared the plugin with the kit's earlier figure and was wrong to quote. Twelve unused seeds have to show
whether there is a lead.

**Growth (row 5) fails in all six cases.** The arm that may not grow past what had worked in its first third leads as
often as the plugin in five comparisons of six, and in the changing world with the aids more often, by 0.44 ± 0.16.
Working parts per ability rise nowhere by more than twice the error, and fall by more than that in the living world with
the aids (-0.31 ± 0.12). In this state nothing is gained by growing larger after the first third. One possible reason,
not measured: with every search at full reach the first readings of a long sense find something more often, the line is
full sooner, and later readings are neither told nor paid.

**Over the run** trips led by thirds, with the aids: changing 7.35, 8.65, 8.57 (kit 6.73, 7.10, 6.88); steady 8.77,
12.83, 13.45 (kit 9.01, 10.23, 10.20); living 2.04, 2.74, 2.39 (kit 2.49, 2.38, 2.08). In the living world the plugin,
the kit and the frozen arm all lead less often in the last third than in the middle one, none by more than twice its
error.

**Twice as long, living world only** (the same six seeds, 96,000 turns, plugin with and without the aids and the kit; a
development run): by thirds the plugin leads 2.39, 2.42, 2.32 trips with the aids and 2.14, 2.33, 2.33 without, the kit
2.44, 2.09, 1.91. In the last third the plugin less the kit is +0.41 ± 0.10 with the aids and +0.42 ± 0.17 without. The
plugin holds what it has over the longer run and the kit loses. The first half of this run is the run above, so it is
not a second sample.

### What a search costs on a server (2026-12-24)

Looking further costs the server more, so this was measured on a real server, and it turned out that it never had been:
the figure in the server kit ("0.47 ms for the worst chunk crossing") timed the event that books a search, not the
search. It is withdrawn; see `server-tests/release-readiness/README.md`.

Measured properly, the worst crossing that can be built (six items, senses of twelve readings, nothing found, the kinds
asked for all around but out of sight) took 9.5 ms of main-thread time in the median and 17 ms at most at ten blocks,
and 3.9 ms at six blocks. A tick has 50 ms. That was too much, so the search was made cheaper: a reading now goes through
the blocks of its kind only, not through every block read, and a block's state is read once a tick however many readings
ask (`Look.each`, `Look.more`, `ServerSurroundings.nearestBlock`). What a reading finds is unchanged, and a block's state
is now checked against the world again before it is told. The same crossing then took 6.5 ms in the median and 10.8 ms
at most. What is left is reading the blocks around the holder once a tick and up to 24 looks along a ray for each
reading whose kind is near but hidden, and the plugin's own budget lets a holder's items answer a scan three times in
1.2 seconds. What a crossing costs in ordinary play, where a sense that finds something stops, was not measured.

### The fifth registered run: fixed before it starts (2026-12-24)

**One run** of 96,000 turns with seeds 701 to 712, which nobody has used, in the changing, the living and the steady world,
made in pieces of six seeds. It measures the plugin and the model of the commit that adds this section: new searches at
full reach, with the one line and the shared line, which the owner has not decided on. Should the owner decide against
the line or against the full reach, this run says nothing about the plugin that ships, and that state gets a run of its
own on other seeds.

**The five rows, and what follows from them, are those fixed for the third round** ("Criteria fixed on 2026-12-23"), word
for word, with "lasts" and "beats" as defined there. **The rule against the kit is the one fixed for the fourth run**:
not behind when plugin with the aids less kit, seed by seed in the last third, is on average not below zero by more
than twice its standard error; ahead when it is above zero by more than twice that error; the same without the aids is
reported and decides nothing.

**I expect:** rows 1 to 4 pass in all three worlds, with the aids and without. Row 5 fails in all six cases. Against the
kit: ahead in the changing and the steady world, by a wide margin. In the living world not behind; whether ahead I cannot
say, because the lead on the development seeds (+0.31 ± 0.12 at 48,000 turns, +0.41 ± 0.10 at 96,000) is the size of what
another draw of the same kit gives. The frozen arm will lead about as often as the plugin everywhere.

Nothing in this is changed afterwards, and the run is not repeated to get another result.

    TURNS=96000 SEEDS=6 FIRST_SEED=701 ./scripts/run-open-endedness-test.sh changing   # then living, steady; then FIRST_SEED=707
    ROWS=directory-with-the-six-files ./scripts/run-open-endedness-test.sh              # the verdict

### The fifth registered run (2026-12-24)

Made once, as fixed above: 96,000 turns, seeds 701 to 712, three worlds, plugin and model of `87d8346`, in six pieces of
six seeds, none of which stopped or was made twice. The numbers and the computed verdict are in
`docs/data/open-ended-evolution/registered-2026-12-24-fifth/`. Trips led are per 1,000 player turns in the last third;
where two numbers stand, the first is with the selection aids and the second without.

| | changing | steady | living |
| --- | --- | --- | --- |
| Rows failed | 5 / 5 | 5 / 5 | 5 / 5 |
| Trips led | 8.99 / 9.04 | 13.66 / 13.58 | 2.40 / 2.32 |
| Hand-made kit | 7.22 | 10.42 | 1.79 |
| Plugin less kit, seed by seed | +1.77 ± 0.17 / +1.82 ± 0.23 | +3.24 ± 0.34 / +3.16 ± 0.15 | +0.61 ± 0.11 / +0.53 ± 0.12 |
| By the rule, with the aids | ahead; 12 of 12 seeds | ahead; 12 of 12 seeds | ahead, by 5.4 times the error; 12 of 12 seeds |
| Without further growth (frozen) | 9.27 | 13.45 | 2.38 |
| Plugin less frozen | -0.28 ± 0.15 / -0.23 ± 0.27 | +0.21 ± 0.22 / +0.13 ± 0.18 | +0.02 ± 0.09 / -0.06 ± 0.14 |
| Working parts, middle third, then last | 2.58, 2.63 / 2.60, 2.64 | 3.18, 3.36 / 3.14, 3.24 | 2.66, 2.63 / 2.56, 2.53 |
| Families born in the last third | 245 / 255 | 380 / 388 | 119 / 106 |
| Random and redrawn arms, trips led | 0.56, 0.18 | 1.04, 0.26 | 0.12, 0.07 |

**What follows, by the rules fixed before the run:**

- **Rows 1 to 4 pass in all three worlds, with the aids and without.** Diversity lasts, lineages are born and die, new
  niches, survival driven by outcomes. The owner's four conditions hold in the model, for the third registered run in a
  row.
- **Row 5 fails in all six cases.** No world may be called growing without end. For all three the text is: it keeps
  adapting and does not keep growing. In the steady world with the aids the working parts do rise (3.18 to 3.36, 2.7
  times the error), as in the fourth run, but the arm that may not grow past its first third rises too (3.09 to 3.36)
  and leads about as often, so growth past what was reached early buys nothing that can be measured.
- **Against the hand-made kit: ahead in all three worlds,** in every one of the twelve seeds, with the aids. In the
  changing world by 1.77 of the kit's 7.22, in the steady world by 3.24 of 10.42, in the living world by 0.61 of 1.79,
  about a third, at 5.4 times the error. Without the aids the same (the living world in 11 of 12 seeds). The owner's
  second requirement, not behind the kit, is met in all three worlds, on this state.

**Against what was expected:** rows 1 to 4 as expected, row 5 as expected. The kit as expected in the changing and the
steady world. For the living world I had written "not behind; whether ahead I cannot say": it is ahead, and by more than
the development seeds had shown (+0.31 ± 0.12 at 48,000 turns, +0.41 ± 0.10 at 96,000). The frozen arm leads about as
often as the plugin, as expected: none of the six differences is beyond twice its error. The nearest to it is the
changing world with the aids, where the arm that may not grow leads more often by 0.28 ± 0.15, 1.9 times the error. On
the development seeds that difference was 0.44 ± 0.16, which is beyond twice its error (2.8 times; six seeds, 48,000
turns, and the one comparison of six that stood out). By the rule this run does not confirm it. So in the changing
world, with the aids, growing past what had worked early may cost a little; nowhere is it shown to pay.

**How the worlds ran over time** (trips led in the first, middle and last third, with the aids): changing 7.77, 8.63,
8.99, kit 6.80, 6.94, 7.22; steady 10.49, 13.21, 13.66, kit 9.65, 10.24, 10.42; living 2.15, 2.41, 2.40, kit 2.07, 1.86,
1.79. In the fourth run the kit started ahead everywhere, because its first items already pointed to things at full
reach. Now the plugin's first items look as far, and with the aids it is ahead of the kit in the first third already
where items lead often (+0.97 ± 0.18 changing, +0.84 ± 0.22 steady) and level with it in the living world (+0.08 ± 0.07);
from the middle third on it is ahead, with the aids, in every seed of every world. In the living world the kit leads less often as the
run goes on (last third less first, -0.27 ± 0.12), and the plugin does not (+0.25 ± 0.19).

**What this run does not show.**

- It is a model and not a server, and the selection aids are on in the plugin.
- **The state measured is a proposal.** It holds the one line and the shared line, and new searches at full reach. The
  owner has decided on none of the three. (Later the same day the owner decided for the line and the shared line; the
  full reach is still not ruled on.) Without the line a server credits items for words nobody saw; without the
  full reach the plugin is, in all the model measures, the one of the fourth run, which was behind the kit in the
  living world.
- **Full reach is set by hand, as the kit's reach is.** The fourth run's gap in the living world was the kit's reach, and
  it was closed by giving new searches the same reach, not by selection finding it. What this run compares is
  everything else: which things an item looks for, in which order and under which conditions, against six forms
  written by hand. In effect reach is no longer something evolution varies.
- **The kit is one kit, written by Claude.** Being ahead of it shows that evolution does better than those six forms in
  this model. It does not show that nobody could write a better kit.
- Growth stays as it was: no row 5 anywhere, and what growth is to mean for an alpha is the owner's to say.
- On a server the open finding E5 stays, what a chunk crossing costs in ordinary play is not measured, and the server
  kit was run on YAML only on this state. (Run on SQLite and MySQL later the same day; results and two findings in
  `server-tests/release-readiness/README.md`.)

## Round 6: variety in what abilities do (begun 2026-12-24)

**Why.** Asked what growth is to mean, the owner answered: "Growth is desired, but too big would get unwieldy. we want
to make sure we've got plenty of different abilities. is everything curently doing this scavenger hunt thing?" So what
is wanted is more different abilities at a size that stays manageable, and row 5, which asks for ever more working
parts, measures the wrong thing. It is reported as before; a measure of variety in what abilities do is to take its
place, and it is fixed in writing before the next registered run.

**The answer to the question, and what it rests on.** For what evolution makes new: yes.

- Of the 54 base abilities one is the sense, 6 tell something and 46 act. The 46 are inherited as they are.
- What evolution builds is a sense: on some occasion, find the nearest thing of a kind and tell where it is. On
  development seed 221 (48,000 turns, with the aids) every trip an item led in the last third had that shape in all three
  worlds. 91, 64 and 95 in a hundred of those trips (changing, steady, living) were led by a way of two working parts;
  the rest added a condition or a mark, and no way of more than six parts led anybody.
- A sense can take on what a base ability does for 7 of the 53: Shepherd's Call, Soothing Hand and Mender's Touch on the
  creature that was clicked, Kindle, Nurture and Stoke on a block the sense found, Night Eyes on the holder. In the fifth
  registered run no sense did so in any trip.
- The test world counts trips that items led. Two of the abilities that act have something to act on in it.

**What the test world could not see, found by reading it:**

1. **Nobody in it asks an item anything.** A player clicks only when they use a creature or a thing with a switch, or
   bring on something they stand at. So whatever answers a click (a sense that tells when asked, and every sense that
   does something to a block it finds, because that needs the holder's click) is set off by accident alone. Of the 491
   senses worn at the end of the development run above in the changing world, 340 answered travelling, 126 a player in
   sight, 20 a harvest, 5 a click on a creature and none a click on a block. On a server a player who holds "Campfire
   Kindle Reflex" clicks to use it.
2. **Things are placed one by one at random,** so nothing about one thing says where another is, and what a player wants
   is one kind of thing in one state, sometimes at one time of day. A way of two or three working parts describes that
   fully, and that is where the ways in use stop. So this world has nothing that a way of more parts would find better,
   and a row that asks for ever more parts has nothing to measure in it. That is read from the model's code; it was
   Claude's view before. (Row 5 did pass twice on the development seeds, barely and without the aids; by the same
   reading such a pass says nothing about growth either.)
3. Forty-three of the abilities that act find nothing to act on, as recorded before.

**What is to be done, in this order.** (a) Players ask: whoever wants something that the item in their hand has a click
sense for clicks the ground to ask it. This changes the measuring world, not the plugin; it is judged by whether players
would do so and not by what comes out, the rate is an assumption and is shown at more than one value, and earlier runs
are not comparable with runs that have it. (b) A measure of variety in what abilities do, which counts ways of acting
beside ways of finding. (c) More base abilities lend what they do, where what they do can stand by itself, so that
evolution has more to build with than seven acts. (d) A registered run on unused seeds, with what counts fixed before.

**Players asking, tried first (development seeds 221-226, 48,000 turns, with the aids).** With a switch in the test
world that is off unless asked for (`-Dobtuseloot.asking=0.25`: a player who wants something that the item in hand has a
click sense for clicks the ground to ask it, one turn in four while they have nowhere to go), nothing moved. In the last
third, wants met a turn in a hundred were 30, 33 and 7 (changing, steady, living) without it and 30, 33 and 7 with it;
trips led 9, 13 and 2 both times. Players asked 430 to 2,912 times a run; 4 to 34 of 1,672 to 11,715 trips in the last
third were led by an answer to a click, and 0 to 9 of the last 500 births carried a sense that answers one. So that
nobody asked is not what keeps click senses rare here: a sense that answers travelling does the same work without being
asked. The switch stays in the test world, off.

**The owner then set the direction (same day), in their words in `skills/obtuseloot/references/decisions.md`:**
abilities are to be extremely varied and far outside "find a thing and say where" (a bow whose arrow hangs at the top
of its flight for ten seconds while the shooter looks out from there; a spear that vaults its holder over an enemy;
armor that makes its wearer one block tall, or three); what an ability does may last a moment, a set time or as long as
the item is worn; an ability may hold charges that come back by waiting (with the clock running or stopped while the
player is away), by a certain action, by crafting a certain item or by killing a certain mob; some abilities may be for
show alone, and everything is to be seen to begin and end; and evolution is to come up with all of this itself, so no
inherited trait is picked from a list written for the purpose. Steps (b) to (d) above are replaced by the plan below.


### The plan, and what is built (2026-12-24)

Everything in this section is Claude's design unless it is marked as the owner's. What the owner asked for is quoted
in the decision ledger; what follows is one way to meet it, and its limits are said where they are known.

**What an evolved ability is now.** Until this round it was a sense: an occasion, conditions, and parts that find
something and tell about it. It is now an occasion, a pace, conditions, and parts that tell or do. Each of the four is
inherited and varied at birth by the same operator as before (`SenseMutation`), one change per item, and nothing in it
is picked from a list of finished abilities.

- **Occasions, twenty-one instead of five.** The old five (travelling, a player in sight, a harvest, a click on a
  block, a click on a creature) and: a blow struck, being hurt, a blow the shield took, a shot, a shot's highest point,
  a shot that lands, a shot that strikes a creature (added after the first server runs, when it turned out a bow had
  no occasion for the commonest thing a bow does), a kill, crafting, sneaking, a jump, eating, breaking a block,
  breeding, being noticed by a creature, and being worn. An item is only born with an occasion its kind can set off: shots for bows, crossbows and tridents, blows
  for what is held and is not a bow or a shield, the shield's occasion for shields, being worn for armor.
- **Ten plain verbs,** each with dials that are inherited and varied one at a time: push the holder (up, toward, away
  from or over something, one to six blocks), toss a creature or one's own shot (up, toward, away), put the holder where
  a thing is (within 4 to 48 blocks), swap places with a creature, hold the holder, a creature or one's own shot still in
  the air (1 to 30 seconds), view from where a thing is (2 to 30 seconds), change the size of the holder or a creature
  (half a block to four blocks tall, 5 to 120 seconds), give a status effect (2 to 60 seconds), show particles in a
  shape, and play a sound. Where a dial is a word, the words are the game's own: every particle that needs no further
  data, every sound that does not go on and on, every status effect except those that only add or take health, armor or
  damage and the omens. A new game version brings its words with it.
- **Kept while worn.** An ability whose occasion is being worn keeps its parts up for as long as its conditions hold:
  a size, a status effect, a show. That is the owner's armor, and "effects can last … unlimited".
- **A pace.** An ability either waits for its item's shared recovery, as all did, or holds one to five charges of its
  own. What brings a charge back is inherited and varied too: time by the clock (it runs while the holder is away),
  time in play (it stops while they are away, and runs twice as fast), or something the holder does, which is any
  occasion narrowed by conditions about it, such as a kill of one kind of creature or crafting one kind of item. The
  kinds are those the item's holders have met.
- **Shows.** Particles and sounds cost nothing, earn nothing and never make an item wait. Every other verb begins and
  ends with a cue of its own that whoever can see the holder sees and hears, and a change of size is eased over twelve
  ticks. Nothing a verb does is written out: it is seen. The one exception is the count of charges, which is a change
  of state and stands above the hotbar for a moment.

**Where the verbs come from.** A new part of an evolved ability is drawn from what its place is known to have: what
can be told about it, what the line's own base abilities do, and the ten verbs, each as likely as any other. So any line
can come by any verb, with dials anywhere in their range. The first build let a line vary only the verbs it already
had. The first births on a server showed where that leads: of the offspring of the vaulting spear, those that lost the
push kept nothing that acts and had no way back, while telling can begin anywhere, so every line would have drifted
back to finding and telling. What a base ability does is still only open to a line that has it.

Eighteen starting abilities are written in the same grammar and drawn for a new item like any base ability. The first
four are the owner's examples as given: a shot that hangs at its highest point for ten seconds while the shooter looks
from there, a spear that vaults its holder over what it strikes, armor that makes its wearer one block tall, and armor
that makes them three. The other fourteen are Claude's, in the same spirit, and between them use every verb and every
way a charge comes back. From the first birth on they belong to their line. With the 54 base abilities that makes 72
things a new item can start with.

**What counts** (as first built; changed on 2026-12-25, see "What counts, measured" below). As for the base abilities
that act: an evolved ability that did something to the world counts once each time, on any occasion that the holder brought about or that happened to them. What an item does by itself while
its holder travels still has to lead to something, as before. Shows never count, and what is kept while worn does not
count either, like the eight worn base abilities. Two limits of this are known and not solved:

1. **Counting uses favours what is cheap.** A new item is meant for one of the kinds of thing its holder deals with,
   each as likely as any other, and its parent is one that was of use for that kind. Until this round a kind was a
   block clicked or broken, or a creature clicked; everything else was "moving about". All the new occasions would have
   fallen under that one heading, where the most frequent wins: a leap on every jump against a ten-second view from an
   arrow. Each use is now filed under what was done, and to what kind of thing where there is one
   (`ActionTarget.of`): the kind of creature struck, slain, bred or met, what did the harm, what was eaten or made,
   and for what has no thing the deed itself, a jump, a sneak, a shot. Whatever a player does is noted as something
   they deal with, whether or not an item of theirs answers it yet. So jumping a thousand times is one kind of doing,
   as breaking a thousand stones always was, and what answers a jump competes with what else answers a jump. Within
   one kind the cheaper act is still ready more often than the dearer one. What a verb costs in recovery, and what a
   deed pays toward a charge, are numbers Claude set by hand (they can be changed in the configuration); nothing has
   been measured to set them. Whether lines drift to the cheapest act of each kind is the first thing the next
   experiment has to show.
2. **The test world cannot see any of it yet.** It brings about the five old occasions only and leaves the verbs out,
   so its items are born as before and the fifth run's findings stand unchanged. Until it brings about blows, shots, jumps and the rest, and
   models what the verbs do, there is no registered run for this round.

**Decisions Claude took here, all open to the owner:** that what a charge costs follows from what the ability does and
is not a free dial (a free dial would be varied toward zero at once, since nothing would hold it back); that an ability
which holds charges neither waits for nor delays the item's other abilities; that another player is never held still or
changed in size by a click, only by a blow that the server let land, and is never held still at all; that a view ends
when the viewer sneaks, when their likeness is struck (the blow then lands on them), when they are moved or their mode
is changed by anything else, when they leave, and when the plugin stops; and that the view is done by making the viewer
a spectator for its length, because the game offers no other way to look from another place. Other plugins see that
change of mode.

**Steps.** 6a the grammar (done). 6b the verbs on a server (done, see the next section for what a server showed). 6c
the starting abilities and what players read (done for names, descriptions and `/ol info`). 6d checks on a real server
with two test players (YAML first). 6e a measure of variety, the test world extended to match, development on seeds
221 to 226, then a registered run on 801 to 812. 6f one look for everything players see, with nothing to download. 6g
close integration with PlaceholderAPI, LuckPerms and AuraSkills.

### What counts, measured (2026-12-25)

**The test world now has what players do.** Beside the three worlds of the earlier rounds, which are untouched, there
are `steady-doing`, `changing-doing` and `living-doing`: the same worlds, in which players also jump, sneak, fall, eat,
craft, fight with what they hold (a pickaxe, a sword, a bow or a spear, by turns among the players), are struck, kill,
break blocks and breed animals. Every occasion an evolved ability can listen to comes about, every verb does in the
model what it does on a server, charges are spent and come back as in the plugin, and seven base abilities answer what
happens by themselves, as they do on a server. The catalog is the plugin's own. The old worlds give the same numbers
as before to the last digit (checked on the changing and the living world, 4,000 turns, seed 221, all arms).

**What this world cannot say.** Its players want things found. Nothing in it wants a leap, a view from an arrow or a
change of size, so it gives what an ability does no value at all. It can show whether abilities that do things crowd
out finding, and how varied they stay. It cannot show whether players like them.

**Five ways of counting, tried on the development seeds** (`living-doing`, 24,000 turns, seeds 221 to 223, with the
aids; last third, for each player in 1,000 turns; the numbers are in
`docs/data/open-ended-evolution/counting-rules-2026-12-25/`, with the rule in the first column; made on states of the
test world during the day's work, so the judging command does not read them):

| What counts as of use at once | Wants met | Trips led |
| --- | --- | --- |
| Items made by hand for this world (the kit) | 6.43 | 1.34 |
| Parents chosen at random | 5.58 | 0.09 |
| Whatever an ability did, every time (as built on 2026-12-24) | 5.76 | 0.41 |
| The same, once for each kind of doing in the time that is looked back on | 5.69 | 0.48 |
| Evolved abilities only when asked for; base abilities that answer by themselves once | 5.85 | 0.52 |
| **Only what the holder asked for; anything else when they go on with what it concerned** | **6.52** | **1.40** |
| The same, with the seven base reactions switched off | 6.41 | 1.24 |

With any credit for what an item does by itself, finding fell to about a third of the kit's level. The cause is plain
from the births: an ability that fires at every jump or every broken block is "of use" thousands of times, so it and
whatever shares its item become the parents, whether or not anybody wanted it. Counting each kind of doing once did
not help: lines then moved to occasions that are filed under many kinds (crafting, eating, kills), and senses that
answer travelling all but died out (3 to 12 of about 740 evolved abilities worn at the end).

**The rule as it now is in the plugin** (Claude's decision; the owner's to overturn):

- What an ability does counts at once only when its holder **asked for it**: a click with the item on a block or a
  creature, or a jump pressed in the air, which does nothing else (`AbilityTrigger.asked`).
- Anything else, told or done, counts when the holder **goes on with what it concerned**: they break, click or strike
  the thing that was named or that something was done to. That was already the rule for everything an item tells. A
  shot of theirs that strikes a creature now counts as going on with it, like a blow; until now nothing a bow told or
  did could be seen to matter.
- Shows never count, and what is kept while worn does not count, as before.

This is the owner's fourth requirement read strictly: survival is driven by what is measured in the game, and an
effect nobody asked for is not a measured wish.

**What follows from it, plainly.** Of the 54 base abilities, 14 answer a click and 28 answer by themselves something
that happens: a block broken, a harvest, a blow given or taken, a kill, a meal, a sneak (the replanting hoe, the
magnet hands, the soft landing and so on). None of the 28 names a block or a creature its holder could go on with, so
none of them is counted any more. (Of the other twelve, eight are kept while worn and never counted, and four tell
something and count as before.) They, and every evolved ability that fires on a jump, a blow or a meal and
names nothing its holder then deals with, are **not selected for**. They vary by mutation and travel with items that
earn their place by finding, or by something asked for. So what abilities *do* is varied by chance and kept by
descent, not chosen for being liked, and nothing in the plugin can tell a liked leap from an unwanted one. A sense
that answers "a creature comes at you" earns whenever its holder then fights the creature, which is a weak sign of
use and is left as it is. What the plugin has to remember is small again: an ability that fires all the time no
longer leaves a sample each time.

### A measure of variety in what abilities do (2026-12-25)

The owner's answer on growth (2026-12-24) was that plenty of different abilities are wanted and ever larger ones are
not. So in a world with deeds row 5 no longer asks for growth. Growth is still computed and printed under the rows,
without being judged.

**What is counted.** An ability *does something in a way* when one item did it at least five times in a third of the
run. A way is the occasion, whom or what it was done to (the holder, what the occasion was about, or something
found), and what was done, without how far or how long: a leap at a jump, a halt in the air at a blow taken, a shove
of the creature a shot struck. Shows are left out. Each ability counts once for each way, however often it fired,
because how often is exactly what nothing in the game can vouch for.

**Row 5, "Plenty of different things done", passes** when in the last third all of these hold, as means over the seeds:

1. among 100 abilities that do something, drawn at random, the ways are as varied as at least **10** equally common
   ways would be (the effective number, as for abilities and kinds in rows 1 and 3). Fewer would mean less than one
   way for each of the ten verbs;
2. that number **lasts**: it is at least three quarters of what it was in the middle third;
3. without the aids it is at least three quarters of what it is with them;
4. ways that worked for nobody in an earlier third still come into use;
5. more abilities do something, for each player, than when parents are chosen at random, by more than twice the
   standard error ("beats", as in the other rows).

The numbers for random parents and for abilities drawn anew at each birth are printed beside. They are not part of
the row, because drawing anew gives the widest variety there can be and almost no ability that anybody keeps.

**What the row does not show.** That there are many kinds of doing is owed to variation and descent, as said above; the
row would catch a collapse to a few cheap acts, and it would catch acting abilities dying out. The number of ways is
finite (occasions times targets times what the verbs do), so new ways must become rarer in a long run; how far or how
long, and under which conditions, varies without end and is not counted.

### With every control, on the development seeds (2026-12-25)

24,000 turns, seeds 221 to 223, all eight arms; numbers and the computed verdict in
`docs/data/open-ended-evolution/development-2026-12-25-deeds/`. Three seeds make wide errors, and a row that needs
"beats" can fail on them alone.

| World | Arm | Rows 1 to 4 | Row 5: ways among 100, then (random, redrawn) | Abilities that do something (random) | Trips led | Against the kit, trips led |
| --- | --- | --- | --- | --- | --- | --- |
| changing-doing | with the aids | passed | passed: 29.4, then 31.4 (26.4, 44.0) | 12.2 (2.9) | 5.93 | ahead, +0.56 ± 0.07 |
| changing-doing | without | passed | passed: 35.4, then 29.3 | 11.8 | 4.19 | **behind**, -1.19 ± 0.42 |
| living-doing | with the aids | **3 failed** | passed: 22.7, then 21.2 (26.6, 33.1) | 9.6 (3.1) | 1.53 | not behind, +0.17 ± 0.28 |
| living-doing | without | passed | passed: 22.4, then 23.3 | 10.3 | 1.54 | not behind, +0.18 ± 0.33 |
| steady-doing | with the aids | passed | passed: 24.6, then 23.3 (30.6, 37.5) | 14.2 (3.6) | 10.97 | ahead, +2.82 ± 0.71 |
| steady-doing | without | passed | passed: 23.3, then 21.0 | 14.6 | 12.44 | ahead, +4.29 ± 0.49 |

The kit led 5.38, 1.36 and 8.15 trips; random parents 0.44, 0.12 and 0.55. Growth, which is no longer judged, failed
in all six cases as in every round before. New ways of doing came into use at 3.8 to 4.5 per 1,000 turns in the last
third, about half the rate of the middle third.

### The sixth registered run: fixed before it starts (2026-12-25)

**One run** of 24,000 turns with seeds 801 to 812, which nobody has used, in `changing-doing`, `living-doing` and
`steady-doing`, all eight arms, made in two pieces of six seeds. It measures the plugin and the model of the commit that
adds this section.

**It is a quarter as long as the earlier registered runs.** A turn in these worlds does several times as much, and a
run of the old length would take most of a day on the machine there is. So this run cannot say whether what it finds
holds over a longer time; a longer one on further unused seeds can follow, and its length would be fixed beforehand
too.

**Rows 1 to 4 are those fixed for the third round** ("Criteria fixed on 2026-12-23"), word for word and computed by the
same code, with "lasts" and "beats" as defined there. They are counted on trips that items led, so they are about
finding, in a world where items also do things. **Row 5 is the one defined above**, in place of growth, as the owner
decided on 2026-12-24; growth is printed and not judged. **The rule against the kit is the one fixed for the fourth
run:** by trips led in the last third, plugin with the aids less kit, seed by seed; the same without the aids is
reported and decides nothing.

**What a result will mean.** All five rows passed with the aids and without, and not behind the kit, in all three
worlds: the owner's four requirements and the two conditions for an alpha are met *in a world where abilities act and
only finding has a value*. Whether that is enough for an alpha is the owner's decision, with the limit above in view.
A failed row is reported as failed; nothing is tuned and the run is not repeated to get another result.

**I expect:** rows 1, 2 and 4 pass everywhere. Row 3 passes in the changing and the steady world; in the living world
it failed with the aids on three development seeds and I do not know which way twelve seeds will put it. Row 5 passes
in all six cases. Against the kit: ahead in the steady world, not behind in the living world, and in the changing
world not behind with the aids; without the aids it may be behind there.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # with TURNS=24000 SEEDS=6 FIRST_SEED=801, then 807
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict

### The sixth registered run (2026-12-25)

Made once, on the classes of `a142901`, the commit that fixed its criteria: 36 runs (three worlds, seeds 801 to 812),
each with all eight arms, in two pieces of six seeds. Every run ended without error. The numbers and the computed
verdict are in `docs/data/open-ended-evolution/registered-2026-12-25-sixth/`. (The commit after it, `8440790`, changes
colours in command output and nothing that breeds or is measured.)

**All five rows passed in all three worlds, with the aids and without.**

| World | Arm | Rows 1 to 4 | Row 5: ways among 100, then (random, redrawn) | Abilities that do something (random) | Trips led | Against the kit, trips led |
| --- | --- | --- | --- | --- | --- | --- |
| changing-doing | with the aids | passed | passed: 24.3, then 26.5 (28.2, 41.7) | 13.3 (3.1) | 6.43 | not behind, +0.12 ± 0.42 |
| changing-doing | without | passed | passed: 27.4, then 25.6 | 13.7 | 6.95 | not behind, +0.64 ± 0.55 |
| living-doing | with the aids | passed | passed: 24.7, then 26.2 (26.3, 36.7) | 9.9 (2.8) | 1.31 | not behind, -0.10 ± 0.14 |
| living-doing | without | passed | passed: 24.9, then 25.7 | 9.1 | 1.08 | **behind**, -0.32 ± 0.10 |
| steady-doing | with the aids | passed | passed: 24.8, then 23.5 (29.4, 41.5) | 15.4 (3.9) | 11.91 | ahead, +3.13 ± 0.65 |
| steady-doing | without | passed | passed: 23.3, then 22.0 | 14.8 | 12.32 | ahead, +3.54 ± 0.36 |

The kit led 6.31, 1.41 and 8.78 trips for each player in 1,000 turns; random parents 0.51, 0.11 and 0.67; abilities
drawn anew at each birth 0.05, 0.01 and 0.05. New ways of doing came into use at 4.4 to 4.9 per 1,000 turns in the
last third, down from 6.7 to 8.4 in the middle third.

**By the rule fixed beforehand** the plugin as it ships, with the aids, is not behind the hand-made kit in the changing
and the living world and ahead of it in the steady one. Without the aids it is behind the kit in the living world by
about a quarter of what the kit leads; that comparison was fixed as reported and deciding nothing.

**Against what I expected.** Rows 1, 2, 4 and 5 passed everywhere, as expected. Row 3, which I could not call in the
living world, passed there with the aids and without (newcomers served 0.67 and 0.69 against 0.23 with random
parents). Against the kit I expected the plugin without the aids to be at risk in the changing world; it was not
behind there, and was behind in the living world instead, which I had not expected.

**Growth, printed and not judged,** would have failed in all six cases by the rule of the earlier rounds. Abilities in
use gained working parts in the steady world (2.81, then 3.08 with the aids; 2.86, then 3.21 without) and slightly in
the changing one, and in no world did the plugin lead more trips than the arm in which nothing new arises after the
first third (6.94, 1.15 and 11.89). As in every round before: what leads players at the end was mostly there after
the first third.

**What this shows and what it does not.** In a world where abilities act, the owner's four requirements hold for the
plugin with its aids and without them, plenty of different things are done and go on being done, and finding is level
with or ahead of items made by hand. It does not show any of the following:

- that this holds over a longer time. The run is a quarter as long as the earlier registered ones.
- that players like what the abilities do. The test world gives doing no value; only finding has one.
- that what abilities do is selected for. Where the holder did not ask and does not go on with what was done, it is
  varied by mutation and kept by descent; the row would catch its collapse and shows none.
- that evolution here is open-ended without limit. The ways of doing are finite, new ones come more slowly, and what
  leads players at the end was mostly there after the first third.

Whether this is enough to call the plugin an alpha is the owner's decision.

## Round 7: what is done unasked is selected for; does evolution level off (begun 2026-12-25)

### What the owner asked for

After the sixth registered run the owner wrote: "unasked abilities should also be evolved/inherited/mutated.
evolution needs to not level off,at least not too bad." The first overturns the cost of the counting rule above: what
an item does by itself was varied by mutation and carried along, and not chosen for anything.

### Tried like a remedy (2026-12-25)

**The difficulty.** Whatever an ability does unasked cannot be counted each time it happens; that was measured above
and made whatever fires most the parent of everything. It can only count for the difference it makes to its holder,
and nothing in the plugin knows what any ability is for.

**What the game counts for every player** is health, food, experience and what they pick up. Five seconds after
something happened to a player each of the four stands higher or lower than before. That is the only measure used.

**Three ways of reading it were built and run; two failed.**

1. *One item against how such occasions usually go.* An item meets too little: in the twenty minutes that are looked
   back on, almost no item had eight occasions of one kind (1,179 items and kinds with evidence, 2 counted).
2. *Everybody's items with the same ability against how such occasions usually go.* This had the numbers, and bred a
   loophole within one run: abilities that answer only "when health is below full" looked good, because health comes
   back by itself, and so did abilities carried by players who fight little. The comparison was between different
   moments and different players, not between doing and not doing.
3. *A trial.* One occasion in ten that an ability would answer unasked passes unanswered, at random, and the answered
   occasions are compared with the passed ones. Only chance can pick occasions that differ in nothing but the
   answer. **This is what the plugin now does.**

**The rule** (`ecology/Fortunes`, `LocalEcosystem.holdsBack`; Claude's decision, the owner's to overturn):

- An ability that is about to do something unasked (not a click, not a jump pressed in the air; not something that
  only tells or shows) is held back one time in ten, by chance. Nothing is said and it costs the item nothing.
  Chance decides once for each deed on each occasion and for everything the holder carries: when a deed passes, none
  of their items does it this time, and the occasion counts once for the deed however many items share it. An ability
  passes when any of its deeds does (changed 2026-12-26, see below).
- Either way the holder's four counts are taken, and taken again five seconds later. The change is put on one scale
  by how occasions of that kind go for everybody (mean and spread; one occasion counts for at most two standard
  deviations either way).
- What is tried is a **deed**: the occasion and one thing done on it, to whom and in which way, as "when hurt: the
  holder is pushed up". How strongly, under what condition and how often are left out, so that abilities which differ
  only in those are tried together. An ability that does several things tries each at once. A hand-made ability is
  its own deed.
- Everybody's trials of a deed are added up for as long as the server runs and kept over restarts. Past 4,096 trials
  in one measure what is known is halved, so that it can stop being true.
- A deed is **shown to help** when answered occasions went better than passed ones by more than three times what
  chance alone would show between as many of each, with at least eight of each. Three and not two, because every deed
  is tried at once in four measures and a deed that passes makes parents: at two, one in forty passes by luck.
- Each time an item does a deed that is shown to help, that is a **measured use** of the item for the kind of thing
  the occasion was about, worth the difference beyond chance. It competes for parenthood like any other use.
- What is shown to go worse is taken from what is shown to go better (changed 2026-12-26): a deed that spares health
  and is shown to cost as much experience is worth nothing.

**Known deeds are tried more rarely** (added 2026-12-26, after the server kit failed five checks of abilities that
had been let pass once each, which is what a player would see). Once sixty-four occasions of a deed have been let
pass on the whole server, about 640 occasions in all, one in a hundred passes and no longer one in ten. It goes by
how often a deed was tried and never by how the trials went, because stopping a trial by its result bends the
result. Sixty-four passed show a difference of four tenths of a standard deviation; a smaller one is still found,
ten times more slowly. When what is known is halved, a deed is tried at the full rate again for a while.

**Three corrections after a second reader went through the rule** (2026-12-26; a helper session on the owner's
machine read `Fortunes` and reported; the changes are mine). Before any registered run:

1. *An occasion was counted once for every item that shared a deed.* A holder with four items that all heal when
   hurt gave four equal observations for one blow, and the line of three times chance, which takes observations for
   independent, was really one and a half times for them: luck passes that about one look in fifteen, and it feeds
   on itself, because a deed that passes makes parents and kin share deeds. And when chance let one of the four pass
   while three answered, the blow went into the "passed" side although the deed was done. Now chance decides once
   for a deed on an occasion for all the holder carries, and the occasion counts once.
2. *Nothing was ever taken away.* A deed shown to raise one count and lower another earned for the gain alone. Now
   it earns for what is left.
3. *"One in a thousand passes by luck" is true of one look,* and a deed is looked at every time it is done. Among
   some hundreds of deeds a few stand above the line by luck at any time. What such a one earns is only what it
   stands above the line by, which is little, and it falls back as more is learned; the sentence is corrected, the
   line is not moved.

An ability asked twice in one tick is also counted once now.

**What it costs.** Every ability that acts unasked stays silent one time in ten until what it does is known, and one
time in a hundred after, the hand-made ones too: a soft landing fails one fall in ten at first. An ability that does
three things passes when any of the three does, so about one time in four at first. Proof is slow: with one in ten let pass, a difference of half a standard deviation
needs about four hundred occasions, and one of a sixth about 3,700, which is the most the memory of 4,096 can show.
Dials and conditions inside a deed are not told apart, and things done together are not told apart while they are
only done together. A deed that pleases players and moves none of the four counts is still not selected for.
`ecology.unasked-pass-one-in: 0` turns the trials off; then nothing done unasked is selected for, as before.

**The test world had nothing for such abilities to be good for,** so it was given something (worlds with deeds only;
the old worlds are untouched). Players have health. A fall costs 6 unless it is a soft landing; a creature that is
fought strikes back and costs 5 unless the holder is out of its reach at that moment (in the air, just thrown or
carried elsewhere, or the creature is held or thrown); health mends by half a point a turn; below 10 a player rests
until 14; at 0 they are away for 30 turns and come back whole. Players who hold a weapon meet three times as many
fights as those who hold a pickaxe. Every number here is an assumption of the model and says nothing about a server.
The model still gives leaps, views and changes of size no value of their own: only what spares harm shows.
Of the nine verbs added on 2026-12-26, a holder taken back to where they were (recall) is out of reach for one
exchange, and a creature that goes for a likeness (lure), is tied (tether) or is carried (carry) is kept busy as a
held one is; riding, guiding a shot, drawing drops in, light and flowers have no value in the model.

**On the development seeds** (`living-doing`, 24,000 turns, seeds 221 and 222, each thing done pooled with the others
it was done with, which is one step coarser than the rule above; three further runs on 223):

- The soft landing was shown to help in every arm in which it survived long enough: answered falls went 2.2 to 2.3
  standard deviations better than passed ones (528 to 2,503 answered, 70 to 272 passed), worth 1.8 to 2.0 each.
- Of what evolution built, one deed was shown to help in one of two runs: "when hurt: hold the creature" (0.64
  better, 368 answered and 30 passed), counted at 57 of 80 looks during the run.
- Nothing that cannot matter in this world was shown to help for long: of several hundred deeds tried in each run,
  two were counted at 3 of 80 looks each and then no more.
- Finding held: trips led 1.02 and 1.42 in the last third on 221 and 222, and 1.73 on 223 against the hand-made kit's
  1.56 there. Health lost for each player in 1,000 turns was 99 with the plugin against 114 with the kit and 106 with
  random parents on 223.

These are development numbers and decide nothing. The registered run is below.

**With each thing done tried by itself** (the rule as it stands; development seeds 221 to 224, `living-doing` and
`steady-doing`, 24,000 turns, plugin against random parents; one run of 72,000 turns on seed 225):

- Of all worn items, those that do unasked something shown to help were, in the last third, 24% with the plugin and
  4% with random parents in the living world, and 15% against 3% in the steady one. In one of the eight runs the soft
  landing died out before it was proven and the share was nothing.
- In the long run "when a creature notices the holder: the holder is held where they are" was shown to help in the
  living world at 111 of 240 looks (0.26 better, 2,079 answered and 227 passed), beside the soft landing at 212. In
  the steady world four evolved deeds were shown to help for between 12 and 40 looks each. One of them is a change of
  size, which this model gives no value: it was done together with a deed that has one, the limit named above.
- Health lost for each player in 1,000 turns in the last third: 102 against 108 (living), 104 against 108 (steady).

### Does evolution level off? (2026-12-26)

**The number that fell was bound to fall.** Row 5 counts *ways of doing* that nobody used before: one thing done on
one occasion. There are only some hundreds of those. In a run three times as long as a registered one (72,000 turns,
development seed 225, living world) the ways new to the run in each twelfth were 128, 48, 32, 29, 33, 20, 11, 9, 14,
7, 3, 5, while the ways in use stayed between 130 and 190. That is a measure running out of things to count, and
says nothing about evolution either way.

**So new things are counted by the shape of a whole ability:** its occasion, everything it does there with whom it is
done to and in which way, and what its conditions look at and how. Numbers are left out (how far, how long, how
often, what a condition compares with), so that turning a dial makes nothing new. Of shapes there is no end. A shape
*works* in a stretch of the run when one item did something with it five times there, as a way does.

**On that count nothing levels off in the long run** (shapes new to the run that worked, in each twelfth of 6,000
turns):

| | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| living, plugin | 216 | 257 | 282 | 371 | 399 | 502 | 375 | 408 | 305 | 322 | 287 | 325 |
| living, random parents | 115 | 120 | 113 | 131 | 100 | 88 | 99 | 85 | 73 | 72 | 57 | 76 |
| steady, plugin | 451 | 402 | 447 | 444 | 498 | 454 | 575 | 672 | 602 | 589 | 653 | 701 |
| steady, random parents | 127 | 158 | 148 | 148 | 104 | 149 | 84 | 118 | 106 | 134 | 127 | 93 |

One seed, looked at and not judged. In the living world the rate rises, falls back from its peak and holds; in the
steady one it rises throughout. With random parents it is a third to a seventh of that and drifts down.

**What this count does not say.** A new shape is new by its description. An ability that gains a condition is a new
shape, and a player may not notice the difference. And the model gives most of what abilities do no value, so most
of these shapes are taken up for what they find, with what they do carried along.

**Nothing in the engine was changed for this.** I had recombination of two parents in mind as a remedy; there was
nothing to remedy, and it stays out.

### The seventh registered run: fixed before it starts (2026-12-26)

**Seeds 901 to 912 are used up and were never read.** The run was started on them on `e6eaa3d` and stopped by me
after twelve of its 108 pieces, without looking at a number, when the server kit showed what the trials cost players
and the rule above about known deeds was added. A run must measure the state that is kept. Wherever this section says
901 to 912 and 901 to 906, the run is made on **1001 to 1012** and **1001 to 1006**; nothing else in it changes.

**Two runs on seeds nobody has used,** on the classes of the first commit after this round's new abilities are in,
which the next section names. Nothing in the measures or in the criteria changes after this section is committed.

1. **The run as before:** 24,000 turns, seeds 901 to 912, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **A long run for one question:** 72,000 turns, seeds 901 to 906, the same three worlds, the plugin and random
   parents only. Its first third is the same history as the run above on those seeds.

**Rows 1 to 5 and the rule against the kit are those of the sixth run,** word for word and by the same code.

**Row 6, what is done unasked is selected for** (the owner, 2026-12-25: "unasked abilities should also be
evolved/inherited/mutated"). Every 300 turns the worn items are looked at: what share of them has an ability that
does, unasked, something trials have shown to help at that moment. The row passes when that share in the last third
is above nothing and beats the share with random parents (the difference, seed by seed, is on average more than twice
its standard error). With random parents the trials run as well and prove the same deeds; only nothing is chosen for
them. Health lost is printed beside it and decides nothing.

**Row 7, new kinds of ability keep coming** (the owner, 2026-12-25: "evolution needs to not level off,at least not
too bad"). Shapes of ability new to the run that worked, for each 1,000 turns. The row passes when the last third has
some, has no less than half as many as the middle third, and beats random parents. Half is what I take "not too bad"
to mean. **The long run decides this row;** the same row in the short run is printed and decides nothing, because a
run of 24,000 turns cannot show a levelling off that comes later.

**What a result will mean.** Rows 1 to 6 passed with the aids and without and not behind the kit in all three worlds,
and row 7 passed in the long run in all three: the owner's four requirements, the two conditions for an alpha and the
two requirements of 2026-12-25 are met *in a model*, in which finding has a value and, of what abilities do, only
what spares harm. A failed row is reported as failed; nothing is tuned and neither run is repeated.

**I expect:** rows 1, 2, 4 and 5 pass everywhere. Row 3 is uncertain in the living world, as before. Row 6 passes
with the aids in all three worlds, by a margin that one seed without a proven deed could close in the living world;
without the aids I do not know. Row 7 passes in the long run in all three worlds. Against the kit as in the sixth
run.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=901, then 907
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 901 to 906
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The seventh registered run (2026-12-26)

Made once, on the classes of `61c4e8a`, on seeds 1001 to 1012. The short run was 36 runs here (three worlds, twelve
seeds, all eight arms, in two pieces of six seeds). The long run was 18 runs of 72,000 turns (three worlds, seeds 1001
to 1006, the plugin and random parents), made by a helper session on the owner's own machine from the same commit,
which pushed only the outputs; the rows and the verdict were made from them here. Every run ended without error and
none was repeated. Everything is in `docs/data/open-ended-evolution/registered-2026-12-26-seventh/`.

**Rows 1 to 7 passed in all three worlds, with the aids and without. The plugin as it ships is behind the hand-made
kit at finding in two of the three worlds.** By what was fixed beforehand, the second sentence means the two
conditions for an alpha are not both met.

| World | Arm | Rows 1 to 5 | Row 6: worn items that do unasked something shown to help (random) | Health lost (random) | Trips led | Against the kit, trips led |
| --- | --- | --- | --- | --- | --- | --- |
| changing-doing | with the aids | passed | passed: 12.3%, then 19.6% (3.8%) | 73.9 (103.7) | 4.74 | **behind**, -1.21 ± 0.33 |
| changing-doing | without | passed | passed: 10.7%, then 17.8% | 77.1 | 4.57 | **behind**, -1.39 ± 0.40 |
| living-doing | with the aids | passed | passed: 21.3%, then 35.0% (3.4%) | 69.2 (105.9) | 0.84 | **behind**, -0.64 ± 0.18 |
| living-doing | without | passed | passed: 17.4%, then 25.6% | 71.6 | 1.16 | not behind, -0.32 ± 0.19 |
| steady-doing | with the aids | passed | passed: 12.1%, then 15.3% (4.1%) | 78.3 (104.3) | 10.04 | ahead, +1.88 ± 0.55 |
| steady-doing | without | passed | passed: 8.8%, then 16.2% | 79.7 | 9.12 | not behind, +0.96 ± 0.62 |

**Row 7, decided by the long run, passed in all three worlds.** Shapes of ability new to the run that worked, for each
1,000 turns, in the three thirds of 72,000 turns:

| World | The plugin | Random parents | Ahead in the last third |
| --- | --- | --- | --- |
| changing-doing | 71.2, then 88.3, then 85.7 | 32.2, then 25.9, then 24.0 | 61.76 ± 10.06 |
| living-doing | 51.8, then 55.4, then 60.9 | 26.9, then 21.1, then 18.6 | 42.38 ± 3.70 |
| steady-doing | 76.3, then 100.1, then 116.7 | 33.8, then 31.2, then 27.1 | 89.58 ± 5.29 |

Over three times the length of any run in which abilities act, new working shapes of ability did not slow down: the
last third has as many as the middle one or more, in every world. With random parents they fall.

**What the trials changed for the players in the model.** With the plugin a player lost 69 to 78 health in 1,000
turns; with random parents 104 to 106; with the hand-made kit 112 to 113, and died two and a half times as often
(0.13 deaths in 1,000 turns against 0.05). The kit does not evolve and has nothing that answers harm. Health lost was
fixed as printed and deciding nothing, and it decides nothing here.

**Against the kit.** The rule goes by trips led, as fixed for the fourth run. The kit led 5.96, 1.48 and 8.16; the
plugin with the aids 4.74, 0.84 and 10.04. In the sixth run the plugin led 6.43, 1.31 and 11.91 against a kit at
6.31, 1.41 and 8.78: the kit is where it was and the plugin leads fewer trips than it did, in every world. What
caused that is looked into in the next section; nothing was changed to move this result, and this run is not
repeated.

**Against what I expected.** Rows 1, 2, 4 and 5 passed everywhere, as expected. Row 3 passed in the living world with
the aids and without. Row 6 passed with the aids everywhere, and by a wide margin in the living world, where I had
thought one seed could close it; without the aids, which I could not call, it passed everywhere too. Row 7 passed in
the long run everywhere, as expected. **Against the kit I expected the sixth run's result and was wrong:** the plugin
with the aids fell behind in the changing and the living world.

**Growth, printed and not judged,** would have failed in all six cases by the rule of the earlier rounds, as before.

**What this shows and what it does not.** In a model in which finding has a value and, of what abilities do, only
what spares harm:

- the owner's four requirements hold with the aids and without them, and plenty of different things are done;
- what is done unasked is selected for by something measured: the share of worn items with a deed that trials have
  shown to help rises through the run and is four to ten times the share with random parents, and players lose a
  third less health;
- new kinds of ability keep coming over 72,000 turns without levelling off;
- **finding is behind items made by hand in two worlds of three**, which the sixth run did not show.

It does not show that players like what the abilities do, that a deed which pleases without moving health, food,
experience or things picked up is ever selected for (it is not), or that any of this holds on a server with real
players: the trials there see four numbers of a real player among everything else that happens to them, and nothing
has been measured there.

### Why finding fell behind the kit (2026-12-26, development seeds only)

Looked into on seeds 221 to 226, which are for development, 24,000 turns, the changing and the living world with
deeds, the plugin with its aids against the kit, last third. Four or six seeds are few: a difference of half a trip in
the changing world is within what chance does. Nothing here is a registered result.

| State | Changing: plugin, kit | Living: plugin, kit | Health lost, plugin |
| --- | --- | --- | --- |
| before this round (`5da2e13`) | 6.37, 5.58 | 1.65, 1.35 | not measured then |
| trials in, before the nine verbs (`0c92f14`) | 6.26, 6.11 | 1.77, 1.40 | |
| the nine verbs in (`e6eaa3d`) | 4.72, 5.99 | 1.00, 1.43 | |
| now | 5.14, 5.99 | 1.06, 1.43 | 89.0, 92.2 |
| now, without the nine verbs | 5.79, 5.76 | 1.18, 1.40 | 105.6, 100.0 |
| now, trials off | 4.65, 5.99 | 0.99, 1.43 | 82.4, 93.8 |
| now, the nine starting abilities never drawn, the verbs kept | 4.18, 5.64 | 1.09, 1.41 | 68.2, 64.0 |
| now, a click gives no credit of its own | 6.49, 5.99 | 0.83, 1.43 | 86.7, 70.1 |
| now, what is done unasked counts by trial alone | 4.82, 5.92 | 1.16, 1.57 | 93.9, 88.1 |
| a new reading is as often something done as something told | 4.06, 5.70 | 0.99, 1.49 | 83.6, 72.4 |

The kit's players lose 112 to 113 health in every line.

**The nine verbs are the cause.** The plugin was level with the kit or ahead until the commit that added them, and
behind from that commit on; with them taken out of today's code it is level again, and its players lose as much
health as before. Four of the nine do something about an attacker in the model (a likeness draws it off, a line or a
carry keeps it busy, the holder is taken back out of reach), and every line may turn to any verb.

**It is a trade, not a fault that one change removes.** An item holds two or three abilities, and each listens to one
occasion. In one run looked at closely (seed 221, changing world), worn senses without the nine verbs listened mostly
to a block being broken, which is where finding pays (213 of them, 74 to an attacker being noticed); with the verbs
they listened mostly to an attacker being noticed (111) and 73 to a block being broken. What an item spends on its
holder's safety it does not spend on finding. Each of the candidates above was tried by itself and none brings finding
back while keeping the rest: without the trials the verbs still spread and still spare harm; without the starting
abilities lines reach the verbs by mutation; counting what is done unasked by trial alone keeps the harm spared but
ends most other doing in use (3 abilities that do something for each player where there were 12). Making a new reading
as often something done as something told, whatever the number of verbs, was built, did not help, and was taken out
again.

**What this means for the rule against the kit.** The kit is made only of abilities that find, and the rule goes by
trips led alone, from a time when finding was the only thing selection paid for. Since this round selection also pays
for sparing harm, which the owner asked for. In the seventh run the plugin's players are led on 20 to 43 percent
fewer trips than the kit's in the two worlds where it is behind, lose 34 to 39 percent less health, and die less than
half as often. By the rule as fixed that is behind. Whether the rule should count both is the owner's decision;
nothing is changed until they decide.

The switches used are in the test world and off unless named: `obtuseloot.withoutTrials`, `withoutNewVerbs`,
`withoutNamedStarters`, `clickDoesNotCount`, `byTrialOnly`.

### Against the kit, finding and safety both count (the owner, 2026-12-26)

Shown the seventh run and three ways forward, the owner chose to count both. The rule, written into
`OpenEndedness.against` before any run it decides:

- **Finding** is trips led and **safety** is health lost, each the plugin less the kit, seed by seed in the last
  third, for each player in 1,000 turns. A difference is clear when it is more than twice its standard error from
  zero, as before.
- **Behind:** clearly behind in one and not clearly ahead in the other.
- **Ahead:** clearly ahead in one and not clearly behind in the other.
- **Not behind:** anything else, which includes clearly behind in one and clearly ahead in the other.
- In worlds where nothing takes health both lose none, and the word goes by finding alone, as it always did.

This is slightly stricter than the sentence the owner was shown: it also calls the plugin behind when its players
lose clearly more health than the kit's and it does not find clearly more. **It does not weigh how much safety makes
up for how much finding.** A small clear gain in one excuses a large loss in the other; rows 1 to 4 are what catch
finding collapsing altogether. Both differences are printed as shares of the kit's level so that the owner can see
the size of the trade.

The seventh run was judged by the rule in force when it was made and that verdict stands. Read by the new rule, for
information only, its two worlds that were behind would be "not behind (finding behind, safety ahead)". That is not a
registered result: the rule was written after those numbers were seen.

### The eighth registered run: fixed before it starts (2026-12-26)

**One run on seeds nobody has used: 1101 to 1112,** 24,000 turns, `changing-doing`, `living-doing` and
`steady-doing`, all eight arms, on the classes of the commit that adds this section. Each seed once, nothing repeated,
nothing tuned.

**What it decides:** the comparison with the kit by the rule above, with the aids. Without the aids it is reported and
decides nothing, as before. Rows 1 to 6 are judged again, word for word and by the same code as in the seventh run.

**The long run is not made again.** Row 7 was decided by the seventh run's long run and that stands. Since `61c4e8a`,
which it measured, nothing that breeds, varies or is measured has changed: the changes are in the gate before acts on
the world, the anticheat bridge, the server kit and documents, and switches in the test world that are off unless
named. This is checked and not assumed: one job on the same seed is run on the classes of `61c4e8a` and on this
commit's, and the outputs must be identical byte for byte before the run starts; if they are not, the run is not
started and the difference is found first. Row 7 in this short run is printed and decides nothing.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, and the plugin with its aids not behind
the kit in all three worlds by the rule above: with row 7 from the seventh run, the owner's four requirements, the two
conditions for an alpha and the two requirements of 2026-12-25 are met *in a model*, in which finding has a value
and, of what abilities do, only what spares harm. Whether that makes it an alpha is then the owner's to say. A failed
row or a "behind" is reported as it is.

**I expect:** rows 1 to 6 pass everywhere, as in the seventh run. Against the kit with the aids: finding behind and
safety ahead in the changing and the living world, so "not behind"; ahead in the steady world. The risk is the living
world, where finding was 43 percent below the kit: if safety there is not clearly ahead on these seeds, it is behind.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1101, then 1107
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict

### The eighth registered run (2026-12-26)

Made once, on the classes of `7b09b9a`, seeds 1101 to 1112, 24,000 turns, three worlds with deeds, all eight arms:
36 jobs, every one ended cleanly, no exception in any output. Nothing was tuned and nothing repeated. A first start
was stopped within seconds because it had been given a time limit that would have cut it off; no job had finished
and nothing had been read. Data and the verdict as the code printed it:
`docs/data/open-ended-evolution/registered-2026-12-26-eighth/`.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; it is decided by the seventh run's long run, which stands.

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 68.1 | 41.6 | 73.2 |
| 2. Lineages born / lost, last third | 33.6 / 32.4 | 7.9 / 6.9 | 47.5 / 44.8 |
| 3. Kinds of want served (random parents) | 38.0 (7.2) | 10.8 (2.0) | 40.6 (12.1) |
| 4. Trips led (random parents) | 5.81 (0.38) | 0.87 (0.09) | 9.38 (0.53) |
| 5. Ways of doing among 100 abilities that do | 30.4 | 24.0 | 27.1 |
| 6. Worn items that do unasked something shown to help (random) | 20.2% (4.0%) | 30.6% (4.0%) | 21.8% (4.0%) |
| 6. Health lost for each player in 1,000 turns (random) | 72.8 (104.5) | 73.2 (104.5) | 74.1 (103.9) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 57.3, 71.9, 85.2 | 46.5, 59.7, 63.6 | 55.1, 70.5, 81.2 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -0.27 ± 0.22 (-4% of 6.08) | -40.47 ± 3.89 (-36% of 113.30) | **ahead** (finding level, safety ahead) |
| living, with the aids | -0.61 ± 0.14 (-41% of 1.48) | -39.65 ± 4.16 (-35% of 112.84) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.04 ± 0.50 (+12% of 8.34) | -39.10 ± 4.63 (-35% of 113.20) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -1.07 ± 0.46 (-18%) | -28.21 ± 4.05 (-25%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.84 ± 0.13 (-56%) | -43.56 ± 5.36 (-39%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.48 ± 0.48 (+18%) | -36.71 ± 2.77 (-32%) | ahead |

Players of the plugin died about a third as often as the kit's (0.05 against 0.14 deaths for each player in 1,000
turns, last third, every world).

**Against what I expected.** Rows 1 to 6 as expected. Against the kit I expected "not behind" in the changing world
and got "ahead": finding there was level with the kit on these seeds (-0.27 ± 0.22), where on the seventh run's seeds
it was clearly behind (-1.21 ± 0.33). The code is the same, so that is what twelve other seeds do to this number, and
the changing world should be read as "about level to somewhat behind at finding", not as settled. The living world
came out as expected and is the weak place: there the plugin's items lead their holders to **41 percent fewer finds
than the kit's**, and the word "not behind" rests wholly on the health they spare.

**What this does and does not show.**

- In the model, by the rule fixed beforehand: the owner's four requirements (rows 1 to 4), plenty of different things
  done (5), what is done unasked selected for by something measured (6), new kinds of ability still coming after
  72,000 turns (7, seventh run), and the plugin with its aids not behind the hand-made kit in any of the three worlds.
- The rule does not weigh how much health makes up for how many finds. In the living world a server owner who cares
  only about finding would call the plugin behind.
- "Not judged: growth" (abilities getting larger, new ways of doing still arriving as fast) fails in most arms, as
  before. The owner asked for more different abilities and not ever larger ones, so it is printed and not judged.
- A model is not a server with players. What finding and sparing harm are worth to real players, and whether real
  players use what is evolved, is not measured anywhere.
- The selection aids were on in what decides. Without them rows 1 to 7 pass as well and the plugin is not behind the
  kit, but that comparison decides nothing by the rule.

### Is the living world's gap at finding only a matter of time? (2026-12-26, read from the registered data, no new run)

No. Read by thirds, the two registered runs say:

| Trips led for each player in 1,000 turns | first third | second | last |
|---|---|---|---|
| living world, plugin with the aids, 24,000 turns (eighth run) | 0.30 | 0.59 | 0.87 |
| living world, kit, 24,000 turns (eighth run) | 1.01 | 1.29 | 1.48 |
| living world, plugin with the aids, 72,000 turns (seventh run's long run, 6 seeds) | 0.63 | 0.97 | 0.99 |
| health lost in that long run | 86.7 | 72.1 | 59.0 |

In 24,000 turns finding is still rising, which could be read as "not there yet". The long run shows where it goes:
it levels off near 1.0 from 24,000 turns on, a third below the kit, while health lost keeps falling for all 72,000
turns. In the changing world it is the same picture (3.57, 4.42, 4.20 against the kit's 6.1); in the steady world
finding keeps climbing (6.5, 13.2, 17.2, twice the kit's). So where what players want changes, lines settle on a mix
of finding and sparing harm and then put what they gain into sparing harm. That is what selection by measured
outcomes does with the worth each outcome is given, not a fault in it and not slowness.

What would move it are choices of the owner's, none taken here: how many abilities an item may hold; how a find is
weighed against harm spared (both worths are set by hand, as the ledger notes); or leaving it, since the owner's rule
counts both.

### The ninth registered run: fixed before it starts (2026-12-27)

**Why another run.** The eighth measured `7b09b9a`. Since then evolution has more to draw from: five acts (`follow`,
`sky`, `hitch`, `mimic`, `tune`), one more thing an ability can read about its holder (how they stand), five starting
abilities (27 then, 32 now) and one hand-made ability (Wall Kick). **The test world gives none of the five acts any
worth and has no reading of how a holder stands**: there they are places on an item that do nothing it counts, and a
condition on standing is never met. So this run asks one thing: whether a larger grammar, whose additions the model
cannot reward, has thinned out what the earlier runs measured. Nothing in the measures, the rows or the rule against
the kit has changed since the eighth run, and nothing changes after this section is committed.

**Two runs on seeds nobody has used,** on the classes of the commit that puts round 12 on `main`, which the next
section names. Each seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1201 to 1212, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1201 to 1206, the same three worlds, the plugin and random
   parents only. The seventh run's long run measured a grammar without these five acts, so it no longer speaks for
   what ships; this one decides row 7 for this state. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh and eighth
runs, word for word and by the same code. Without the aids everything is reported and the comparison with the kit
decides nothing, as before.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the eighth run showed in a model still holds with
the larger grammar. A failed row or a "behind" is reported as it is. It would mean that acts the model cannot reward
cost evolution something the model can measure. It would not by itself say those acts are bad for players, because
the model was never able to say they are good: that limit is the model's and is fixed here, before any number is
seen, so that it cannot be reached for afterwards as an excuse. What to do about a failure (give the acts a worth in
the model where they have a physical one, change how a new ability is drawn, or leave it) would be put to the owner
with the numbers.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes; it is the row most at risk,
in the living world, because every act that does nothing in the model is one more way for a birth to turn an ability
that helps unasked into one that does not. Row 7 passes in the long run in all three worlds: more to draw from should
not make new shapes rarer. Against the kit with the aids, as in the eighth run: finding behind and safety ahead in
the living world ("not behind"), about level at finding in the changing world, ahead in the steady world. I expect
finding to be somewhat lower against the kit than in the eighth run, for the same reason as row 6; if the living
world's safety is then not clearly ahead on these seeds, it is "behind".

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1201, then 1207
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1201 to 1206
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The ninth registered run (2026-12-27)

Made once, on the classes of `2f6072d` (the commit that put round 12 on `main`; its tree is that of `a1821a1`, which
the classes were compiled from). Nothing was tuned and nothing repeated. Data and the verdict as the code printed it:
`docs/data/open-ended-evolution/registered-2026-12-27-ninth/`.

**The short run:** seeds 1201 to 1212, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 61.7 | 41.9 | 70.1 |
| 2. Lineages born / lost, last third | 25.5 / 27.0 | 6.7 / 6.7 | 49.6 / 47.9 |
| 3. Kinds of want served (random parents) | 29.8 (7.5) | 10.3 (1.2) | 38.7 (12.3) |
| 4. Trips led (random parents) | 4.83 (0.36) | 0.84 (0.06) | 9.50 (0.63) |
| 5. Ways of doing among 100 abilities that do | 31.9 | 24.8 | 26.9 |
| 6. Worn items that do unasked something shown to help (random) | 16.9% (3.4%) | 32.6% (4.0%) | 20.1% (3.5%) |
| 6. Health lost for each player in 1,000 turns (random) | 81.8 (105.9) | 64.6 (105.5) | 79.2 (104.2) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 52.5, 70.5, 82.8 | 48.9, 60.5, 67.9 | 50.8, 63.6, 76.3 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.09 ± 0.39 (-18% of 5.91) | -31.15 ± 3.08 (-28% of 112.93) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.61 ± 0.13 (-42% of 1.45) | -47.30 ± 5.38 (-42% of 111.93) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +0.88 ± 0.47 (+10% of 8.62) | -33.30 ± 4.61 (-30% of 112.51) | **ahead** (finding level, safety ahead) |
| changing, unaided (decides nothing) | -0.66 ± 0.32 (-11%) | -35.13 ± 4.24 (-31%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.64 ± 0.10 (-44%) | -47.63 ± 3.75 (-43%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +0.87 ± 0.55 (+10%) | -27.03 ± 3.65 (-24%) | ahead (finding level, safety ahead) |

Players of the plugin died less than half as often as the kit's (0.05 to 0.06 against 0.13 to 0.14 deaths for each
player in 1,000 turns, last third, every world).

**Against what I expected.** Rows 1 to 5 as expected. Row 6 passed, and not narrowly in the living world, where I had
put the risk: 32.6 percent against 4.0 with random parents (28.66 ± 3.41). Against the kit: the living world as
expected. In the changing world I expected finding about level and it is clearly behind (-18 percent); the word is
"not behind" because health lost is clearly ahead. In the steady world I expected ahead and it is, though finding is
this time level and not clearly ahead (+0.88 ± 0.47). I expected finding against the kit to be somewhat lower than in
the eighth run: it is lower in the changing world and about where it was in the other two; the next paragraph says
how much of that the seeds explain.

**The long run:** seeds 1201 to 1206, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 71.6, 102.0, 110.2 | 59.0, 73.5, 75.6 | 67.2, 97.9, 110.9 |
| random parents | 32.2, 29.6, 29.4 | 26.8, 22.3, 21.5 | 36.2, 35.7, 33.0 |
| for comparison, the seventh run's long run (other seeds, the grammar before) | 71.2, 88.3, 85.7 | 51.8, 55.4, 60.9 | 76.3, 100.1, 116.7 |

The row asks that the last third have no less than half as many as the middle third and beat random parents. Here
the last third has more than the middle third in all three worlds, as I expected. In the same long run, finding in
the living world levels off as it did before (trips led by thirds 0.50, 0.84, 0.73, health lost 80.3, 47.9, 48.7);
in the steady world it keeps climbing (6.2, 13.4, 16.7).

**Has the larger grammar thinned out what the earlier runs measured?** By the criteria fixed beforehand: no, every
row passes and the plugin is behind the kit nowhere. Beyond the criteria, read from the registered data after the run
(so this paragraph decides nothing): the ninth run was set beside the seventh and eighth, which measured the grammar
before the five acts, twelve other seeds each. Nine measures, three worlds, with the aids and without, last third
(`compared-with-the-seventh-and-eighth.txt` beside the data):

- **Finding is where it was.** Trips led with the aids: changing 4.83 (earlier 4.74 and 5.81), living 0.84 (0.84 and
  0.87), steady 9.50 (10.04 and 9.38). The changing world's -18 percent against the kit lies between the seventh
  run's -20 percent and the eighth's -4: that number moves this much from one set of seeds to the next, on the same
  code.
- **Two cells of 54 are lower by more than twice the error of the difference:** kinds of want served in the changing
  world with the aids (29.8 against 35.9, -17 percent), and the share of worn items that help unasked in the steady
  world without the aids (10 percent against 18). In the changing world with the aids, diversity (-10 percent) and
  health lost (+11 percent) lean the same way without reaching that mark.
- **Three cells are higher by as much,** all without the aids: new working shapes in the changing world (92.0
  against 74.4 for each 1,000 turns, +24 percent, more than four times the error) and in the living world (+14
  percent), and diversity in the changing world (+13 percent).
- Among 54 comparisons two or three such cells are expected from seeds alone. The one thing that stands out beyond
  that is more new shapes without the aids, which is what more acts to draw from would do.

So this run shows no cost of the five acts that the model can measure, and the changing world with the aids is the
place to watch in the next run. This is a comparison across different seeds; only a run of both grammars on the same
seeds could say more, and none was made.

**What this does and does not show.**

- In the model, by what was fixed beforehand: with five more acts, one more reading and five more starting abilities
  to draw from, the owner's four requirements (rows 1 to 4), plenty of different things done (5), what is done
  unasked selected for by something measured (6) and new kinds of ability still coming after 72,000 turns (7) all
  hold, and the plugin with its aids is not behind the hand-made kit in any of the three worlds.
- The living world is still the weak place: 42 percent fewer finds than the kit, and "not behind" rests wholly on
  the health spared. Nothing in rounds 9 to 12 was meant to change that and nothing did.
- It says nothing about what the five acts are worth to players. The model gives them no worth, so all it can show
  is that adding them has not cost what it does measure.
- "Not judged: growth" fails in all three worlds, with the aids and without, as before: abilities do not keep
  getting larger, which the owner does not ask for (variety in place of growth, 2026-12-24).
- A model is not a server with players, and the selection aids were on in what decides.

Seeds 1201 to 1212 are used up.

### The tenth registered run: fixed before it starts (2026-12-28)

**Why another run.** The ninth measured `2f6072d`. Since then evolution has seven more acts to draw from (`soar`,
`bounce`, `flare` from round 13; `weight`, `slide`, `reach`, `tint` from round 14: 24 acts then, 31 now) and seven
more starting abilities (32 then, 39 now). Nothing else that evolution reads or does has changed. **The test world
gives none of the seven acts any worth**: its model of what an act does (`ModeledWorld`) has no case for them, so
there they are places on an item that do nothing it counts, as the five acts of rounds 9 to 12 already are. This is
a larger addition than the one the ninth run measured, and twelve of the 31 acts are now of that kind. So this run
asks the same one thing again: whether a grammar grown further by acts the model cannot reward has thinned out what
the earlier runs measured. Nothing in the measures, the rows or the rule against the kit has changed since the ninth
run, and nothing changes after this section is committed.

**Two runs on seeds nobody has used,** on the classes of `0cf0724` (the commit that put round 14 on `main`). Each
seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1301 to 1312, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1301 to 1306, the same three worlds, the plugin and random
   parents only. The ninth run's long run measured a grammar without these seven acts; this one decides row 7 for
   this state. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh, eighth and
ninth runs, word for word and by the same code. Without the aids everything is reported and the comparison with the
kit decides nothing, as before.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the ninth run showed in a model still holds with
the larger grammar. A failed row or a "behind" is reported as it is. It would mean that acts the model cannot reward
cost evolution something the model can measure. It would not by itself say those acts are bad for players, because
the model was never able to say they are good: that limit is the model's and is fixed here, before any number is
seen, so that it cannot be reached for afterwards as an excuse. What to do about a failure (give the acts a worth in
the model where they have a physical one, change how a new ability is drawn, or leave it) would be put to the owner
with the numbers.

**What will be set beside the ninth run afterwards,** and decides nothing because the seeds differ: the same nine
measures in three worlds, with the aids and without. The ninth run named the changing world with the aids as the
place to watch (kinds of want served there were 17 percent lower than before). I will say what that cell does.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes; it is still the row most at
risk, because every act that does nothing in the model is one more way for a birth to turn an ability that helps
unasked into one that does not, and there are seven more of them. Row 7 passes in the long run in all three worlds,
with the last third no lower than the middle third: more to draw from has so far meant more new shapes. Against the
kit with the aids I expect the same three words as in the ninth run: "not behind" in the changing world (finding
behind by something between 4 and 20 percent, safety ahead), "not behind" in the living world (finding behind by
about 40 percent, safety ahead), and "ahead" or "not behind" in the steady world (finding about level). If any world
turns "behind", the likeliest is the changing one, and through finding. In the comparison with the ninth run I
expect kinds of want served in the changing world with the aids to be at or a little below the ninth's 29.8, not
back at the 35.9 of the runs before it.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1301, then 1307
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1301 to 1306
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The tenth registered run (2026-12-28)

Made once, on the classes of `0cf0724` (the commit that put round 14 on `main`). Nothing was tuned and nothing
repeated. Data and the verdict as the code printed it: `docs/data/open-ended-evolution/registered-2026-12-28-tenth/`.

**The short run:** seeds 1301 to 1312, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 58.9 | 40.1 | 72.9 |
| 2. Lineages born / lost, last third | 25.0 / 24.8 | 7.6 / 8.4 | 44.3 / 43.3 |
| 3. Kinds of want served (random parents) | 26.1 (6.0) | 9.3 (0.8) | 40.5 (10.3) |
| 4. Trips led (random parents) | 4.04 (0.25) | 0.80 (0.05) | 8.65 (0.42) |
| 5. Ways of doing among 100 abilities that do | 29.9 | 28.0 | 28.0 |
| 6. Worn items that do unasked something shown to help (random) | 18.0% (3.6%) | 27.6% (3.0%) | 17.8% (4.0%) |
| 6. Health lost for each player in 1,000 turns (random) | 82.9 (106.0) | 75.4 (106.9) | 80.9 (104.7) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 52.6, 71.6, 83.3 | 55.6, 76.8, 78.4 | 58.4, 83.4, 95.9 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.64 ± 0.40 (-29% of 5.68) | -30.34 ± 4.59 (-27% of 113.23) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.74 ± 0.17 (-48% of 1.54) | -37.03 ± 3.82 (-33% of 112.45) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +0.40 ± 0.57 (+5% of 8.25) | -32.64 ± 3.80 (-29% of 113.59) | **ahead** (finding level, safety ahead) |
| changing, unaided (decides nothing) | -1.52 ± 0.34 (-27%) | -21.31 ± 4.06 (-19%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.73 ± 0.14 (-48%) | -34.89 ± 3.31 (-31%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.87 ± 0.46 (+23%) | -29.03 ± 3.28 (-26%) | ahead (finding ahead, safety ahead) |

Players of the plugin died less than half as often as the kit's (0.05 to 0.06 against 0.14 to 0.15 deaths for each
player in 1,000 turns, last third, every world).

**The long run:** seeds 1301 to 1306, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 71.0, 107.3, 116.4 | 71.7, 87.7, 83.2 | 76.0, 103.7, 120.7 |
| random parents | 36.5, 35.9, 31.6 | 32.4, 29.9, 28.6 | 38.9, 37.2, 37.9 |
| for comparison, the ninth run's long run (other seeds, the grammar before) | 71.6, 102.0, 110.2 | 59.0, 73.5, 75.6 | 67.2, 97.9, 110.9 |

The row asks that the last third have no less than half as many as the middle third and beat random parents. In the
same long run, trips led by thirds: changing 3.28, 4.57, 4.49 (the ninth's long run: 3.54, 5.58, 5.58); living 0.80,
1.05, 1.01 (0.50, 0.84, 0.73); steady 5.66, 10.99, 14.53 (6.21, 13.38, 16.67).

**Against what I expected.** Rows 1 to 6 as expected. Row 7 passed in the long run as expected; I had also said the
last third would be no lower than the middle third, and in the living world it is 5 percent lower (83.2 after 87.7).
Against the kit the three words are the ones I expected. The sizes are not: I put finding in the changing world
between 4 and 20 percent behind and it is 29 percent behind; in the living world I said about 40 percent and it is
48. In both, the word is "not behind" only because health lost is clearly ahead. Kinds of want served in the
changing world with the aids are 26.1, a little below the ninth's 29.8, as I expected.

**Has the larger grammar thinned out what the earlier runs measured?** By the criteria fixed beforehand: no. Every
row passes, with the aids and without, and the plugin with its aids is behind the kit in no world.

**Beyond the criteria there is a cost this time, and it should be said plainly.** Read from the registered data
after the run, so this decides nothing; the seeds differ from the ninth's, so part of any difference is the seeds
(`compared-with-the-ninth.txt` beside the data; nine measures, three worlds, with the aids and without, last third):

- **Finding against the kit has gone down two runs in a row in the changing world** (-4 percent in the eighth run,
  -18 in the ninth, -29 now) and is at its lowest in the living world (-41, -42, -48). The kit itself found about
  what it did before (5.68 against 5.91 trips led in the changing world), so the plugin's own finding fell: 4.04
  trips led with the aids against 4.83 in the ninth run (-16 percent, 1.8 times the error of the difference).
- **Without the aids, six of the 27 cells are worse by more than twice the error, five of them in the changing
  world:** abilities in 100 trips (-16 percent), kinds of want served (-18 percent), worn items that help unasked
  (11 percent against 18), health lost (+18 percent) and wants met (-3 percent); and health lost in the living world
  (+21 percent). Two cells are better by as much: ways of doing in the changing world (+17 percent) and new working
  shapes in the steady world (below).
- **With the aids no cell is worse by twice the error.** The same cells lean the same way: trips led in the changing
  world (-16 percent, 1.8 times the error), kinds of want served there (-12 percent), health lost in the living
  world (+17 percent).
- **New working shapes are up** in the steady world by more than twice the error with the aids and without (+26
  and +18 percent), and in the living world with the aids (+15 percent, 1.7 times the error). More acts to draw from
  make more new shapes, as before.
- In the ninth run's comparison two cells of 54 were lower by this much and three higher. Here six are worse and
  three better, and five of the six are in one world and one arm.

So the reading that fits is the one this section's registration named as the risk: every act the model cannot
reward is one more way for a birth to turn a place on an item into something that neither finds nor spares, and
that now shows in what the model measures, most where conditions change and finding has to be learned again. No row
has failed. Which of these differences are the acts and which are the seeds is looked into in the next section.

**A correction to the registration above (2026-12-28, after the run).** It says twelve of the 31 acts have no worth
in the test world. That counted only the acts added since the eighth run. Counted from the model's code
(`ModeledWorld.verb`), 22 of 31 earn nothing there: 21 have no case at all, and `view` has one that only makes it
wait. Nine earn something: push, toss, put, recall, lure, tether, carry, hold, give. At the eighth run it was 10 of
19 and at the ninth 15 of 24. Nothing in the criteria depends on the count.

**What this does and does not show.**

- In the model, by what was fixed beforehand: with seven more acts and seven more starting abilities to draw from,
  the owner's four requirements (rows 1 to 4), plenty of different things done (5), what is done unasked selected
  for by something measured (6) and new kinds of ability still coming after 72,000 turns (7) all hold, and the
  plugin with its aids is not behind the hand-made kit in any of the three worlds.
- The margin is thinner than it was. "Not behind" in the changing and the living world rests wholly on health
  spared, and finding there is now 29 and 48 percent below the kit.
- It does not show that the seven acts are bad for players. The model can only count finding and health, and gives
  an act that changes weight, grip, reach or the colour of the sky no worth at all, though three of the seven are
  about falls, which the model has (a glide, a spring, a lighter body). What the run shows is the price, in the
  model's two currencies, of variety the model cannot value.
- "Not judged: growth" fails in all three worlds, with the aids and without, as before: abilities do not keep
  getting larger, which the owner does not ask for (variety in place of growth, 2026-12-24).
- A model is not a server with players, and the selection aids were on in what decides.

Seeds 1301 to 1312 are used up.

### What the seven acts cost, on the same seeds (2026-12-28, development seeds only)

The tenth run was set beside the ninth on other seeds, so its differences mix the acts with the seeds. Here the
ninth run's classes (24 acts) and today's (31 acts) ran on the same six development seeds, 221 to 226, 24,000 turns,
the changing and the living world with deeds, the plugin with its aids, without them, and the kit; last third. Six
seeds are few and nothing here is a registered result. The kit's own numbers differ a little between the two (5.68
and 5.59 trips led in the changing world), so the same seed is not the same world turn for turn.

| 24 acts, then 31; the difference seed by seed ± its error | Changing, with the aids | Changing, unaided | Living, with the aids | Living, unaided |
|---|---|---|---|---|
| Trips led | 4.52, 3.62; -0.89 ± 0.87 | 4.90, 3.52; **-1.38 ± 0.64** | 0.89, 0.82; -0.07 ± 0.19 | 1.25, 0.71; **-0.53 ± 0.20** |
| Kinds of want served | 33.5, 31.8; -1.7 ± 5.3 | 33.7, 27.0; **-6.7 ± 2.6** | 10.2, 10.2; 0.0 ± 1.9 | 10.7, 9.2; -1.5 ± 1.4 |
| Health lost | 86.3, 80.9; -5.4 ± 4.8 | 86.3, 82.6; -3.7 ± 6.0 | 73.5, 69.9; -3.6 ± 9.7 | 88.5, 72.0; **-16.5 ± 5.1** |
| Worn items that help unasked | 21%, 25% | 14%, 16% | 26%, 32% | 14%, 23%; **+9 ± 3** |
| New working shapes per 1,000 turns | 82.2, 94.4; +12.3 ± 15.3 | 83.7, 88.2; +4.5 ± 7.4 | 77.5, 91.7; +14.2 ± 13.9 | 69.8, 68.6; -1.2 ± 5.9 |
| Against the kit: trips led, health lost | -21%, -23%, then -35%, -28% | | -43%, -34%, then -47%, -38% | |

**What holds up on both sets of seeds: finding in the changing world is down by about a fifth.** Trips led there
fell by 16 percent with the aids and 21 without in the registered comparison, and by 20 and 28 percent here. Taken
together that is about 0.8 ± 0.4 trips fewer with the aids and 1.2 ± 0.4 without. Kinds of want served and wants met
without the aids go the same way both times (-18 and -20 percent; -3 and -3).

**What does not hold up, and so is most likely the seeds:** everything the registered comparison showed about
health and about what is done unasked. Health lost without the aids was 18 and 21 percent worse there and is 4 and
19 percent better here; worn items that help unasked were fewer there and are more here. The living world with the
aids shows no clear change either time. New working shapes are up both times, clearly only in the registered one.

**Where the loss comes from, read from the code.** Two places where every act or starting ability added is one more
entry in an even draw, whatever it is worth:

- When an item needs an ability and has none to inherit, it draws evenly from the base abilities that fit it and the
  starting abilities that fit it (`AbilityInheritance.draw`). Seven more starting abilities that the model cannot
  reward make fewer of those draws come out as something that finds.
- When a reading is new or changes what it asks, that is drawn evenly from what the place is known to have and one
  entry for each act that can happen there (`SenseMutation.property`). All seven new acts can happen at the holder,
  where there were twelve such entries and are now nineteen.

**This was looked into once before, with the same answer** ("Why finding fell behind the kit", above, after the
nine verbs of round 7): it is a trade, not a fault that one change removes. An item holds two or three abilities;
what it spends on one thing it does not spend on finding. Making a new reading as often something done as something
told, whatever the number of acts, was built then, did not help, and was taken out. The difference this time is that
the nine verbs of round 7 bought safety in the model (four of them do something about an attacker), and the seven of
rounds 13 and 14 buy nothing the model can count.

**What follows, and what does not.**

- Nothing in the plugin's selection is changed. What could be changed without top-down control was tried in round 7
  and did not help; a share kept for finding, or acts drawn less often than their number, would be a quota, which
  the owner's rule forbids.
- By the rule the owner decided, the plugin is still not behind the kit: the word turns "behind" only if the health
  spared stops being clearly ahead, and that difference is more than six times its error in every world. What is
  going down is finding itself, and each batch of acts that the model cannot value will take a little more of it.
- The test world should be given what a new act physically does wherever it already has the means, at the time the
  act is added, so that the model is blind to as little as it has to be. Three of the seven are about falls, which
  the model has: a glide begun at a jump, landings that bounce, and a lighter body all take the harm out of a hard
  landing. That is the next change to the test world, fixed in writing before the next registered run. A hard
  landing is about a fifth of what the kit's players lose (0.4 percent of turns, 6 points of 20), and a soft landing
  and slow falling spare it already, so this will not bring finding back; it only stops the model from counting
  three acts as nothing.
- **For the owner, as information:** more abilities that do things other than find, and finding as good as a kit
  made only of finders, pull against each other, and these two runs put a number on it: about a fifth of the finding
  in a changing world for seven acts. If finding is to be held nearer the kit, the choices that would do it are
  theirs: how many abilities an item may hold (more places, less crowding out), or fewer acts.

### The test world is given what three acts do about falls (2026-12-28, fixed before the next registered run)

Until now the test world had a case for ten of the 31 acts and a payoff for nine. From this commit on it also has
three of the seven acts of rounds 13 and 14, each as the plugin has it and refused where the plugin refuses it
(`ModeledWorld.verb`, `ModeledWorld.falls`):

- **A glide (`soar`)** begins at a jump, or while the holder floats (from the tick after they were made to), because
  nobody in the test world is in the air otherwise. Whoever hangs in the air or looks from elsewhere is refused it,
  and a glider is not hung in the air or taken to look from elsewhere. It ends at the ground, so it takes the harm
  out of a hard landing in the turn it began in and no other. That a glider comes down unhurt is the game's own, as
  on wings; the plugin adds nothing to it.
- **A lighter body (`weight` as a quarter, a third or half, on the holder)** comes down unhurt while it lasts and for
  the twelve ticks its weight takes to come back, or to get heavier if a heavier weight follows at once. A weight
  that is changed is not changed again until it has run out. Heavier, or on a creature, it changes nothing that is
  counted.
- **A spring (`bounce`)** waits a minute, not counting what its holder spends looking from elsewhere, and ten seconds
  more after a landing that left it some. At each landing that hurts it throws the holder back up by six tenths of
  the fall, and its last throw comes down unhurt, so a holder with a spring takes nothing from a hard landing. The
  game takes a fall's whole blocks over three (`LivingEntity.calculateFallDamage` rounds down; read from the
  server's own code), so the test world's hard landing (six points, a fall of nine blocks) spends two landings of a
  spring: the comedown from 5.4 blocks takes two points and the one from 3.24 takes none. A spring that is there and
  no emptier is not wound again.

**A hard landing now goes in the order a server has it.** A fall that a glide, slow falling or a lighter body spares
hurts nobody, so no item is asked about it. A fall that a spring waits for is the spring's before any ward is asked
(server check R13-21), and is no hurt to answer either. Any other is a hurt and is looked at twice. A ward is asked
first, and if it takes the landing whole nothing else hears of it: no other item answers and no charge is paid back
for it. Otherwise the rest answer once the hurt is settled, so what an evolved ability does can spare a later
landing and never the one that set it off. A view also takes its holder away for thirty ticks more than it lasts
(the eyes' way out and back), as on a server.

**This corrects the test world as it has been since round 6**, not only the three new acts. Until today every hard
landing was one occasion for every item at once. Slow falling given in answer to one spared that very landing, and
an item answered a landing that a ward on another item had already taken whole; the plugin does neither. Every
registered run so far was made with those two faults. They can only have touched the plugin's side: the kit has
nothing that answers a hurt. The first flattered it in health lost, by at most what hard landings take (about 24
points in 1,000 turns of the kit's 112); the second let an answer be done and paid for where the plugin would not
have asked. On development seeds nothing clearly changes with the corrections (the table below). The earlier runs
stand as what that test world gave.

**How it was checked.** The first version of this change was read against the plugin's code by one independent
reviewer before anything was committed. It found six disagreements, all real: an answer to a fall spared that same
fall; a ward was spent ahead of a waiting spring; the three acts ignored who hangs in the air or looks from
elsewhere; a weight was refused one tick too long and spared twelve ticks too short; a landing of six points spent
three landings of a spring where the game's rounding makes it two; and one check in the test could not fail. A
second reviewer read the corrections and found five more, smaller: the ward that takes a landing whole (above); a
weight made heavier while still light; a glide begun in the very tick its holder was made to float; the thirty
ticks of a view; and checks that could not fail. All eleven are corrected. Then each of twelve corrections was
undone in turn and the test run: it fails every time
(`OpenEndedEvolutionTest.aGlideALighterBodyAndASpringTakeTheHarmOutOfAHardLanding`). The corrections after the
second review were not reviewed a third time.

Nothing else is changed: not what the plugin does, not how often anything happens in the test world, not a measure,
a row or the rule against the kit. The other four acts of those rounds (`flare`, `slide`, `reach`, `tint`) and the
five of rounds 9 to 12 still earn nothing there, because the test world has nothing they could change: 19 of 31 acts
earn nothing in it, and twelve earn something.

**What it changes, on development seeds 221 to 226** (today's code with and without this, 24,000 turns, the changing
and the living world, last third; not a registered result). The kit's numbers are the same to the last digit both
ways, as they must be: the kit has none of the three acts and nothing that answers a hurt. For the plugin's side
the same seed is not the same world any more, because one act that goes differently changes every draw after it, so
each difference is between two sets of six worlds.

| Without, then with; the difference seed by seed ± its error | Changing, with the aids | Changing, unaided | Living, with the aids | Living, unaided |
|---|---|---|---|---|
| Trips led | 3.62, 3.72; +0.10 ± 0.86 | 3.52, 4.26; +0.74 ± 0.73 | 0.82, 1.23; +0.42 ± 0.25 | 0.71, 0.94; **+0.22 ± 0.10** |
| Health lost | 80.9, 73.8; -7.1 ± 4.6 | 82.6, 80.1; -2.5 ± 11.3 | 69.9, 75.4; +5.4 ± 10.0 | 72.0, 76.5; +4.5 ± 6.6 |
| Against the kit: trips led, health lost | -35%, -28%, then -33%, -35% | | -47%, -38%, then -20%, -33% | |

**Nothing here is established, and nothing is worse.** Of 28 cells looked at (seven measures, two worlds, with and
without the aids), two are past twice their error, both in the living world without the aids (trips led
+0.22 ± 0.10, new shapes +12.3 ± 5.9), which with six seeds is no more than chance gives. How far these six seeds
can be trusted showed on the way: the version after the first review gave trips led in the changing world with the
aids as 4.65 (+1.03 ± 0.39), and this one, which differs from it only in rare corners, gives 3.72. A hard landing is
one turn in 250, so an act that only spares landings is seldom tried and seldom earns anything. The change makes the
model less wrong and less blind; what it does to finding and to safety is for the next registered run to say, on
seeds nobody has seen.

The next registered run is made with this in the test world, and says so where it is fixed beforehand.

### The test world is given what a dot on the locator bar does (2026-12-28, fixed before the next registered run)

Round 16 adds two acts, `beacon` and `window`, so the grammar has 33 acts and 41 starters. The test world has a case
for one of them (`ModeledWorld.verb`, `ModeledWorld.shows`):

- **A dot on the locator bar (`beacon`)** toward a thing an item found shows its holder where the thing is as plainly
  as words do. So where the thing is of the kind the holder wants, they set out for it and the item is credited with
  leading them, exactly as when it tells the way or takes them there. As in the plugin, the bar holds one mark at a
  time, a mark on what is marked already is refused and costs nothing, and a mark is gone when its time is up or its
  holder dies. Put on a creature the holder met, it changes nothing that is counted.
- **Walls not seen (`window`)** has no case: the test world has no walls, and nothing in it is hidden behind
  anything. It is carried, inherited and paid for there like any act that earns nothing.

This is a new way to the same payoff and not a new payoff: nothing was added to what selection counts, and nothing in
selection was changed. One test holds the rule in place (`aDotOnTheLocatorBarShowsTheWayAsWordsDo`): a scan that
tells the way leads, one that puts the thing on the bar leads, one that strews flowers about it or looks through
what is behind it does not, and a dot for a thing out of the scan's reach does not.

**Development seeds 221 to 226, both worlds, 24,000 turns, last third** (not a registered result; 12 of 12 jobs
clean). Set beside the same seeds before this round (the state of round 15). The two are not the same draws: two
more starters change what every item is born with, and the kit's numbers moved a little with them (trips led in the
changing world 5.59 before, 5.75 now), so this is six seeds against six, not pair by pair.

| | Before (round 15) | Now (round 16) | Difference |
| --- | --- | --- | --- |
| Changing world, with the aids: trips led | 3.72 ± 0.55 | 6.41 ± 0.70 | +2.69, 3.0 errors |
| Changing world, with the aids: wants met | 26.33 ± 0.36 | 28.14 ± 0.60 | +1.81, 2.6 errors |
| Changing world, with the aids: health lost | 73.8 ± 3.6 | 87.1 ± 4.2 | +13.4, 2.4 errors (worse) |
| Changing world, with the aids: families born | 24.3 ± 2.3 | 33.7 ± 3.4 | +9.3, 2.3 errors |
| Changing world, without the aids: trips led | 4.26 ± 0.45 | 4.76 ± 0.69 | +0.49, 0.6 errors |
| Changing world, without the aids: health lost | 80.1 ± 8.7 | 82.4 ± 6.9 | +2.3, 0.2 errors |
| Living world, with the aids: trips led | 1.23 ± 0.13 | 1.11 ± 0.14 | -0.13, 0.6 errors |
| Living world, with the aids: health lost | 75.4 ± 6.6 | 84.5 ± 5.9 | +9.1, 1.0 errors (worse) |
| Living world, without the aids: trips led | 0.94 ± 0.15 | 1.00 ± 0.21 | +0.06, 0.2 errors |
| Living world, without the aids: health lost | 76.5 ± 3.8 | 86.9 ± 5.4 | +10.4, 1.6 errors (worse) |
| The kit, changing world: trips led, health lost | 5.59, 112.8 | 5.75, 112.5 | |
| The kit, living world: trips led, health lost | 1.54, 112.6 | 1.51, 112.6 | |

Of 28 cells looked at (seven measures, two worlds, with and without the aids), six are past twice their error, which
is more than six seeds give by chance: in the changing world with the aids, trips led, wants met, families born and
abilities carried are up and health lost is up too; in the living world without the aids, ways of doing are up. Read
with care, it looks like what one would expect of a second way to lead a holder: more finding where the world
changes, and more harm taken, because two more acts that keep nobody safe share the items with those that do. In
every row health lost stays well under the kit's. None of this is established. It is six development seeds that have
been looked at many times, and the eleventh registered run says what holds on seeds nobody has seen.

The next registered run is made with this in the test world, and says so where it is fixed beforehand.

### The eleventh registered run: fixed before it starts (2026-12-28)

**Why another run.** The tenth measured `0cf0724`. Two things have changed since, and this run measures both at once
and cannot tell them apart:

- **The test world is less blind and less wrong (round 15, test code only).** It gives a glide, a lighter body and a
  spring what they do about a hard landing, and two faults that every earlier registered run was made with are
  gone: a hard landing is now settled before anything answers it, and an item no longer answers a landing that a
  ward took whole. The first of the two had flattered the plugin's safety by at most what hard landings take (about
  24 points in 1,000 turns of the kit's 112).
- **Evolution has two more acts to draw from (round 16):** `beacon` and `window`, 31 acts then and 33 now, and two
  more starting abilities, 39 then and 41 now. The test world gives `beacon` toward a found thing the worth it has
  (it leads a holder as words do) and `window` none. Thirteen of the 33 acts earn something there, twenty nothing.

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the tenth run,
and nothing changes after this section is committed.

**Two runs on seeds nobody has used,** on the classes of `0dbed35` (the commit that put round 16 on `main`). Each
seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1401 to 1412, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1401 to 1406, the same three worlds, the plugin and random
   parents only. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to tenth runs,
word for word and by the same code. Without the aids everything is reported and the comparison with the kit decides
nothing, as before.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed in a model holds for the
plugin as it is now, in a model that is nearer to it than theirs was. A failed row or a "behind" is reported as it
is. Because the test world itself changed, a difference from the tenth run is not by itself a change in the plugin:
safety that reads worse than in the tenth may be the flattery gone and not harm done, and that is fixed here, before
any number is seen, so that it is said either way and not only if it is needed. What to do about a failure would be
put to the owner with the numbers.

**What will be set beside the tenth run afterwards,** and decides nothing because the seeds and the test world
differ: the same nine measures in three worlds, with the aids and without. The tenth run named finding against the
kit as the thing to watch (29 percent behind in the changing world, 48 in the living one). I will say what those two
cells do.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes; of its two halves the one about
health lost is the one more at risk this time, because the test world no longer flatters it and two more acts that
keep nobody safe share the items. Row 7 passes in the long run in all three worlds. Against the kit with the aids:
in the changing world, finding nearer the kit than the tenth's 29 percent behind (somewhere between level and 20
percent behind: the development seeds had the plugin a little over the kit there, which I do not expect to hold),
safety ahead by less than the tenth's 27 percent (between 12 and 25), and the word "not behind" or "ahead"; in the
living world, finding still clearly behind (between 25 and 48 percent), safety ahead (between 15 and 30 percent),
"not behind"; in the steady world "ahead" or "not behind", finding about level. If any world turns "behind", the
likeliest is the living one, and it would take safety no longer clearly ahead while finding stays behind.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1401, then 1407
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1401 to 1406
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The eleventh registered run (2026-12-28)

Made once, on the classes of `0dbed35` (the commit that put round 16 on `main`), after the section above was
committed and pushed (`4f20738`). Nothing was tuned and nothing repeated. Data and the verdict as the code printed
it: `docs/data/open-ended-evolution/registered-2026-12-28-eleventh/`.

**The short run:** seeds 1401 to 1412, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 61.1 | 41.8 | 71.3 |
| 2. Lineages born / lost, last third | 27.5 / 27.6 | 6.5 / 6.8 | 42.2 / 39.4 |
| 3. Kinds of want served (random parents) | 31.4 (7.6) | 8.8 (1.3) | 40.7 (9.8) |
| 4. Trips led (random parents) | 4.77 (0.32) | 0.78 (0.06) | 9.47 (0.47) |
| 5. Ways of doing among 100 abilities that do | 34.3 | 29.8 | 33.9 |
| 6. Worn items that do unasked something shown to help (random) | 17.6% (2.9%) | 30.1% (2.8%) | 12.0% (3.3%) |
| 6. Health lost for each player in 1,000 turns (random) | 78.9 (105.4) | 80.7 (105.8) | 88.4 (104.0) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 67.5, 92.5, 108.8 | 62.4, 79.9, 86.8 | 72.0, 93.6, 110.2 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.17 ± 0.38 (-20% of 5.94) | -33.67 ± 4.23 (-30% of 112.61) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.59 ± 0.12 (-43% of 1.37) | -31.91 ± 3.48 (-28% of 112.57) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.37 ± 0.74 (+17% of 8.10) | -25.04 ± 3.24 (-22% of 113.48) | **ahead** (finding level, safety ahead) |
| changing, unaided (decides nothing) | -1.02 ± 0.55 (-17%) | -34.78 ± 4.21 (-31%) | ahead (finding level, safety ahead) |
| living, unaided (decides nothing) | -0.49 ± 0.17 (-36%) | -23.80 ± 4.07 (-21%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +2.01 ± 0.63 (+25%) | -31.75 ± 3.50 (-28%) | ahead (finding ahead, safety ahead) |

Players of the plugin died about half as often as the kit's (0.06 to 0.07 against 0.13 to 0.14 deaths for each
player in 1,000 turns, last third, every world).

**The long run:** seeds 1401 to 1406, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 77.8, 106.5, 120.0 | 82.2, 110.8, 111.5 | 91.4, 127.6, 149.1 |
| random parents | 42.1, 41.3, 34.0 | 37.2, 32.0, 32.3 | 44.0, 45.3, 44.4 |
| for comparison, the tenth run's long run (other seeds, the grammar and the test world before) | 71.0, 107.3, 116.4 | 71.7, 87.7, 83.2 | 76.0, 103.7, 120.7 |

In the same long run, trips led by thirds: changing 3.52, 5.53, 5.40 (the tenth's long run: 3.28, 4.57, 4.49);
living 0.53, 1.05, 1.16 (0.80, 1.05, 1.01); steady 5.87, 12.90, 16.83 (5.66, 10.99, 14.53).

**Against what I expected.** Rows 1 to 6 as expected, and row 7 in the long run as expected, with the last third
above the middle third in every world this time. Against the kit the three words are among those I named. Finding
in the changing world is 20 percent behind, the very edge of the range I gave (level to 20 behind); the development
seeds, which had the plugin a little over the kit there, did not hold, as I said they would not. Safety in the
changing world I had wrong: I expected it ahead by 12 to 25 percent, less than in the tenth run, and it is ahead by
30. The living world is as I said (finding 43 percent behind, safety 28 percent ahead), and the steady one too.

**What the run was asked.** By the criteria fixed beforehand: the plugin as it is now holds every row, with the aids
and without, in a test world that is nearer to it than the earlier ones were, and with its aids it is behind the kit
in no world.

**Set beside the tenth run,** which decides nothing because the seeds and the test world both differ
(`compared-with-the-tenth.txt` beside the data; nine measures, three worlds, with the aids and without, last third):

- **The two cells the tenth run named.** Finding against the kit in the changing world: 29 percent behind then, 20
  now, after going down for three runs. In the living world: 48 percent behind then, 43 now. The plugin's own trips
  led in the changing world are 4.77 after 4.04 (1.6 errors of the difference); in the living world 0.78 after 0.80.
  So the changing world looks better and the living world has not moved; neither difference is past twice its error.
- **Past twice their error, with the aids:** in the changing world, kinds of want served (31.4 after 26.1), ways of
  doing among 100 abilities that do (34.3 after 29.9) and new working shapes (108.8 after 83.3); in the steady
  world, ways of doing (33.9 after 28.0). Nothing in the living world.
- **Health lost** with the aids is 78.9 after 82.9 in the changing world, 80.7 after 75.4 in the living one and 88.4
  after 80.9 in the steady one. None is past twice its error. I said beforehand that safety reading worse than in
  the tenth run might be the test world's flattery gone and not harm done; it reads a little worse in two worlds
  and a little better in one, so there is nothing here to explain either way.
- **The kit** found what it did before (5.94 after 5.68 trips led in the changing world, 1.37 after 1.54 in the
  living one, 8.10 after 8.25 in the steady one) and lost the same health.

**What stays as it was.** Finding in the living world is still far behind the kit's, as in every run since the
seventh, and the word there is "not behind" only because health lost is clearly ahead. The row that is printed and
not judged (growth in the size of an ability) fails as in every run; the owner wants growth as more different
abilities, which rows 5 and 7 measure. And this is a model: a player's game is not in it.

Seeds 1401 to 1412 are used up. The next registered run starts at 1501.

### The test world is given a reach that is asked for (2026-12-28, fixed before the next registered run)

Round 17 adds three acts, `stride`, `hush` and `bench`, so the grammar has 36 acts and 44 starters. None has a case
in the test world (`ModeledWorld.verb`): it has no ledges to walk up, nothing that listens, and nothing to craft.
They are carried, inherited and paid for there like any act that earns nothing. Thirteen of the 36 acts earn
something there, twenty-three nothing.

Two rules of the plugin that came with them are mirrored, so that the test world does not count what the plugin
would not do. Neither adds worth to anything.

- **A reach that is asked for (`Reach.ASKED`).** `bench` is done only when its holder asked with a click. The test
  world gives an act its reach as the plugin does (`ModeledWorld.Around.act`, the same line as
  `ServerSurroundings.act`): on a click it is done and counts as a deed of its holder's, on any other occasion it
  cannot be built and is not done. The first build of round 17 never gave this reach in the test world, so a bench
  would have been carried there and never once done, which is not what the plugin does. One part is not mirrored:
  in the plugin a click the game had a use for (a door, a lever, a torch placed) asks for nothing. The test world
  has no such clicks. (Wrong, and corrected on 2026-12-31: most of its clicks are such clicks. See "The test world is
  corrected: a click the game had a use for", below.)
- **One at a time (`Verb.once`).** Of `stride`, `hush` and `bench`, one ability does one for one body and a second
  is left undone and unpaid (`Sense.sense`, which both worlds share). Both worlds answer what an act is one of from
  the same line (`ServerSurroundings.single`). Corrected the same day after a second review: as first written, the
  test world's answer was never true, because it asked by the act's name and acts are named `verb:Noun` there. No
  registered run was made on that build.

Two changes are in what is born, in both worlds.

A new part of an ability was, about one time in 150 for a pickaxe's first ability, a bare reading of its holder (the
act drawn for it could not stand on the occasion drawn for it, and what was left told the holder only about
themselves). Such a reading is now turned to something around the holder and settled again
(`SenseMutation.stood`), for a founder's first ability and for every part an item gains later. A birth is as it
was. Corrected twice the same day, after a second and a third review. As first written, the turn was made for
every reading that had lost its act, also one beside the holder that had always been left as it was, and the result
was not settled, so that an item holding an ability whose act is done to a found thing could begin one that names
that act where it can never be done. The correction of that then put the turn into every birth as well, which
changed what any act becomes that cannot stand in a child (a creature carried, on an item that answers no click on
a creature), and with it every later draw of such a birth, with no bench in it at all.

Measured with the reviewers' two programs against the build before round 17's first review (`c551cfa`), and with
the same result against `main` as the eleventh registered run had it (`38f147c`; the class that makes births and
new parts was not changed between those two). A new part,
200,000 seeds: with no bench among what can be drawn, the same part and the same state of the draw afterwards for
every seed, with and without an ability that is done to a found thing (on the build between the first two reviews
2,233 differed with such an ability held); with a bench among them the parts that drew a bench differ, as they
must; no act that cannot stand and no bare reading of the holder in any case. Three births in a row, 240,000 lines
(320,000 with a bench): the same sense and the same state of the draw afterwards on every line, with and without a
bench, an ability done to a found thing, and an ability that has left the catalog (on the build between the second
and third reviews 7,798, 7,951, 35,537 and 37,371 lines differed). So the births of every ability that existed
before round 17 are drawn as they were in the eleven registered runs, apart from what a larger list of acts to draw
from changes by itself.

An act that can only be asked for with a click is not offered to an item whose every click the game takes: bows,
crossbows, tridents, spears and shields (`AbilityActivationPolicy.asks`, `AbilityInheritance.skills`). They neither
begin with a bench nor inherit one; in a child of that kind the reading that held it is a plain reading of the
holder, as that of any act is which cannot stand where a child has it. The test world has no bows, so nothing
changes there.

### The twelfth registered run: fixed before it starts (2026-12-28)

**Why another run.** The eleventh measured `0dbed35`. Since then round 17 is on `main`, and this run measures the
plugin with it:

- **Evolution has three more acts to draw from:** `stride`, `hush` and `bench`, 33 acts then and 36 now, and three
  more starting abilities, 41 then and 44 now. None of the three earns anything in the test world, which has no
  ledges, nothing that listens and nothing to craft: thirteen of the 36 acts earn something there, twenty-three
  nothing.
- **Two rules that came with them are mirrored in the test world** (the section above): an act that has to be asked
  for is done there on a click and cannot be built on any other occasion, and of the acts a body can have only one
  of, one ability does one.
- **A new part of an ability is no longer a bare reading of its holder** (about one in 150 was). Births are drawn as
  they were.

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the eleventh
run, and nothing changes after this section is committed. No development seeds were run on this state: what follows
is expected from the runs before and from what changed, not from a look at this code's numbers.

**Two runs on seeds nobody has used,** on the classes of `5c96b34` (the commit that put round 17 on `main`). Each
seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1501 to 1512, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1501 to 1506, the same three worlds, the plugin and random
   parents only. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to eleventh
runs, word for word and by the same code. Without the aids everything is reported and the comparison with the kit
decides nothing, as before.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
36 acts, of which more than ever earn nothing where this is measured. A failed row or a "behind" is reported as it
is. The plain reading of one would be that acts the test world cannot value crowd out the ones it can; whether that
is a fault of the plugin or of the test world's blindness would have to be said with the numbers, and what to do
about it would be put to the owner.

**What will be set beside the eleventh run afterwards,** and decides nothing because the seeds differ: the same nine
measures in three worlds, with the aids and without. The two cells every run since the seventh has watched are
finding against the kit in the changing world (20 percent behind in the eleventh) and in the living world (43
percent behind). I will say what those two do.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both halves. Row 7 passes in
the long run in all three worlds. Three more acts that earn nothing there should cost some finding, most in the
changing world, as the seven acts of rounds 13 and 14 did (about a fifth there; three acts should cost less than
seven did), and should not lower the ways of doing. Against the kit with the aids: in
the changing world, finding between 12 and 32 percent behind, safety ahead by 20 to 32 percent, and the word "not
behind"; in the living world, finding between 35 and 50 percent behind, safety ahead by 18 to 30 percent, "not
behind"; in the steady world finding between level and 20 percent ahead, safety ahead, and the word "ahead" or "not
behind". Ways of doing among 100 abilities that do: at or above the eleventh's (34.3, 29.8, 33.9), not past twice
the error below it in any world. If any world turns "behind", the likeliest is the living one, and it would take
safety no longer clearly ahead while finding stays behind.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1501, then 1507
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1501 to 1506
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The twelfth registered run (2026-12-28)

Made once, on the classes of `5c96b34` (the commit that put round 17 on `main`), after the section above was
committed and pushed (`1b3de1e`). Nothing was tuned and nothing repeated. Data and the verdict as the code printed
it: `docs/data/open-ended-evolution/registered-2026-12-28-twelfth/`.

**The short run:** seeds 1501 to 1512, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 63.2 | 39.8 | 72.2 |
| 2. Lineages born / lost, last third | 28.7 / 29.1 | 6.8 / 7.0 | 41.7 / 40.3 |
| 3. Kinds of want served (random parents) | 34.8 (6.0) | 8.8 (1.1) | 39.9 (10.3) |
| 4. Trips led (random parents) | 4.88 (0.31) | 0.69 (0.06) | 9.06 (0.48) |
| 5. Ways of doing among 100 abilities that do | 34.7 | 33.7 | 36.8 |
| 6. Worn items that do unasked something shown to help (random) | 17.5% (4.2%) | 30.0% (2.9%) | 12.8% (3.4%) |
| 6. Health lost for each player in 1,000 turns (random) | 78.7 (103.8) | 74.4 (107.0) | 87.2 (104.1) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 77.1, 96.9, 111.8 | 59.7, 78.6, 86.4 | 75.1, 104.1, 117.8 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.04 ± 0.34 (-18% of 5.91) | -34.21 ± 3.99 (-30% of 112.86) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.79 ± 0.10 (-53% of 1.48) | -38.60 ± 5.45 (-34% of 112.98) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.00 ± 0.53 (+12% of 8.06) | -25.77 ± 3.35 (-23% of 113.01) | **ahead** (finding level, safety ahead) |
| changing, unaided (decides nothing) | -1.17 ± 0.42 (-20%) | -32.18 ± 2.48 (-29%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.75 ± 0.11 (-51%) | -41.97 ± 5.50 (-37%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.27 ± 0.50 (+16%) | -31.52 ± 4.14 (-28%) | ahead (finding ahead, safety ahead) |

Players of the plugin died less than half as often as the kit's (0.05 to 0.08 against 0.13 to 0.14 deaths for each
player in 1,000 turns, last third, every world).

**The long run:** seeds 1501 to 1506, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 85.5, 125.6, 133.2 | 78.4, 108.8, 118.0 | 102.8, 148.6, 162.5 |
| random parents | 43.5, 42.4, 34.8 | 36.2, 30.5, 28.9 | 47.5, 47.7, 49.2 |
| for comparison, the eleventh run's long run (other seeds, 33 acts) | 77.8, 106.5, 120.0 | 82.2, 110.8, 111.5 | 91.4, 127.6, 149.1 |

In the same long run, trips led by thirds: changing 3.78, 5.31, 5.34 (the eleventh's long run: 3.52, 5.53, 5.40);
living 0.49, 0.95, 0.90 (0.53, 1.05, 1.16); steady 6.37, 14.01, 17.09 (5.87, 12.90, 16.83).

**Against what I expected.** Rows 1 to 6 as expected (row 6 in both its halves, the share of worn items and the
health lost, in every world), and row 7 in the long run as expected, the last third above the middle third in every
world. The three words against the kit are the ones I named. Two numbers in the living world are outside the ranges
I gave, in opposite directions: finding is 53 percent behind the kit where I said 35 to 50, and safety is 34 percent
ahead where I said 18 to 30. The changing world is inside both ranges (18 behind, 30 ahead) and so is the steady one
(finding level at +12 percent, safety 23 ahead). Ways of doing are above the eleventh's in every world (34.7, 33.7
and 36.8 after 34.3, 29.8 and 33.9). And one thing I expected did not show: I said three more acts that earn
nothing would cost some finding, most in the changing world. The plugin's own trips led there are 4.88 after 4.77.
Where they are lower is the living world (0.69 after 0.78), by less than the error of the difference.

**What the run was asked.** By the criteria fixed beforehand: what the earlier runs showed holds for the plugin with
36 acts, of which twenty-three earn nothing where this is measured. Every row passes with the aids and without, row
7 passes in the long run, and with its aids the plugin is behind the kit in no world.

**Set beside the eleventh run,** which decides nothing because the seeds differ
(`compared-with-the-eleventh.txt` beside the data; nine measures, three worlds, with the aids and without, last
third):

- **The two cells every run since the seventh has watched.** Finding against the kit in the changing world: 20
  percent behind then, 18 now. In the living world: 43 percent behind then, 53 now. About half of that widening is
  the plugin (0.69 trips led after 0.78, a difference of -0.09 ± 0.11) and half is the kit, which found more on
  these seeds (1.48 after 1.37, +0.11 ± 0.11). Neither is past its error. In the long run the living world's trips
  led are lower than the eleventh's too (0.90 in the last third after 1.16, six seeds each), and without the aids
  they are 0.73 after 0.88. Three readings one way, none of them past its error: not shown, and the cell to look at
  first in the next run, which adds three more acts that earn nothing there.
- **Past twice their error:** with the aids, ways of doing in the living world (33.7 after 29.8, twice the error
  and no more). Without them, health lost in the living world (71.0 after 88.8, 2.6 errors). Nothing else among 54
  comparisons, which is about what chance gives.
- **Health lost** with the aids is 78.7 after 78.9 in the changing world, 74.4 after 80.7 in the living one and
  87.2 after 88.4 in the steady one. None is past twice its error.
- **The kit** found what it did before in two worlds (5.91 after 5.94 trips led in the changing world, 8.06 after
  8.10 in the steady one), a little more in the living one (1.48 after 1.37), and lost the same health.

**Not asked for, and deciding nothing.** I also had the code judge each six seeds of the short run by themselves
(1501 to 1506, and 1507 to 1512), which the plan above did not ask for. With half the seeds three results are
"failed" that pass with all twelve: row 6 without the aids in the changing world and with them in the steady world
(both in the second six: the share of worn items is ahead of random parents by less than twice its error there),
and row 3 in the living world in the first six, with the aids and without. The rows are fixed for twelve seeds and
are judged on twelve; I write this down so that nobody finds it later and wonders.

**What stays as it was.** Finding in the living world is still far behind the kit's, as in every run since the
seventh and further than in the last four (41, 42, 48 and 43 percent), and the word there is "not behind" only because health lost is clearly
ahead. The row that is printed and not judged (growth in the size of an ability) fails as in every run; the owner
wants growth as more different abilities, which rows 5 and 7 measure. And this is a model: a player's game is not
in it.

Seeds 1501 to 1512 are used up. The next registered run starts at 1601.

### Round 18 adds three acts that earn nothing in the test world (2026-12-28)

Round 18 adds `vantage`, `gauge` and `douse`, so the grammar has 39 acts and 47 starters. None has a case in the
test world: nothing there looks at itself from behind, no creature there has health to read, and nothing burns.
They are carried, inherited and paid for there like any act that earns nothing. Thirteen of the 39 acts earn
something there and twenty-six earn nothing. The twelfth registered run was made on the state before them (the
classes of `5c96b34`); what they do to the measures is for the thirteenth to say.

Two things in the test world differ from that plain rule, both found by a review before any registered run had
these acts, and neither adds worth to anything:

- **Douse is not done there at all** (`ModeledWorld.verb` answers nothing for it). The plugin does and spends
  nothing where no fire burns within reach, and nothing burns in the test world. Carried like the others, it
  would have rested its item after every hurt and counted as something done at every click, which the plugin
  does not do.
- **Six more acts are one at a time** (`Verb.once`: weight, slide, reach, vantage, gauge, douse, beside stride,
  hush and bench). An ability that names one of them twice for the same body does the first and leaves the second
  undone and unpaid, in both worlds (`Sense.sense`). Before, the plugin paid for both and had the second alone.
  The test world did the same as the plugin: a weight was refused there while an earlier one ran, but two named in
  one ability were both carried and paid for and the second stood, as two slides or two reaches were. Weight is
  the only one of the six that earns anything there, so this is the one place where the change can move what a
  registered run measures: an ability that reads "light, then heavy" for the same body left it heavy before and
  leaves it light now.

### The thirteenth registered run: fixed before it starts (2026-12-28)

**Why another run.** The twelfth measured `5c96b34`. Since then round 18 is on `main`, and this run measures the
plugin with it:

- **Evolution has three more acts to draw from:** `vantage`, `gauge` and `douse`, 36 acts then and 39 now, and three
  more starting abilities, 44 then and 47 now. None of the three earns anything in the test world: thirteen of the
  39 acts earn something there, twenty-six nothing. Vantage and gauge are carried and paid for there like any act
  that earns nothing. Douse is never done there and costs nothing, as in the plugin where nothing burns.
- **Six more acts are one at a time** (the section above): an ability that names weight, slide, reach, vantage,
  gauge or douse twice for the same body does and pays for the first only. Weight is the only one of the six that
  earns anything in the test world. Before, an ability that read "light, then heavy" left its holder heavy; now it
  leaves them light.

The other changes of round 18 are about how claim plugins are asked and are not in the test world. Nothing in
selection, in the measures, in the rows or in the rule against the kit has changed since the twelfth run, and
nothing changes after this section is committed. No development seeds were run on this state: what follows is
expected from the runs before and from what changed, not from a look at this code's numbers.

**Two runs on seeds nobody has used,** on the classes of `7089204` (the commit that put round 18 on `main`). Each
seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1601 to 1612, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1601 to 1606, the same three worlds, the plugin and random
   parents only. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to twelfth
runs, word for word and by the same code. Without the aids everything is reported and the comparison with the kit
decides nothing, as before. The rows are judged on the twelve seeds together and on nothing else; I will not have
the code judge halves of them this time.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
39 acts, of which two in three earn nothing where this is measured. A failed row or a "behind" is reported as it
is. The plain reading of one would be that acts the test world cannot value crowd out the ones it can; whether that
is a fault of the plugin or of the test world's blindness would have to be said with the numbers, and what to do
about it would be put to the owner.

**The cell this run looks at first: finding in the living world.** The plugin's own trips led there were 0.78 in
the eleventh run and 0.69 in the twelfth, and lower in the twelfth's long run and without the aids too: three
readings one way, none past its error. This run says whether that goes on. I will call it shown if the plugin's
trips led in the living world with the aids are below the eleventh's 0.78 by more than twice the error of the
difference, and not shown otherwise; the seeds differ, so even then it is a reading set beside another and decides
no row. If it is shown, I will say so plainly and put to the owner what could be done; nothing will be tuned for it.

**What will be set beside the twelfth run afterwards,** and decides nothing because the seeds differ: the same nine
measures in three worlds, with the aids and without.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both its parts (the share of
worn items that do unasked something shown to help, and the health lost) in every world, with the aids and without.
Row 7 passes in the long run in all three worlds. The twelfth run showed no cost in finding from three acts that
earn nothing, where I had expected one, so I expect none this time in the changing and the steady world: the
plugin's trips led within twice the error of the twelfth's (4.88 and 9.06). In the living world I expect between
0.60 and 0.85. Against the kit with the aids: in the changing world, finding between 10 and 30 percent behind,
safety ahead by 22 to 36 percent, and the word "not behind"; in the living world, finding between 40 and 58 percent
behind, safety ahead by 22 to 38 percent, "not behind"; in the steady world finding between level and 20 percent
ahead, safety ahead, and the word "ahead" or "not behind". Ways of doing among 100 abilities that do: at or above
the twelfth's (34.7, 33.7, 36.8), not past twice the error below it in any world. If any world turns "behind", the
likeliest is the living one, and it would take safety no longer clearly ahead while finding stays behind. The
change to a second weight in one ability I expect to be too rare to see in any measure.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1601, then 1607
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1601 to 1606
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run
### The thirteenth registered run (2026-12-28)

Made once, on the classes of `7089204` (the commit that put round 18 on `main`), after the section above was
committed and pushed (`e99077d`). Nothing was tuned and nothing repeated. Data and the verdict as the code printed
it: `docs/data/open-ended-evolution/registered-2026-12-28-thirteenth/`.

**The short run:** seeds 1601 to 1612, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 67.4 | 40.7 | 75.4 |
| 2. Lineages born / lost, last third | 28.8 / 28.0 | 9.3 / 9.8 | 44.3 / 42.8 |
| 3. Kinds of want served (random parents) | 33.8 (6.8) | 8.1 (1.6) | 43.7 (10.2) |
| 4. Trips led (random parents) | 5.06 (0.30) | 0.99 (0.07) | 10.08 (0.50) |
| 5. Ways of doing among 100 abilities that do | 37.5 | 31.8 | 35.3 |
| 6. Worn items that do unasked something shown to help (random) | 16.6% (3.1%) | 30.5% (3.5%) | 13.2% (2.6%) |
| 6. Health lost for each player in 1,000 turns (random) | 83.4 (105.4) | 77.8 (105.2) | 87.1 (104.4) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 84.4, 104.0, 112.2 | 64.2, 83.4, 93.9 | 80.1, 108.0, 123.9 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -0.72 ± 0.34 (-12% of 5.79) | -29.70 ± 3.89 (-26% of 113.11) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.51 ± 0.19 (-34% of 1.50) | -35.41 ± 4.07 (-31% of 113.19) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +2.01 ± 0.48 (+25% of 8.07) | -25.94 ± 2.58 (-23% of 113.07) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -0.49 ± 0.44 (-8%) | -25.05 ± 2.53 (-22%) | ahead (finding level, safety ahead) |
| living, unaided (decides nothing) | -0.69 ± 0.16 (-46%) | -28.47 ± 4.27 (-25%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.90 ± 0.71 (+24%) | -24.42 ± 3.30 (-22%) | ahead (finding ahead, safety ahead) |

Players of the plugin died about half as often as the kit's (0.06 to 0.08 against 0.14 to 0.15 deaths for each
player in 1,000 turns, last third, every world).

**The long run:** seeds 1601 to 1606, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 104.8, 131.4, 140.9 | 82.3, 111.2, 112.5 | 108.6, 153.3, 160.3 |
| random parents | 40.9, 38.4, 34.9 | 36.3, 33.2, 28.6 | 47.1, 46.5, 44.5 |
| for comparison, the twelfth run's long run (other seeds, 36 acts) | 85.5, 125.6, 133.2 | 78.4, 108.8, 118.0 | 102.8, 148.6, 162.5 |

In the same long run, trips led by thirds: changing 3.85, 5.37, 6.37 (the twelfth's long run: 3.78, 5.31, 5.34);
living 0.51, 0.94, 0.85 (0.49, 0.95, 0.90); steady 6.81, 14.63, 18.86 (6.37, 14.01, 17.09).

**The cell this run looked at first: finding in the living world.** Not shown. The plugin's trips led there with
the aids are 0.99 ± 0.22, above the eleventh's 0.78 and not below it. The rule I wrote down asked only whether
they were lower, and they are not. What the number is worth has to be said with it, though: three of the twelve
seeds carry it (2.52, 2.26 and 1.59 trips led; the other nine lie between 0.16 and 1.01, and the middle of the
twelve is 0.83), and its error is three times the twelfth's. Without the aids it is 0.81 (0.73 in the twelfth,
0.88 in the eleventh), and in the long run's last third 0.85 (0.90, 1.16). So: the slide of the last two runs did
not go on, and nothing here shows a rise either. Finding in the living world is where the last two runs had it,
somewhere between 0.7 and 1.0 trips led against the kit's 1.4 to 1.5.

**Against what I expected.** Rows 1 to 6 as expected (row 6 in both its parts in every world, with the aids and
without), and row 7 in the long run as expected. The three words against the kit are the ones I named. The
plugin's trips led in the changing and the steady world are within twice the error of the twelfth's, as I said
(5.06 after 4.88, +0.19 ± 0.42; 10.08 after 9.06, +1.02 ± 0.69). Safety against the kit is inside my ranges in all
three worlds (26, 31 and 23 percent ahead). **Three numbers are outside what I wrote, all on the better side:**

- trips led in the living world, 0.99 where I said 0.60 to 0.85 (see above for what that is worth);
- finding against the kit in the living world, 34 percent behind where I said 40 to 58;
- finding against the kit in the steady world, 25 percent ahead where I said level to 20 percent ahead.

Finding against the kit in the changing world is inside my range (12 percent behind; I said 10 to 30). Ways of
doing are above the twelfth's in the changing world (37.5 after 34.7) and below it in the other two (31.8 after
33.7, a difference of -1.89 ± 1.75; 35.3 after 36.8, -1.49 ± 2.51). I had said "at or above, and in no world past
twice the error below": two are below, neither past twice its error, so the line I drew holds and the plain
expectation "at or above" did not come true in two worlds of three. The change to a second weight in one ability
is, as expected, in nothing I can see.

**What the run was asked.** By the criteria fixed beforehand: what the earlier runs showed holds for the plugin
with 39 acts, of which two in three earn nothing where this is measured. Every row passes with the aids and
without, row 7 passes in the long run, and with its aids the plugin is behind the kit in no world.

**Set beside the twelfth run,** which decides nothing because the seeds differ (`compared-with-the-twelfth.txt`
beside the data; nine measures, three worlds, with the aids and without, last third):

- **The two cells every run since the seventh has watched.** Finding against the kit in the changing world: 18
  percent behind then, 12 now. In the living world: 53 percent behind then, 34 now, with the caution above. The kit
  found what it did before in all three worlds (5.79 after 5.91, 1.50 after 1.48, 8.07 after 8.06 trips led), so
  what moved is the plugin, and none of its three differences is past twice its error (+0.19 ± 0.42, +0.30 ± 0.23,
  +1.02 ± 0.69).
- **Past twice their error:** without the aids, health lost in the changing world (88.1 after 80.7, 2.1 errors)
  and in the living world (84.7 after 71.0, 2.0 errors): the plugin without its aids kept its players less safe on
  these seeds than on the twelfth's. With the aids, nothing. Two among 54 comparisons is about what chance gives,
  but both point the same way and the third world does too (88.7 after 81.5, 1.3 errors), so I write it down as
  something to look at in the next run and not as nothing. Against the kit the unaided plugin is still 22 to 25
  percent ahead in safety in every world.
- **Health lost with the aids** is 83.4 after 78.7 in the changing world, 77.8 after 74.4 in the living one and 87.1
  after 87.2 in the steady one. None is past its error.
- **New working shapes** in the last third of the short run are what they were (112.2 after 111.8; 93.9 after
  86.4; 123.9 after 117.8), none past its error.

**What stays as it was.** Finding in the living world is still clearly behind the kit's, as in every run since the
seventh (41, 42, 48, 43 and 53 percent in the five runs before this one, 34 now), and the word there is "not
behind" only because health lost is clearly ahead. The row that is printed and not judged (growth in the size of an ability) fails as in every run; the
owner wants growth as more different abilities, which rows 5 and 7 measure. I did not have the code judge halves of
the seeds this time, as I said I would not. And this is a model: a player's game is not in it.

Seeds 1601 to 1612 are used up. The next registered run starts at 1701.

### Round 19 adds three acts: two are not done in the test world and one is done for nothing (2026-12-28)

Round 19 adds `soak`, `dye` and `camp`, so the grammar has 42 acts and 50 starters. The thirteenth registered run
was made on the state before them (the classes of `7089204`); what they do to the measures is for a later run to
say. Thirteen of the 42 acts earn something in the test world and twenty-nine earn nothing.

- **Soak and dye are not done there at all** (`ModeledWorld.verb` answers nothing for them), as douse is not: no
  field lies there to be watered and nothing there wears wool or a collar, and where there is nothing to water or
  to dye the plugin does and spends nothing.
- **Camp is done there on a click and paid for,** as a bench is, and earns nothing: where the dead wake is not
  part of the test world, in which a player who dies starts again where every player does. As first written the
  test world left it undone, with a comment that nobody there asks for anything by a click. A review showed that
  was not true (players of that world do click, and a bench is done and paid for there), so the plugin would have
  paid for an act the test world gave away. It was put right before any run had these acts.
- All three are one at a time (`Verb.once`), as the six of round 18 are.

One change of this round reaches further than the three acts. A starting ability whose act is only ever done when
asked for by a click (a camp; the bench of round 17 is such an act too, and its starter is given to tools only) is no longer
drawn for an item that can never ask: a bow, a crossbow, a trident, a spear, a shield. New parts and inheritance
were kept from such acts since round 17; the first draw for a new item was not, and a review of this round showed
a bow drawing "Wayfarer's Rest". In the test world this changes which starting abilities those five kinds of item
can begin with, by that one starter and no other.


### The fourteenth registered run: fixed before it starts (2026-12-29)

**Why another run.** The thirteenth measured `7089204`. Since then round 19 is on `main`, and this run measures the
plugin with it:

- **Evolution has three more acts to draw from:** `soak`, `dye` and `camp`, 39 acts then and 42 now, and three more
  starting abilities, 47 then and 50 now. None of the three earns anything in the test world: thirteen of the 42
  acts earn something there, twenty-nine nothing. Soak and dye are never done there and cost nothing. A camp is
  made there on a click by whoever stands on the ground, and paid for (the section above).
- **A bow, a crossbow, a trident, a spear and a shield no longer begin with a starting ability that is only ever
  asked for by a click.** Among the 50 starters that is the camp's alone, which is new, so against the thirteenth
  run nothing that those items could draw then is taken from them.

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the thirteenth
run, and nothing changes after this section is committed. No development seeds were run on this state: what
follows is expected from the runs before and from what changed, not from a look at this code's numbers.

**Two runs on seeds nobody has used,** on the classes of `0bfeed6` (the commit that put round 19 on `main`). Each
seed once, nothing repeated, nothing tuned.

1. **The run as before:** 24,000 turns, seeds 1701 to 1712, `changing-doing`, `living-doing` and `steady-doing`, all
   eight arms.
2. **The long run, for row 7:** 72,000 turns, seeds 1701 to 1706, the same three worlds, the plugin and random
   parents only. The same row in the short run is printed and decides nothing.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to thirteenth
runs, word for word and by the same code. Without the aids everything is reported and the comparison with the kit
decides nothing, as before. The rows are judged on the twelve seeds together and on nothing else.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
42 acts, of which more than two in three earn nothing where this is measured. A failed row or a "behind" is
reported as it is. The plain reading of one would be that acts the test world cannot value crowd out the ones it
can; whether that is a fault of the plugin or of the test world's blindness would have to be said with the numbers,
and what to do about it would be put to the owner.

**Two things this run looks at first,** both readings set beside another run's on other seeds, and neither decides
a row:

- **Safety without the aids.** In the thirteenth run the plugin without its aids lost more health than in the
  twelfth in the changing and the living world, by two errors each, and the steady world pointed the same way
  (88.1, 84.7 and 88.7 for each player in 1,000 turns after 80.7, 71.0 and 81.5). I will call a drift shown if in
  this run the unaided plugin's health lost is above the *thirteenth's* by more than twice the error of the
  difference in at least two of the three worlds, and not shown otherwise. If it is back down toward the twelfth's
  in two worlds or more, the thirteenth's reading was the seeds. If it is shown, I will say so plainly and look for
  what changed between the twelfth and now before anything else is added; nothing will be tuned for it.
- **Finding in the living world with the aids,** as in every run: 0.78, 0.69 and 0.99 trips led in the last three,
  the last carried by three seeds of twelve. I will call a fall shown if it is below the eleventh's 0.78 by more
  than twice the error of the difference.

**What will be set beside the thirteenth run afterwards,** and decides nothing because the seeds differ: the same
nine measures in three worlds, with the aids and without.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both its parts in every
world, with the aids and without. Row 7 passes in the long run in all three worlds. The plugin's trips led with the
aids within twice the error of the thirteenth's in the changing and the steady world (5.06 and 10.08), and between
0.60 and 1.10 in the living world. Against the kit with the aids: in the changing world, finding between 5 and 25
percent behind, safety ahead by 20 to 34 percent, and the word "not behind" or "ahead"; in the living world,
finding between 30 and 55 percent behind, safety ahead by 22 to 38 percent, "not behind"; in the steady world
finding between level and 30 percent ahead, safety ahead, and the word "ahead" or "not behind". Ways of doing among
100 abilities that do: within twice the error of the thirteenth's in every world (37.5, 31.8, 35.3), in either
direction; the camp is one more thing done, which could raise it a little, and I do not expect to see that. Safety
without the aids: I expect it not shown, with health lost between the twelfth's and the thirteenth's in at least
two worlds. If any world turns "behind", the likeliest is the living one, and it would take safety no longer
clearly ahead while finding stays behind.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1701, then 1707
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1701 to 1706
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The fourteenth registered run (2026-12-29)

Made once, on the classes of `0bfeed6` (the commit that put round 19 on `main`), after the section above was
committed and pushed (`00e141f`). Nothing was tuned and nothing repeated. Data and the verdict as the code printed
it: `docs/data/open-ended-evolution/registered-2026-12-29-fourteenth/`.

**The short run:** seeds 1701 to 1712, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 68.3 | 48.4 | 76.8 |
| 2. Lineages born / lost, last third | 31.3 / 31.3 | 8.3 / 9.0 | 49.3 / 48.1 |
| 3. Kinds of want served (random parents) | 36.3 (7.6) | 10.8 (1.7) | 41.4 (10.8) |
| 4. Trips led (random parents) | 5.53 (0.30) | 0.85 (0.08) | 10.21 (0.49) |
| 5. Ways of doing among 100 abilities that do | 35.9 | 30.7 | 32.8 |
| 6. Worn items that do unasked something shown to help (random) | 14.8% (3.3%) | 29.0% (2.5%) | 15.1% (2.9%) |
| 6. Health lost for each player in 1,000 turns (random) | 89.5 (105.8) | 76.6 (106.6) | 86.1 (106.1) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 77.3, 100.3, 111.3 | 62.1, 80.4, 90.3 | 75.6, 99.2, 115.6 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -0.77 ± 0.46 (-12% of 6.29) | -23.32 ± 3.37 (-21% of 112.87) | **ahead** (finding level, safety ahead) |
| living, with the aids | -0.54 ± 0.13 (-39% of 1.39) | -36.34 ± 3.60 (-32% of 112.91) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.93 ± 0.70 (+23% of 8.29) | -26.93 ± 2.29 (-24% of 113.04) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -1.09 ± 0.42 (-17%) | -20.07 ± 3.21 (-18%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.63 ± 0.11 (-46%) | -29.65 ± 4.64 (-26%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +2.04 ± 0.54 (+25%) | -27.81 ± 4.45 (-25%) | ahead (finding ahead, safety ahead) |

The word "ahead" in the changing world is the rule's and is no gain in finding: the plugin found 12 percent less
than the kit there, as in the thirteenth run, and the difference is 1.7 errors where it was 2.1, so the rule reads
it as level this time. Players of the plugin died about half as often as the kit's (0.06 to 0.08 against 0.14
deaths for each player in 1,000 turns, last third, every world).

**The long run:** seeds 1701 to 1706, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 90.0, 114.3, 130.2 | 76.6, 110.3, 116.2 | 91.4, 138.1, 153.7 |
| random parents | 43.1, 37.7, 36.8 | 39.7, 33.1, 27.9 | 49.5, 44.9, 41.0 |
| for comparison, the thirteenth run's long run (other seeds, 39 acts) | 104.8, 131.4, 140.9 | 82.3, 111.2, 112.5 | 108.6, 153.3, 160.3 |

Ahead of random parents in the last third by 93.3 ± 7.4, 88.3 ± 6.2 and 112.7 ± 12.0. In the same long run, trips
led by thirds: changing 4.21, 5.02, 5.45 (the thirteenth's long run: 3.85, 5.37, 6.37); living 0.67, 1.05, 0.90
(0.51, 0.94, 0.85); steady 7.71, 15.12, 17.18 (6.81, 14.63, 18.86). Health lost by thirds: changing 97.2, 83.2,
73.5; living 89.3, 61.5, 50.0; steady 95.8, 80.8, 67.8, against 104 to 107 under random parents throughout.

**The first thing this run looked at: safety without the aids.** By the rule I wrote down, a drift is **not
shown.** Set beside the thirteenth run, the unaided plugin's health lost is 92.8 after 88.1 in the changing world
(+4.7 ± 4.3, 1.1 errors), 83.3 after 84.7 in the living one (-1.5 ± 6.3) and 85.2 after 88.7 in the steady one
(-3.4 ± 5.6): above the thirteenth's in one world of three and past twice its error in none. The other half of
what I wrote, that the thirteenth's reading was the seeds if health lost came back down toward the twelfth's in two
worlds or more, is not shown either. The living world stayed where the thirteenth had it (83.3; the twelfth had
71.0), the steady world came about half way back (85.2 between 88.7 and 81.5), and the changing world went further
up.

**What the rule does not catch, and I say because it is there to see: the changing world alone.** Health lost
there has risen in each of the last two runs, with the aids and without:

| Health lost in the changing world, last third | eleventh (33 acts) | twelfth (36) | thirteenth (39) | fourteenth (42) |
|---|---|---|---|---|
| the plugin with the aids | 78.9 ± 4.3 | 78.7 ± 4.0 | 83.4 ± 3.8 | 89.5 ± 3.2 |
| the plugin unaided | 77.8 ± 4.0 | 80.7 ± 2.4 | 88.1 ± 2.6 | 92.8 ± 3.3 |
| the kit | 112.6 | 112.9 | 113.1 | 112.9 |
| random parents | 105.4 | 103.9 | 105.4 | 105.8 |

Against the twelfth run the fourteenth is higher by 10.9 ± 5.1 with the aids (2.1 errors) and by 12.1 ± 4.1
without (2.9 errors). In the same four runs the share of worn items that do unasked something shown to help went,
in that world, 18, 18, 17 and 15 percent with the aids and 19, 13, 12 and 9 percent without. The other two worlds
show nothing of the kind (with the aids 80.7, 74.4, 77.8, 76.6 in the living world and 88.4, 87.2, 87.1, 86.1 in
the steady one). This is a comparison I chose after seeing the numbers, across runs on different seeds, so it is a
lead and not a finding. But it is the reading the section above named as the plain one if something went wrong:
each round adds acts the test world cannot value, and the ones that keep a player safe may be drawn and kept less
often among them. The plugin is still 21 percent ahead of the kit in safety there with the aids and 18 percent
without, row 6 passes in both its parts, and in the long run health lost in that world goes on falling to 73.5. I
will look at it on the same seeds with the earlier states' classes, as a development look that decides nothing,
and write down what it shows below; nothing is tuned for it.

**The second: finding in the living world with the aids.** A fall is **not shown.** Trips led are 0.85 ± 0.11
against the eleventh's 0.78. This time no few seeds carry it: the twelve lie between 0.38 and 1.73 and their
middle is 0.78. Without the aids 0.76; in the long run's last third 0.90. Finding in the living world is where the
last four runs had it, between 0.7 and 1.0 trips led against the kit's 1.4 to 1.5.

**Against what I expected.** Everything I wrote came true this time, which the changing world's safety shows is
less than it sounds, because I had written nothing about one world alone. Rows 1 to 6 as expected, row 7 in the
long run as expected. Trips led with the aids are within twice the error of the thirteenth's in the changing and
the steady world (5.53 after 5.06, +0.47 ± 0.51; 10.21 after 10.08, +0.13 ± 0.80) and 0.85 in the living one, where
I said 0.60 to 1.10. Against the kit with the aids: changing 12 percent behind in finding (I said 5 to 25) and 21
percent ahead in safety (20 to 34, so at the lower edge), the word "ahead" (I said "not behind" or "ahead");
living 39 percent behind (30 to 55) and 32 percent ahead (22 to 38), "not behind"; steady 23 percent ahead (level
to 30), safety ahead, "ahead". Ways of doing are within twice the error of the thirteenth's in every world, and
below it in all three (35.9 after 37.5, -1.6 ± 2.3; 30.7 after 31.8, -1.1 ± 2.0; 32.8 after 35.3, -2.5 ± 2.2).
Safety without the aids: not shown, as I expected, and between the twelfth's and the thirteenth's in two worlds
(living and steady), as I expected.

**What the run was asked.** By the criteria fixed beforehand: what the earlier runs showed holds for the plugin
with 42 acts, of which more than two in three earn nothing where this is measured. Every row passes with the aids
and without, row 7 passes in the long run, and with its aids the plugin is behind the kit in no world.

**Set beside the thirteenth run,** which decides nothing because the seeds differ
(`compared-with-the-thirteenth.txt` beside the data; nine measures, three worlds, with the aids and without, last
third):

- **Past twice their error among the plugin's 54 comparisons: one,** and on the better side: kinds of want served
  in the living world with the aids, 10.8 after 8.1 (+2.8 ± 1.4, 2.0 errors). One among 54 is less than chance
  gives.
- **The two cells every run since the seventh has watched.** Finding against the kit in the changing world: 12
  percent behind then and now. In the living world: 34 percent behind then, 39 now. The kit found a little more
  than before in the changing world (6.29 after 5.79 trips led, 1.7 errors) and what it did before in the other
  two (1.39 after 1.50, 8.29 after 8.07).
- **Health lost with the aids** is 89.5 after 83.4 in the changing world (+6.1 ± 5.0, 1.2 errors), 76.6 after 77.8
  in the living one and 86.1 after 87.1 in the steady one.
- **New working shapes** in the last third of the short run are what they were with the aids (111.3 after 112.2;
  90.3 after 93.9; 115.6 after 123.9, the last 1.1 errors below). In the long run the first third is lower than the
  thirteenth's in every world (90.0 after 104.8; 76.6 after 82.3; 91.4 after 108.6) and the last third lower in two
  (130.2 after 140.9; 153.7 after 160.3) and higher in one (116.2 after 112.5). All of them lie inside what the
  eleventh's and the twelfth's long runs span with the thirteenth's (first thirds 77.8 to 104.8, 78.4 to 82.3 and
  91.4 to 108.6; last thirds 120.0 to 140.9, 111.5 to 118.0 and 149.1 to 162.5), except the living world's first
  third, which is just under. On six seeds each I read nothing into it.

**What stays as it was.** Finding in the living world is still clearly behind the kit's, as in every run since the
seventh (41, 42, 48, 43, 53 and 34 percent in the six runs before this one, 39 now), and the word there is "not
behind" only because health lost is clearly ahead. The row that is printed and not judged (growth in the size of
an ability) fails as in every run; the owner wants growth as more different abilities, which rows 5 and 7 measure.
And this is a model: a player's game is not in it.

Seeds 1701 to 1712 are used up. The next registered run starts at 1801.

### A look at safety in the changing world on the same seeds (2026-12-29; development, decides nothing)

The section above ended on a lead: in the changing world the plugin's health lost rose over three registered runs,
each on other seeds. Different seeds cannot tell a change in the plugin from a change of luck, so I ran the earlier
states on the same seeds. This is not a registered run. Its seeds were used before, nothing was fixed in writing
beforehand, and it decides no row. The changing world only, 24,000 turns, the plugin with its aids and without:

- the classes of the twelfth run (`5c96b34`, 36 acts) on the fourteenth's seeds, 1701 to 1712;
- the classes of the thirteenth run (`7089204`, 39 acts) on the same seeds;
- the classes of the fourteenth run (`0bfeed6`, 42 acts) on the twelfth's seeds, 1501 to 1512.

With the two registered runs themselves that makes the 36-act state and the 42-act state on both sets of seeds.
36 jobs, every one ended cleanly. The rows and what was read from them: `same-seeds-look/` beside the fourteenth
run's data.

| Health lost for each player in 1,000 turns, last third | seeds 1501 to 1512 | seeds 1701 to 1712 |
|---|---|---|
| with the aids, 36 acts | 78.7 ± 4.0 (the twelfth run) | 88.3 ± 3.1 |
| with the aids, 39 acts | | 82.7 ± 3.2 |
| with the aids, 42 acts | 87.4 ± 4.8 | 89.5 ± 3.2 (the fourteenth run) |
| unaided, 36 acts | 80.7 ± 2.4 (the twelfth run) | 82.2 ± 4.8 |
| unaided, 39 acts | | 82.3 ± 4.2 |
| unaided, 42 acts | 83.8 ± 2.9 | 92.8 ± 3.3 (the fourteenth run) |

**What it shows.**

- **Most of what the registered runs seemed to show with the aids was the seeds.** The twelfth run's own classes
  lose 88.3 on the fourteenth's seeds, where the fourteenth's lose 89.5: a difference of 1.2 ± 4.4. The 10.9 that
  stood between the two registered runs is almost all in the seeds (the same 36-act classes lose 9.7 ± 5.0 more on
  the one set of seeds than on the other).
- **Something small is left, and it is not only safety.** Seed by seed, the 42-act state less the 36-act state,
  both sets of seeds:

  | 42 acts less 36 acts, same seeds | with the aids (24 pairs) | unaided (24 pairs) | both (48 pairs) |
  |---|---|---|---|
  | health lost | +5.0 ± 4.0 | +6.9 ± 4.1 | +5.9 ± 2.9 (2.1 errors) |
  | trips led | +0.45 ± 0.36 | +0.66 ± 0.33 | +0.55 ± 0.24 (2.3 errors) |
  | worn items that do unasked something shown to help | -0.033 ± 0.029 | -0.033 ± 0.038 | -0.033 ± 0.024 |
  | deaths | +0.004 ± 0.007 | +0.011 ± 0.007 | +0.008 ± 0.005 |
  | ways of doing among 100 abilities that do | +0.6 ± 1.4 | -0.3 ± 1.3 | +0.2 ± 1.0 |

  All four single comparisons of health lost point the same way (+1.2, +8.7, +10.6, +3.1) and none is past twice its
  own error. Pooled, the state with six more acts keeps its players a little less safe (about 6 of 85) and leads
  them a little more often (about half a trip of 5), each at about two errors. I looked at six measures and chose
  the pooling after seeing the numbers, so two of them at two errors is a lead still, though a firmer one than
  before.
- **The 39-act state does not sit between the two.** On the fourteenth's seeds it loses 82.7 with the aids, less
  than either neighbour, and 82.3 without, the same as the 36-act state. If acts the test world cannot value simply
  thinned out the ones that keep a player safe, each batch of three should cost a little; this look does not show
  that step by step.

**What I make of it.** The plugin in the changing world is not sliding the way the three registered runs made it
look. There may be a small shift from safety toward finding between the 36-act and the 42-act state; it is at the
edge of what 48 pairs can show, it is one world, and the plugin is ahead of the kit in safety by 18 to 30 percent
in every reading here. Nothing is changed for it and nothing is tuned.

**What changes in how I measure.** A run set beside the last one on other seeds has now twice sent me after
something that was mostly luck (the living world's finding after the twelfth, this after the fourteenth). From the
next registered run on, the state before is run on the new seeds as well, in every world, with the aids and
without, and what is to be read from the pairs is fixed in writing before the run starts. That costs about a
quarter more machine time and tells a change in the plugin from a change of seeds.

### Round 20 adds three acts: two are not done in the test world and one is done for nothing (2026-12-29)

Round 20 adds `peal`, `rest` and `perch`, so the grammar has 45 acts and 53 starters. The fourteenth registered
run is made on the state before them (the classes of `0bfeed6`, as fixed above); what they do to the measures is
for a later run to say. Thirteen of the 45 acts earn something in the test world and thirty-two earn nothing.

- **Peal and rest are not done there at all** (`ModeledWorld.verb` answers nothing for them): no bell hangs there
  and nobody there goes without sleep, and where there is no bell to ring or no sleeplessness to take off the
  plugin does and spends nothing.
- **Perch is done there on a click and paid for,** as a camp and a bench are, by whoever stands on the ground, and
  earns nothing: sitting is no part of what the test world counts.
- All three are one at a time (`Verb.once`).

"Wayside Seat" is the second starting ability whose act is only ever done when asked for by a click and that is
given to any item that can ask (the camp's is the first). Like the camp's it is not drawn for a bow, a crossbow, a
trident, a spear or a shield.

### The fifteenth registered run: fixed before it starts (2026-12-29)

**Why another run.** The fourteenth measured `0bfeed6`. Since then round 20 is on `main`, and this run measures the
plugin with it:

- **Evolution has three more acts to draw from:** `peal`, `rest` and `perch`, 42 acts then and 45 now, and three
  more starting abilities, 50 then and 53 now. None of the three earns anything in the test world: thirteen of the
  45 acts earn something there, thirty-two nothing. Peal and rest are never done there and cost nothing. A seat is
  taken there on a click by whoever stands on the ground, and paid for (the section above).

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the fourteenth
run, and nothing changes after this section is committed. No development seeds were run on this state: what
follows is expected from the runs before and from what changed, not from a look at this code's numbers.

**Three runs on seeds nobody has used.** Each seed once for each state, nothing repeated, nothing tuned.

1. **The run as before,** on the classes of `e74b8e7` (the commit that put round 20 on `main`): 24,000 turns, seeds
   1801 to 1812, `changing-doing`, `living-doing` and `steady-doing`, all eight arms.
2. **The long run, for row 7,** on the same classes: 72,000 turns, seeds 1801 to 1806, the same three worlds, the
   plugin and random parents only. The same row in the short run is printed and decides nothing.
3. **The state before, on the same seeds,** which is new (the look after the fourteenth run says why): the classes
   of `0bfeed6`, 42 acts, 24,000 turns, seeds 1801 to 1812, the same three worlds, the plugin with its aids and
   without. It decides no row. It is there so that what differs between this run and the last can be told from
   what differs between their seeds.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to
fourteenth runs, word for word and by the same code. Without the aids everything is reported and the comparison
with the kit decides nothing, as before. The rows are judged on the twelve seeds together and on nothing else.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
45 acts, of which more than two in three earn nothing where this is measured. A failed row or a "behind" is
reported as it is. The plain reading of one would be that acts the test world cannot value crowd out the ones it
can; whether that is a fault of the plugin or of the test world's blindness would have to be said with the numbers,
and what to do about it would be put to the owner.

**What is read from the pairs, fixed here.** For each seed and world, the 45-act state less the 42-act state, in
the last third. The two arms of a seed (with the aids, without) share their world's weather and are not two
independent draws, so they are averaged first: twelve differences for each world, thirty-six in all, and the error
is taken from those.

- **Two measures are named: health lost and trips led.** The look after the fourteenth run left a lead that six
  more acts moved the plugin a little from safety toward finding in the changing world (health lost +5.9 ± 2.9,
  trips led +0.55 ± 0.24, 42 acts less 36). I will call a change in a measure **shown** if its difference over all
  thirty-six is past twice its error, and **shown in one world** only past three times that world's error, since
  that is six looks. Anything else is **not shown**.
- **What this can and cannot see.** If the lead were true and even, three acts would be worth about 3 of health
  lost and a quarter of a trip in one world. Twelve pairs in one world have an error of about 4 and 0.4, so one
  run cannot show a step of that size, and "not shown" here will not mean there is none. It can show one two or
  three times as large. The pairs are kept, and each later run adds its own step; I will give the sum of the steps
  with its error from the run after this one on.
- **Printed and deciding nothing:** the same differences for the share of worn items that do unasked something
  shown to help, deaths, ways of doing among 100 abilities that do, abilities in 100 trips, kinds of want served,
  lineages born and new working shapes, in each world, with the aids and without. How many of them lie past twice
  their error is set against what chance gives among that many.
- **The comparison with the fourteenth run on its own seeds** is still printed (nine measures, three worlds, with
  the aids and without), and from now on it is read only together with the pairs: a difference between the runs
  that the pairs do not show is called the seeds.

**One thing more, as in every run: finding in the living world with the aids** (0.69, 0.99 and 0.85 trips led in
the last three). I will call a fall shown if it is below the eleventh's 0.78 by more than twice the error of the
difference.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both its parts in every
world, with the aids and without. Row 7 passes in the long run in all three worlds. Against the kit with the aids:
in the changing world, finding between 5 and 25 percent behind, safety ahead by 15 to 30 percent, and the word
"not behind" or "ahead"; in the living world, finding between 30 and 55 percent behind, safety ahead by 22 to 38
percent, "not behind"; in the steady world finding between level and 30 percent ahead, safety ahead, and the word
"ahead" or "not behind". From the pairs: neither named measure shown, over all thirty-six or in any one world; the
sign of health lost above nought and of trips led above nought in the changing world, which is all the lead
predicts at this size and is a coin's toss if the lead is nothing. Ways of doing in the pairs: within twice its
error of no change in every world; a seat is one more thing done, which could raise it a little, and I do not
expect to see that. Finding in the living world: a fall not shown, trips led between 0.60 and 1.10. If any world
turns "behind", the likeliest is the living one, and it would take safety no longer clearly ahead while finding
stays behind.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1801, then 1807
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1801 to 1806
    # the state before: the same call at 24,000 turns with "SELECTION,UNAIDED" on the classes of 0bfeed6
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The fifteenth registered run (2026-12-29)

Made once, on the classes of `e74b8e7` (the commit that put round 20 on `main`), after the section above was
committed and pushed (`b635c59`). Nothing was tuned and nothing repeated. Data, the verdict as the code printed it
and what was read from the pairs: `docs/data/open-ended-evolution/registered-2026-12-29-fifteenth/`.

**The short run:** seeds 1801 to 1812, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 68.1 | 46.8 | 73.4 |
| 2. Lineages born / lost, last third | 28.8 / 27.2 | 8.1 / 7.5 | 44.3 / 42.2 |
| 3. Kinds of want served (random parents) | 32.6 (5.6) | 10.4 (1.5) | 42.2 (10.0) |
| 4. Trips led (random parents) | 5.39 (0.31) | 0.99 (0.06) | 9.60 (0.40) |
| 5. Ways of doing among 100 abilities that do | 38.4 | 32.8 | 33.6 |
| 6. Worn items that do unasked something shown to help (random) | 13.7% (2.6%) | 21.5% (2.0%) | 8.4% (3.2%) |
| 6. Health lost for each player in 1,000 turns (random) | 89.7 (105.7) | 78.0 (107.6) | 89.9 (104.4) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 74.5, 102.0, 113.1 | 61.6, 82.1, 96.0 | 74.1, 99.2, 117.8 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -0.84 ± 0.42 (-13% of 6.22) | -22.95 ± 3.41 (-20% of 112.68) | **ahead** (finding level, safety ahead) |
| living, with the aids | -0.39 ± 0.16 (-28% of 1.38) | -35.15 ± 4.47 (-31% of 113.17) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.37 ± 0.65 (+17% of 8.23) | -23.09 ± 2.08 (-20% of 112.95) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -1.64 ± 0.25 (-26%) | -18.72 ± 3.27 (-17%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.44 ± 0.13 (-32%) | -28.76 ± 5.13 (-25%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.88 ± 0.67 (+23%) | -25.71 ± 3.39 (-23%) | ahead (finding ahead, safety ahead) |

As in the fourteenth run, the word "ahead" in the changing world is the rule's and is no gain in finding: the
plugin found 13 percent less than the kit there, and at just under two errors (1.98) the rule reads that as level. Players of
the plugin died about half as often as the kit's (0.06 to 0.08 against 0.13 to 0.14 deaths for each player in
1,000 turns, last third, every world).

**The long run:** seeds 1801 to 1806, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 103.2, 132.8, 145.9 | 82.1, 108.8, 112.2 | 97.8, 144.0, 158.5 |
| random parents | 44.6, 38.9, 35.4 | 37.8, 34.8, 30.3 | 43.2, 47.9, 42.7 |
| for comparison, the fourteenth run's long run (other seeds, 42 acts) | 90.0, 114.3, 130.2 | 76.6, 110.3, 116.2 | 91.4, 138.1, 153.7 |

Ahead of random parents in the last third by 110.5 ± 2.1, 81.9 ± 14.0 and 115.9 ± 6.7. In the same long run, trips
led by thirds: changing 3.78, 6.22, 6.69 (the fourteenth's long run: 4.21, 5.02, 5.45); living 0.89, 1.51, 1.40
(0.67, 1.05, 0.90); steady 6.48, 13.31, 16.51 (7.71, 15.12, 17.18). Health lost by thirds: changing 93.8, 71.6,
67.1 (the fourteenth's long run: 97.2, 83.2, 73.5); living 91.5, 70.7, 64.9 (89.3, 61.5, 50.0); steady 97.5, 87.4,
80.6 (95.8, 80.8, 67.8), against 104 to 108 under random parents throughout. In the last third that is 6.4 ± 5.2
less health lost than in the fourteenth's long run in the changing world and 14.9 ± 11.5 and 12.8 ± 6.0 more in the
other two: other seeds and six of them, so it decides nothing, and I set it down because two of the three point the
way the pairs below do.

**The state before, on the same seeds:** the classes of `0bfeed6` (42 acts), seeds 1801 to 1812, 24,000 turns,
three worlds, the plugin with its aids and without: 36 jobs, every one ended cleanly. Its rows are in
`the-state-before/` beside the data; what follows is `the-pairs.txt` there, read as fixed above.

| The 45-act state less the 42-act state, same seeds, last third, the two arms of a seed averaged first | changing (12) | living (12) | steady (12) | all three (36) |
|---|---|---|---|---|
| health lost (the state before: 88.7, 75.7, 84.5) | +3.2 ± 2.6 | +5.6 ± 4.8 | +4.0 ± 3.2 | **+4.2 ± 2.0 (2.1 errors): shown** |
| trips led (the state before: 4.47, 0.78, 10.64) | +0.52 ± 0.38 | +0.18 ± 0.13 | -0.79 ± 0.63 | -0.03 ± 0.26: not shown |

**One of the two named measures is shown, and I had expected neither.** Over all thirty-six differences the plugin
with three more acts lost 4.2 more health for each player in 1,000 turns than the plugin before them, about one
part in twenty, and that is past the line I drew beforehand, by very little: 4.25 where the line lies at 4.09 (2.08
errors where two were asked). It is shown in no one world (1.2, 1.2 and 1.3 errors where three were asked). The
other named measure, trips led, is not shown: two worlds up, one down, nothing over all.

**How much weight that bears.** The rule was fixed before the numbers and I report by it. What I looked at after
the numbers, and what speaks for and against, labelled as that:

- All three worlds point the same way, and 23 of the 36 differences are above nought. Neither is strong: 23 of 36
  is within what a coin gives, and arm by arm the worlds are uneven (+0.7 with the aids and +5.6 without in the
  changing world, +6.9 and +4.3 in the living one, +7.5 and +0.5 in the steady one).
- The thirty-six are twelve seeds in three worlds. Taken as twelve seeds, the three worlds of a seed averaged, the
  same difference is +4.2 ± 2.2, 1.9 errors, and 7 of the 12 lost more. The rule I fixed counts thirty-six, so the
  word stays "shown"; by this other count it would not be.
- Two measures were each held to the two-error line. One of two passing by chance alone happens about one time in
  eleven, not one in twenty-two.
- This is one step. The only other step of three acts measured on the same seeds, 36 acts to 39 in the look after
  the fourteenth run (the changing world only), showed none: 88.3 to 82.7 with the aids, 82.2 to 82.3 without.
- The lead that look left was about the changing world. There this run gives +3.2 ± 2.6, which by the rule is not
  shown. What is shown is something wider and fainter than the lead: a little more health lost over the three
  worlds together.

So what the run shows is this and no more: **on these seeds the plugin with `peal`, `rest` and `perch` kept its
players a little less safe than the plugin without them, by a rule fixed beforehand and only just.** It does not
show that every batch of acts costs safety. None of the three earns anything where this is measured, and
thirty-two of the 45 acts are now like that, which is why the question is worth carrying into the next run.

**Printed and deciding nothing** (seven measures, three worlds, with the aids and without, 42 differences): two lie
past twice their error, and chance gives about that many (1.9). One is the share of worn items that do unasked
something shown to help, in the steady world with the aids: 17.8 to 8.4 percent (-9.4 ± 3.0 points). In the other
five cells it went 13.4 to 13.7 and 31.1 to 21.5 with the aids, and 9.8 to 8.7, 19.9 to 21.1 and 12.5 to 11.6
without. The other is ways of doing in the steady world without the aids (-3.8 ± 1.7, 31.3 after 35.1). A link I
made after the numbers, which decides nothing: fewer worn items with a proven deed on them is how health lost would
rise, and seed by seed the two changes do go together (over the 72 differences of one arm in one world, where the
share fell health lost rose, a correlation of -0.8). Against reading the share as part of what is shown: pooled as
the named measures are it is -3.2 ± 2.1 points, 1.6 errors, and the cell where health lost rose most clearly (the
changing world without the aids, +5.6 ± 2.8) is one where the share hardly moved.

**Finding in the living world with the aids.** A fall is **not shown.** Trips led are 0.99 ± 0.12 against the
eleventh's 0.78; the twelve seeds lie between 0.40 and 1.80 and their middle is 0.90. Without the aids 0.94; in the
long run's last third 1.40.

**Against what I expected.** Rows 1 to 6 as expected, row 7 in the long run as expected. Against the kit with the
aids: changing 13 percent behind in finding (I said 5 to 25) and 20 percent ahead in safety (15 to 30), the word
"ahead" (I said "not behind" or "ahead"); living 28 percent behind (I said 30 to 55, so just outside, on the better
side) and 31 percent ahead (22 to 38), "not behind"; steady 17 percent ahead (level to 30), safety ahead, "ahead".
From the pairs I was **wrong in the one thing that mattered:** I wrote that neither named measure would be shown,
and health lost is. The signs I named came as written (health lost and trips led both above nought in the changing
world), which I had called a coin's toss. Ways of doing in the pairs: I wrote "within twice its error of no change
in every world", and the plan prints that measure arm by arm, where **one of the six cells is past it** (the steady
world unaided, above), so that expectation missed in one cell. With the two arms averaged, a form I chose after the
numbers, all three worlds are within it (-1.9 ± 1.3, +0.2 ± 1.5, -2.5 ± 1.4). A seat did not raise it; if anything
it went the other way. Finding in the living world: a fall not shown and 0.99 where I said 0.60 to 1.10.

**What the run was asked.** By the criteria fixed beforehand: what the earlier runs showed holds for the plugin
with 45 acts, of which more than two in three earn nothing where this is measured. Every row passes with the aids
and without, row 7 passes in the long run, and with its aids the plugin is behind the kit in no world.

**What the shown change means, and what it does not.**

- **How large.** 4.2 of about 83, for three acts. The plugin with its aids is still 20 to 31 percent ahead of the
  kit in safety (23 to 35 of health lost), row 6 passes in both its parts everywhere, and within the long run
  health lost goes on falling from third to third in every world.
- **What it would come to, if it went on.** Taken at its face, a step of 4.2 against a lead of 23 to 35 is five to
  eight more batches before the lead in safety over the kit is gone, and about six before the word in the living
  world, where finding is behind, turns to "behind". With one error either way on the step that is anything from
  about four batches to sixteen, and nothing here says the steps are alike: the one before this one that was
  measured showed none. It is a sum from one step. From the next run on the steps are added up with their error,
  as fixed above.
- **Two guesses at why, neither shown by this run.** One is the measuring: the test world values thirteen acts,
  and several of the others do keep a player safe in the game without the model knowing it (sleeplessness taken
  off keeps phantoms away, a camp shortens the walk back after a death, fires put out do not burn), so that in the
  model an act it cannot value is only something drawn in place of one it can. The other would hold on a server
  too: an item holds few abilities, and every act added makes each of the others a little rarer at birth, so that
  selection has to find the useful ones among more. Nothing in the data says how much of the step is which, or
  that either is the cause.
- **What I do about it.** Nothing in selection is changed for it: that would be tuning the engine to a measure.
  Round 21 was written before this was read and adds three more acts; the sixteenth run measures its step on new
  seeds and gives the sum. Before that I will look at whether the test world can be given what acts that are there
  already really do about harm in the game, as round 15 did for a glide, a bounce and a lighter body: only what the
  game does, fixed in writing before it is used, and measured as a change to the measuring and not as a gain. The
  owner is told of the finding as it stands.

**Set beside the fourteenth run,** which decides nothing because the seeds differ
(`compared-with-the-fourteenth.txt` beside the data; nine measures, three worlds, with the aids and without, last
third), and read together with the pairs as fixed above:

- **Past twice their error among the plugin's 54 comparisons: three,** where chance gives two or three. Ways of
  doing without the aids are lower in the changing world (33.6 after 37.9, -4.3 ± 2.1) and in the steady one (31.3
  after 36.4, -5.0 ± 1.9), and lineages born without the aids are higher in the living world (9.7 after 6.7,
  +3.0 ± 1.2). By the words fixed above, what the pairs do not show is called the seeds, and the pairs show one of
  the three: ways of doing without the aids in the steady world (-3.8 ± 1.7, 2.2 errors). The same in the changing
  world (-3.3 ± 1.7, 1.9 errors) and the lineages (+2.0 ± 1.5) are the seeds by that rule, though the first leans
  the same way. With the aids the pairs give -0.5, +1.9 and -1.3 for ways of doing, nothing. The one cell is a
  lead and no more: it decides nothing, the pairs' own count is what chance gives, and row 5 passes. One guess at
  a cause is that a seat is taken on a click by anybody who stands on the ground, so that many abilities come to
  do the same one thing.
- **What the runs side by side could not have told.** Health lost with the aids is 89.7 after 89.5 in the changing
  world, 78.0 after 76.6 in the living one and 89.9 after 86.1 in the steady one (+0.2, +1.5 and +3.7, each with an
  error of 3 to 6). A step of four cannot be told from none in a table like that. The 42-act state itself lost
  2.6 ± 2.6 less on these seeds than on the last run's (both arms, three worlds), which is not shown either and is
  about the size of the step. That is what the pairs were added for.
- **The two cells every run since the seventh has watched.** Finding against the kit in the changing world: 12
  percent behind then, 13 now. In the living world: 39 percent behind then, 28 now. The kit did what it did before
  in all three worlds (6.22 after 6.29 trips led, 1.38 after 1.39, 8.23 after 8.29).
- **New working shapes** in the last third of the short run are what they were with the aids (113.1 after 111.3;
  96.0 after 90.3; 117.8 after 115.6). In the long run the first third is higher than the fourteenth's in every
  world and the last third higher in two; on six seeds each I read nothing into it.

**What stays as it was.** Finding in the living world is still clearly behind the kit's, as in every run since the
seventh (41, 42, 48, 43, 53, 34 and 39 percent in the seven runs before this one, 28 now), and the word there is
"not behind" only because health lost is clearly ahead. The row that is printed and not judged (growth in the size
of an ability) fails as in every run; the owner wants growth as more different abilities, which rows 5 and 7
measure. And this is a model: a player's game is not in it.

Seeds 1801 to 1812 are used up. The next registered run starts at 1901.

### Round 21 adds three acts: one is not done in the test world and two are done for nothing (2026-12-29)

Round 21 adds `keep`, `stash` and `trail`, so the grammar has 48 acts and 56 starters. It was written before the
fifteenth run was read. The fifteenth run is made on the state before them (the classes of `e74b8e7`); what they do
to the measures is for the sixteenth to say, which will have the 45-act state beside it on the same seeds.
Thirteen of the 48 acts earn something in the test world and thirty-five earn nothing.

- **Keep is not done there at all** (`ModeledWorld.verb` answers nothing for it): nothing there is young, and where
  no young creature is met the plugin does and spends nothing.
- **Stash is done there on a click and paid for,** as a bench, a camp and a seat are, and earns nothing: what lies
  in an ender chest is no part of what the test world counts.
- **Trail is done there and paid for,** not again while a marked way lasts, ended by a death as the plugin ends
  it, and earns nothing: nobody there has to find the way back.
- All three are one at a time (`Verb.once`), and a worn item may keep a trail up.

"Deep Pockets" is the third starting ability whose act is only ever done when asked for by a click and that is
given to any item that can ask. "Springkeeper" is drawn for tools and "Ariadne's Thread" for boots.

Given what the fifteenth run showed, this is three more acts of the kind whose step is being measured: I expect
nothing of them in the test world but that step.

### Round 23 adds three acts: none is done in the test world (2026-12-29)

Round 23 adds `court`, `skiff` and `pose`, so the grammar has 51 acts and 59 starters. It was written while the
sixteenth run was under way; that run is made on the state before them (the classes of `8000715`). What they do to
the measures is for the seventeenth to say, which will have the 48-act state beside it on the same seeds. Thirteen
of the 51 acts earn something in the test world and thirty-eight earn nothing.

- **None of the three is done there** (`ModeledWorld.verb` answers nothing for them): there is no animal to breed,
  no water and no armor stand, and where there is none the plugin does and spends nothing.
- All three are one at a time (`Verb.once`), and no worn item keeps one up.

"Matchmaker" is drawn for tools. "Nutshell" and "Living Statues" are given to any item that can ask, and the act of
"Living Statues" is only ever done when asked for by a click.

As with the acts of rounds 17 to 21, I expect nothing of them in the test world but what it costs to have more acts
to draw from that do nothing there.

### The test world is checked against the plugin act by act: fixed before it is changed (2026-12-29)

The fifteenth run's record said what comes next: before another registered run, look at whether the test world can
be given what the acts that are there already really do in the game. One reader went through all 48 acts, the
plugin's code beside the test world's (`ModeledWorld.verb`), and I then read each of its claims myself in the
plugin and in the server's own code (26.2, by `javap`). The test world turns out to be wrong in both directions,
and in a third way that is neither: **it does, and charges for, acts the plugin would refuse.** This section fixes
what is changed before any of it is measured. Nothing in the plugin changes, and no measure, row or rule. (Two things
in the plugin did, and some rules below were wrong: see the next section.)

**A. Not done, and so not paid for or counted, where the plugin refuses.**

1. *What lasts is not done again while it lasts.* The plugin refuses a lantern while one is lit, and likewise a sky
   of one's own, a hush, a tint, a longer reach, a view from further back, a window (each one to a holder); a slide,
   a stride or a weight on a body that has one; a bar for a creature whose bar is shown; a tether on a creature
   that is tied; a hold on what is held; a ride while riding, a carry while carrying, a seat while seated, a ride
   on a shot while on one. The test world had this only for a hold and a weight on the holder, a view, a spring, a
   dot and a trail. A following of a creature or a shot is refused while the holder looks from elsewhere, as a view is
   (`Stage.mayView`); until now it was done for nothing whenever asked. An effect given to a creature is not given
   again unless it would last longer, the game's own rule, which the test world had for the holder only.
2. *Whoever sits on something.* A holder who rides, sits or is on their shot is in a vehicle, and the plugin then
   refuses to throw them, take them elsewhere, swap them, take them back, hang them in the air, let them look from
   elsewhere, put them on a shot or on another mount. A creature on the holder's shoulders is in a vehicle too:
   it is not thrown, swapped, held, tied, ridden or lifted again.
3. *Taking after a creature (`mimic`)* is done only where the kind has something to lend (`Mimic.LENDS`: of the
   test world's eight kinds of foe a spider, a drowned and a slime) and the effect would be given at all. Until now
   it was done for nothing on anything alive.
4. *A higher step (`stride`)* is never put on what hunts players (`Stride.refused`).
5. *A carry* takes nothing wider than a block or taller than two (`Bonds.liftable`): not a spider (1.4 wide) or an
   enderman.
6. *A ride on a shot (`hitch`)* is refused once the shot has landed (`Stage.mayHitch`). Where it is done, the holder
   is set down where the shot comes to rest, which the test world now does for a shot that misses.
7. *A throw of the holder (`push`)* is refused while they glide.
8. *The way back (`recall`)* goes to where the holder stood so many seconds ago, and is refused when that is within
   a block of where they stand or was not remembered; a way back taken empties the memory
   (`Bonds.stood`, `Bonds.recall`). The test world gave it to anyone at any time and left them where they were. It
   now remembers a place a turn (the plugin: a place a second, sixteen of them) and takes the holder back there.
9. *A window* opens only where a wall lies on the line (`Bonds.walled`). In a level field that is the ground
   behind the thing looked at: always for the wide one, and for the narrow one when the line from the eyes through
   the middle of the thing goes under the ground within its depth (the thing nearer than about 2.2 times the
   depth). Before a holder who looks level across the field there is no wall, so that one is not done.
10. *A likeness (`lure`)* is not left further than 48 blocks away, and a new one takes the old one's place even when
    it lasts shorter (`Bonds.lure`); the test world kept the longer of the two.

**B. Credit the game does not give, taken away.** These are my own errors, from rounds 6 and 7 ("a creature that
goes for a likeness, is tied or is carried is kept busy as a held one is"; "while the holder hangs or floats in the
air"). For a likeness that sentence is right (`Bonds.drawnTo`). For the others it is not:

1. *A tied creature* is only drawn back when it strays beyond the rope's length; nothing else about it changes
   (`Bonds`, the tether's tick). One that is at its holder strikes as before. The test world counted it out of the
   fight for as long as the rope lasted.
2. *A carried creature* is a passenger and nothing more. A zombie on the shoulders sits 1.1 blocks up (the
   player's seat at 1.8, the zombie's riding offset 0.7: `EntityTypes`), so its reach, which is measured from its
   own height (`Mob.getAttackBoundingBox`), still covers its carrier; a skeleton and a witch need no reach and a
   creeper only nearness. The plugin sets the creature down at the first hurt (`Bonds.hurt`). The test world
   counted it out of the fight for up to a minute. Not settled from the code: a slime, which I count like the
   others.
3. *A holder hung in the air (`hold` on the holder)* hangs where they are (`Stage.hover`: flight at no speed),
   which is the ground or at most a jump's height, within a creature's reach either way. The test world counted
   them out of reach, and let them go on walking and jumping. Now they are struck and strike as on the ground, and
   for as long as they hang they go nowhere, jump nowhere and have no hard landing.
4. *A holder who floats (`give` levitation)* rises at the game's pace (`LivingEntity.travel`: 0.045 blocks a tick
   once under way), so a creature two blocks tall reaches them for the first 47 ticks, and they it. When the
   floating ends they come down from as high as it took them, and the game takes the whole blocks over three: a
   float of ten seconds ends in a landing of 8.9 blocks and five points, one of thirty seconds kills. The test
   world counted them out of reach from the first tick and never brought them down. The landing is spared by
   whatever spares any landing; a glide begun while floating brings the holder to the ground unhurt and the float
   starts again from there. While afloat nobody jumps or has another hard landing. A creature made to float is in
   reach for its first 47 ticks likewise.
5. *A hold on one creature* does not keep the next one busy: the test world carried the time over to the next
   fight.

**C. What the game gives and the test world did not.**

1. *Looking from elsewhere (`view`, `follow`)* makes the holder a spectator for as long as it lasts and thirty
   ticks more (`Stage.look`), and a spectator is nobody's enemy (`LivingEntity.canBeSeenByAnyone`); the likeness
   that stands in for them is no player and is not hunted. So for that long nothing strikes them, they strike
   nothing, go nowhere, and nothing else happens to them; the creature is still there afterwards. The test world
   counted a view as nothing in a fight and a following as nothing at all.
2. *A higher jump (from a slime, a rabbit, a frog or a goat by `mimic`)* is in the game one more block of safe fall
   (`MobEffects`: the effect adds one to `safe_fall_distance`), so a landing takes one point less.

**Not changed, and known to be wrong or missing.** A foe is one creature that strikes from near, whatever its
name: a skeleton's arrows and a witch's potions reach a holder the test world calls out of reach, so every "out of
reach" that is left still flatters the plugin a little. A creature that was thrown up or floated is not hurt by its own fall. Players of the test
world never cut a view short by sneaking. Nothing here burns, drowns, is dark, raids or gets lost, so the acts
about those still earn nothing (`douse`, `rest`, `hush`, `lantern`, `sky`, `peal`, `trail` and what a creature of
the water lends). A change of size still changes nothing.

**How it is checked.** Each rule above gets a check in `OpenEndedEvolutionTest` that fails when the rule is undone.
One independent reviewer reads the change against the plugin's code before it is committed, and what it finds is
listed here. A rule above is changed after this commit only where a review or my own reading shows it disagrees
with the plugin or the game, never because of a number, and each such change is listed.

**How it is measured, fixed now.** As a change to the measuring and not as a gain or a loss of the plugin's: the
same state of the plugin (48 acts, `main` at `8658b66`) in the test world as it was and as it is after this, on
development seeds 221 to 226 (used up long ago; nothing registered), 24,000 turns, the changing, the living and the
steady world, last third, three arms: the plugin with its aids, the plugin without, and the hand-made kit. Read:
trips led, health lost and deaths, for each arm before and after with the difference seed by seed and its error,
and the plugin against the kit before and after. The kit's numbers must be the same to the last digit both ways, as
in round 15: its items only tell, and none of them acts. I expect the plugin's health lost to go up, and with it
what it loses against the kit, since four of the eight deeds that "helped" most often in the fifteenth run were a
tie, a carry, a hold on the holder and a slide that changes nothing; by how much I do not know, and what a view
now spares goes the other way. Nothing is required of the result and nothing is tuned by it. Every registered run so far was made with these faults and stands as what that test world
gave; what they say about safety against the kit is weaker than it read, in a direction I cannot give until this
is measured.

The sixteenth registered run is made with this in the test world, with the 45-act state on the same seeds in the
same test world, and says so where it is fixed beforehand. A step from 45 acts to 48 measured there is not
comparable with the steps measured in the old test world, and the sum of the steps will say so.

### The test world corrected: what the reviews changed, and how it was checked (2026-12-29)

The change was made as fixed above (plan pushed as `22e0797`), and read by two fresh readers one after the other, the
second on the state after the first one's findings, and by a third on what was changed after the second. Each finding
was read in the plugin's and the game's code by me before anything followed from it. Nothing was measured before all
of this was in.

**Rules of the plan that were wrong or said too little**, each because the plugin or the game says otherwise:

- *A likeness (A10)* draws only what is within sixteen blocks of it (`Bonds.draw`); until now, and in the plan, one put
  anywhere within 48 blocks drew the creature. What it drew stays after it, but one the holder strikes turns on them
  as the game has it, until the likeness draws it again from as near (but for a slime, which goes for no one because
  of a blow).
- *A window (A9)*: the line goes through the middle of the thing, half a block up for a block and half its height for a
  creature, not through its foot; the wide one is a block wider and does not always find ground; it closes for a tick
  a block after its time; and behind a shot leaving the bow there is no wall.
- *A slime (A5)* that is big enough to hurt is wider than a block and is not carried.
- *A sneak* ends a carrying, a ride and a seat, which the plan left out.
- *A following of a shot (C1)* is over thirty ticks after the shot has come to rest, not when its time is up.
- *A float (B4)*: reach is not the same both ways: a creature reaches as high as it stands, a blade three blocks from the
  eyes. Whoever hangs in the air, looks from elsewhere, or sits on something is not lifted meanwhile; whoever is
  taken to the ground floats from there; one made to float again in mid-fall goes on from where they have fallen to,
  and one who was down already owes that landing.
- *A hang (B3)*: whoever stands on the ground is not hung there at all, in the game (it ends a flight on the ground) and
  since this round in the plugin, which refuses it. It takes a jump or a float, and one begun high up in a float keeps
  its holder that high, out of reach, also when the float has run out. It is over when its holder is taken elsewhere.
- *Riding the creature one fights* was not in the plan. The game lets no blow and no shot strike what sits in the same
  saddle, and a rider sits above what most of these creatures reach (a zombie's seat is at 2.01 blocks, its own
  height 1.95); a spider, an enderman and a slime reach theirs. So a ride takes both out of the fight while it lasts,
  or, on those three, only the rider's blows.
- *A throw toward a thing* goes as many blocks as its dial says, up to the thing. Until now it always ended there.
- *One rope to a holder*: a second creature takes the first one's place.
- *A spectator's items do nothing* also within one occasion: once one of them has begun a view, the rest say nothing.
- Whoever sits on something jumps nowhere and has no hard landing.

**The plugin was changed after all, in two places.** The plan said nothing in it would be. Reading the acts against
the game showed two that were paid for at a moment at which they do nothing: a ride on a shot asked for as the shot
lands, and a hang in the air asked for on the ground. The second was no rarity: in the seventh run's records a hang
at a sneak is among the things done most often, in one run 18 percent of all that was done; the test world paid for it
with safety the game does not give. Both are now refused and cost nothing (R22-1 and R22-2 in the kit's README,
each failing on the build before its fix). Neither changes what is measured below, which uses the test world's own
model of the acts; a line that only ever hangs its holder at a sneak will now earn nothing there, as on a server.

**Known to be wrong or missing, besides what the plan lists.** A swap with a creature that floats takes the holder to
the ground here and to the creature's height in the game. A holder whose float has run out comes down at their next
turn, not over the second and more the fall takes. In the game a hang begun as a blast or another player's blow hurts
its holder on the ground may until now have caught them on the way up; the plugin gives that up with its refusal, and
this world has neither blasts nor blows between players.

**How it is checked.** Seven tests in `OpenEndedEvolutionTest`. Every rule was then undone in a copy, one at a time, and
the seven run against it: all 162 fail. After the second reader's findings, thirteen rules had no check that noticed.
Writing those checks showed two mistakes of mine that neither reader had seen: in what a creature's end does for
whoever rode it, and in the sums of a float begun in mid-fall (nearly half a block too high for one who had hung
there), where an older check had allowed a whole block either way. The third reader then found that several times of
being kept still, one after or over another, were folded into one and got in each other's way in four different ways;
each is now kept on its own.

### The test world before and after: what was measured (2026-12-29)

As fixed above: the 48-act state in the test world as it was (`8658b66`) and as corrected (`bf70a0f`, committed before
any of these numbers was seen), seeds 221 to 226, 24,000 turns, last third, for each player in 1,000 turns. The
difference is seed by seed, with its standard error. All 36 jobs ended cleanly, and the kit's rows are the same to
the last digit. Data: `docs/data/open-ended-evolution/development-2026-12-29-test-world/`.

| World, arm | Trips led | Difference | Health lost | Difference |
|---|---|---|---|---|
| changing, with the aids | 4.98, then 4.04 | -0.93 ± 0.54 | 84.8, then 78.6 | -6.2 ± 8.0 |
| changing, without | 5.09, then 3.51 | **-1.59 ± 0.40** | 92.4, then 86.4 | -6.0 ± 4.6 |
| living, with the aids | 1.09, then 0.90 | -0.19 ± 0.21 | 74.9, then 70.9 | -4.1 ± 6.8 |
| living, without | 1.27, then 0.69 | **-0.58 ± 0.19** | 77.6, then 81.7 | +4.2 ± 5.9 |
| steady, with the aids | 8.00, then 8.63 | +0.63 ± 0.77 | 92.3, then 79.4 | **-12.9 ± 6.3** |
| steady, without | 9.51, then 8.59 | -0.92 ± 0.94 | 89.6, then 87.1 | -2.4 ± 7.1 |

Bold: more than twice its error (the last only just). Deaths moved nowhere by twice their error. Against the
hand-made kit:

| World, arm | Trips led, before | after | Health lost, before | after |
|---|---|---|---|---|
| changing, with the aids | -7% (-1.7) | **-24%** (-2.5) | **-25%** (-4.0) | **-30%** (-12.6) |
| changing, without | -5% (-1.3) | **-34%** (-3.7) | **-18%** (-3.7) | **-23%** (-6.2) |
| living, with the aids | **-33%** (-2.8) | **-45%** (-3.6) | **-34%** (-5.9) | **-37%** (-6.3) |
| living, without | **-22%** (-2.4) | **-58%** (-4.9) | **-31%** (-6.9) | **-28%** (-4.3) |
| steady, with the aids | -9% (-1.1) | -2% (-0.2) | **-18%** (-8.7) | **-29%** (-6.2) |
| steady, without | +8% (+0.7) | -3% (-0.5) | **-20%** (-6.9) | **-22%** (-5.3) |

In brackets the difference in its own errors; less health lost than the kit is better.

**What it says.**

- **I expected the plugin's lead in safety to shrink. That was not seen.** Taking away what a tie, a carry, a hang and
  an early float earned did not make its holders lose more health in any row by twice the error, though errors of
  five to eight points in some eighty leave room for a loss of a tenth. Lines that evolve without that credit come
  to other things that spare their holders (likenesses, throws, views, blinks).
- **What it lost is finding**, clearly in two rows of six, both without the aids, and it moves the plugin further
  behind the kit at finding in the changing and the living world. That was not expected either. Part of it has a
  known cause: whoever looks from elsewhere goes nowhere meanwhile, as in the game, where the old test world let
  them walk on. Counted in a copy that changes nothing else (its rows are identical), holders spent between 1 and
  20 percent of the last third's turns that way, 7 percent on average. That does not account for all of it: in the
  living world without the aids views take under 3 percent of the turns and trips fell by 46 percent. A throw
  toward a wanted thing no longer always ends at it, which may take trips too. **How much each rule costs was not
  measured,** and six seeds are few.
- By the rule against the kit (both finding and safety count) no world is "behind" after the change: behind at
  finding and ahead in safety is "not behind" in the changing and the living world, and the steady one is ahead. On
  six development seeds that is a look and no verdict.
- The registered runs before this stand as what the old test world gave. For safety against the kit this look gives
  no ground to doubt them. For finding it does: they probably read better than this test world would have shown.

**What follows.** Nothing is tuned by it. The sixteenth registered run uses this test world and is fixed in writing
first. A view that begins unasked costs its holder their walk in the game as here; players can end one by sneaking,
which nobody in this test world does, so in that respect the cost here is more than a player's.

### The sixteenth registered run: fixed before it starts (2026-12-29)

**Why another run.** The fifteenth measured `e74b8e7`. Since then two things have changed:

- **Evolution has three more acts to draw from:** `keep`, `stash` and `trail`, 45 acts then and 48 now, and three
  more starting abilities, 53 then and 56 now. None of them earns anything in the test world: keep is never done
  there, stash and trail are done and paid for.
- **The test world was corrected against the plugin and the game** (the three sections above). So this run is not
  comparable with the ones before it: what differs between them is the plugin, the seeds and the measuring at once.
  Its rows and its comparison with the kit are the first a plugin state gets in the corrected world.

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the fifteenth
run, and nothing changes after this section is committed. Six development seeds were run on this state in this
test world (the section above), so what I expect below is not blind to them; the seeds here are ones nobody has used.

**Three runs.** Each seed once for each state, nothing repeated, nothing tuned.

1. **The run as before,** on the classes of `8000715` (the commit that put round 22 on `main`): 24,000 turns, seeds
   1901 to 1912, `changing-doing`, `living-doing` and `steady-doing`, all eight arms.
2. **The long run, for row 7,** on the same classes: 72,000 turns, seeds 1901 to 1906, the same three worlds, the
   plugin and random parents only. The same row in the short run is printed and decides nothing.
3. **The state before, on the same seeds and in the same corrected test world:** the plugin code of `e74b8e7`, 45
   acts, with the test code of `8000715`; 24,000 turns, seeds 1901 to 1912, the same three worlds, the plugin with
   its aids and without. One line is added to that plugin code so that the test world can read what a creature
   lends (`Verbs.lends`), which changes nothing it does. It decides no row.

Both sets of classes were started once beforehand, for 3,000 turns on the development seed 221, to see that they run and
that the older one lacks the three newest acts. Nothing else was read from that.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to
fifteenth runs, word for word and by the same code. Without the aids everything is reported and the comparison
with the kit decides nothing, as before. The rows are judged on the twelve seeds together and on nothing else.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
48 acts, also where the test world no longer gives credit the game does not. A failed row or a "behind" is
reported as it is, and would mean that some of what the earlier runs showed rested on that credit. What to do about
one would be put to the owner.

**What is read from the pairs, fixed here.** As in the fifteenth run: for each seed and world the 48-act state less
the 45-act state in the last third, the two arms of a seed averaged first, twelve differences for each world and
thirty-six in all.

- **Two measures are named: health lost and trips led.** A change is **shown** if its difference over all thirty-six
  is past twice its error, and **shown in one world** only past three times that world's error. Anything else is
  **not shown**. The same difference with the three worlds of a seed averaged (twelve in all) is printed beside it,
  since the fifteenth run's step passed by one count and not by the other; the thirty-six decide.
- **The fifteenth run found three acts of the same kind (they earn nothing here) to cost 4.2 ± 2.0 of health lost.** If
  each such batch cost that, this step would show it about half the time. If it is not shown here either way, that
  settles nothing by itself.
- **The sum of the steps,** which the fifteenth run's plan promised from this run on, is given with its error, and with this
  said beside it: the step from 42 acts to 45 was measured in the old test world and the one from 45 to 48 in the
  corrected one, so the sum adds two things measured with different rules. It decides nothing.
- **Printed and deciding nothing:** the same differences for the seven other measures of the fifteenth run, and how
  many lie past twice their error against what chance gives among that many.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both its parts in every
world, with the aids and without; the likeliest to fail is its share of worn items in a world without the aids. Row
7 passes in the long run in all three worlds. Against the kit with the aids: in the changing world finding between
10 and 35 percent behind, safety ahead by 18 to 35 percent, and the word "not behind"; in the living world finding
between 35 and 60 percent behind, safety ahead by 25 to 42 percent, "not behind"; in the steady world finding between
20 percent behind and 20 ahead, safety ahead by 15 to 32 percent, "ahead" or "not behind". From the pairs: neither
named measure shown, with health lost a little above nought. If any world turns "behind", the likeliest is the
living one.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=1901, then 1907
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 1901 to 1906
    # the state before: the same call at 24,000 turns with "SELECTION,UNAIDED" on the plugin code of e74b8e7 with this test code
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The sixteenth registered run (2026-12-29)

Made once, on the classes of `8000715` (the commit that put round 22 on `main`), after the section above was
committed and pushed (`e1de5ae`). Nothing was tuned and nothing repeated. Data, the verdict as the code printed it
and what was read from the pairs: `docs/data/open-ended-evolution/registered-2026-12-29-sixteenth/`.

This is the first registered run in the corrected test world. Its figures are not to be set beside those of the
runs before it, not even roughly: the plugin, the seeds and the measuring all differ.

**The short run:** seeds 1901 to 1912, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**Rows 1 to 6 passed in all three worlds, with the aids and without.** Row 7 is printed from this short run and
passed everywhere too; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 66.0 | 43.2 | 74.0 |
| 2. Lineages born / lost, last third | 28.8 / 27.7 | 6.5 / 6.5 | 40.3 / 38.8 |
| 3. Kinds of want served (random parents) | 31.2 (8.9) | 9.1 (1.4) | 36.4 (11.8) |
| 4. Trips led (random parents) | 5.11 (0.32) | 0.65 (0.08) | 8.57 (0.46) |
| 5. Ways of doing among 100 abilities that do | 31.9 | 26.0 | 33.1 |
| 6. Worn items that do unasked something shown to help (random) | 21.4% (2.2%) | 27.1% (3.0%) | 17.9% (2.5%) |
| 6. Health lost for each player in 1,000 turns (random) | 79.1 (106.5) | 81.6 (106.4) | 83.2 (105.3) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 66.5, 87.3, 99.3 | 48.4, 65.7, 70.9 | 64.0, 88.2, 107.2 |

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -0.83 ± 0.50 (-14% of 5.94) | -34.79 ± 2.67 (-31% of 113.92) | **ahead** (finding level, safety ahead) |
| living, with the aids | -0.81 ± 0.15 (-55% of 1.45) | -30.56 ± 5.58 (-27% of 112.14) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +0.44 ± 0.46 (+5% of 8.12) | -29.56 ± 3.81 (-26% of 112.74) | **ahead** (finding level, safety ahead) |
| changing, unaided (decides nothing) | -1.15 ± 0.42 (-19%) | -32.13 ± 3.12 (-28%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.69 ± 0.13 (-48%) | -25.78 ± 2.44 (-23%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +1.21 ± 0.33 (+15%) | -30.40 ± 2.48 (-27%) | ahead (finding ahead, safety ahead) |

The word "ahead" is the rule's, twice for safety alone. In the changing world the plugin found 14 percent less than
the kit, 1.7 errors, which the rule reads as level; in the steady one it found as much. **In the living world it
finds less than half of what the kit finds,** and what keeps it from "behind" there is that its players lose a
quarter less health. Players of the plugin died about half as often as the kit's (0.07 to 0.08 against 0.13 to 0.14
deaths for each player in 1,000 turns, last third, every world).

**The long run:** seeds 1901 to 1906, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 78.7, 109.5, 121.1 | 64.1, 78.7, 86.6 | 84.7, 119.9, 140.6 |
| random parents | 37.1, 38.3, 31.7 | 31.6, 29.7, 25.5 | 40.8, 39.6, 38.6 |

Ahead of random parents in the last third by 89.4 ± 10.2, 61.0 ± 11.9 and 102.0 ± 13.7. In the same long run, trips
led by thirds: changing 3.00, 5.07, 5.68; living 0.45, 1.01, 0.92; steady 5.45, 12.21, 15.36. Health lost by thirds:
changing 88.6, 68.9, 66.6; living 94.3, 70.8, 60.6; steady 88.3, 78.3, 72.9, against 104 to 108 under random parents
throughout. So the plugin's players go on getting safer in every world over three times the length of the short run;
what they find goes on rising in two, and in the living world stops after the second third.

**The state before, on the same seeds and in the same test world:** the plugin code of `e74b8e7` (45 acts), seeds
1901 to 1912, 24,000 turns, three worlds, the plugin with its aids and without: 36 jobs, every one ended cleanly. Its
rows are in `the-state-before/` beside the data; what follows is `the-pairs.txt` there, read as fixed above.

| The 48-act state less the 45-act state, same seeds, last third, the two arms of a seed averaged first | changing (12) | living (12) | steady (12) | all three (36) |
|---|---|---|---|---|
| health lost (the state before: 85.4, 83.3, 87.2) | -4.9 ± 4.5 | +0.6 ± 4.0 | -4.4 ± 4.0 | **-2.9 ± 2.4 (1.2 errors): not shown** |
| trips led (the state before: 5.30, 0.79, 9.17) | -0.35 ± 0.28 | -0.08 ± 0.12 | -0.22 ± 0.37 | **-0.22 ± 0.16 (1.4 errors): not shown** |

**Neither named measure is shown,** over all thirty-six or in one world. With the three worlds of a seed averaged:
health lost -2.9 ± 2.9, trips led -0.22 ± 0.19, the same answer by that count.

The fifteenth run found three acts of the same kind to cost 4.2 ± 2.0 of health lost, only just. Three more did not
do that here; the difference lies on the other side of nought, by little more than its error. As fixed beforehand,
that settles nothing by itself: a cost of 4.2 for every such batch would have shown about half the time. What can be
said is that a second step has not borne out the first. The sum of the two steps, which decides nothing and adds two
things measured with different rules: health lost +1.3 ± 3.1, trips led -0.24 ± 0.30.

**Printed and deciding nothing** (seven measures, three worlds, with the aids and without, 42 differences): two lie
past twice their error, where chance gives about 1.9. Both are the share of worn items that do unasked something
shown to help, with the aids, and they point opposite ways: +7.5 ± 2.1 points in the changing world, -9.6 ± 3.2 in
the living one. The other four cells of that measure lie between -5.0 and +5.8.

**Against what I expected.** Rows 1 to 6 as expected. Against the kit with the aids every figure lies in the range I
gave: changing 14 percent behind in finding (10 to 35) and 31 percent ahead in safety (18 to 35); living 55 percent
behind (35 to 60, so near the worse end) and 27 percent ahead (25 to 42); steady 5 percent ahead (20 behind to 20
ahead) and 26 percent ahead in safety (15 to 32). The words "not behind" for the living world and "ahead" for the
steady one were as written; for the changing world I wrote "not behind" and it is "ahead", since the finding came
out level by the rule. From the pairs: neither named measure shown, as written; health lost I expected a little
above nought, and it is a little below. Row 7 passed in the long run in all three worlds, as expected.

**What the run was asked.** By the criteria fixed beforehand: what the earlier runs showed holds for the plugin
with 48 acts, also where the test world no longer gives credit the game does not. Every row passes with the aids
and without, row 7 passes in the long run, and with its aids the plugin is behind the kit in no world. Its weakest
point is where it was: finding things in the living world.

### The seventeenth registered run: fixed before it starts (2026-12-30)

**Why another run.** The sixteenth measured `8000715`. Since then evolution has three more acts to draw from,
`court`, `skiff` and `pose`: 48 acts then and 51 now, and three more starting abilities, 56 then and 59 now. None of
them is ever done in the test world, so whoever has one there has an ability that does nothing. (Of the three the
sixteenth run's step added, two were done and paid for.) Other changes of round 23 are to what the plugin does on a
server and to whom it asks there; the test world does not see them.

Nothing in selection, in the measures, in the rows or in the rule against the kit has changed since the sixteenth
run. The test world has one new line, which says that the three are not done. So this is the first run that can be
set beside the one before it: the same test world, other seeds, three more acts. Nothing changes after this section
is committed, and no development run was made on this state.

**Three runs.** Each seed once for each state, nothing repeated, nothing tuned.

1. **The run as before,** on the classes of `dcc6b0e` (the commit that put round 23 on `main`): 24,000 turns, seeds
   2001 to 2012, `changing-doing`, `living-doing` and `steady-doing`, all eight arms.
2. **The long run, for row 7,** on the same classes: 72,000 turns, seeds 2001 to 2006, the same three worlds, the
   plugin and random parents only. The same row in the short run is printed and decides nothing.
3. **The state before, on the same seeds and in the same test world:** the plugin code of `8000715`, 48 acts, as it
   is, with the test code of `dcc6b0e`; 24,000 turns, seeds 2001 to 2012, the same three worlds, the plugin with its
   aids and without. It decides no row.

Both sets of classes are started once beforehand, for 3,000 turns on the development seed 221, to see that they run
and that the older one lacks the three newest acts. Nothing else is read from that.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to sixteenth
runs, word for word and by the same code. Without the aids everything is reported and the comparison with the kit
decides nothing, as before. The rows are judged on the twelve seeds together and on nothing else.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the
plugin with its aids not behind the kit in all three worlds: what the earlier runs showed holds for the plugin with
51 acts. A failed row or a "behind" is reported as it is, and what to do about one would be put to the owner.

**What is read from the pairs, fixed here.** As in the sixteenth run: for each seed and world the 51-act state less
the 48-act state in the last third, the two arms of a seed averaged first, twelve differences for each world and
thirty-six in all.

- **Two measures are named: health lost and trips led.** A change is **shown** if its difference over all thirty-six
  is past twice its error, and **shown in one world** only past three times that world's error. Anything else is
  **not shown**. The same difference with the three worlds of a seed averaged (twelve in all) is printed beside it;
  the thirty-six decide.
- **The two steps measured in this test world, taken together:** the step from 45 acts to 48 (-2.9 ± 2.4 of health
  lost, -0.22 ± 0.16 trips led) and this one, added, with the error of the sum. Different seeds, the same rules. It
  is **shown** past twice its error, and that is the question behind these pairs: whether having more acts to draw
  from that earn nothing wears the plugin down. If it is shown to cost safety or finding, no more acts of that kind
  are added until it is known why. Not shown is no proof that nothing is lost: a loss smaller than twice the error
  of the sum would not be seen, and that figure is given.
- The step from 42 acts to 45 (+4.2 ± 2.0 of health lost) was measured in the old test world and is left out of it.
- **Printed and deciding nothing:** the same differences for the seven other measures of the sixteenth run, and how
  many lie past twice their error against what chance gives among that many.

**I expect:** rows 1 to 5 pass everywhere, with the aids and without. Row 6 passes in both its parts in every
world, with the aids and without; the likeliest to fail is its share of worn items in a world without the aids. Row
7 passes in the long run in all three worlds. Against the kit with the aids: in the changing world finding between
30 percent behind and level, safety ahead by 22 to 38 percent, and the word "ahead" or "not behind"; in the living
world finding between 38 and 62 percent behind, safety ahead by 20 to 36 percent, "not behind"; in the steady world
finding between 15 percent behind and 20 ahead, safety ahead by 18 to 34 percent, "ahead" or "not behind". From the
pairs: neither named measure shown, trips led a little below nought; the two steps together not shown in health
lost, and in trips led the nearest to being shown. If any world turns "behind", the likeliest is the living one.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=2001, then 2007
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 2001 to 2006
    # the state before: the same call at 24,000 turns with "SELECTION,UNAIDED" on the plugin code of 8000715 with this test code
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each run

### The seventeenth registered run (2026-12-30)

Made once, on the classes of `dcc6b0e` (the commit that put round 23 on `main`), after the section above was
committed and pushed (`adca0cb`). Both sets of classes had been started for 3,000 turns on seed 221 as fixed: they run,
and the older lacks the three acts. Nothing was tuned and nothing repeated. Data, the verdict as the code printed it
and what was read from the pairs: `docs/data/open-ended-evolution/registered-2026-12-30-seventeenth/`.

**The short run:** seeds 2001 to 2012, 24,000 turns, three worlds with deeds, all eight arms: 36 jobs, every one
ended cleanly, no exception in any output.

**With the aids, as the plugin runs, rows 1 to 6 passed in all three worlds. Without the aids they passed in the
changing and the steady world, and in the living world rows 3 and 4 failed.** Row 7 is printed from this short run
and passed everywhere; the long run decides it (below).

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 64.7 | 42.8 | 73.9 |
| 2. Lineages born / lost, last third | 27.3 / 27.2 | 9.9 / 10.3 | 46.8 / 47.9 |
| 3. Kinds of want served (random parents) | 31.7 (7.2) | 10.8 (1.1) | 42.8 (11.2) |
| 4. Trips led (random parents) | 4.55 (0.29) | 0.99 (0.06) | 9.61 (0.51) |
| 5. Ways of doing among 100 abilities that do | 35.9 | 27.6 | 30.9 |
| 6. Worn items that do unasked something shown to help (random) | 19.0% (2.1%) | 25.9% (2.7%) | 13.1% (2.6%) |
| 6. Health lost for each player in 1,000 turns (random) | 81.0 (105.7) | 86.8 (105.7) | 85.9 (103.6) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 67.6, 87.7, 97.0 | 50.5, 60.9, 70.0 | 74.0, 98.7, 112.6 |

**The two failed rows, living world, without the aids.** Each row asks for several things at once, and each failed
in one of them:

| Living world, without the aids, last third | Difference | In its errors (more than 2 asked) |
|---|---|---|
| Row 3: kinds of want served, more than random parents | +7.6 ± 1.0 | 7.7 |
| Row 3: newcomers served, more than random parents | +0.14 ± 0.08 | **1.7** |
| Row 3: newcomers served, more than redrawn abilities | +0.34 ± 0.07 | 5.2 |
| Row 4: trips led, more than random parents | +0.68 ± 0.13 | 5.2 |
| Row 4: wants met, more than random parents | +0.38 ± 0.16 | 2.3 |
| Row 4: wants met, more than redrawn abilities | +0.29 ± 0.15 | **1.98** |

No row of 1 to 4 had failed in the registered runs from the sixth, the first in worlds with deeds, to the sixteenth. They
were nearer than I had seen: the same two parts stood at 2.3 and 2.2 errors in the sixteenth run, and I wrote "rows 1
to 5 pass everywhere" without looking at that. Nor is it only the plugin without its aids that is near the line there:
in the sixteenth run the arm *with* them met more wants than redrawn abilities by 2.01 errors, where 2 are asked (in
this run by 4.1). With both runs taken together, which decides nothing and mixes 48
acts with 51, they are +0.17 ± 0.06 and +0.31 ± 0.10 over 24 seeds, both three errors from nought. So it is more
likely that the lead is small than that there is none. Why it is small is looked into
in the next section.

**Against the hand-made kit, by the rule the owner decided (finding and safety both count), in the last third, this
arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.28 ± 0.38 (-22% of 5.83) | -31.78 ± 3.31 (-28% of 112.80) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.40 ± 0.11 (-29% of 1.39) | -26.27 ± 3.22 (-23% of 113.10) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.66 ± 0.57 (+21% of 7.95) | -25.98 ± 3.86 (-23% of 111.91) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -1.47 ± 0.28 (-25%) | -30.57 ± 3.50 (-27%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.66 ± 0.12 (-47%) | -36.70 ± 5.19 (-32%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +0.86 ± 0.60 (+11%) | -28.50 ± 3.16 (-25%) | ahead (finding level, safety ahead) |

Deaths for each player in 1,000 turns, last third: 0.07, 0.10 and 0.12 with the aids, 0.14, 0.14 and 0.15 for the kit.

**The long run:** seeds 2001 to 2006, 72,000 turns, the same three worlds, the plugin with its aids and random
parents: 18 jobs, every one ended cleanly, no exception in any output. **Row 7 passed in all three worlds.**

| New working shapes for each 1,000 turns, by thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| the plugin with the aids | 79.2, 103.8, 111.1 | 57.2, 66.6, 69.9 | 90.2, 127.5, 139.8 |
| random parents | 38.6, 35.8, 31.9 | 29.5, 31.0, 28.3 | 42.6, 41.6, 37.8 |

Ahead of random parents in the last third by 79.2 ± 10.6, 41.7 ± 3.8 and 102.0 ± 10.0. In the same long run, trips
led by thirds: changing 3.16, 4.82, 4.92; living 0.68, 0.81, 0.94; steady 6.09, 12.56, 15.14. Health lost by thirds:
changing 87.9, 65.7, 55.6; living 94.6, 73.4, 61.5; steady 96.9, 76.7, 67.2, against 100 to 108 under random parents
throughout. So the plugin's players go on getting safer over three times the length of the short run in every world,
and finding does not fall in any.

**The state before, on the same seeds and in the same test world:** the plugin code of `8000715` (48 acts), seeds
2001 to 2012, 24,000 turns, three worlds, the plugin with its aids and without: 36 jobs, every one ended cleanly. Its
rows are in `the-state-before/` beside the data; what follows is `the-pairs.txt` there, read as fixed above.

| The 51-act state less the 48-act state, same seeds, last third, the two arms of a seed averaged first | changing (12) | living (12) | steady (12) | all three (36) |
|---|---|---|---|---|
| health lost (the state before: 86.2, 75.2, 78.5) | -4.5 ± 2.2 | +6.4 ± 3.6 | +6.2 ± 3.2 | **+2.7 ± 1.9 (1.4 errors): not shown** |
| trips led (the state before: 5.20, 0.74, 9.21) | -0.74 ± 0.37 | +0.12 ± 0.10 | -0.01 ± 0.59 | **-0.21 ± 0.24 (0.9 errors): not shown** |

**Neither named measure is shown,** over all thirty-six or in one world. With the three worlds of a seed averaged:
health lost +2.7 ± 2.0, trips led -0.21 ± 0.27, the same answer by that count.

**The two steps measured in this test world, taken together** (45 acts to 48, and 48 to 51): health lost -0.3 ± 3.1
(0.1 errors), trips led -0.43 ± 0.28 (1.5 errors). **Neither is shown.** That is no proof that nothing is lost: a
change smaller than 6.1 of health lost, nearly eight percent of it, or than 0.57 trips led, some eleven percent, would
not have been seen. By the rule fixed beforehand, more acts of that kind may be added (but see below).

**Printed and deciding nothing** (seven measures, three worlds, with the aids and without, 42 differences): six lie
past twice their error, where chance gives about three (with errors taken from twelve seeds; the 1.9 printed in
`the-pairs.txt`, and given in the two records before, is for errors known exactly). **Five of the six are for the
worse with 51 acts:** fewer ways of doing in the living world without the aids (-3.5 ± 1.6); fewer items with a proven
deed (-7.4 ± 2.8 points) and fewer abilities in 100 trips (-4.0 ± 1.8) in the steady world with the aids; and in the
living world with them more deaths (+0.037 ± 0.018) and fewer new shapes (-8.2 ± 3.6). One is for the better: more
ways of doing in the changing world with the aids (+5.6 ± 2.1).

**Two things the fixed reading does not decide and that should not be passed over:**

- *With the aids alone* health lost is higher with 51 acts than with 48 by 12.4 ± 3.4 in the living world (3.6 errors)
  and by 11.9 ± 5.7 in the steady one (2.1), and lower by 2.5 ± 4.7 in the changing one: **over all three +7.3 ± 2.9
  (2.5 errors), and that is the plugin as it runs.** Without the aids it is lower by 1.9 ± 3.1. The reading fixed
  beforehand averages the two arms, since the aids are the same in both states, and by it nothing is shown. In the
  step before, the same cells read +3.7 ± 5.2, -0.1 ± 5.5 and -9.6 ± 3.7; both steps together +5.2 ± 4.1.
- *Newcomers served,* looked at only because row 3 failed on it: 51 acts less 48, two arms averaged, -0.40 ± 0.13 in
  the changing world and -0.07 ± 0.07 in the living one, both together -0.24 ± 0.08 (3.0 errors). The step before:
  -0.08 ± 0.09.

Figures picked after the fact show nothing by themselves. **The next registered run asks both beforehand, on new
seeds, with the aids.** Until it has answered no more acts of that kind are added, though the rule fixed for this run
would allow it.

**Against what I expected.** Wrong: rows 1 to 5 "everywhere, with the aids and without"; rows 3 and 4 failed in the
living world without the aids. Outside the range I gave, on the better side: finding in the living world, 29 percent
behind the kit (I wrote 38 to 62), and in the steady one, 21 percent ahead (15 behind to 20 ahead). As expected: rows
1 to 5 with the aids, row 6 in every world with the aids and without, row 7 in the long run, finding in the changing
world (22 percent behind; level to 30), safety against the kit (28, 23 and 23 percent ahead), the three words, neither
named measure shown, trips led a little below nought, and of the two steps together trips led the nearest to being
shown.

**What the run was asked.** By the criteria fixed beforehand, what the earlier runs showed does **not** hold in full
for the plugin with 51 acts. It holds with the aids, which is how the plugin runs: every row in every world, row 7
in the long run, and behind the kit nowhere. Without the aids it holds in two worlds of three; in the living one it
is not shown that evolution alone serves more newcomers than random parents do, nor that its players meet more of
their wants than those whose abilities are redrawn at every birth. What to do about it is put to the owner, as
written beforehand; nothing is changed by this run.

### Where the small lead in the living world comes from: looked into after the run (2026-12-30)

Not registered, and made after the seventeenth run was read. It decides nothing about that run. Development seeds
221 to 226 only, 24,000 turns, the classes with 51 acts and those with 48, with a counter added to the test world:
what each player's turn went to in the last third. Counting changes nothing: every row of the 48-act state that was
stored on 2026-12-29 without the counter comes out the same to the last digit with it. Data, and the counter as a
patch: `docs/data/open-ended-evolution/development-2026-12-30-where-time-goes/`. (An independent reader checked the
first version of this section and of the record above against the data. The figures held; four conclusions said more
than the data do, and an earlier count that did not fit was not mentioned. Both are rewritten.)

**Wants met has two parts,** those an item led its holder to and those the holder came upon alone. In the living
world without the aids the first part is what it was before the test world was corrected (0.73 trips led in the
seventeenth run, 0.76 in the sixteenth, 0.94 and 0.76 in the two before). The second is not. In the last third the
plugin's holders came upon less alone than those with redrawn abilities by 0.16 to 0.18 in the thirteenth to
fifteenth runs, and by 0.43 in the sixteenth and again in the seventeenth, which is 8 percent of it; with the aids by
0.40 and 0.39. The kit and the tracker, whose holders never act, moved by 0.08 at most.

**Holders spend time looking on from elsewhere, without having asked to.** Time in a view that began unasked, mean of
six seeds, with the lowest and the highest seed:

| Last third | 48 acts | 51 acts |
|---|---|---|
| changing, with the aids | 8.6% (2.5 to 19.5) | 6.0% (1.3 to 13.8) |
| changing, without | 6.3% (1.7 to 13.5) | 3.1% (0.7 to 5.6) |
| changing, random parents | 1.9% (1.4 to 2.9) | 2.7% (1.1 to 4.4) |
| living, with the aids | 8.6% (2.8 to 14.1) | 5.7% (1.8 to 10.5) |
| living, without | 2.7% (1.2 to 8.4) | 10.5% (5.2 to 16.5) |
| living, random parents | 1.3% (0.5 to 2.0) | 3.5% (1.4 to 7.9) |
| steady, with the aids | 9.5% (2.5 to 15.4) | 7.0% (2.7 to 15.2) |
| steady, without | 6.6% (1.3 to 18.2) | 7.2% (2.7 to 14.6) |
| steady, random parents | 4.3% (1.7 to 6.8) | 2.9% (1.0 to 5.0) |

The plugin's holders: 7 percent on average in either state, as the count of 2026-12-29 had it, and very different from
seed to seed. Redrawn abilities: 0.2 to 0.3 percent. Views somebody asked for and hanging in the air take well under one
percent on average. **What it costs:** over the eighteen runs of a world, each hundredth of the time spent in views or
hanging goes with about 0.8 percent less come upon alone, at the same number of trips led (-0.85 ± 0.10, -0.75 ± 0.18
and -0.86 ± 0.08 with 51 acts in the changing, living and steady world, -0.83 ± 0.08, -1.07 ± 0.24 and -0.76 ± 0.07 with
48). That it is so in both states and all three worlds is the firmest thing here.

**What starts them.** For each of the plugin's players a view begins unasked once in 55 to 95 turns, that is about once
in two to three minutes, and lasts 11 to 12 seconds on average; under random parents once in some 250 turns. A
broken block and a creature that notices the holder start most of that time between them (60 to 68 percent with either
state and arm).

**Evolution favours them.** Over the three worlds and both arms the plugin's holders spend 3.6 ± 0.8 points more of
their time in such views than those of random parents with 51 acts, and 4.5 ± 0.6 with 48; for the changing world
with 51 acts it is not shown by itself. Why is only partly shown:

- *A view when a creature has noticed the holder is shown to help by trial* in 9 of 18 runs with 51 acts and 22 of 36
  with 48: nothing strikes a spectator, and five seconds later their health stands higher.
- *A view at a broken block is not:* trials never showed one to help in either state. It can earn as any report
  does, when its holder deals with the thing it showed within half a minute, whether it led them there or they would
  have gone anyway. That this is how it spreads is likely and was not counted.

**What a view takes is hardly counted.** The time somebody could not play enters nothing. In this test world trials
see health alone. In the plugin they also see food, experience and what is picked up in the five seconds after, so
drops missed for a view do count there, but only against what the same ability has been shown to help with: it can
earn nothing, never less than nothing, and what it earns by leading somebody stays.

**The plugin has such views too.** They last 2 to 30 seconds and can begin at a broken block or a blow; the holder can
leave by sneaking, and nothing takes note that they did. The players of the test world never sneak out, so real ones
should lose less. How often such views begin on a server with real players has not been measured.

**What is explained and what is not.** On the development seeds with 51 acts views go with about 8 of the 13.5 percent
that the living world's holders without the aids came upon less alone. In the two registered runs that loss is 8
percent and the time in views was not counted; at the average share it would be the larger part of it, but the
shares differ so much that this is **likely and not shown.** What failed in row 4, wants met against redrawn
abilities, lost its lead here, to whatever part views have in it. Row 3 is not explained, or only a little: newcomers
served counts led trips alone, and a tenth less time to walk takes about 0.04 from the 0.35 served, where the lead
over random parents is 0.14 now and was between 0.21 and 0.38 in the ten runs before. Over the eleven runs since the
seventh it falls there by 0.016 ± 0.007 a run (each run weighed by its error), but rises in the changing world with the
aids (+0.038 ± 0.016) and does neither in the other two cases, so no trend is claimed.

**What could be done, put to the owner and not begun:** count it against an ability when its holder sneaks out of a
view it began unasked. That would be something a player did, not a rule about views: whoever likes the view from
where their arrow hangs stays, and the ability is passed on as now. The two other ways are to leave it as it is, or
to let views begin only when asked for, which would take a whole kind of ability away from evolution and with it the
bow that shows the view from its arrow. No option is chosen by whether it makes the two rows pass.

### The eighteenth registered run: fixed before it starts (2026-12-30)

**Why another run, and why this one.** In the seventeenth run the players of the plugin with its aids, which is how it
runs, lost 7.3 ± 2.9 more health with 51 acts than with 48 (2.5 errors, all three worlds). The reading fixed for that
run averages the arm with the aids and the one without, and by it nothing was shown. The figure was picked after the
fact, and so was the one for newcomers served (-0.24 ± 0.08), so neither proves anything; but the first is about the
plugin as it runs, and what it points at is the very thing the pairs were made to find: whether having more acts to
draw from that earn nothing wears the plugin down. The way to know is to ask it once, beforehand, on new seeds, with
more of them and across a longer stretch.

**One run.** The plugin with its aids and no other arm; 24,000 turns; seeds 2101 to 2136, which nobody has used;
`changing-doing`, `living-doing` and `steady-doing`; three states of the plugin on the same seeds: the code of
`e74b8e7` (45 acts), of `8000715` (48) and of `dcc6b0e` (51), each with the test code of `dcc6b0e`. 324 jobs. Each seed
once for each state, nothing repeated, nothing tuned. The states differ in whatever else was changed in the plugin
between them, too; what is compared is the plugin then and now, not one act.

**What decides, fixed here.** The 51-act state less the 45-act state in the last third, seed by seed, the worlds of a
seed averaged first, so 36 differences. Three measures are named:

1. **health lost** for each player in 1,000 turns;
2. **trips led** for each player in 1,000 turns;
3. **newcomers served** for each 1,000 turns (changing and living world only; the steady one has none).

A change is **shown** if it is past **two and a half** times its error. (Three questions are asked at once; at that line
chance alone answers yes to one of the three about one time in twenty.) Anything else is **not shown**.

- **If more health lost, fewer trips led or fewer newcomers served is shown,** no more acts that earn nothing in this
  test world are added until it is known why, and the batch now being prepared waits.
- **If none is shown,** acts may go on being added. The change that would not have been seen, two and a half errors, is
  given for each.
- A change for the better is reported in the same way.

**Printed and deciding nothing:** each world by itself; each of the two steps by itself (45 to 48, 48 to 51); deaths,
the share of worn items with a proven deed, ways of doing, abilities in 100 trips, and new working shapes.

No row is judged, nothing is compared with the kit, and the seventeenth run is not judged again by this one.

**I expect** health lost a little higher with 51 acts, by 1 to 5, and not shown; trips led lower by up to 0.4, not
shown; newcomers served lower by 0.05 to 0.2, the nearest to being shown. An error of about 1.6 for health lost.

    # for each state: OpenEndedEvolutionTest.main(world, 24000, seed, "SELECTION") for seeds 2101 to 2136

### The eighteenth registered run (2026-12-30)

Made as fixed above, once: 324 jobs, all ended cleanly, no exceptions, 324 of 324 rows of the last third there. The
script that reads them was written while the run was going, before any of its figures had been looked at. Data, the
script and what it printed: `docs/data/open-ended-evolution/registered-2026-12-30-eighteenth/`.

**The three named measures, 51 acts less 45, 36 seeds, with the aids:**

| Measure | 45, 48, 51 acts | 51 less 45 | Errors | Would have been seen from | |
| --- | --- | --- | --- | --- | --- |
| health lost | 80.43, 79.91, 81.50 | +1.07 ± 1.75 | 0.6 | 4.37 | not shown |
| trips led | 4.97, 5.02, 5.08 | +0.11 ± 0.20 | 0.5 | 0.51 | not shown |
| newcomers served | 1.32, 1.29, 1.17 | **-0.146 ± 0.059** | **2.49** | 0.147 | not shown, by a hair |

**None is shown, so by the rule fixed beforehand acts may go on being added.** The 7.3 more health lost of the
seventeenth run did not come again: the step from 48 to 51 reads +1.6 ± 1.8 here. Trips led are, if anything, up.

**But newcomers served missed the line by less than a hundredth of it,** and it would be wrong to lean on that. It is the
measure I had written was nearest to being shown, in the size I had written; 23 seeds of 36 have fewer, 11 more, 2 the
same; asked by itself, at two errors, it would have counted as shown. The seventeenth run leans the same way, but less
than its -0.24 ± 0.08 for the step from 48 to 51 says: that averages in the arm without the aids, which this run does
not have. With the aids alone it read -0.14 ± 0.10, and the same step reads -0.12 ± 0.07 here. So it is not shown, and I
think it likely.

**Looked at after the run, deciding nothing.**

- *Where it is:* in the changing world, 2.20 with 45 acts, 2.10 with 48 and 1.87 with 51 (-0.33 ± 0.12, some 15 percent),
  and only in the last third (+0.01 ± 0.12 and +0.05 ± 0.10 in the two before). In the living world, where few
  newcomers are served at all, +0.04 ± 0.06.
- *Health lost by world:* +7.3 ± 3.3 in the changing world, +1.3 ± 3.2 in the living one, -5.4 ± 3.1 in the steady one.
- *Two more are lower in the changing world past two errors:* parts in what works (2.59 to 2.43, -0.15 ± 0.05, in 27
  seeds of 36) and the share of worn items with a proven deed (23.0 to 16.3 percent, -6.7 ± 3.1 points, in 26). Of some 56
  such cells, every measure in every world, four are past two errors, about what chance gives; but all four are in the
  changing world and all four for the worse.
- *The six newest acts are the whole difference between the two states here.* The code of today with those six taken
  out of its list (`without-the-six.patch`) gives the very rows of the 45-act state: 6 of 6 jobs tried, seeds 2101 and
  2102 in all three worlds. In this test world four of the six do nothing whatever.
- *The plain explanation is not seen.* A newcomer is served when an item tells its holder where something new is, so
  more acts to draw from might mean fewer abilities that tell. In the changing world 96.7 percent of the last 500 births
  carry an act with 45 acts and 96.5 with 51 (-0.3 ± 0.6 points), and over the whole run 45.5 percent of the trips are
  led by an act in both (-0.1 ± 3.9 points; `acts-in-births.txt`). By what way the six would cost newcomers is not known.

**Against what I expected.** As expected: health lost a little higher and not shown (I wrote 1 to 5), newcomers lower by
0.05 to 0.2 and nearest to being shown. Wrong: trips led, which I expected lower and are not. The error for health lost
was 1.75 (I wrote 1.6).

### The nineteenth registered run: fixed before it starts (2026-12-30)

**Why.** The eighteenth left one question on the line: whether acts that earn nothing in this world make evolution serve
fewer of the things that are new to it. That is close to the heart of what "open-ended" is to mean here, so it is asked
once more, by itself and with enough seeds, before more such acts are added; the rule of the eighteenth would allow
them now. The eighteenth stands as it is, not shown, whatever this one says, and the two are not added up.

**One run.** The plugin with its aids and no other arm; 24,000 turns; `changing-doing` only, the world where newcomers
are many; seeds 2201 to 2344, which nobody has used; two states on the same seeds: the classes of `dcc6b0e` (51 acts),
and the same with the six newest acts and their six starting abilities taken out of the list and nothing else changed
(`without-the-six.patch`). 288 jobs. Each seed once for each state, nothing repeated, nothing tuned.

**What decides, fixed here.** The state with the six less the state without them, in the last third, seed by seed, 144
differences. Two measures are named:

1. **newcomers served** for each 1,000 turns;
2. **health lost** for each player in 1,000 turns (+7.3 ± 3.3 in this world in the eighteenth, looked at afterwards).

A change is **shown** if it is past **two and a quarter** times its error. (Two questions at that line: chance alone
answers yes to one of them about one time in twenty.) Anything else is **not shown**.

- **If fewer newcomers served or more health lost is shown,** no more acts that earn nothing in this test world are added
  until it is known by what way they cost it and what is to be done about it.
- **If neither is shown,** acts go on being added, and the question is not put again for these six. The change that would
  not have been seen, two and a quarter errors, is given for each.
- A change for the better is reported in the same way.

**Printed and deciding nothing:** the first two thirds; trips led, wants met, deaths, share with a proven deed, ways of
doing, abilities in 100 trips, parts in what works, new working shapes.

**What it cannot say:** anything about the other two worlds, about acts that do earn something, or about players, who may
well make something of an act this world has no use for.

**What it can see.** From the spread in the eighteenth the errors should be about 0.06 and 1.7, so the lines about 0.13
and 3.8. A true drop in newcomers served of 0.2 would be shown some 88 times in a hundred, one of 0.3 nearly always, one
of 0.1 some 29 times; a true rise in health lost of 6 some 91 times, one of 3 some 33. "Not shown" will therefore not
mean "nothing", only nothing much larger than 0.2 of the 2.2 newcomers.

**I expect** newcomers served lower by 0.15 to 0.3, and shown; health lost higher by 0 to 6, and more likely not shown.

    # for each state: OpenEndedEvolutionTest.main("changing-doing", 24000, seed, "SELECTION") for seeds 2201 to 2344

### The nineteenth registered run (2026-12-30)

Made as fixed above, once: 288 jobs, all ended cleanly, no exceptions, 288 of 288 rows of the last third there. The
script that reads them was written before there were any. Data, the script, what it printed and the patch that takes the
six out: `docs/data/open-ended-evolution/registered-2026-12-30-nineteenth/`.

**The two named measures, with the six newest acts less without them, 144 seeds, the changing world, last third:**

| Measure | Without, with | Difference | Errors | Would have been seen from | |
| --- | --- | --- | --- | --- | --- |
| newcomers served | 1.99, 2.05 | +0.057 ± 0.060 | 1.0 | 0.134 | not shown |
| health lost | 81.07, 82.27 | +1.20 ± 1.57 | 0.8 | 3.53 | not shown |

**Neither is shown. By the rule fixed beforehand acts go on being added, and the question is not put again for these
six.**

**Newcomers served lean the other way.** 73 seeds have more with the six, 63 fewer, 8 the same. The errors came out as
written beforehand (0.06; 1.57 where I wrote 1.7), so this run could see what it was made to see: a true drop of 0.2
would have been shown some 86 times in a hundred, and at two and a quarter errors either way what it found leaves room
for a drop of no more than 0.08, or a rise of up to 0.19. The third of a newcomer that the eighteenth had lost in this
world, looked at afterwards, is well outside that.

**So I now take the eighteenth's reading for chance, though not a common one.** I had called it likely real, and wrote
that I expected it to be shown here. It did not come again on four times the seeds. Two things speak the other way and
are not to be left out. In this world the two runs read -0.33 ± 0.12 and +0.06 ± 0.06, nearly three errors apart, which
seldom happens to two honest draws of one thing. And the seventeenth, on seeds of its own, leaned the same way as the
eighteenth here, with the aids alone -0.23 ± 0.18 for three of these six. The largest of the three runs by far decides
what I take for true, but the eighteenth's figures stand as they are, and the runs are not added up.

**Health lost** is up by 1.2 of 81, which is not told apart from nothing; a rise of up to 4.7 is not ruled out. The +7.3
that the eighteenth had for these six in this world, looked at afterwards, is. (The seventeenth's +7.3 was for three of
them over all three worlds, two of which were not run here.)

**Printed and deciding nothing:** none of the twelve others is past two errors. Nearest is newcomers served in the
second third, +0.10 ± 0.05, for the better. The two that were lower in the changing world in the eighteenth are not
here: parts in what works -0.00 ± 0.03, share with a proven deed +1.0 ± 1.3 points.

**Against what I expected.** Wrong on newcomers served, which I expected lower by 0.15 to 0.3 and shown. As expected on
health lost: a little higher, and not shown.

**What it does not say.** Nothing of the other two worlds, of acts that do earn something here, of a seventh or a tenth
such act, or of players. Each step adds its own, and six more could cost what these six did not; the usual twelve-seed
run after a batch would show only a large change.

### Round 24 adds three acts: all are done in the test world, and none earns anything there (2026-12-30)

Round 24 adds `ghost`, `model` and `ruins`, so the grammar has 54 acts and 62 starters. Unlike those of round 23 they
find something to do in the test world, and an item there pays for them (`ModeledWorld.verb`):

- **A ghost** goes where the holder's way within its seconds led four blocks or more from where it began, takes as long
  as they took, and none goes while one is on its way. A
  place a turn is remembered there, for sixteen seconds, so a ghost of 20 or 30 seconds goes over sixteen.
- **A model** stands from a click until its time is up. That a wall may be in its place, or the land under a ceiling, is
  not there. Nor is it taken away when the holder walks off.
- **Images of what stood here** need something within reach that the holder broke in the last ten minutes and that has
  not grown back. What they are breaking just now does not count: on the server it still stands when the ability is
  weighed. Crops are nothing solid. There are no blasts there. Images stay their full time there even where the thing
  grows back meanwhile or the holder walks off, which on the server would end them.

None of them changes anything for the holder there. That it is worth something to see one's own way, the land from
above or a broken wall is not modelled, so an item that has one is no better for it in any measure, and has paid. I
expect nothing of them but what the acts before them brought: that there are more acts to draw from that earn nothing
there. They change what is drawn at a birth, so no run on this state gives the rows of one before it.

"Pacemaker" is drawn for boots and "Mason's Memory" for tools; "World in Miniature" is given to any item that can ask,
and its act is only ever done when asked for by a click.

### The twentieth registered run: fixed before it starts (2026-12-30)

**Why another run.** Round 24 gave evolution three more acts to draw from, `ghost`, `model` and `ruins`: 51 acts before
and 54 now, 59 starting abilities before and 62 now. The seventeenth run was the last to judge the rows. The nineteenth
found no harm in the six acts before these and said that each step adds its own, so these three are asked about as well.
All three are done and paid for in the test world and earn nothing there. Nothing in selection, in the measures, in the
rows or in the rule against the kit has changed since the seventeenth run; the test world has the lines for the three
acts and is otherwise the same. No development run was made on this state.

**Four parts.** Each seed once for each state, nothing repeated, nothing tuned.

1. **The run as before,** on the classes of `6da2828` (the commit that put round 24 on `main`): 24,000 turns, seeds 2401 to
   2412, `changing-doing`, `living-doing` and `steady-doing`, all eight arms.
2. **The long run, for row 7,** on the same classes: 72,000 turns, seeds 2401 to 2406, the same three worlds, the plugin
   and random parents only. The same row in the short run is printed and decides nothing.
3. **More seeds for the pairs,** on the same classes: 24,000 turns, seeds 2413 to 2436, the same three worlds, the plugin
   with its aids only.
4. **The same without the three acts:** the classes of `6da2828` with the three acts and their three starting abilities
   taken out of the list and nothing else changed (`without-the-three.patch`): 24,000 turns, seeds 2401 to 2436, the
   same three worlds, the plugin with its aids only.

Both sets of classes are started once beforehand, for 3,000 turns on the development seed 221, to see that they run and
that the second lacks the three acts. Nothing else is read from that.

**Rows 1 to 7 and the rule against the kit** (finding and safety both count) are those of the seventh to seventeenth
runs, word for word and by the same code, on seeds 2401 to 2412 together and on nothing else. With the aids they decide;
without them they are reported just so, and the comparison with the kit decides nothing there, as before.

**What a result will mean.** Rows 1 to 6 passed with the aids and without, row 7 passed in the long run, and the plugin
with its aids not behind the kit in all three worlds: what the runs up to the sixteenth showed holds for the plugin with
54 acts. The seventeenth had two rows fail in the living world without the aids. If they, or others, fail again, or a
world says "behind", that is reported as it is, and what to do about it is the owner's to say.

**The pairs, fixed here.** The state with the three acts less the state without them, in the last third, seed by seed,
the worlds of a seed averaged first, so 36 differences. As in the eighteenth run three measures are named: **health
lost, trips led,** and **newcomers served** (changing and living world only). A change is **shown** if it is past **two
and a half** times its error; anything else is **not shown**, and the change that would not have been seen is given.

- **If more health lost, fewer trips led or fewer newcomers served is shown,** no more acts that earn nothing in this
  test world are added until it is known by what way they cost it.
- **If none is shown,** acts go on being added.
- A change for the better is reported in the same way.

**Printed and deciding nothing:** each world by itself; deaths, the share of worn items with a proven deed, ways of
doing, abilities in 100 trips, and new working shapes.

**I expect** rows 1 to 6 to pass with the aids in every world and row 7 in the long run in all three. Without the aids
rows 1, 2, 5 and 6 pass everywhere, and rows 3 and 4 in the changing and the steady world; in the living one the two parts
that failed in the seventeenth run (newcomers served against random parents, wants met against redrawn abilities) lie so
near the line that I give each about an even chance. Against the kit with the aids: in the changing world finding 10 to
35 percent behind and safety 20 to 38 percent ahead; in the living one 25 to 60 behind and 18 to 36 ahead; in the steady
one between 15 behind and 25 ahead, and 18 to 34 ahead; the word "behind" nowhere. From the pairs none of the three
shown: health lost within 3 of nought, trips led within 0.4, newcomers served within 0.1, with errors of about 1.8, 0.2
and 0.06.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=2401, then 2407
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 2401 to 2406
    # the pairs: OpenEndedEvolutionTest.main(world, 24000, seed, "SELECTION") for seeds 2413 to 2436, and 2401 to 2436 without the three
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for the short run and once for the long

### The twentieth registered run (2026-12-30)

Made once, as fixed above, on the classes of `6da2828`, after the section above was committed and pushed (`d4335ce`):
234 jobs, all ended cleanly, no exception in any output. Both sets of classes had been started for 3,000 turns on seed
221 as fixed. Nothing was tuned and nothing repeated. Data, the verdicts as the code printed them, the script for the
pairs and what it printed: `docs/data/open-ended-evolution/registered-2026-12-30-twentieth/`.

**With the aids, as the plugin runs, rows 1 to 6 passed in the changing and the steady world; in the living world row 3
failed. Without the aids rows 1 to 6 passed in all three.** Row 7 passed in the long run in all three.

| With the aids | changing | living | steady |
|---|---|---|---|
| 1. Diversity lasts (abilities in 100 trips, last third) | 64.3 | 41.0 | 73.4 |
| 2. Lineages born / lost, last third | 27.1 / 24.9 | 6.3 / 8.0 | 40.8 / 41.9 |
| 3. Kinds of want served (random parents) | 30.4 (8.4) | 7.9 (1.2) | 39.5 (11.7) |
| 3. Newcomers served for each 1,000 turns (random parents) | 2.14 (1.05) | **0.26 (0.22)** | none arrive |
| 4. Trips led (random parents) | 4.42 (0.34) | 0.75 (0.07) | 9.27 (0.57) |
| 5. Ways of doing among 100 abilities that do | 34.2 | 27.9 | 29.5 |
| 6. Worn items that do unasked something shown to help (random) | 22.9% (2.9%) | 30.6% (3.3%) | 16.7% (3.9%) |
| 6. Health lost for each player in 1,000 turns (random) | 80.6 (105.4) | 79.9 (106.5) | 83.2 (103.1) |
| 7. New working shapes per 1,000 turns, by thirds (not deciding) | 60.1, 80.7, 92.0 | 52.0, 66.6, 70.7 | 69.9, 92.7, 111.6 |

**The failed row is the first for the plugin with its aids in a registered run in worlds with deeds.** It asks for
five things at once there and failed in one of them, by far (kinds in 100 trips last, 6.7 then 6.6, and kinds served more
than redrawn abilities, +7.9 ± 0.9, are not in the table and passed):

| Living world, last third | With the aids | Without |
|---|---|---|
| Row 3: newcomers served, more than random parents | +0.04 ± 0.07 (**0.6 errors**, more than 2 asked) | +0.17 ± 0.06 (2.9) |
| Row 3: newcomers served, more than redrawn abilities | +0.23 ± 0.06 (4.0) | +0.35 ± 0.05 (7.0) |
| Row 3: kinds of want served, more than random parents | +6.8 ± 0.9 (7.3) | +6.3 ± 0.7 (9.2) |
| Row 4: wants met, more than random parents | +0.35 ± 0.13 (2.6) | +0.35 ± 0.09 (4.0) |
| Row 4: wants met, more than redrawn abilities | +0.36 ± 0.12 (2.9) | +0.36 ± 0.08 (4.4) |

**Against the hand-made kit, by the rule the owner decided, in the last third, this arm less the kit seed by seed:**

| | Trips led | Health lost | The word |
|---|---|---|---|
| changing, with the aids | -1.61 ± 0.37 (-27% of 6.02) | -31.89 ± 3.74 (-28% of 112.47) | **not behind** (finding behind, safety ahead) |
| living, with the aids | -0.73 ± 0.14 (-49% of 1.49) | -32.17 ± 4.80 (-29% of 112.11) | **not behind** (finding behind, safety ahead) |
| steady, with the aids | +1.26 ± 0.57 (+16% of 8.01) | -30.48 ± 2.09 (-27% of 113.66) | **ahead** (finding ahead, safety ahead) |
| changing, unaided (decides nothing) | -1.75 ± 0.33 (-29%) | -25.06 ± 3.65 (-22%) | not behind (finding behind, safety ahead) |
| living, unaided (decides nothing) | -0.66 ± 0.08 (-44%) | -43.73 ± 4.93 (-39%) | not behind (finding behind, safety ahead) |
| steady, unaided (decides nothing) | +0.19 ± 0.48 (+2%) | -35.29 ± 4.38 (-31%) | ahead (finding level, safety ahead) |

Deaths for each player in 1,000 turns, last third: 0.08, 0.07 and 0.07 with the aids, 0.14 in each world for the kit.

**The long run** (seeds 2401 to 2406, 72,000 turns). **Row 7 passed in all three worlds.**

| By thirds of 72,000 turns | changing | living | steady |
|---|---|---|---|
| New working shapes per 1,000 turns, with the aids | 79.9, 115.5, 120.3 | 65.9, 83.6, 84.9 | 94.3, 132.2, 135.0 |
| the same, random parents | 37.1, 33.3, 32.5 | 31.6, 31.6, 23.7 | 41.2, 38.8, 35.4 |
| Trips led, with the aids | 3.28, 5.39, 5.34 | 0.58, 0.83, 1.06 | 7.02, 13.15, 15.05 |
| Health lost, with the aids | 88.2, 69.6, 63.1 | 91.8, 71.1, 63.3 | 88.1, 67.2, 67.9 |

Ahead of random parents in new shapes in the last third by 87.9 ± 5.6, 61.2 ± 3.1 and 99.6 ± 11.5.

**The pairs, 54 acts less 51, 36 seeds, with the aids, last third:**

| Measure | 51, 54 acts | Difference | Errors | Would have been seen from | |
| --- | --- | --- | --- | --- | --- |
| health lost | 81.55, 80.78 | -0.77 ± 1.74 | 0.4 | 4.34 | not shown |
| trips led | 5.00, 4.75 | -0.25 ± 0.17 | 1.4 | 0.43 | not shown |
| newcomers served | 1.20, 1.17 | -0.03 ± 0.06 | 0.5 | 0.15 | not shown |

**None of the three is shown. By the rule fixed beforehand acts may go on being added.** Of what the script prints and
decides nothing one is past two errors: fewer deaths with the three acts (-0.013 ± 0.006). A larger one, which the script
does not print, is for the worse: **wants met** are lower with the three acts by 0.44 ± 0.17 (2.6 errors, 20.02 to 19.58,
fewer in 22 seeds of 36; changing -0.70 ± 0.34, living +0.02 ± 0.09, steady -0.63 ± 0.31). It was not named beforehand and
is one of nineteen measures, so it shows nothing by itself, but it is named in the next run.

**Against what I expected.** Wrong: "rows 1 to 6 with the aids in every world"; row 3 failed in the living one. There,
without the aids, the two parts that failed in the seventeenth run passed, where I had given each about an even chance.
As expected: all else without the aids, row 7, every range against the kit, "behind" nowhere, none of the pairs shown,
and their sizes and errors.

**What the run was asked.** By the criteria fixed beforehand, what the runs up to the sixteenth showed does **not** hold
in full for the plugin with 54 acts, as it did not for 51. This time the failure is in the plugin as it runs. What to do
about it is the owner's to say, as written beforehand; nothing is changed by this run.

**Looked at after the run, deciding nothing** (`after-the-run.py` and what it printed, beside the data; two independent
readers checked this record and the next section before they were committed, and what they found wrong or missing is put
right here).

- *The plugin served few newcomers where there were many to serve.* In the living world something new comes every 150
  turns, 636 times over the twelve seeds in the last third. The plugin served 25 of them, random parents 21, the
  hand-made kit 79 and the tracker 169. The plugin's 25 is the lowest of the thirteen registered runs in worlds with deeds
  (42 to 64 before); random parents' 21 is ordinary (14 to 27). Behind the kit by 0.56 ± 0.10 for each 1,000 turns, the
  widest gap of the thirteen (0.06 to 0.42 before).
- *Is it these twelve seeds?* For it: the same state on the 24 further seeds of the third part served 0.46 for each 1,000
  turns where these twelve have 0.26, which is 2.9 errors apart, a rare draw; all 36 together 0.39 ± 0.04, and random
  parents 0.24 ± 0.02 in the three runs made in the corrected test world. Against it: everything else that evolves did
  better on the very same seeds: the plugin without its aids served 37, without fresh founders 38, small 32, and the
  state without the three newest acts 41, which would have passed the row (+0.21 ± 0.06 over random parents). With the
  three acts it is lower there by 0.17 ± 0.08; over all 36 seeds by 0.07 ± 0.06, not shown. So I think it more likely
  than not that the lead is there and small, and do not know it. The long run has the plugin ahead by 0.69 ± 0.10 on six
  of these seeds, but that is another scale: what counts must come and be served within one third, and a third is three
  times as long there. On those six seeds the short run has +0.19 ± 0.08.
- *The lead has been getting smaller as the acts grew from 10 to 54.* Drawn as a line through the thirteen runs, the lead
  over random parents in this part falls by 0.052 ± 0.016 for every ten acts without the aids, and that holds whichever
  run is left out (0.045 to 0.050 without the sixth, the twentieth or both, at two errors and more). With the aids it reads
  0.045 ± 0.016, but that rests on this very run: without it 0.023 ± 0.018, not told apart from nothing.
- *Safety goes the same way in the living world.* The plugin's players still lose far less health than random parents' or
  the kit's, but there by 3.5 to 3.9 less for every ten acts more, with the aids and without (twelve runs, 19 to 54 acts;
  the sixth did not measure health). With the aids that is past three errors however the scatter between runs is counted;
  without them it is at two. In the other two worlds it leans the same way, by 1.1 to 2.4, and none is past two errors
  once the scatter is counted.
- *Trips led and kinds served* lean the same way. Often most of that is the step from the sixth run to the seventh, but not
  always: without the sixth three lines are still past two errors, all against the kit (kinds served without the aids in
  the living and the steady world, trips led with them in the changing one).
- *Why the pairs do not see such a thing.* By its line three acts would take 0.014 from the newcomers served in the living
  world; the pairs see nothing smaller than 0.14 there. On the same seeds the steps of three or six acts read: 36 to 42
  worse in health lost (+5.9 ± 2.9, looked at afterwards), 42 to 45 shown, only just (+4.2 ± 2.0), and every one since not
  shown, two of them close. "Not shown" of a small step says nothing about the sum of many.
- *What it does not show.* These lines were drawn because a row had failed, they share runs, and much else changed between
  the runs: what is counted, what the aids do, and the test world itself before the sixteenth. They cannot tell the acts
  from the rest. That is asked by itself, below, before any act is added, though the rule fixed for this run would allow
  it.

### The twenty-first registered run: fixed before it starts (2026-12-30)

**Why.** The twentieth left two questions that twelve seeds, or a step of three acts, cannot answer. Is the lead of the
plugin over random parents in serving newcomers in the living world there or not? And do the many acts that nobody gains
anything by in this test world, each too little to be seen, together cost evolution something?

**The two states.**

- *54 acts:* the classes of `6da2828`, as in the twentieth run.
- *17 acts:* the same with 37 acts taken out of the list and nothing else changed (`without-the-thirty-seven.patch`).
  Left are the acts by which a holder can gain something this test world counts, read from what it does with each
  (`ModeledWorld.verb`): push, toss, put, swap, recall, lure, ride, hold, view, follow, give, mimic, soar, bounce, weight,
  beacon and hitch (swap only just: it brings down who hangs or floats). Of the 62 starting abilities the 22 that do one of
  these are left; five of them had shown something as well (`show`), and lose that part. None of the 22 is for helmets or
  tools alone. Of the 37 one has a tiny use that is counted: whoever sits (`perch`) cannot fall in that turn.

This is a measuring instrument and not a proposal: nobody means to take 37 acts away.

**The run.** 24,000 turns, seeds 2501 to 2572, which nobody has used; the plugin with its aids, both states,
`changing-doing`, `living-doing` and `steady-doing`: 432 jobs. In the living world with 54 acts random parents run beside
the plugin in the same job, because they are given as many founders as it had. (A first draft had them run alone; that
would have ended in an error at the first birth.) Each seed once for each state, nothing repeated, nothing tuned. Both
sets of classes were started for 3,000 turns on the development seed 221 with both arms: they run, and the second offers
17 acts and 22 starting abilities. Nothing else was read from that.

**First question: newcomers served in the living world, the plugin with 54 acts less random parents,** last third, seed
by seed, 72 differences. **Shown** if the plugin is ahead by more than two errors, the line of row 3. Shown means that the
lead is there with 54 acts; the twentieth's failed row stays failed whatever comes out.

**Second question: 54 acts less 17,** last third, seed by seed, 72 differences. Four measures are named: **health lost,
trips led, wants met,** and **newcomers served** (changing and living world only).

- With the worlds of a seed averaged first, a change is **shown** past two and a half errors.
- In one world by itself it is **shown in that world** past three. That is asked because what was seen in the lines above is
  in the living world, and an average with worlds of larger numbers would hide it.
- Anything else is **not shown.** Fifteen questions at these lines: if nothing at all were there, one or more would still
  come out shown about one time in ten, or less, since they hang together.

**What follows, fixed here.**

- **If more health lost, fewer trips led, fewer wants met or fewer newcomers served is shown in the second,** over all
  worlds or in one, the price is given for the 37 together and for each ten, and **no further act of any kind is added**
  until something that makes them cost less has been found and has shown it on new seeds, or the owner, told the price,
  wants more all the same.
- **If none is shown,** acts go on being added, and the question is not put again for these 37.
- **If the lead of the first is not shown,** no act is added either way until it is known why.
- A change for the better is reported in the same way.

**Printed and deciding nothing:** the first two thirds, deaths, kinds served, the share of worn items with a proven deed,
ways of doing, abilities in 100 trips, parts in what works, new working shapes. Ways of doing and new shapes must be
expected to be fewer with 17 acts, because there is less to do.

**What it cannot say.**

- *By what way they cost it.* Two things change at once, how many acts there are to draw from and how many of them are idle.
  A new part of an ability is drawn evenly from what can be told or done at its place, so 37 useful acts would crowd out
  finding as well. And 22 of the 37 count as asked for when they are done on a click, and so earn their item offspring
  though they give its holder nothing here. Either could be what costs something.
- *What it would be on a server.* It could be less, because somebody may like what an act does and this world cannot know
  that. It could be more, because nine of the 37 are never done here and so never paid for, and on a server they are.
- *What a 55th act would do.*

**What it can see.** From the spread in the twentieth the errors over all worlds should be about 1.2 for health lost, 0.12
for trips led and wants met and 0.04 for newcomers served, so the lines about 3.1, 0.31 and 0.11. A true change of that size
is shown one time in two; for four times in five it takes 4.1, 0.41 and 0.14. In the living world by itself the errors should
be about 2.5, 0.05, 0.06 and 0.04. The lines above would make 37 acts 0.17 fewer newcomers served there, which would be
shown some nine times in ten, and 4 to 14 more health lost. For the first question the error should be about 0.03, the line
0.065.

**I expect** the first shown, a lead of 0.10 to 0.25. In the second health lost higher with 54 acts by 2 to 9 over all worlds,
rather shown than not; trips led and wants met lower by 0 to 0.6, each about an even chance; newcomers served in the living
world lower by 0.05 to 0.2, about an even chance, and in the changing world not shown.

    # OpenEndedEvolutionTest.main(world, 24000, seed, "SELECTION") for seeds 2501 to 2572 in three worlds, for both states;
    # in living-doing with 54 acts "SELECTION,NEUTRAL" instead

### The twenty-first registered run (2026-12-30)

**In short.** The lead over random parents in the living world is there. And the 37 acts by which nobody gains anything
in this test world, with the 40 starting abilities that do nothing else, do cost evolution something together: more
health lost, fewer trips led, fewer wants met and fewer newcomers served, all shown over all worlds, and ten of the
eleven also in one world by itself. **By the rule fixed beforehand no further act of any kind is added** until something
that makes them cost less has been found and has shown it on new seeds, or the owner, told the price, wants more all the
same.

**The run.** Made once, as fixed (`eff8324`): 432 jobs, all ended cleanly, 504 of 504 rows needed. Nothing was repeated
or tuned. The figures are printed by `reading.py` as committed before the run (`reading.txt`), and were counted again
from the raw output by separate code, which gives the same. The rows and both files are in
`docs/data/open-ended-evolution/registered-2026-12-30-twenty-first/`.

**First question: shown.** In the last third the plugin with 54 acts serves 0.41 newcomers for each 1,000 turns in the
living world and random parents 0.16: +0.25 ± 0.03, 7.7 errors, ahead in 54 seeds of 72 and behind in 7. The failed row
3 of the twentieth stays failed. With the lead found here twelve seeds would fail that row about one time in seven, so a
failure is no surprise. A lead as small as it had (+0.04 ± 0.07) is: it would come some three times in a thousand, and
the two runs lie 2.7 errors apart. I take it for a rare draw and know no other reason.

**Second question: shown, for the worse, in all four measures.** 54 acts less 17, last third, 72 seeds:

| | 17 acts | 54 acts | 54 less 17 | errors | |
|---|---|---|---|---|---|
| health lost | 71.4 | 82.1 | +10.7 ± 1.4 | 7.8 | **shown**, 15 percent more |
| trips led | 6.40 | 4.86 | -1.54 ± 0.13 | 11.5 | **shown**, 24 percent fewer |
| wants met | 20.35 | 19.75 | -0.60 ± 0.15 | 4.1 | **shown**, 3 percent fewer |
| newcomers served | 1.54 | 1.22 | -0.32 ± 0.04 | 7.7 | **shown**, 21 percent fewer |

In one world by itself:

| | changing | living | steady |
|---|---|---|---|
| health lost | +10.2 ± 2.1, shown | +9.1 ± 2.3, shown | +12.8 ± 2.1, shown |
| trips led | -1.68 ± 0.20, shown | -0.51 ± 0.08, shown (40 percent fewer) | -2.43 ± 0.32, shown |
| wants met | -0.59 ± 0.25, not shown | -0.35 ± 0.10, shown | -0.86 ± 0.28, shown, only just |
| newcomers served | -0.39 ± 0.08, shown | -0.24 ± 0.04, shown (37 percent fewer) | none arrive |

**The price for each ten of the 37,** if they all cost the same, against which something speaks (below): 2.9 ± 0.4 more
health lost, 0.42 ± 0.04 fewer trips led, 0.16 ± 0.04 fewer wants met, 0.09 ± 0.01 fewer newcomers served.

**What this says about the runs before.** The fifteenth to the twentieth asked after three or six acts at a time and
mostly found nothing shown, and acts went on being added on the strength of it. Three acts at this price are 0.9 more
health lost, 0.12 fewer trips led and 0.03 fewer newcomers served, and six acts twice that. The errors of the three
largest of those runs were 1.6 to 1.8, 0.14 to 0.20 and 0.06 (the nineteenth in the changing world only). **They could
hardly have shown it.** "Not shown" was true where it was said, and as a ground for going on it was too weak.

**Nor was there no warning.** The fifteenth run did show a cost, only just (+4.2 ± 2.0 health lost for three acts). And
the look of 2026-12-28 ("What the seven acts cost") had already put about a fifth of the finding in the changing world
down to seven acts, had named the two even draws every new act goes into, and had written, for the owner too, that each
batch the model cannot value would take a little more. Acts went on being added all the same, from 31 to 54. What they
cost together should have been asked in a registered run then.

**One of those runs speaks against an even price.** In the changing world, on 144 seeds, the nineteenth found the six
newest of its 51 acts at +0.10 ± 0.14 trips led and +0.06 ± 0.06 newcomers served, where the even price would be -0.27
and -0.06: 2.6 and 2.0 errors apart (health lost fits). So the cost is probably not spread evenly, and the later acts
seem to have cost less than the earlier ones. That is what crowding in an even draw would do: each further entry takes
less than the one before. It is a reading and not shown.

**Deciding nothing.** The cost is there from the first third on. In health lost it grows from third to third (+5.1 ±
0.7, +8.6 ± 1.1, +10.7 ± 1.4) and is not seen to level off. In trips led and wants met it grows to the second third and
stays (-0.90, -1.47, -1.54 and -0.22, -0.61, -0.60). In newcomers served it gets a little smaller (-0.45, -0.34, -0.32).
Fewer worn items have a proven deed (23.9 percent against 26.6, -2.7 ± 1.1 points). With 54 acts fewer kinds are served
(26.9 against 35.3), fewer different abilities are at work in 100 trips (59.7 against 68.8), and slightly fewer parts
are in what works (2.53 against 2.75). More new shapes come to work (92.9 against 55.8) and more ways of doing (31.2
against 28.9), as had to be expected with more to do. Deaths are not told apart over all worlds (+0.007 ± 0.008); in the
steady one they lean to more (+0.023 ± 0.010).

**Against what I expected.** The lead over random parents is at the upper end of what I wrote (0.10 to 0.25). The cost
is larger than I expected in three of the four measures: health lost +10.7 where I wrote 2 to 9, trips led -1.54 where I
wrote 0 to 0.6, newcomers in the living world -0.24 where I wrote 0.05 to 0.2, and in the changing world shown where I
wrote not shown. Wants met lie within what I wrote, at its very end (-0.60; 0 to 0.6).

**What it does not say.**

- By what way the 37 cost it: by how many acts there are to draw from when a reading changes, by the 40 starting
  abilities that went with them (62 against 22, drawn evenly beside the base abilities whenever an item needs a new
  one), or by their being idle and earning offspring all the same.
- That they are worth nothing. This test world counts what is found and what hurts. It cannot count that somebody likes
  to see the land as a small model at their feet. With 17 acts a holder is safer and finds more, and there are far fewer
  different things an ability can do, though more of the holder's abilities do something (13.0 against 11.7 for each
  player in 1,000 turns).
- What it would be on a server.
- How the plugin stands against the hand-made kit with 17 acts: the kit was not in this run.

**What follows.** No act is added, unless the owner, told the price, wants more all the same. Next it is looked into, on
development seeds, by what way the cost comes about, and whether something real that the plugin leaves out of account
can lessen it, without a cap, a quota or a favoured act. What is found then has to show itself on new seeds (from 2601
on).

### The test world is corrected: a click the game had a use for asks nothing of the item (2026-12-31)

**What was wrong.** On a server a click that fed an animal, sheared it, opened a door or lit something was meant for that.
What an ability does only when asked for (a bench, a camp, a seat, the ender chest, the land as a model, a pose) is not done
on such a click and costs nothing (`ServerSurroundings.own`, since round 17). The test world asked the same function and
always told it that the click was a free one. Most clicks there are no free ones: players click on an animal or a thing with
a switch exactly when it is what they want, and use it by that click. So since round 17 the test world has done, on those
clicks, acts that no server would have done, and has paid for them as asked for.

**What is changed.** The test world now says of such a click that the game had a use for it (`ModeledWorld.use`). Free ones
are left: a click on a crop that is not ripe yet, by a player whose item makes it grow. The same click on a fire that is to
be lit is not free, since campfires and candles answer clicks themselves. Nothing else about it is changed.

**The plugin had the same slip in what it counts.** What was asked for by a click counts at once. On a click that fed a cow
an ability that lifts its holder lifted them, which is right, since that may be done on any occasion, and counted as asked
for, which is wrong. From now on a click the game had a use for has asked only for what is done to the clicked thing itself.
What happens on it to the holder (a leap over the cow too, which leaves the cow as it is) or anywhere else no longer counts
at once (`Sense.Report.asked`, which the plugin and the test world share). It counts when the holder goes on to deal with
something it named. It is not put to trial, as what an item does at a jump or a blow is: trials are for occasions that are
no clicks. So an ability that only ever does something to its holder on such clicks earns nothing by it.

Abilities made by hand are as they were: what one does on the click it answers counts at once. Pack Order answers a click on
one's own pet and Twin Doors one on a door, and who has them clicks for that.

**It was corrected because it was wrong,** and before it was known what it does to any figure. What it does is told with
the looks of this round. The registered runs stay as they are. Those from the twelfth (round 17 brought the first act that
has to be asked for) to the twenty-first were made with such acts done on clicks that were not free. The other half is
older: what an evolved ability did on such a click to its holder has counted as asked for since such abilities do anything
to their holders in the test world (2026-12-24), so in the sixth run and all after it.

### By what way the idle acts cost it, and two rules that rest on use (2026-12-31)

**Looks for development, not a registered run.** Seeds 9001 to 9024, set aside for looking and never to be used in a
registered run; the changing and the living world, 24,000 turns, the plugin with its aids, last third, seed by seed. A
star is a difference past two errors. Nineteen states were run to the end on the same seeds and read in ten measures and
two worlds (more were begun and stopped): a few stars come by luck, and what looks best of several is flattered by having
been picked. So nothing here is shown; it says what to ask on new seeds. The rows, the switches (for looking only, no part
of the plugin) and a reading script are in
`docs/data/open-ended-evolution/development-2026-12-31-what-the-idle-acts-cost/`.

**In short.** The idle acts cost what they cost because there are more things a new part may be. Two rules were found that
go by what was of use, and with them players are led to about 30 percent more than without. **They are not shown to make the
idle acts cost less:** on the whole they help about as much where there are none. And there is less variety among what is
worn.

**By what way.** The 37 idle acts (those nobody gains by in this test world) were taken out of one place at a time:

| the idle acts taken out of | trips led (2.54) | newcomers served (1.13) | wants met (15.34) | health lost (79.6) | new working shapes (84.1) |
|---|---|---|---|---|---|
| what a new part may be | +1.34 ± 0.19 * | +0.44 ± 0.08 * | +0.62 ± 0.18 * | -6.0 ± 2.4 * | -33.0 ± 2.5 * |
| the starting abilities | +0.29 ± 0.17 | +0.10 ± 0.10 | +0.14 ± 0.18 | -1.7 ± 2.6 | +7.1 ± 3.3 * |
| both | +1.05 ± 0.13 * | +0.30 ± 0.08 * | +0.35 ± 0.18 | -9.0 ± 2.4 * | -33.3 ± 2.6 * |
| what earns offspring | +0.40 ± 0.17 * | +0.13 ± 0.10 | +0.36 ± 0.21 | -1.3 ± 2.4 | +4.3 ± 3.6 |
| what an item has to recover from | +0.16 ± 0.12 | +0.03 ± 0.07 | +0.10 ± 0.17 | +1.2 ± 2.2 | +1.1 ± 2.8 |

Most of it is the draw of new parts: 37 more things a new part may be, and so fewer that lead anywhere. That idle acts earn
their item offspring when asked for by a click may be a part of it too, perhaps a third and only just seen; that they make
an item rest is none that can be seen. Taking them out is no remedy: it takes the variety with it (two fifths of the new
shapes).

**What was tried against it, leaving every act where it is:**

| | trips led | newcomers served | wants met | health lost | new working shapes |
|---|---|---|---|---|---|
| a new part is half the time one in use near by | +0.61 ± 0.12 * | +0.13 ± 0.10 | +0.51 ± 0.19 * | +3.4 ± 2.2 | -16.2 ± 3.1 * |
| what tells stays telling, what does stays doing | +0.20 ± 0.14 | +0.09 ± 0.07 | +0.37 ± 0.18 * | +5.2 ± 2.6 * (worse) | -12.3 ± 3.3 * |
| unused parts go first | +0.10 ± 0.16 | -0.04 ± 0.10 | +0.03 ± 0.24 | -2.2 ± 2.2 | +0.1 ± 3.0 |
| unused parts and unused abilities go first | +0.54 ± 0.16 * | +0.07 ± 0.10 | +0.23 ± 0.22 | +0.2 ± 3.2 | +3.0 ± 3.1 |

The first two pay with variety and were dropped. Meanwhile the test world was corrected (the section before this one). By
itself the correction is not shown to change any of these measures (trips led +0.18 ± 0.13, newcomers +0.08 ± 0.08, health
lost +2.0 ± 2.1). In the corrected world:

| | trips led (2.72) | newcomers served (1.22) | wants met (15.43) | health lost (81.6) | new working shapes (83.0) |
|---|---|---|---|---|---|
| unused parts and unused abilities go first | +0.67 ± 0.17 * | +0.10 ± 0.09 | +0.50 ± 0.20 * | -4.8 ± 2.4 * | +4.9 ± 3.3 |
| unused abilities alone go first | +0.17 ± 0.15 | -0.04 ± 0.08 | +0.42 ± 0.17 * | -4.9 ± 3.1 | +4.5 ± 3.3 |
| a new ability may be one in use near by | +0.88 ± 0.21 * | +0.19 ± 0.08 * | +0.31 ± 0.30 | +0.7 ± 3.1 | +9.4 ± 3.5 * |

**What the plugin did after these looks** (what became of the two rules stands in the twenty-second and the twenty-third
registered run; what the plugin does now, in `skills/obtuseloot/references/engine-map.md`, 3a):

- *Use it or lose it.* What was of measured use to the parent's holder passes on as it was, and a birth's losses and
  changes fall on the rest first. As many changes as before, and nothing is closed to change.
- *What serves near by may be the new ability.* Where a birth draws a whole new ability, the evolved ones that were of
  measured use around the birthplace are in the draw too, each once. Until now such a draw knew only what was written by
  hand, so what evolution had found could pass from parent to child and no other way. Two parents for one child, tried in
  the fourth round and left out, was something else: there the second parent gave parts whatever they were good for.

Neither is a cap, a quota or a favourite: no act is named anywhere, and both go by what holders did.

**What a review found on the way,** older than both rules: a trial was of everything an ability could do on the occasion,
also of parts that found nothing to do, so an item that only gathered was paid for the speed it might have given (in a
short run 69 of 236 uses by trial). Now what is tried and paid for is what is done. And of two marks left on one block in
one moment the wrong one could be thanked. By themselves, with neither rule, these corrections go with +0.84 ± 0.16 * trips
led, +0.66 ± 0.18 * wants met, +0.15 ± 0.07 newcomers served and -2.2 ± 2.4 health lost, nearly as much as the rules.
Whether an idle act earns by being done together with a helpful one was looked at as well: in five runs, looked at four
times each, one idle deed ever stood above zero, at most at about a tenth of the worth of all deeds together there. That
is left as it is.

**The two rules in the corrected code** (`58e86b6`), with 54 acts and with the 17 that are left without the idle ones
(states "c" in the rows; the rules taken out by the two patches beside them). The commit after it, `22b65cb`, changed whom a
mark thanks when several abilities mark one block at once, and what random parents are given. Six of the runs with both rules
were made again with it. The three in the living world gave the same rows. The three in the changing world went other ways
(one other credit is enough for that), and gave the same rows once the old way of thanking was put back. So the figures here
are those of the commit before; nothing speaks for the other way of thanking being better or worse by them.

| | trips led | newcomers served | wants met | health lost | new working shapes |
|---|---|---|---|---|---|
| 54 acts, neither rule | 3.56 | 1.36 | 16.08 | 79.5 | 88.6 |
| the first rule alone | +0.65 ± 0.20 * | +0.11 ± 0.06 | +0.54 ± 0.19 * | -6.1 ± 2.3 * | +3.6 ± 4.2 |
| both rules | +1.06 ± 0.21 * | +0.28 ± 0.09 * | +0.68 ± 0.23 * | -4.0 ± 2.9 | +10.6 ± 3.5 * |
| 17 acts, neither rule | 4.41 | 1.59 | 16.29 | 71.3 | 49.7 |
| both rules | +1.14 ± 0.24 * | +0.15 ± 0.07 * | +0.47 ± 0.31 | -5.7 ± 2.1 * | +0.6 ± 1.5 |

The gain with 54 acts is there in both worlds for trips led and newcomers served (living world alone: 0.78 to 1.32 trips,
0.41 to 0.61 newcomers). With 54 acts it is one of the later part of a run: in the first third there is none (-0.02 ± 0.16
trips led), while with 17 there is (+0.42 ± 0.16 *). In health lost it is all in the changing world (-8.6 ± 4.0 *; living
+0.6 ± 4.3).

**What the 37 idle acts cost, without the rules and with them** (54 acts less 17):

| | trips led | newcomers served | wants met | health lost | new working shapes |
|---|---|---|---|---|---|
| without the rules | -0.85 ± 0.17 * | -0.23 ± 0.07 * | -0.21 ± 0.22 | +8.2 ± 2.2 * | +38.9 ± 2.6 * |
| with them | -0.93 ± 0.24 * | -0.10 ± 0.10 | -0.00 ± 0.29 | +9.9 ± 3.3 * | +48.9 ± 3.2 * |
| with less without | -0.08 ± 0.32 | +0.13 ± 0.08 | +0.21 ± 0.34 | +1.7 ± 3.4 | +10.0 ± 3.5 * |

**So the price is not shown to be lower.** The condition set by the twenty-first run asks for something that makes the idle
acts cost less, and by these looks this is not it. Two things in the rows point to one side and one to the other. In the living
world the acts cost fewer newcomers with the rules (+0.25 ± 0.11 *): there the rules bring some with 54 acts and none with 17.
In the first third they cost more trips led with them (-0.44 ± 0.15 *). Of so many figures looked at a few pass two errors by
luck. Taken as one, the mean of the four losses, each as a share of what 17 acts reach without the rules, is 11.6 ± 2.4
percent without the rules and 10.4 ± 2.7 with them (-1.3 ± 3.2).

What can be said is something else: the plugin with 54 acts and both rules stands about where the one with 17 acts and
neither stood (trips led +0.21 ± 0.20, newcomers +0.04 ± 0.11, wants met +0.47 ± 0.26, health lost +4.2 ± 2.9), with twice its
new working shapes. That is a price made good and not a price taken away.

**What the rules cost, seen in the same looks.**

- *Variety among what is worn.* Among 100 abilities that do something there are fewer different ways of doing with both
  rules, 26.7 against 29.1 (-2.4 ± 0.9 *, 8 percent). That is so from the first third on (-3.0 ± 0.9 *), before there is
  any gain, and more in the living world (-3.3 ± 1.3 *, 12 percent) than in the changing one (-1.4 ± 1.4). What is of use is
  passed on unaltered more often and handed on near by, so more of what is worn is the same. With 17 acts it is so too (-2.0
  ± 0.8 *), and there the different abilities in 100 trips are fewer as well (-3.9 ± 1.3 *; with 54 acts +1.4 ± 1.6). New
  ways of doing come as often as before (-0.10 ± 0.30).
- *Worn items that do unasked something shown to help.* The first rule alone makes them more (+6.1 ± 2.2 points * on 24
  percent); the second takes that back (-5.8 ± 2.5 *).
- *What is only for show.* No use of it can ever be measured, so under the first rule it is among the first to go: with that
  rule alone shows of particles, sounds, tunes, bursts of light and scattered things are a third or so rarer at the end on
  what is worn. With both rules there are as many as without (94 shows for each run and 94, 85 sounds and 86), but among more
  evolved abilities (865 against 605), so a smaller part of them.
- *What is kept up while worn* was rare and is rarer (1.2 for each run against 2.4 *).
- *The hand-made base abilities* are drawn less where much is in use (in the look at the second rule alone fewer than half
  as many of them came with a birth), and evolved ones more. All of them go on being drawn.

**The comparison with random parents is a fairer one now.** They always had as many items without a parent as the plugin
at that time of its run. They now have as many abilities from near by in the draw as well, picked at random from what is
worn. So copies are drawn as often on both sides, and what the plugin has beyond them is that parents, losses, changes and
what comes from near by all go by use. A lead over them is no longer a lead of the choice of parents alone.

**The hand-made kit is another one too.** It has one ability for each item, so it draws none from near by, but the first
rule holds for it as for the plugin: its ways that were of no use go first. And the test world itself is another than in the
runs up to the twenty-first: what a click asks for, and what a trial pays for. Figures of those runs and of later ones are
not to be set side by side.

### The twenty-second registered run: fixed before it starts (2026-12-31)

**Why.** What an item born to a parent gets has changed since the last run: what was of use passes on first, a new ability
may be one that serves near by, and only what is done is paid for (the section before this one). So it has to be asked on
new seeds whether the rows still hold, whether the two rules do what they seemed to do, what they cost in variety, and
whether the 37 acts nobody gains by cost less with them, which the twenty-first run made the condition for adding more.

**The four states.** All on the code of `22b65cb`.

- *54 acts with the rules:* as it is, the plugin.
- *54 acts without:* a birth is told of no use, and of nothing in use near by (`without-the-two-rules.patch` in this run's
  data folder; the one of the same name in the folder of the looks fits the commit before). Everything else that is new
  stays, so what the review put right is on both sides.
- *17 acts with, 17 acts without:* the same two, with the 37 acts and 40 starting abilities of the twenty-first run taken
  out of the list (`without-the-thirty-seven.patch` there). A measuring instrument, as it was there, and no proposal.

**The run.** Each seed once for each state, nothing tuned; `changing-doing`, `living-doing` and `steady-doing`.

1. *The run as before,* on the plugin: 24,000 turns, seeds 2601 to 2612, all eight arms.
2. *The long run, for row 7,* on the plugin: 72,000 turns, seeds 2601 to 2606, the plugin and random parents.
3. *The rest of the four states:* 24,000 turns, seeds 2601 to 2672, the plugin with its aids only; for 54 acts with the
   rules the seeds 2613 to 2672, since the first part has the others. In the living world random parents run beside that
   state on those seeds too.

Together 36, 18 and 828 jobs. They run on GitHub's machines, as the owner asked for research runs, by a workflow that
builds the four sets of classes from `22b65cb` and the two patches; the workflow is taken off the branch again before review.
A job whose machine fails is started again from its beginning; one that ends in an error of the program is not, and is
reported. Beforehand each set of classes is started there for 3,000 turns on the development seed 221, to see that it runs,
that it has the acts and the rules it should, and that it gives the rows this machine gives. Nothing else is read from
that.

**First: rows 1 to 7 and the rule against the kit,** word for word as in the seventh to seventeenth and the twentieth run and
by the same code, on seeds 2601 to 2612 and on nothing else, row 7 in the long run. With the aids they decide, without them
they are reported just so. A failed row or a "behind" is reported as it is, stays failed whatever the fifth question
says, and what to do about it is the owner's to say. *What they are measured against is not what it was:* random parents
are given as many abilities from near by as the plugin had at that time, taken by lot; the hand-made kit loses its unused
ways first, as the plugin does; and the test world is corrected in what a click asks for and what a trial pays for. So a
row can be compared with its line and not with the figures of earlier runs.

**Second: what the rules do,** 54 acts with them less 54 without, last third, seed by seed, 72 differences. Four measures
are named as in the twenty-first run: **health lost, trips led, wants met,** and **newcomers served** (changing and living
world only). With the worlds of a seed averaged first a change is **shown** past two and a half errors; in one world by
itself past three.

**Third: what they cost in variety,** the same differences over all worlds, shown past two and a half errors: **different
ways of doing among 100 abilities that do something, new ways of doing,** and **new working shapes.** The share is of the
level of 54 acts without the rules over all worlds.

**The two together decide, and nothing else does.** The two rules **stay** if all three hold, and **come out** if one does
not:

- at least one of the four measures is shown for the better over all worlds (one world by itself is not enough);
- none of the four is shown for the worse, over all worlds or in one;
- none of the three of variety is shown lower by a tenth or more.

If they stay and variety is shown lower by less than a tenth, the owner is told the price. If they come out, the plugin of
the first and the fifth question is not the one that is kept, and both have to be asked again of that one, on new seeds.

The tenth is a guard set by hand. The ledger has my own choice that kinds of change at a birth are judged by how often items
lead players and never by diversity. This departs from it, on one side only: variety can cost the rules their place and
cannot earn it. The owner wants both. That the living world loses more than the average (12 percent in the looks, and 5 in
the changing one) is printed, told to the owner, and left out of what decides: a tenth of one world is within the error.

**Fourth: whether the 37 acts cost less with the rules.** One figure decides: the mean of the four losses that 54 acts have
against 17 (health lost, trips led, wants met, newcomers served), each as a share of the level of 17 acts without the
rules, with the rules less without them, 72 differences. The price is **shown to be lower** past two errors below nought.

- **If it is, if none of the four by itself is shown to cost more** (the lines of the second question), **and if the rules
  stay,** the condition of the twenty-first run is met, and acts may be added again, two or three at a time.
- **Otherwise it is not met,** and no act is added unless the owner, told the price, wants more all the same. That holds
  too if the plugin with 54 acts and the rules should stand as high as the one with 17 acts and none: a price made good
  elsewhere is not a lower price. The owner is told both.

One figure and not the best of four, because in the looks newcomers alone would have about an even chance to pass while the
price in trips led, the largest, does not move.

**Fifth: newcomers served in the living world, the plugin less random parents,** 72 seeds, last third. **Shown** past two
errors, the line of row 3, as in the twenty-first run. If the lead is not shown, no act is added either way until it is
known why.

**Printed and deciding nothing:** the four losses by themselves, with the rules less without; variety in one world by
itself; the first two thirds; deaths, kinds served, the share of worn items with a proven deed, abilities in 100 trips,
parts in what works; what the rules do with 17 acts; 54 acts with the rules less 17 without.

**What it cannot say.** Which of the two rules does what: they are asked about together, because they run together. What
they do on a server, where players are not the model's.

**What it can see.** From the looks, and with the steady world as it was in the twenty-first run, the errors over all worlds
in the second question should be about 1.5 for health lost, 0.15 for trips led, 0.14 for wants met and 0.05 for newcomers
served. In the fourth the price is about 12 percent and the error of the difference about 1.9: it is shown lower half the
time if it falls by a third, and four times in five if it falls by nearly half. "Not shown" will not mean that it is the same.

**I expect** rows 1 to 6 to pass with the aids in the changing and the steady world; in the living world row 3 may fail
again, one time in five. Row 7 passes in the long run in all three. Against the kit nowhere "behind". The rules shown for
the better in trips led (+0.5 to +1.3 over all worlds) and rather than not in newcomers served and wants met, health lost
not shown; none for the worse. Ways of doing among 100 shown lower, by 1 to 3; there are about three chances in ten that
it is a tenth or more, and then the rules come out. The other two of the third question not lower. The fourth not met. The
fifth shown, a lead of 0.2 to 0.5.

    ./scripts/run-open-endedness-test.sh changing-doing,living-doing,steady-doing   # TURNS=24000 SEEDS=6 FIRST_SEED=2601, then 2607
    # the long run: OpenEndedEvolutionTest.main(world, 72000, seed, "SELECTION,NEUTRAL") for seeds 2601 to 2606
    # the four states: OpenEndedEvolutionTest.main(world, 24000, seed, "SELECTION") for seeds 2601 to 2672 in three worlds;
    # with 54 acts and the rules only from 2613 on, and in living-doing "SELECTION,NEUTRAL" there
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for the short run and once for the long

### The twenty-second registered run (2026-12-31)

**In short.** The two rules make the plugin better in all four named measures over all worlds: a third more trips led, a
fifth more newcomers served, 6 percent more wants met, each by far more than error, and 5 percent less health lost, which
is just past the line. **And they come out,**
by the line fixed beforehand: among 100 abilities that do something there are 12.2 percent fewer different ways of doing,
and the line was a tenth. They do not make the 37 acts cheaper either, so no act is added. The lead over random parents is
there. Rows 1 to 7 passed.

**The run.** Made once, as fixed (`885d661`; started by `a2123c8`): 882 jobs on twenty of GitHub's machines (run 52907558474),
all ended cleanly, none started again, 936 of 936 rows needed. Nothing was tuned. Beforehand the four sets of classes had
been tried there on seed 221: each ran, had the acts and the rules it should, and gave the rows this machine gives. The
figures are printed by `reading.py` as committed before the run (`reading.txt`), and were counted again from the raw
output by separate code, which gives the same. Everything is in
`docs/data/open-ended-evolution/registered-2026-12-31-twenty-second/`.

**First: rows 1 to 7 and the kit.** For the plugin with the two rules rows 1 to 6 passed in all three worlds, with the aids and
without, and row 7 in the long run in all three (`verdict.md`, `verdict-long.md`). Against the hand-made kit, with the
aids: changing **ahead** (finding 23 percent ahead, health lost 29 percent less), living **not behind** (finding 31 percent
behind, health lost 46 percent less), steady **ahead** (67 percent ahead, 36 percent less). This is the plugin that is not
kept, so by the text above it has to be asked again of the one that is.

What was promised or belongs beside it: without the aids it is ahead of the kit in all three worlds. In the living world it
meets fewer wants than the kit, with the aids -0.76 ± 0.16 of 6.50 and without them -0.62 ± 0.15; wants met do not count in
the rule against the kit. *Growth,* that abilities get larger over the run, has not been judged since the owner answered on
it (2026-12-24); it would have failed in all three worlds with the aids, as in most runs before.

**Second: what the rules do.** 54 acts with them less 54 without, last third, 72 seeds:

| | without | with | difference | errors | |
|---|---|---|---|---|---|
| health lost | 82.9 | 78.7 | -4.2 ± 1.5 | 2.8 | **shown**, 5 percent less |
| trips led | 5.72 | 7.72 | +2.00 ± 0.14 | 13.8 | **shown**, 35 percent more |
| wants met | 20.34 | 21.53 | +1.19 ± 0.15 | 8.1 | **shown**, 6 percent more |
| newcomers served | 1.34 | 1.62 | +0.28 ± 0.05 | 5.5 | **shown**, 21 percent more |

In one world by itself trips led are shown in all three, wants met in the changing and the steady world, newcomers in the
changing one. Health lost is lower in each and shown in none. Nothing is shown for the worse.

**Third: what they cost in variety.**

| | without | with | difference | errors | |
|---|---|---|---|---|---|
| different ways of doing among 100 abilities | 28.9 | 25.4 | -3.5 ± 0.4 | 8.4 | **shown, 12.2 percent lower** |
| new ways of doing | 9.78 | 9.81 | +0.04 ± 0.14 | 0.3 | not shown |
| new working shapes | 90.9 | 100.8 | +9.9 ± 1.7 | 5.7 | **shown**, 11 percent more |

The first is lower in every world: by 13 percent in the changing, 17 in the living and 7 in the steady one.

**So the two rules come out as they stand.** One of the three conditions does not hold. The tenth was set by hand, and the
result lies 2.2 points past it with an error of about 1.4, so on other seeds it could have fallen on the other side. That is
no reason to move it now.

**Fourth: the 37 acts are not cheaper.** The mean of the four losses is 14.5 ± 1.1 percent without the rules and 14.8 ± 1.3
with them, +0.3 ± 1.5: not shown, and here with an error small enough to say that the price did not fall by more than about
a fifth. **The condition of the twenty-first run is not met.** Without the rules its price is found again on these seeds:
11.4 more health lost, 1.34 fewer trips led, 0.46 fewer wants met, 0.35 fewer newcomers served.

**Fifth: the lead over random parents is shown.** In the living world the plugin serves 0.53 newcomers and random parents
0.22, +0.31 ± 0.03, 9.7 errors. That is with random parents copying what is worn near by as often as the plugin does.

**Looked at afterwards, deciding nothing: is there less, or is it spread otherwise?** In the raw output stands how many
different ways of doing are at work in the whole world at a time. **There are more of them with the rules,** 154 against 142
(+11.4 ± 1.6), and more different shapes (374 against 313). Of the acts that are worn at all often only `give` is worn
clearly less (9 for each run against 12; `after-the-run.txt`). What is only for show or gives
nobody anything is worn more often than without the rules (928 for each run against 748), and what gives somebody something
far more often (1,167 against 749), because half as many evolved abilities again are worn (854 against 588). So there is
more to be found in the world as a whole, and what one meets is more often one of the common ones. The line was drawn for
what one meets. Whether that or the whole is the variety the owner wants is the owner's to say.

**What I had expected, and got wrong.** I gave three chances in ten that variety would fall by a tenth or more, and it did.
I expected health lost not shown, and it is, for the better. Row 3 in the living world, which I gave one chance in five to
fail, passed. The rest came as written; trips led gained more than the range I gave (+0.5 to +1.3; it is +2.0), because the
looks had left the steady world out, where the gain is largest.

**What is done next, fixed before it is done.** The two rules were asked about together. Each is now looked at alone, on these
same 72 seeds, against the 54 acts without either: a look, since the seeds are used, that decides only which is asked about
on new ones. *The candidate is the rule that loses less in ways of doing among 100, if by itself it brings at least half of
the gain in trips led; else the other, if that one does; else none.* It then has to pass the same three conditions, with
the same tenth, on seeds nobody has used, beside the state with neither rule, and with rows and kit for what is kept.
Nothing of this round goes to `main` before that.

### Each of the two rules by itself (2026-12-31)

**In short.** Each helps by itself. The second, *what serves near by may be the new ability,*
brings most of the gain. The first, *use it or lose it,* brings less than a third of it and costs as much variety. By the
choice fixed beforehand the second is the candidate. The first is taken out of the plugin.

The same 72 seeds (2601 to 2672), the same code (`22b65cb`), 54 acts, one of the two rules taken out by a patch each time;
432 jobs on GitHub's machines (run 52913561379), all ended cleanly. Less the 54 acts with neither, last third, over all
worlds:

| | neither | use it or lose it | what serves near by | both |
|---|---|---|---|---|
| trips led | 5.72 | +0.60 ± 0.15 (10 percent) | +1.24 ± 0.14 (22 percent) | +2.00 ± 0.14 (35 percent) |
| wants met | 20.34 | +0.47 ± 0.15 | +0.65 ± 0.14 | +1.19 ± 0.15 |
| newcomers served | 1.34 | -0.06 ± 0.05 | +0.14 ± 0.05 | +0.28 ± 0.05 |
| health lost | 82.9 | -3.4 ± 1.6 | -3.2 ± 1.4 | -4.2 ± 1.5 |
| different ways of doing among 100 | 28.9 | -1.54 ± 0.42 (5 percent) | -1.29 ± 0.46 (4 percent) | -3.51 ± 0.42 (12 percent) |
| new working shapes | 90.9 | +1.7 ± 1.9 | +6.9 ± 1.5 | +9.9 ± 1.7 |

- **The choice** was: the one that loses less in ways of doing among 100, if by itself it brings at least half of the gain in
  trips led; else the other, if that one does. The second loses less and brings 62 percent. That it loses less is within
  the error (0.25 ± 0.45), but it does not hang on that: the first brings 30 percent and could not have been chosen.
- **In the living world** the first by itself loses 10 percent of the ways of doing (-2.9 ± 0.7) and gains no trips that
  could be told from chance; the second loses 3 percent (-0.7 ± 0.8) and leads a third more trips (+0.27 ± 0.07).
- **In the other two worlds it is the second that loses more:** 7 percent in the changing one (-2.0 ± 0.8) against 4 (-1.3 ±
  0.7), and 4 percent in the steady one (-1.1 ± 0.7) against 2 (-0.5 ± 0.8).
- **What going without the first costs,** both less the second alone: 0.76 ± 0.14 trips led, 0.54 ± 0.13 wants met and 0.14 ±
  0.04 newcomers served. It gives back 2.2 ± 0.4 ways of doing among 100.
- **Together they serve more newcomers than the two gains added up,** by 0.20 ± 0.07, three errors. In the other measures no
  such thing can be seen.
- These seeds have been used, and the second is the better of two on them. What it does has to be shown on new ones.

**What was taken out.** All that only the first rule needed: the note of which *part* of an ability had been of use, in
the plugin, in its saved state and in the test world, and the kit's losing its unused ways first. What the review of the
looks had put right stays: only what was done this time is tried and paid for, whoever left a mark that was read and
replaced in one tick is known, a click the game had a use for asks nothing of the item, and random parents have as many
of others' abilities in the draw as the plugin. With the first rule gone the code gave, letter for letter, the rows and the
detailed output of the patched one in all six jobs compared (seeds 2601 and 2650, three worlds). After that one thing more
was simplified, which draws other random numbers with the same chances: which abilities a birth changes is again drawn for
each by itself.

### The twenty-third registered run: fixed before it starts (2026-12-31)

**Why.** The twenty-second run took two rules out together because of what they cost in variety. The one that seemed better
by itself is asked about here on seeds nobody has used, and so are the rows, the kit and the lead over random parents,
which have to be asked again of whichever plugin is kept. **It is a second attempt** at a rule for births, with one
candidate, the same measures and the same lines. If it fails there is no third in this round.

**The two states,** both on the code of `a2c9609`.

- *With the rule:* as it is. A birth that draws a whole new ability has the evolved abilities that were of use around
  there in the draw too.
- *Without it:* a birth is told of nothing near by (`without-near-by.patch` in this run's data folder). That is the plugin
  as it was before this round, with what the reviews put right.

**Changed after the trial and before the run.** This text first named `6115c0a`, and the trial on seed 221 was made with that.
A reviewer then found that the patch left the rule in where the test world draws a birth again (the arms `small` and
`frozen`, which decide nothing here), and that on a server an item could still go unthanked for its mark when another
ability of the reader's item had marked the same block anew (which takes a first one with charges of its own, as the whole
item rests otherwise). Both are put right, what is done about a job that ends in an
error is said below, and the trial is made again. Nothing of the run itself had been started.

**The run.** Each seed once for each state, nothing tuned; `changing-doing`, `living-doing` and `steady-doing`.

1. *The run as before,* on both states: 24,000 turns, seeds 2701 to 2712, all eight arms.
2. *The long run, for row 7,* on both: 72,000 turns, seeds 2701 to 2706, the plugin and random parents.
3. *The rest:* 24,000 turns, seeds 2713 to 2772, on both, the plugin with its aids only; in the living world random parents
   beside it.

Together 72, 36 and 360 jobs, on GitHub's machines by the same workflow, which is taken off the branch before review. A job
whose machine fails is started again from its beginning; one that ends in an error of the program is not, and is
reported. Its seed is then left out everywhere in both states. If that takes more than two seeds, or one of the first
twelve, nothing has been shown and the rule comes out. Beforehand each set of classes is started there for 3,000 turns on the development seed 221, to see that it
runs, has the rule it should, and gives the rows this machine gives.

**First: rows 1 to 7 and the rule against the kit,** word for word as before and by the same code, on seeds 2701 to 2712,
row 7 in the long run, **for the state that is kept.** With the aids they decide, without them they are reported just so. The
other state's are reported beside it and decide nothing. A failed row or a "behind" is reported as it is and stays failed.

**Second: what the rule does,** with it less without, last third, seed by seed, 72 differences: **health lost, trips led,
wants met,** and **newcomers served** (changing and living world only). With the worlds of a seed averaged first a change is
**shown** past two and a half errors; in one world by itself past three.

**Third: what it costs in variety,** the same differences over all worlds, shown past two and a half errors: **different ways
of doing among 100 abilities that do something, new ways of doing,** and **new working shapes.** The share is of the level
without the rule over all worlds.

**The two together decide, and nothing else does.** The rule **stays** if all three hold, and **comes out** if one does not:

- at least one of the four measures is shown for the better over all worlds (one world by itself is not enough);
- none of the four is shown for the worse, over all worlds or in one;
- none of the three of variety is shown lower by a tenth or more.

If it stays and variety is shown lower by less than a tenth, the owner is told the price. If it comes out, the plugin that is
kept is the one without it.

**Fourth: newcomers served in the living world, the plugin less random parents,** 72 seeds, last third, for the state that is
kept. **Shown** past two errors. If it is not, no act is added until it is known why. The other state's is printed.

**Not asked again: whether acts may be added.** The condition of the twenty-first run was not met by both rules together, and
one of them cannot be said to have met it. It stays not met, whatever comes out here, unless the owner, told the price,
wants more all the same.

**Printed and deciding nothing:** variety in one world by itself; the first two thirds; deaths, kinds served, the share of
worn items with a proven deed, abilities that do something, abilities in 100 trips, parts in what works; and (`worn.py`)
how many different ways of doing and shapes are at work in the whole world at a time, and what is worn at the end.

**I expect** the rule to stay. Trips led better by 0.9 to 1.6 over all worlds and shown; wants met by 0.3 to 1.0 and shown;
newcomers by 0.05 to 0.25, shown rather than not; health lost lower and rather not shown; none for the worse. Ways of
doing among 100 lower by 0.3 to 2.3, as likely shown as not, and a tenth or more about one time in a hundred. New working
shapes higher. Rows 1 to 6 pass with the aids in the changing and the steady world, and in the living one row 3 may fail,
one time in five; row 7 passes in the long run in all three. Against the kit nowhere "behind". The lead over random parents
shown, 0.2 to 0.4.

    # OpenEndedEvolutionTest.main(world, 24000, seed) for seeds 2701 to 2712, (world, 72000, seed, "SELECTION,NEUTRAL") for
    # 2701 to 2706, (world, 24000, seed, "SELECTION") for 2713 to 2772 and in living-doing "SELECTION,NEUTRAL"; both states
    ROWS=directory-with-the-files ./scripts/run-open-endedness-test.sh               # the verdict, once for each state and each length

### The twenty-third registered run (2026-12-31)

**In short.** **The rule stays:** what serves near by may be the new ability. On seeds nobody had used the plugin with it leads
a fifth more trips, serves a tenth more newcomers and spares its holders 5 percent of the health they lose. **Its price is
variety:** among 100 abilities that do something there are 8.4 percent fewer different ways of doing, against a line of a
tenth. The lead over random parents is there. **One row failed:** row 4 in the living world, with the aids: what items lead
their holders to is nearly all taken back by what these no longer come upon alone. It fails without the rule as well, and
the rule adds to that loss.

**The run.** Made once, as fixed (`a2c9609`; started by `bc35892`): 468 jobs on twenty of GitHub's machines (run 52919945307),
all ended cleanly, none started again, 576 of 576 rows needed. Nothing was tuned. Beforehand both sets of classes had been
tried there on seed 221, in every arm, and gave what this machine gives. The figures are printed by `reading.py` as
committed before the run (`reading.txt`), and were counted again from the raw output by separate code, which gives the
same. Everything is in `docs/data/open-ended-evolution/registered-2026-12-31-twenty-third/`.

**Second question: what the rule does.** With it less without, last third, 72 seeds, over all worlds:

| | without | with | difference | errors | |
|---|---|---|---|---|---|
| health lost | 82.2 | 77.9 | -4.2 ± 1.5 | 2.8 | **shown**, 5 percent less |
| trips led | 5.76 | 6.88 | +1.12 ± 0.14 | 8.0 | **shown**, 19 percent more |
| wants met | 20.44 | 20.81 | +0.37 ± 0.16 | 2.3 | not shown |
| newcomers served | 1.38 | 1.52 | +0.14 ± 0.05 | 2.6 | **shown**, only just, 10 percent more |

In one world by itself trips led are shown in the changing and the steady world and wants met in the steady one. In the
living world nothing is shown by itself (trips led +0.20 ± 0.07, 2.9 errors where 3 are asked). Nothing is shown for the
worse; wants met in the changing world go down, -0.31 ± 0.27.

**Third question: what it costs in variety.**

| | without | with | difference | errors | |
|---|---|---|---|---|---|
| different ways of doing among 100 abilities | 29.5 | 27.0 | -2.5 ± 0.4 | 6.4 | **shown, 8.4 percent lower** |
| new ways of doing | 10.03 | 9.80 | -0.23 ± 0.15 | 1.5 | not shown |
| new working shapes | 92.9 | 98.5 | +5.5 ± 1.6 | 3.5 | **shown**, 6 percent more |

The first is lower by 8 to 9 percent in every world by itself, and by more from third to third of the run (-1.2, -2.0, -2.5).
In the long run, six seeds and deciding nothing, it is lower by 6 percent over all worlds and by 16 in the living one (-4.8 ±
1.2 of 30.9). The gain in new working shapes is not to be seen there any more (-1.8 ± 6.3), new ways of doing are 7 percent
fewer (-0.25 ± 0.10), and trips led are 9 percent more (+0.76 ± 0.36). So over a longer time the rule may gain less and cost
more than the figures it was judged by.

**So the rule stays.** All three conditions hold. The third by little: 8.4 ± 1.3 percent, 1.2 errors from the tenth. The look
on the seeds before had found 4.5 percent for the same rule. It had been picked there, in part for costing less, so the figure
to go by is this one.

**First question, for the plugin that is kept** (seeds 2701 to 2712; `verdict-with-the-rule.md`, `verdict-long-with-the-rule.md`):

| | changing | living | steady |
|---|---|---|---|
| rows 1 to 6, with the aids | all passed | **row 4 failed,** the others passed | all passed |
| rows 1 to 6, without the aids | all passed | all passed | all passed |
| row 7, the long run | passed | passed | passed |
| against the kit, with the aids | **ahead** (trips led +7 percent, level; health lost -28) | **not behind** (trips led -30 percent; health lost -37) | **ahead** (+51; -29) |
| against the kit, without the aids | ahead (+19; -24) | not behind (-35; -34) | ahead (+49; -24) |

Wants met, which do not count in the rule against the kit, are fewer than the kit's in the changing (-1.9 ± 0.7) and the living
world (-0.9 ± 0.3), with the aids, and more in the steady one (+1.7 ± 0.6). *Growth,* not judged, would have failed in all
three.

The other state, without the rule, decides nothing (`verdict-without-the-rule.md`, `verdict-long-without-the-rule.md`): the same
row 4 fails in the living world with the aids, all other rows pass, row 7 in the long run too. Against the kit with the
aids it is ahead (trips led +3 percent, level; health lost -24), not behind (-44; -30) and ahead (+31; -25).

**The failed row.** Row 4 asks that trips led and wants met are both clearly more than with random parents and with redrawn
abilities, past two errors each. Trips led are, by far (0.98 against 0.09 and 0.01). Wants met are not, on these twelve seeds:

| Living world, with the aids, last third | with the rule | without it |
|---|---|---|
| wants met, more than random parents | +0.27 ± 0.22 (**1.2**) | +0.28 ± 0.12 (2.3) |
| wants met, more than redrawn abilities | +0.13 ± 0.21 (**0.6**) | +0.20 ± 0.13 (**1.6**) |

It is the first time that row fails for the plugin with its aids in a world with deeds. Without the aids the same part
failed there in the seventeenth run (1.98 errors against redrawn abilities).

**Why it failed: what items lead to is nearly all taken back by what their holders no longer come upon alone.** Wants met are
those an item led to and those come upon alone. Living world, with the aids, the same twelve seeds:

| | the plugin | random parents | redrawn abilities | the plugin less redrawn |
|---|---|---|---|---|
| led to | 0.98 | 0.09 | 0.01 | +0.97 ± 0.13 |
| come upon alone | 4.41 | 5.03 | 5.26 | -0.85 ± 0.15, **16 percent fewer** |

Over all 72 seeds the plugin's holders come upon 0.48 ± 0.05 fewer alone than those of random parents. The same loss, against
redrawn abilities, with the aids, twelve seeds a run: 2 to 4 percent in the seventh to the fifteenth run, 7 to 8 in the
sixteenth, seventeenth and twentieth, 12 in the twenty-second (with both rules), 16 now, and 11 now without the rule. **It has
grown.** In the other two worlds it is larger still (19 percent in the changing, 23 in the steady one), but there many
more are led to (6.5 and 12.5), and some of those the holder would probably have met alone a little later.

**The rule adds to it.** Over all worlds and 72 seeds it leads to 1.12 more wants and lets holders come upon 0.75 ± 0.09 fewer
alone; that is why wants met are not shown. In the living world the second is 0.14 ± 0.06.

*What takes it:* mostly **views that begin unasked,** in which a holder looks on from elsewhere and does not walk. They had been
suspected since the seventeenth run. A look at these same seeds, made after this run and told below ("What holders come upon
alone"), finds 13 percent of the holders' time in them; without them the loss is 4 percent and not 16.

*How much twelve seeds can say.* Random parents ran on all 72 seeds, and against them the plugin does meet more wants, +0.50 ±
0.07, seven errors; twelve seeds would miss a lead of that size one time in five. Redrawn abilities ran on the twelve only,
where they meet 0.14 ± 0.07 more than random parents do. Were the lead over them some 0.36, twelve seeds would miss it about
every second time. So the row is too weak to tell a small lead from none, and **whether the plugin meets more wants there
than redrawn abilities is not known from this run.** The next registered run has to ask it on enough seeds.

**Fourth question: the lead over random parents is shown.** In the living world, 72 seeds, the plugin serves 0.56 newcomers
for each 1,000 turns and random parents 0.21, +0.35 ± 0.04, 9.7 errors. Without the rule it is +0.28 ± 0.03, also shown.

**Printed and deciding nothing.** In the whole world more different ways of doing are at work at a time, 151 against 144 (+7.3 ±
1.5), and more shapes (358 against 318; `worn.txt`). So, as with both rules, there is more to be found, and what one meets
is more often one of the common ones. Nearly half as many evolved abilities again are worn (866 against 595). Of the acts
worn at all often only `give` is worn clearly less (9 for each run against 13). Evolved abilities that do something for a
holder come half as often again. Kinds served go up by 1.5 ± 0.4 of 30; abilities in 100 trips go down by 2.1 ± 0.8, 2.5 errors.

**What I had expected, and got wrong.** Wants met shown: they are not. Health lost rather not shown: it is, for the better.
Ways of doing lower by 0.3 to 2.3: it is 2.5, and a tenth or more, which I had given one chance in a hundred, came near.
A row failing in the living world, but row 3, not row 4. The rest came as written.

**What follows.** The rule goes to `main` with the corrections that were found on the way. The owner is told the price and can
have it taken out again. The condition of the twenty-first run stays not met, so no act is added. What keeps holders from
coming upon things alone was looked at next.

*Checked* by an independent reader, who counted everything again. The figures held but for one: the first version put the wants
met alone at 5.1 instead of 4.4 and called the failed row a likely unlucky draw. It also left the long run out.

### What holders come upon alone: a look, written down before it is made (2026-12-31)

**Why.** Row 4 failed in the living world because the plugin's holders come upon 16 percent fewer wants alone than those with
redrawn abilities. Views that begin unasked are suspected. **A look at seeds that have been used; it decides nothing.**

1. *Where the time goes.* The jobs of the twenty-third run on seeds 2701 to 2712, both states, all arms, with the counter of
   2026-12-30 in the test world, which only counts: every row has to come out as it was. What each holder's turns went to in
   the last third: walking, walking to what an item led to, looking on from elsewhere (asked or not), hanging, resting.
2. *What it costs.* The plugin with its aids on seeds 2701 to 2736, in a test world where a view nobody asked for never begins:
   it takes no time and keeps nobody out of reach either. Against the same seeds of the run: wants come upon alone, wants
   met, trips led, health lost. That is the most that could be won by doing something about such views.

**I expect** 6 to 14 percent of the plugin's time to go to unasked views, about 1 of redrawn abilities', more with the rule than
without. Without such views about half of the loss gone, and health lost a little up.

**What came of it** (run 52926041614 on GitHub's machines, made as written by `37ec532`; 180 jobs, all ended cleanly; the 72 counted
jobs gave every row of the run again to the last digit; `reading.txt` in
`docs/data/open-ended-evolution/look-2026-12-31-what-holders-come-upon-alone/`).

**Views nobody asked for take an eighth of the time of the plugin's holders in two of the three worlds.** Last third, seeds 2701
to 2712, with the rule, percent of all turns, with the lowest and the highest seed:

| | the plugin | random parents | redrawn abilities |
|---|---|---|---|
| changing | 12.2 (3.7 to 37.3) | 4.2 | 0.2 |
| living | 13.1 (1.7 to 36.7) | 2.5 | 0.1 |
| steady | 7.5 (2.9 to 19.8) | 5.4 | 0.2 |

After the seventeenth run it was 6 to 7 with 51 acts. That there are more with the rule than without is not shown (+5.2 ± 3.5, +4.6 ± 2.0
and -2.2 ± 2.1 points). Walking to what an item led to takes 0.3 to 4 percent, everything else hardly anything.

**They are the larger part of what is lost in the living world.** The plugin where such views never begin, less the plugin as it
is, seeds 2701 to 2736:

| | changing | living | steady | all worlds |
|---|---|---|---|---|
| come upon alone | +1.58 ± 0.28 | +0.43 ± 0.06 | +0.90 ± 0.27 | +0.97 ± 0.15, 7 percent more |
| trips led | +0.29 ± 0.37 | +0.18 ± 0.08 | +1.58 ± 0.54 | +0.68 ± 0.24, 10 percent more |
| wants met | +1.87 ± 0.39 | +0.61 ± 0.11 | +2.49 ± 0.39 | +1.65 ± 0.20, 8 percent more |
| health lost | +6.9 ± 3.1 | +11.9 ± 3.5 | +7.9 ± 3.1 | **+8.9 ± 2.1, 11 percent more** |
| ways of doing among 100 | +2.9 ± 0.9 | +0.8 ± 1.0 | +0.7 ± 1.0 | +1.5 ± 0.5, 5 percent more |

In the living world the loss against redrawn abilities falls from 16 percent to 4, and wants met, on which row 4 failed, stand at
+0.88 ± 0.13 more than theirs instead of +0.13 ± 0.21. In the changing world about half of the loss goes, in the steady one a
fifth; the rest there is not explained by views.

**And they are a part of the plugin's safety.** Without them its holders lose 11 percent more health. Nothing strikes somebody who
looks on from elsewhere. So a part of what the plugin is ahead of the kit in safety (28 to 37 percent less health lost) is
time in which its holders are not in the game. That speaks against the plugin, and no registered run so far has taken it into
account.

**What this does and does not say.** It is a look at used seeds, and the most that could be won: a remedy would keep some of the
views. The players of the test world never sneak out of a view, as real ones can, so on a server it should be less; how much
less nobody has measured. What I had expected held for the time spent; the loss that goes is three quarters in the living
world and not half, and health lost goes up more than a little.

### Time out of the game counts for nothing: a development look, written down before it is made (2026-12-31)

**What was changed** (`4460ae2`). Trials compare how the five seconds after an occasion go with an answer and without one. Whoever
looks on from elsewhere is a spectator, whom nothing strikes, so a view was shown to spare health for as long as it lasted.
Now the clock of a trial stands still while its holder is a spectator, and what changes meanwhile (health that comes back)
counts neither for the deed nor against it. No deed is given a worth by hand and none is named: a view may still earn by
what is different once its holder is back, and a hang, a leap or a push are tried as before.

In the same commit crouching out of an unasked view counts against the ability, as the owner decided. **The players of the test
world never crouch out of one, so nothing below says anything of that rule.** How often real players would is not known, and
no number is made up for it.

**The look.** Development seeds 9001 to 9024, which are in no registered run; three worlds; the plugin with its aids; before
(`963b322`) and after; with the counter of 2026-12-30. It decides whether a registered run is made, and nothing else.

**I expect** unasked views to take clearly less of the time (from about 11 percent to under 5), more wants come upon alone and met, and
health lost to go up, by no more than the 11 percent it does where such views never begin. If the time in unasked views does
not fall, the change does not do what it is for and is looked at again. If health lost goes up by more than that, or trips led
fall, it takes something else along, and that is looked for before anything is registered.

**The first look and why it is made again.** It was made on `4460ae2` (run 52942826166; `first-look/`). Unasked views went from
7.1 to 6.5 percent of the time (-0.60 ± 0.53): not shown to fall, so the expectation above failed. Afterwards a review found two
faults in how the time away was left out. One was mine from after the look and never ran in it; the other is on the server only.
A third was in the look itself: an occasion that bears a later tick than the view that follows from it was watched up to 30 ticks
too long. All are mended in `2497ddd`, and the look is made again on that, on the same development seeds, with nothing else changed.
The expectation stays as written, and I now expect it to fail again, for the reason given with the result.

**Result of the second look** (run 52948735604, commit `eb9c2d7`, 144 jobs, all ended cleanly; the 72 jobs of the state before gave the
same rows as in the first look). Third 3, 24 seeds; the error is over seeds.

| After less before | changing | living | steady | all three |
|---|---|---|---|---|
| % of time in unasked views | -1.64 ± 0.81 | -1.28 ± 0.92 | +0.70 ± 1.28 | -0.74 ± 0.52, from 7.1 to 6.4 |
| come upon alone | -0.03 ± 0.19 | +0.00 ± 0.06 | -0.09 ± 0.24 | -0.04 ± 0.10 |
| trips led | +0.85 ± 0.26 | -0.05 ± 0.12 | -0.18 ± 0.45 | +0.21 ± 0.21 |
| wants met | +0.82 ± 0.25 | -0.05 ± 0.11 | -0.27 ± 0.49 | +0.17 ± 0.21 |
| health lost | +2.73 ± 1.99 | -2.26 ± 3.26 | +0.28 ± 3.55 | +0.25 ± 1.69 |
| ways of doing among 100 | -1.26 ± 1.15 | -0.46 ± 0.81 | -0.21 ± 1.24 | -0.64 ± 0.60 |

**The credit is gone.** At the end of the 72 runs before, 63 of 415 deeds that look from elsewhere were shown to help their holder's
health. After, none of 370; four are shown to harm it (`deeds-that-look-from-elsewhere.txt`).

**The time is not shown to go, so what I expected did not come true.** Not under 5 percent, no more come upon alone, no more health
lost. That credit was wrong, but it is not what the views live on. Over all worlds nothing is shown to be better or worse. In the
changing world trips led and wants met stand 3.3 errors higher; that is one world of three on used seeds, among dozens of
comparisons, and nothing is claimed from it.

**What they do live on is not settled.** Four seeds, two worlds, counted on the classes of the first look
(`what-items-with-views-live-on.txt`, with its patch): most abilities with an unasked view also tell of something, and are
paid when their holder deals with that thing, at about the rate of abilities that only tell (in the living world 0.9 against 1.4
trips led and 24.5 against 16.2 credits in passing, for each 1,000 times one was counted as worn). The view comes along with the
telling. Items with a view are 12 and 14 percent of those worn, with random parents 18 and 14; time in views is 4.3 and 2.6
percent against 4.8 and 2.5, and differs up to eightfold from seed to seed. Four seeds do not overturn what eighteen runs
showed on 2026-12-30, that the plugin's holders spend 3.6 points more of their time in views than those of random parents.

**No registered run is made of this, and row 4 stays failed.** The plan was to ask row 4 in the living world anew once views earn less.
Wants met there did not move (-0.05 ± 0.11), so a new run would only draw the same lot again. The change stays because the credit
was wrong, not because anything got better by it. What an unasked view takes from its holder, time, is still measured by
nothing in the trials; what now speaks against one is its holder crouching out, which only real players do.

### How often would players have to crouch out of a view? A development look, written down before it is made (2026-12-31)

**Why.** Crouching out of a view nobody asked for counts against the ability (owner). It is the only thing that speaks against such a view,
and the players of the test world never do it. How often real players will is not known, and no number is claimed for it here. What can be
found out is what the rule does if they do it seldom, now and then, or always.

**What is run.** Development seeds 9001 to 9024, three worlds, 24,000 turns, the plugin with its aids as it is on `main`, and a test world in
which a player crouches out of a share of the views nobody asked for: none, 0.1, 0.3 or all of them, drawn for each view by itself. They do it at
their next turn, unless the eyes are on their way home by then, and it costs them two seconds: the rest of the turn the view began in, and
the way they would have gone in the next. Each share is run twice: with the crouch
counting as on a server, and with it ignored. **The rule's effect is the difference between those two;** against a world where nobody
crouches, the time that is saved by leaving early would be taken for it. 504 jobs. The crouching and the counter are a patch
(`docs/data/open-ended-evolution/development-2026-12-31-crouching-out/crouching-out.patch`) and not in the test world on `main`.

**What it can decide.** Nothing in the plugin is changed by it and no number is tuned to it. One crouch weighs as much as one plain use, which was
Claude's choice; if the rule is not shown to make such views fewer even at 0.3, the owner is told so together with what the choice is.

**Seen before this was written:** one seed (9001, living world). With nobody crouching it gives the stored row to the last digit. With all views
crouched out of, 554 began in the last third where it counts and 2,070 where it is ignored; so much is known of the direction.

**Begun a second time.** It was started once before (`93f87a6`, run 52976550457). While it ran, a review found that a view of an ability with two
acts that look from elsewhere was counted twice, that the time taken by a view somebody leaves was not counted, and that leaving cost no
way at all. That is mended above and in the patch, and **nothing of that run was read.** The expectations below stand as they were written before
it; only the one seed was run again (as first counted it
had shown 885 against some 26,600, so one seed says little about the size).

**I expect,** the rule against the same crouching ignored, over all worlds: at 1, views begun fewer by more than half; at 0.3, fewer, shown; at 0.1, not
shown. Wants met more at 1, by less than half a want, and not shown at 0.3 and 0.1. Health lost not shown to change, as those who leave a view are
in the game either way. Ways of doing not shown to change.

**Result** (run 52977437972, commit `fa3d29b`; 504 jobs, all ended cleanly; with nobody crouching all 216 rows are the stored ones to the last digit;
the main figures counted again from the raw output by separate code, with the same result; `reading.txt`). Third 3, 24 seeds, all three worlds, the
rule against the same crouching ignored:

| Share of the views crouched out of | 0.1 | 0.3 | all |
|---|---|---|---|
| views begun unasked, for each player in 1,000 turns | 13.3 to 6.1, **-54%** (4.8 errors) | 14.6 to 4.1, **-72%** (9.5) | 31.0 to 2.5, **-92%** (10.7) |
| percent of the time they took | 6.4 to 3.4 (5.0) | 5.9 to 2.1 (8.1) | 3.1 to 0.3 (10.7) |
| wants met | +0.43 ± 0.13 (3.2) | +0.72 ± 0.14 (5.2) | +0.65 ± 0.18 (3.7) |
| trips led | +0.19 ± 0.14 | +0.23 ± 0.19 | +0.44 ± 0.24 |
| health lost | +4.8 ± 2.6 (1.9) | +4.4 ± 3.2 (1.4) | +2.8 ± 2.3 (1.2) |
| ways of doing among 100 | +0.5 ± 0.8 | -1.0 ± 0.6 | -0.3 ± 0.7 |

**The rule works, and it takes little crouching.** Where players leave one such view in ten, half as many begin, and players meet 2 percent more of what they
want; at three in ten 72 percent fewer begin and 3 percent more is met. So one crouch weighing as much as one plain use is not too little.

**It very likely costs some safety.** Against the same crouching ignored, health lost is at no share by itself shown to go up. Against a world where nobody crouches it is: +5.7 ± 1.9 at 0.1 (3.1 errors), +7.5 ± 3.4 at 0.3 (2.2),
+9.0 ± 2.1 where all are left (4.3, 11 percent), but that holds what leaving early does as well. The rule by itself, taken over the three shares together, which was not written down
beforehand, it is +4.0 ± 1.5, 2.7 errors, some 5 percent. That is what one would expect: nothing strikes somebody who looks on from elsewhere, and
without such views at all it was 11 percent more.

**What I had expected, and got wrong.** At 0.1 I expected nothing to be shown: views are halved. Wants met I expected to be shown only where all views are
left, and by less than half a want: they are shown at every share, and by more than half at two of them. The rest came as written.

**What this does not say.** Used seeds, and many comparisons. How often real players crouch out is still not known. Here every player leaves the same share of
them, drawn anew for each view. Should a few players leave every one and the others none, the abilities would live on with those who stay, which may be as it
should, and the figures would be others. In the living world by itself wants met go up by 0.34 ± 0.13 at 0.1, 0.27 ± 0.15 at 0.3 and
0.08 ± 0.12 where all are left, all short of the three errors asked of one world.

### The twenty-fourth registered run: fixed before it starts (2026-12-31)

**Why.** Row 4 failed in the living world in the twenty-third run, on twelve seeds that could not tell a small lead from none. Since then the plugin was
changed twice: time out of the game earns nothing, and crouching out of a view nobody asked for counts against the ability. On development seeds the second
makes such views rarer and lets players meet more of what they want. Both are asked about here on seeds nobody has used, and the rows and the kit are asked
again, since the plugin is another one.

**The plugin** is that of `9d8fcc9`, for all of it. What differs is what the players of the test world do (the patch of the look before; with nobody
crouching it changes no row):

- *Nobody:* nobody crouches out of a view, as in every run so far.
- *Counts:* they crouch out of one unasked view in ten, drawn for each view by itself, and it counts as on a server.
- *Ignored:* the same, and it is not counted.

**That it is one in ten is an assumption, not a measurement.** It is the lowest share looked at, and not chosen for doing best: three in ten did better. How
often real players would is not known. Whatever holds only where they crouch is said to hold only there.

**The run.** Each seed once for each of the three, nothing tuned, 546 jobs on GitHub's machines by the same workflow, which is taken off the branch before
review; seeds 2801 to 2872, 24,000 turns.

1. *The run as before:* nobody; seeds 2801 to 2812, three worlds, all eight arms. *The long run, for row 7:* 72,000 turns, seeds 2801 to 2806, the plugin and
   random parents.
2. *The living world,* seeds 2801 to 2872: the plugin with its aids, random parents and redrawn abilities, with nobody and with counts.
3. *The rule:* the plugin with its aids, counts and ignored, three worlds, seeds 2801 to 2872.

A job whose machine fails is started again from its beginning; one that ends in an error of the program is not, and is reported. Its seed is then left out
everywhere. If that takes more than two seeds, nothing is shown.

**First: does row 4 hold in the living world, on enough seeds?** The plugin as it is, nobody crouching, last third, 72 seeds: trips led and wants met, each more
than with random parents and each more than with redrawn abilities, **all four past two errors.** That is row 4 word for word, on six times the seeds. If it
holds, the row that failed in the twenty-third run is answered for the plugin as it is now; that run stays failed as it was. If it does not, evolution is not
shown to bring players more of what they want in the living world, and that is said wherever the plugin is described.

**Second: the same where one view in ten is crouched out of** and it counts, all three arms in that world.

**Third: what the rule does,** counts less ignored, last third, 72 differences: **views begun unasked, wants met, health lost, trips led,** and **newcomers
served** (changing and living world only). **Shown** past two and a half errors over all worlds, the worlds of a seed averaged first; in one world by itself
past three.

**Fourth: what it costs in variety,** the same for ways of doing among 100, new ways of doing and new shapes.

**Rows 1 to 7 and the rule against the kit,** word for word as before and by the same code, on seeds 2801 to 2812 with nobody crouching, row 7 in the long run.
With the aids they decide, without them they are reported just so. A failed row or a "behind" is reported as it is and stays failed. Row 4 in the living world
is among them, on twelve seeds; what it says there is reported beside the first question, and the first question, on 72 seeds, is the one to go by.

**What follows.** Nothing in the plugin comes in or goes out by this run. That crouching out counts is the owner's decision. What it costs, health or variety, is told
to the owner, and so is the strength of one crouch if views are not shown to become fewer. No act is added, whatever comes out: the condition of the twenty-first
run is not asked here.

**Printed and deciding nothing:** the time views take, wants come upon alone, deaths, kinds served, abilities that do something; health lost for the time a
player is in the game at all, since nothing strikes somebody who looks on from elsewhere; the plugin against the kit in wants met and by that measure, and where one view in
ten is crouched out of.

**I expect** the first to hold, nine times in ten: wants met 0.3 to 0.6 more than random parents and 0.15 to 0.5 more than redrawn abilities. The second to hold,
with 0.1 to 0.4 more than in the first. The rule: views begun fewer by a third to two thirds, shown; wants met 0.2 to 0.6 more, shown; health lost 1 to 7 more, as
likely shown as not; trips led and newcomers not shown; variety not shown to fall. Rows 1 to 6 to pass in the changing and the steady world; in the living one row 3 or 4 may
fail on twelve seeds, one time in three; row 7 to pass. Against the kit nowhere "behind", with a lead in safety that is partly time out of the game.

*Beforehand* the scripts were tried on the development seed 221 (3,000 turns), and the reading on the look's own output under other names, whose answer was known.

### The twenty-fourth registered run (2026-12-31)

(An independent reader recounted all of this and the look before it from the data. The figures held. The first version said the plugin is ahead of the kit in the living world without the warning below, and left out some of what speaks against it.)

**In short.** **Row 4 holds in the living world,** on 72 seeds nobody had used: with the plugin's items players lead themselves to more and meet more of what they
want than with those of random parents and with redrawn abilities, wants met by more than nine errors. With the aids rows 1 to 7 pass in all three worlds. By the rule the plugin is ahead of the
kit in all three, **but in the living world that is likely luck:** the twelve seeds the kit ran on are the plugin's best dozen of six, and over all 72 it finds less than the kit and is not behind only for its safety.
**The crouch rule works** where players leave one unasked view in ten: 55 percent fewer begin than if the same crouching is ignored, and 2.5 percent more wants are met. Its cost in health
missed the line by a hair and is best taken for real. **One row failed without the aids:** row 6 in the changing world.

**The run.** Made once, as fixed (`98ef486`; run 52983331319): 546 jobs on twenty of GitHub's machines, all ended cleanly, none started again, 792 of 792 rows needed.
Nothing was tuned. The main figures were counted again from the raw output by separate code, with the same result. Everything is in
`docs/data/open-ended-evolution/registered-2026-12-31-twenty-fourth/` (`reading.txt`, `verdict.md`, `verdict-long.md`).

**First and second question: row 4 in the living world.** Last third, 72 seeds, for each player in 1,000 turns:

| | the plugin | random parents | redrawn abilities | less random parents | less redrawn |
|---|---|---|---|---|---|
| nobody crouches: trips led | 1.13 | 0.08 | 0.01 | +1.05 ± 0.06 (18 errors) | +1.13 ± 0.06 (19) |
| nobody crouches: **wants met** | 5.87 | 5.17 | 5.27 | **+0.70 ± 0.06 (11)** | **+0.60 ± 0.06 (10)** |
| one view in ten left: trips led | 1.17 | 0.08 | 0.00 | +1.09 ± 0.06 (18) | +1.16 ± 0.06 (19) |
| one view in ten left: **wants met** | 6.05 | 5.19 | 5.27 | **+0.86 ± 0.05 (16)** | **+0.78 ± 0.05 (15)** |

All eight are shown, so it holds in both. It does not hang on the crouching. Cut into six dozens of seeds, wants met with nobody crouching are more than two errors above redrawn abilities in each
(+0.40 to +0.98). In the twenty-third run one dozen gave +0.13 ± 0.21. **Whether that was bad luck or the plugin has got better since is not known:** the two runs
are on different seeds, and the plugin before was not run on these. The twenty-third run's row stays failed as it was.

The lead is 11 to 14 percent of the wants met. It is that small because most of what players want they still come upon by themselves (4.74 of 5.87), and the plugin's holders come upon 0.53 ± 0.04
fewer alone than those with redrawn abilities, 10 percent.

**Third question: what the rule does,** where one unasked view in ten is crouched out of, counted less ignored, all worlds, 72 seeds:

| | ignored | counted | difference | errors | |
|---|---|---|---|---|---|
| views begun unasked | 13.3 | 6.0 | -7.3 ± 0.7 | 10.1 | **shown**, 55 percent fewer |
| wants met | 21.5 | 22.0 | +0.53 ± 0.11 | 5.0 | **shown**, 2.5 percent more |
| health lost | 80.9 | 84.1 | +3.3 ± 1.3 | 2.47 | not shown; the line was 2.5 |
| trips led | 7.27 | 7.38 | +0.11 ± 0.14 | 0.8 | not shown |
| newcomers served | 1.65 | 1.61 | -0.04 ± 0.04 | 0.9 | not shown |

In one world by itself fewer views are shown in all three, wants met in the steady one. Against a world where nobody crouches, which ran on all seeds in the living world only, 47 percent fewer
views begin (10.3 to 5.5) and 0.18 ± 0.07 more wants are met; that holds what leaving early saves as well.

**The health it costs is best taken for real,** some 4 percent, though by the rule fixed beforehand it is not shown: the look before, on other seeds, found the same (+4.8 ± 2.6 at one
in ten). For the time a player is in the game at all it is +0.7 ± 1.3, not shown (in the changing world by itself +3.2 ± 2.2). That fits with players simply being in the game for more of the time; a small rise beyond that is not excluded.

**Fourth question: variety** is not shown to change in any of the three measures (-0.9, -0.1 and -1.5 percent).

**Rows 1 to 7 and the kit** (seeds 2801 to 2812, nobody crouching; row 7 in the long run too):

| | changing | living | steady |
|---|---|---|---|
| rows 1 to 7, with the aids | all passed | all passed | all passed |
| rows 1 to 7, without the aids | **row 6 failed,** the others passed | all passed | all passed |
| row 7, the long run | passed | passed | passed |
| against the kit, with the aids | **ahead** (trips led +9 percent, level; health lost -30) | **ahead** (-1, level; -28) | **ahead** (+55; -31) |
| against the kit, without the aids | ahead (+22; -24) | not behind (-31; -30) | ahead (+55; -28) |

**The kit in the living world is not beaten as the table has it.** The kit ran on twelve seeds only, and they are the plugin's best dozen there: trips led are 1.34 on them and 0.95 to 1.19 on the other five
dozens, wants met 6.23 and 5.65 to 5.92. Random parents and redrawn abilities do no better on them than elsewhere, so it is not that the seeds are easy. All 72 of the plugin's seeds against the kit's twelve, which is not the rule and was not
planned: trips led 17 percent fewer (-0.23 ± 0.10), wants met 7 percent fewer (-0.45 ± 0.08), health lost 30 percent less. That would be "not behind" and not "ahead", as in the twenty-third run. The verdict by the rule stays as
printed; what to go by is this. In the other two worlds the first dozen is no better than the rest, as far as the arms with crouching can tell.

Row 6 asks that more of the worn items do something unasked that is shown to help than with random parents, and that less health is lost. Without the aids the first is +6.8 ± 3.6 points, 1.9 errors where two are asked.
*Growth,* not judged, would have failed in all three.

**What speaks against the plugin.** *Wants met against the kit* do not count in the rule: with the aids they are fewer in the changing world (-0.70 ± 0.29), level in the living on those twelve seeds, more in the steady one (+1.8 ± 0.8). Without the aids the living world is worse: trips led 31 percent fewer (3.1 errors), wants met 10 percent fewer
(-0.62 ± 0.17), and only its safety keeps it from being behind. Where one view in ten is left, against the kit's twelve: in the changing world wants met turn to +0.8 ± 0.2, in the living one trips led are -0.19 ± 0.15 and wants met -0.23 ± 0.13.
*A part of the lead in safety is time out of the game,* though a small one: for the time players are in the game it is 24 to 26 percent and not 28 to 31, still 5.7 errors and more. *And evolution
does favour views nobody asked for* where nobody leaves them: in the living world the plugin's holders spend 6.1 percent of their time in them, 3.3 ± 0.6 points more than those of random parents, 5.2 errors. That was open
since the four seeds of the look at time out of the game and is what the eighteen runs of 2026-12-30 had said. Where one in ten is crouched out of it is 2.9 percent, and more than with random parents by 0.3 ± 0.3 only,
which is not shown any more. All of this was printed and decides nothing.

**What I had expected.** The first and second to hold: they do, the first by more than I gave (I had 0.3 to 0.6 and 0.15 to 0.5), the second by 0.17 and 0.18 above it, as written. The rule's figures are all within what I wrote. That a row without the aids fails in
the changing world I had not expected.

**What it does not say.** That one view in ten is crouched out of is assumed, and that everybody does it alike. Players are modelled, and so are their wants. How often real players crouch out, nobody has measured.

**What follows.** Nothing in the plugin is changed. One crouch goes on weighing as much as one plain use. No act is added: the condition of the twenty-first run was not asked here and stays not met.

### Where a new part comes from, and whether that makes further acts cheaper: a development look, written down before it is made (2027-01-01)

**Why.** No act is added until something is found that makes acts nobody gains by cost less (twenty-first run). Most of their cost is the draw of new parts: a fresh one
is drawn evenly from what can be told and what can be done, so every act added thins out the rest. A share held for telling would be a quota and is ruled out. But a
part may also come from what is of measured use near by, and **how good that source is does not hang on how many acts there are.** So the more of the new parts come
from there, the less a further act should cost. That was never asked. In the look of 2026-12-31 half the parts came from near by, with all 54 acts only: more trips led, and
16 fewer new working shapes for it. What the 37 idle acts cost under it was not measured. Whole abilities from near by have been in the draw since round 25, and were not shown to make the acts cheaper.

**What is run.** Where a birth brings a new part into an evolved ability (today as often a fresh one as a copy of the ability's own turned to something else), four ways:

| | fresh | a copy of its own, turned | from an ability of measured use near by |
|---|---|---|---|
| *now* | 1/2 | 1/2 | none |
| *as-is* | 1/3 | 1/3 | 1/3, as it is |
| *turned* | 1/3 | 1/3 | 1/3, a copy turned to something else |
| *half* | 1/4 | 1/4 | 1/2, as it is (as tried before) |

Where nothing near by fits, it is as now. No act is named anywhere, and what is near by goes by what holders did. Each way with all 54 acts and with the 17 of the twenty-first run, in three worlds,
24,000 turns, the plugin with its aids, nobody crouching: 1,728 jobs. **Seeds 9001 to 9072:** the first 24 have been used for looking many times, 9025 to 9072 are new and from now on for looking only. With 24 the error of
what is asked would be about a third of the price itself.

**What is asked.** *The price:* in health lost, trips led, wants met and newcomers served, what 54 acts reach less than 17, each as a percentage of what 17 reach today, and the mean of the four.
*Less now's* is what counts.

**What goes on to a registered run** (new seeds, from 2901 on): the way whose price is lowest, if it is lower than now's by at least a quarter of it and by more than two errors, and if with 54 acts it has not more
than 10 percent fewer ways of doing among 100, nor more than 10 percent fewer new working shapes. If none does, none goes, and nothing is tried with other fractions on these seeds: the three ways are not tuned. A way
that helps, but helps as much with 17 acts, does not meet the condition of the twenty-first run, whatever else speaks for it.

**Seen before this was written:** seed 9001 in the changing world with 54 acts, all four ways; *now* is the stored row to the last digit. Trips led 8.4 now, 7.7 *as-is*, 6.3 *turned*, 4.7 *half*. One seed says nothing.

**I expect:** the price now 8 to 13. *Half* lower by 2 to 5, *as-is* by 1 to 3, *turned* not shown to be lower. Trips led more with all three. Ways of doing among 100 fewer by 5 to 12 percent with *half* and 2 to 8 with *as-is*. I think
it is as likely as not that none goes on, because of variety or because 17 acts gain as much.

**What came of it (2027-01-01).** In short: **none of the three ways makes the 37 idle acts cost less, so none goes on, and the plugin stays as it is.**

The price in percent of what 17 acts reach today, the mean of the measures, 72 seeds (in the steady world without newcomers, which are not counted there):

| | all worlds | less now's | changing | living | steady |
|---|---|---|---|---|---|
| *now* | 12.6 ± 1.2 | | 12.1 ± 1.4 | 13.0 ± 2.6 | 15.5 ± 1.3 |
| *as-is* | 14.2 ± 1.1 | +1.6 ± 1.6 | 12.1 ± 1.6 | 19.1 ± 2.4 | 16.4 ± 1.4 |
| *turned* | 13.3 ± 0.9 | +0.7 ± 1.4 | 10.7 ± 1.4 | 23.7 ± 2.8 | 14.5 ± 1.4 |
| *half* | 14.5 ± 1.0 | +2.0 ± 1.5 | 13.2 ± 1.4 | 20.8 ± 2.5 | 15.8 ± 1.4 |

To go on, a way had to be lower than now's by 3.1 and by more than two errors. All three stand higher, none of them clearly over all worlds. In the living world each is higher by more than two errors (+6.1 ± 3.0, +10.7 ± 3.8, +7.8 ± 3.7).

What each way does with all 54 acts, less now, all worlds (* past two errors):

| | now | *as-is* | *turned* | *half* |
|---|---|---|---|---|
| trips led | 7.10 | -0.37 ± 0.16 * | +0.34 ± 0.15 * | -0.76 ± 0.16 * |
| wants met | 21.39 | -0.36 ± 0.13 * | +0.29 ± 0.13 * | -0.60 ± 0.13 * |
| newcomers served | 1.57 | -0.14 ± 0.05 * | +0.11 ± 0.04 * | -0.20 ± 0.04 * |
| health lost | 80.3 | +0.9 ± 1.4 | +1.9 ± 1.5 | +1.5 ± 1.5 |
| kinds of thing served | 32.9 | -4.0 ± 0.4 * | +2.1 ± 0.5 * | -6.4 ± 0.5 * |
| ways of doing among 100 | 27.3 | +0.2 ± 0.5 | -0.1 ± 0.4 | -0.6 ± 0.4 |
| new working shapes | 99.0 | +8.2 ± 2.0 * | +0.6 ± 1.7 | +9.0 ± 1.7 * |

- **What was hoped for is not seen.** That the source near by stays as good however many acts there are was taken for granted. With more than half of the parts added to or changed for another in an evolved ability from there, the price is no lower.
  This says so for that one place only: the first part of a new evolved ability, an act changed inside a part, and the starting abilities were drawn as ever. Whether the source itself gets worse with more acts was not measured. It may: an idle act done on purpose by a
  click counts as use, so idle acts can stand near by as useful themselves.
- **What is taken as it is narrows what is found:** with 54 acts *as-is* and *half* serve 12 and 19 percent fewer kinds of thing and lead to less. With 17 acts *half* does too; for *as-is* fewer trips are then not shown (-0.10 ± 0.16).
- ***Turned* leads players a little more** (trips +5 percent, newcomers +7), with 17 acts as much as with 54, and serves 6 percent more kinds of thing (4.2 errors). As said beforehand, that does not meet the condition of the twenty-first run. Against it: 3 percent fewer
  new ways of doing with 54 acts (2.0 errors), 3 percent fewer ways of doing among 100 with 17 (2.3 errors), and more health lost in the steady world with 17 acts (+5.4 ± 1.9). In the living world players gain by it with 17 acts only, which is where most of its higher price there comes
  from. It is no part of the plugin. Whether it is worth having for what it leads to would be a question of its own, on new seeds.
- **The three higher prices in the living world** are not three findings: they are held against the same *now*, and two are only just past two errors.
- **What the plugin pays today for its 37 idle acts, seen again on 72 development seeds, 48 of them new:** 18 percent more health lost, 18 percent fewer trips led, 13 percent fewer newcomers served, 2 percent fewer wants met, and, outside the price, 18 percent fewer kinds of thing served (32.9 for 40.1).
- **So the condition of the twenty-first run is still not met,** no act is added, and there is no next candidate against the price at the moment.
- **Of what I expected** this came true: the price now (12.6, within 8 to 13), *turned* not shown to be lower and leading more trips. This did not: *half* and *as-is* are not lower, they lead fewer trips, and ways of doing are not fewer.

**Said wrongly in the plan: *half* is not "as tried before",** and in the look of 2026-12-31 it was not half the parts. That look found +0.61 trips led and -16.2 new working shapes, in two worlds on 24 seeds. In the same two worlds *half* gives -0.96 ± 0.12 and +6.5 ± 2.0 here (72 seeds), both the other way round.
They are different things. There a quarter of the new parts came from near by, a quarter was fresh and half were copies of the ability's own, turned; here it is a half, a quarter and a quarter. There the first part of a new ability and the change of an act inside a part could come from near by too, a
part that did not fit was moved to where it did, and worn abilities gave nothing. Whole abilities from near by were not in the draw yet. And both the test world and what the plugin pays for have been corrected since. Which of these turns it round was not looked at.

**How it was run.** Runs 53107599822 (`138455e`) and 53132879570 (`275cb78`) on GitHub. In the first a mistake in how it was started had machine *k* run every *k*-th job in place of its own share. Machines 5 to 20 finished 1,112 of the 1,728 jobs, 643 of them more
than once and then with the same output to the last byte; the other 616 (`left.txt`) were run in the second. Nothing had been read before that, and what is run and how it is read stayed as written. Machines 1 to 4 of the first run are not used. All 1,728 jobs ended
without an error. *Now* with 54 acts equals the stored rows of 2026-12-31 in every figure (seeds 9001 to 9024, three worlds). With *as-is* 36 to 38 percent of the new parts came from near by, with *half* 52 to 53, and with *turned* 9 to 10 happened to be one that stands near by. That counts
fresh parts and own copies that are the same as one near by, so it is a little more than the third and the half that were taken from there. In fewer than 1 draw in 100 there was nothing near by. An independent reader recounted every figure from the raw output and found the same; what they
found wrong in the words is put right above. Rows, reading and scripts: `docs/data/open-ended-evolution/development-2027-01-01-where-a-new-part-comes-from/`.
