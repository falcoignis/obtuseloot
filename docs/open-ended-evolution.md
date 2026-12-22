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

    ./scripts/run-open-endedness-test.sh            # every world, about 25 minutes on four cores
    ./scripts/run-open-endedness-test.sh changing   # one world

## Results

Not run yet.
