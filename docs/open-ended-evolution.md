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

- Far fewer births. Only generated chests, vaults, trial spawners and enchanting tables make artifacts. At an assumed two
  per player and hour, the births of the short run take five players about 1,160 hours.
- Players choose what to wear, and old items stay. The model puts every newborn item on at once.
- Evidence runs out after 24,000 ticks even while nobody is online, so a quiet server forgets every parent.
- Only one of several identical worn abilities acts, and at most two travel abilities per chunk crossing.
- Evidence under open sky never serves a chest under a roof.

**Next.** A second round has to give every ability the same standard of use, pay only for telling something new, keep evidence
while nobody plays, correct the model, and count only abilities that were acted on, always against chance. It needs a new
registration and new seeds.
