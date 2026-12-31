# ObtuseLoot engine map (baseline verified at HEAD fab9f2b, 2026-10-19)

**2026-10-30 outcome evidence:** unobserved items retain the classifier's GENERALIST
profile; the memory/lineage-inferred niche fallback is removed. Empty memory formerly
broke ties as NAVIGATION, favoring mobility before any use. Unseen-template
qualification now receives the same outcome-derived profile. Existing memory,
lineage and utility scoring remain; coefficients and regulatory gates do not change.
The generated-cohort diagnostic also reports complete ability-set Simpson beside
the legacy dominant-tag value. See `docs/outcome-evidence-niche-fix.md` and its run.

**2026-10-29 utility batch:** four existing templates gain live catalog handlers and
genome-owned output/recovery models. Per-item format 5 adds validated ID-keyed
waypoints; shared recovery and current-revision fitness remain. Generic utility
delivery reserves owned state/recovery before sending and rolls back failed delivery.
Chunk sensing accepts ordinary boundary crossings and retains final cancellation;
entity inspection uses the general interaction event. Read
[`docs/noncombat-ability-batch.md`](../../../docs/noncombat-ability-batch.md).

**2026-10-29 replay inputs:** founder lineage IDs include a random storage UUID;
ordinary lineage drift seeds on the lineage ID as well as the artifact seed.
Item measurements now control identity on a separate input stream through a
package-private test constructor; public constructors keep random UUIDs. Read
[`docs/ability-replay-inputs.md`](../../../docs/ability-replay-inputs.md).

**2026-10-28 item variation follow-up:** inherited seed affinities receive small
birth-only deltas on a separate seeded stream; parent choice and ordinary genome
mutation are unchanged. The name composer uses the stored naming seed with the
existing operator prefix/suffix pools and complete-entry length checks. Read
[`docs/item-affinity-name-variation.md`](../../../docs/item-affinity-name-variation.md)
for the measured collision rates and limitations. Exact hidden identity and
distinct visible names/abilities are different measurements.

**2026-10-24 holder target context (weighting changed on 2026-12-23, see section 3a):** ecology samples (storage version 6) record
holder and exact action-target material. `LocalInheritancePool.selectionCandidates`
weights each competing parent's per-target fitness by the receiving holder's recent
target mix, after the unchanged nearest-column filter; no holder or no overlap keeps
pooled fitness. Read [`docs/holder-target-context.md`](../../../docs/holder-target-context.md).

**2026-10-23 independent-condition diagnostic:** four crossed target/ceiling sites
and varied assigned loadouts/opportunities retain the production sampler. An
inspection-only witness shows crop/stone evidence at the same column height
receives identical pooled weights despite different target-specific tradeoffs.
The population experiment records a stone/sky output/cost deficit and keeps
other outcomes separate; it adopts no context rule or health verdict. Read
[`docs/independent-ecosystem-conditions.md`](../../../docs/independent-ecosystem-conditions.md).

**2026-10-23 native habitat validation:** the first overhead-relative model selected
neighboring-room parents for native low-ceiling loot because airborne and chest
reference heights differed. The correction captures lower/upper column boundaries,
uses their span and stores explicit version 5 units. No sampler weight or genetic
transform changes. Read [`docs/native-habitat-validation.md`](../../../docs/native-habitat-validation.md).


**2026-10-22 habitat-aware competition follow-up:** captured overhead-column evidence
conditions current-genome parent competition inside the unchanged chunk radius/window.
Nearest supported depths retain their original measured utility, including failure and
repeat penalties. Read [`docs/habitat-aware-competition.md`](../../../docs/habitat-aware-competition.md)
for version 4 ecology storage, the broader census versus conditional breeding diagnostics,
and limitations. This is a first measured contextual mechanism, not proof of emergence.


**2026-10-22 local health follow-up:** a read-only census and staff command expose
current measured item/revision eligibility, observed lineage/gene variation and actual
benefit/recovery data inside the existing chunk radius/window. Shared scoring preserves
the parent sampler; the new multi-seed neutral and overlapping-habitat controls identify
modeled habitat mixing while distinguishing ancestry contraction from useful specialization.
Read [`docs/local-ecosystem-health.md`](../../../docs/local-ecosystem-health.md).

**2026-10-22 ecological gene-multiplier follow-up:** the blanket context transform
retained by #417 is removed from active and latent genes. Fixed trait-specific
environmental modifiers and existing ecological mutation/support controls remain.
Read [`docs/ecological-gene-multiplier-ablation.md`](../../../docs/ecological-gene-multiplier-ablation.md).
The earlier comparison below is now reproduced with frozen test controls.

**2026-10-22 genetic reinforcement ablation:** aggregate fitness no longer directly
multiplies every expressed/latent trait at genetic transitions. Per-revision measured
history, ordinary variation and local measured parent selection remain. Other existing
context/ecological and fixed environmental biases still alter genes. The paired
mid-run condition-swap experiment and its limits are documented in
[`docs/blanket-gene-reinforcement-ablation.md`](../../../docs/blanket-gene-reinforcement-ablation.md).
This removes one term, not every historical aid described below.

**2026-10-20 follow-up:** the first effects slice implements Gentle Harvest and Material Insight with
observed outcomes, protection checks and immediate utility-history updates. It also replaces the old
post-break replant callback. Unfinished live effects return no-op. The baseline descriptions below
remain historical; see `status.md` and the repository's `docs/measured-ability-effects.md` for the new
implementation and its validation limits. Movement sensing and noncombat evolution timing remain
separate follow-ups.

**Local-inheritance follow-up:** the timing branch now has game-tick measured-outcome progression. The subsequent local-inheritance work adds per-item profiles, persistent genomes and parent selection from recent outcomes in a configurable 20-chunk range. Read `docs/local-artifact-inheritance.md` and `status.md` for its review state and limits; it does not establish all emergence criteria. The one-player-profile and seed-only genome descriptions below are historical baseline behavior.

**2026-10-21 compression ablation:** the follow-up removes the final top-three
weight compressor from production. Its historical policy survives only as a test
control. The rest of the selection pipeline remained at that snapshot; the next
normalization follow-up is described below. Read
[`docs/top-three-compression-ablation.md`](../../../docs/top-three-compression-ablation.md)
for the paired fixture and limits. The current live catalog has at most two
implemented templates per category, so this layer was dormant there.

**2026-10-21 normalization ablation:** the next follow-up removes gamma and mean
blending from within-category score preparation. The mean-relative soft-cap formula,
constant and original-mean reference remain for a separate ablation. The old transform
exists only in a paired test control that calls the same production cap. Read
[`docs/score-normalization-ablation.md`](../../../docs/score-normalization-ablation.md)
for the generation-trace comparison, multi-entry live-category scope and limits.

This file condenses what the 2026-10-19 doc-ingest agents verified against source. The full evidence, with file:line citations, is in `ingest-2026-10-19-fab9f2b/`. Items marked **inference:** were not directly verified. "What confirms it" says how to settle each one.

Line numbers drift. Re-grep before citing any of them in a PR.

**Heritable-performance follow-up, 2026-10-21:** Double Jump expresses persisted kinetic
bias through a catalog-owned output/recovery model. Peak observed rise and committed
recovery feed item utility and local reproductive fitness; unchanged registrations retain
fixed performance. Local evidence format is version 2. Read
[`docs/heritable-ability-performance.md`](../../../docs/heritable-ability-performance.md)
and dated validation status; this is not proof of natural niche formation.

## Contents
1. Runtime wiring and lifecycle
2. Identity and persistence
3. Ability generation pipeline
4. Ecology: niches, bifurcation, lineage, pressure
5. Metrics as actually computed
6. Scaffolding inventory (the removal list)
7. Tooling: what runs the real engine and what doesn't
8. Unverified inferences to settle

---

## 1. Runtime wiring and lifecycle

- **Bootstrap.** `ObtuseLoot.onEnable` runs in this order: config/runtime settings and paths, then telemetry (archive, buffer, service, `RollupStateHydrator`), then persistence (a failure disables the plugin), then `EngineBootstrap` engines, then commands, then reports and scheduled tasks, then `ObtuseEngine` listeners, then `EngineScheduler`.
- **Engines.** `EngineBootstrap.initialize` builds these live:
  - `EvolutionEngine`
  - `ArtifactUsageTracker`, which owns `NichePopulationTracker` and `NicheBifurcationRegistry`
  - `ArtifactEcosystemSelfBalancingEngine`, which owns `EnvironmentPressureEngine`
  - `ExperienceEvolutionEngine`
  - `DriftEngine`, `AwakeningEngine`, `ConvergenceEngine`, `ArtifactMemoryEngine`
  - `LineageRegistry`, which owns `LineageSpeciationEngine`. Species snapshots are restored from the store.
- **The niche ecology runs live, not only in simulation.** Live feed: `ItemAbilityManager` -> `ArtifactUsageTracker.trackAbilityExecution` -> `NichePopulationTracker.recordTelemetry` -> throttled `evaluateBifurcations`. The simulation harness (`WorldSimulationHarness`) calls the same entry point.
- **Kill path.** `ArtifactProcessor` handles kills: reputation, evolution, ability dispatch, drift, awakening, convergence, subscription rebuild, history, action bar. It is the highest-coupling class.
- **55 abilities have real effects (since 2026-12-23):** 54 by default, plus Double Jump when enabled. Artifacts are only offered these (`AbilityRegistry.implementedOnly`). The catalog's other 80 entries have metadata only. An implemented ability carries `withPlayerHint`, the sentence on the item; a test fails without it, and `AbilityCatalogTest` fails below 50.
- **The 45 added that day** (`abilities/effects`: `Wards`, `Strikes`, `Harvests`, `Gestures`, `Moves`, `AttributeBonus`; registered in `AbilityRegistry.deeds`) are each one `Deed` on `MeasuredUtilityEffect`: it does something, or returns null and costs nothing. Everything they ask of the server goes through `DeedServer`, so tests need no server. `ReactionAbilityListener` hands them what happens to the holder (ten `AbilityTrigger` reactions: hurt, strike, slay, shot, harvest, eat, breed, tread, noticed, each second), with no trigger budget and in every equipment slot; clicks and sneaking come from `NonCombatAbilityListener` as before. Settings, limits and what was checked where: `docs/abilities-that-act.md`.
- **Known listener bugs:**
  - `NonCombatAbilityListener` movement sensing checks a single move-event displacement against a squared distance of 16. It does not accumulate small steps.
  - The HARVEST_RELAY replant callback reads the block after it has been broken. The expected replant failure is inferred from the code, not reproduced.
- **Progression thresholds.**
  - Evolution stages are reached by total reputation: 10, 25, 45 and 70 (`config.yml`, `EvolutionEngine`).
  - Drift chance is 0.05 + chaos x 0.01 - consistency x 0.005, capped at 0.40.
  - Awakening requires memory pressure >= 5, history >= 10 and kills >= 6, then an archetype-specific check.
  - Convergence is a single-artifact identity transformation.
  - The real stage names are `-formed`, `-tempered`, `-advanced` and four hybrid names. `EVOLUTION_FUSION_TABLE.md` is mostly dead. `paragon` is never returned.

## 2. Identity and persistence

- **One artifact per player.**
  - `ArtifactManager` caches by player UUID, and storage keys are `player:<uuid>`.
  - `give`, `convert`, `reroll` and `give-specific` replace the player's single artifact.
  - `LootInsertionListener.stampIfEligible` stamps every non-air item from generated loot or enchanting with that player's key; it has no equipment filter.
  - The decided target is per-item identity with equipment-only stamping (see decisions.md).
- **Item PDC v3** holds the storage key, owner UUID, seed, mechanic fingerprint and memory pressure. The durable profile lives in the store, not on the item.
- **Load failure is treated as a missing record.** `JdbcPlayerStateStore.loadArtifact` catches non-`IllegalStateException` exceptions, logs them, and returns `null`. `ArtifactManager.getOrCreate` treats `null` as absent and generates a new identity, which later saves over the real row. The decided behavior is fatal at startup, and at runtime a per-player refusal with retry.
- **Saves.** SQL saves log failures without reporting success or failure to the caller. The cache marks the entry saved regardless. Some save paths save the same profile twice.
- **SQL I/O.** It is synchronous, on the thread that saves (joins, commands, item switches, autosave). `DatabaseManager` keeps one connection open for reuse; an item whose saved form has not changed is not written again (`WrittenPayloads`).
- **The periodic save writes together (2026-12-24).** `ArtifactManager.saveAll` hands the store all changed items, and `LineageRegistry.saveChanged` all changed lineages, through `LineageStateStore.inOneTransaction`. `JdbcPlayerStateStore` keeps them as one transaction on one connection and returns true; if it throws, nothing of it is stored, the profiles it wrote are forgotten by `WrittenPayloads`, and the caller writes the records one by one as before, so one that cannot be written holds up only itself. Dirty marks, saved lineage states, cache eviction and dropping lineages from memory happen only after the store has the record. YAML returns false without writing and is saved one by one. A single item saved outside the periodic save is still a transaction of its own. The save is still on the main thread; about 0.4 ms of it for each changed item is turning the item into text. Figures in `server-tests/release-readiness/README.md`, "What the periodic save holds the server for".
- **YAML** uses a single-executor, revision-aware write queue.
- **Item migration.** `ArtifactItemStorage` migration also matches modern items (the current storage key) and restamps them to whoever interacts with them.
- **Convert/reroll** replace the main-hand item with `new ItemStack(material)`, so enchantments and durability are lost.
- **Ecology state is persisted (2026-12-21).** `NichePopulationTracker.encodeState` holds child niches, partitions, every window counter and lineage affinities; `ecology_state` row `niches` in SQL, `niche-state.yml` in YAML. Damaged state aborts startup. Item membership and the unfinished interval are not stored: items rejoin with their own history when equipped, and the first use after a start opens a new interval.
- **Lineage state is persisted (2026-12-21).** One record per lineage (`lineage_state` table, or `lineages/` in YAML). `LineageRegistry` loads a lineage when it is first needed, writes only changed ones at autosave and drops those without an item in play from memory. An unreadable record is logged and never overwritten; that lineage starts over in memory.
- **Seasons follow the saved game tick.** `EnvironmentPressureEngine.advanceTo` replays the fixed event sequence, so a restart lands in the same season.

## 3. Ability generation pipeline

**An item chooses its abilities once per genome revision (2026-12-21).** `SeededAbilityResolver.resolve` returns the set stored with the item (`StoredAbilities`, saved in its profile) and only generates when the item has none: a new item without a parent, one given a new identity by staff, or `/ol debug ability refresh`. Since 2026-12-22 changed genes no longer replace the set, and a child receives its abilities from its parent (section 3a). Catalog and config changes, inspection, equipping and restarts leave the set alone; an ability missing from the catalog is left out until it returns. The offline harness still generates per encounter.

`ProceduralAbilityGenerator.generate(artifact, stage, memoryProfile)` runs these steps:

1. **Context.** Parse utility history, assign a lineage, and get support/ecology pressure from `ExperienceEvolutionEngine`.
2. **Genome.** `GenomeResolver.resolve(seed)` -> `GenomeMutationEngine.mutate` -> `LineageGenomeInheritance.inherit` -> `applyExperienceFeedback` -> latent trait activation.
3. **Regulatory gating.** `RegulatoryEligibilityFilter` keeps templates with gate weight >= `MIN_ELIGIBILITY = 0.18`. If nothing survives, the full registry is used. **inference:** this is the only place the genome affects template choice.
4. **Niche profile and variant.** The niche profile comes from utility history, or from hand-written formulas over the memory profile when there is none. The variant is ALPHA/BETA, the active pool comes from `AbilityDiversityIndex`, and a motif anchor is chosen.
5. **RNG.** `new Random(seed ^ path hashCodes ^ memory pressure)`.
6. **Picks.** 2 before awakening, 3 at stages 4-5. Selection has two stages, category then template (`selectNextTemplate`):
   - The composite template score multiplies about 15 factors: ecological yield (clamped), hand bonuses, a utility-history blend, trigger and niche saturation penalties, lineage and mechanic weights, `nicheWeight^1.58`, category weight, recency, lineage combination, motif anchor, novelty bonus, novelty floor, similarity penalty, tail preservation, cold boost, context dampening and an applicability boost.
   - Within a category, the scores then go through nonlinear normalization (gamma 2.50, mean-anchor blend 0.35), a soft top cap (1.28x mean), cold balancing, small-category flattening, **top-3 compression** (if top-3 share > 0.55, weights are pulled toward the mean until it is 0.50) and a 12% unseen-template override.
7. **Recording.** Recent-selection windows (template 96, category 144) and the diversity index are updated, and lineage descendant bias is recorded.

**Registry:** 88 templates in 10 categories: Traversal 9, Sensing 10, Survival 14, Combat 8, Defense 5, Resource 8, Crafting 5, Social 8, Ritual 12, Stealth 9. There are six families: PRECISION, MOBILITY, SURVIVAL, CHAOS, CONSISTENCY, BRUTALITY.

**Dead or by-construction checks:**
- The similarity weights sum to 0.82, so novelty is always >= 0.18. As a result:
  - `NOVELTY_FLOOR = 0.15` never fires;
  - the novelty gates on the tail, low-volume and unseen-override layers always pass;
  - the tests' `novelty >= 0.17` and `similarity < 0.83` are true by construction.
- **No runtime authenticity gate exists.** The former "authenticity validation" script only matched keywords; it was removed 2026-12-21.
- `ColdCompletionDeepValidationTest` asserts only that its report file exists. Its strict criteria hard-code defense == 8 and ritual == 13, which the registry can never meet.

**Forced-probe results.** **inference:** these are explained by correlated `java.util.Random` first rolls across 500 sequential seeds, not by the scoring. Agent C reproduced the bands with `ingest-2026-10-19-fab9f2b/scripts/jrand*.py`. What confirms it: a JVM rerun with decorrelated seeds. This is separate from the `IntraCategoryNormalizationProbeTest` sensing flake (16 vs 27 hits on identical code, cause not isolated).

## 3a. Inherited abilities, senses and credit (2026-12-22)

- **`AbilityInheritance.inherit`** gives a child its parent's abilities. A birth brings one change on average (`CHANGES`)
  for everything the item holds together: whole abilities (lost, drawn anew, added) and the parts of its senses alike
  (`AbilityInheritance.rate`), more or less by the parent's `GenomeMutationEngine.amplitude`. The generator
  above only serves items without a parent, so its diversity aids act on founders alone.
- **Use it or lose it (since 2026-12-31).** Where a birth loses or replaces whole abilities, those that were of no use to
  the parent's holder within the evidence window go first (`AbilityInheritance.altered`); inside a sense that was of use,
  the parts that were of none go first (`SenseMutation.idle`, `spot`). When none of those is left, any may go, as before.
  The two are drawn apart: how many changes fall on whole abilities and how many on each sense is as before, so a useful
  sense of one part still varies in that part. What comes new is drawn as before: half the new parts are drawn afresh and
  half are turned copies, of the part they replace if they replace one, which is now more often an idle one. The occasion, conditions and
  pace of a sense change as often as ever, and another occasion can turn a useful part into something else.
- **Which parts were of use** (`Proven`, `LocalInheritancePool.proven`, `parts` in the saved ecology state). A report knows
  which of its parts named each thing (`Sense.Report.named`, `Parts`), so when the holder goes on to deal with it those
  parts were of use; by a click, the parts that did what was asked for; by trial, of the parts that did something those
  whose own deed is shown to help (a harmful or idle act that is only ever done together with a helpful one shows the same
  as that one and is taken for helpful, until it is also done without it: `Fortunes`). A mark that led somebody proves the parts of its maker that leave marks. A part that
  leads back to a remembered place is kept together with the one that remembers it. States saved before say which
  ability it was and no part. Not seen: a mark that led its own holder there through another ability of the same item.
- What only shows and what is kept up while worn is never proven, and so among the first to go. It comes back by the
  same even draws as before.
- **What serves near by may be the new ability (since 2026-12-31).** Where a birth draws a whole new ability, the evolved
  abilities that were of measured use around there are in the draw too, each once beside the base and starting abilities,
  if the child can use them (`LocalInheritancePool.inUse`, `LocalEcosystem.inUse`, `AbilityInheritance.draw`). "Around
  there" is what it is for parents: the same reach, window and kind of place, and only items as they are now. They come
  as they are; what becomes of them is decided by use like anything else. The more is in use around a place, the
  smaller the share of base and starting abilities in such a draw. Founders, whom nobody's use precedes, and the ability an
  awakening adds are drawn as before. In the experiment the arm with random parents has as many in the draw as the
  plugin had at that time, taken by lot from what is worn there; the hand-made kit has one ability and never draws a whole
  one, so this gives it nothing.
- **`abilities/sense`**: a `Sense` is an input, conditions and readings; `SenseMutation` varies it and only builds parts the
  input can answer. One change is, one time in four each, a reading that comes, one that goes or one replaced by
  another, at any place; one that comes or takes another's place is as often fresh as it is a copy turned to something else
  (`turned`: the way, the reach and what is asked stay). A search that is new starts at the full reach, ten blocks (since
  2026-12-24; before, anywhere from two to ten), and offspring change reach two blocks at a time. The fourth time the change is finer (a detail of one reading, the input, or a condition that comes, goes or is
  altered). A sense of two or more readings is as likely to grow as to shrink; one of a single reading can only grow, so
  length drifts upward even without selection, and nothing in the rule bounds it. Until the fourth round every part had the
  same chance to change: most changes were small edits that broke a reading, and a longer sense lost readings faster than it
  gained them (see `docs/open-ended-evolution.md`, fourth round). Its words come from `Artifact.experience`, the last 24 kinds of thing the parent's holder acted on.
  Founders get words from recent acts near their birthplace. `SenseEffect` and `ServerSurroundings` read the server and only
  report what the holder can see. All readings of all items that ask about the blocks around one spot in one tick share one
  reading of those blocks (`abilities/effects/Look`, `Look.Shared`); each reading goes through the blocks of its kind only
  (`Look.each`), a block's state is read once a tick (`Look.more`), and a reading looks along at most 24 rays to the
  nearest of them (since 2026-12-24; measured cost in `server-tests/release-readiness/README.md`, "What a search costs").
  Creatures and marks are searched anew each time. What is found, its state included, is checked against
  the world again before it is told; a block that became the kind looked for later in the same tick is found a tick later. On an item a sense that looks at more than three places is
  told in short (`Sense.brief`, `AbilityRegistry.itemHint`); `/ol info` prints it in full.
- **Above the hotbar one firing tells one line** (`Sense.LINE`, 80 characters with the name; `Sense.sense`). Readings are
  gone through in their order. At the first whose text no longer fits the line is closed: that reading and all later ones
  are not told, cost no recovery and are not in `Report.about`, so they earn nothing, and they are not searched for. The
  first thing is always told. What a sense does (a borrowed act, remembering a place) it does whether or not there is room
  to say so, and that costs what it costs. Senses that answer a click are told in chat, which wraps, and are not limited.
  The line is the holder's: `SenseEffect` keeps what it has sent to a player in the current tick, gives the next sense only
  the room that is left (`Surroundings.taken`, `ServerSurroundings.beside`) and sends both as one line joined by
  `Sense.BETWEEN`. Beside another line even the first thing must fit; a sense with nothing left to tell or do returns no
  report and stays ready. The model's players have the same line (`ModeledWorld.Player.line`).
  The model runs the same code. Pending the owner's word (2026-12-23), see `decisions.md`. Ids are `perception.sense#<hash>`; recovery is 20 ticks for every
  part that had something to tell (`Sense.Report.parts`), so a silent part costs nothing. Whatever is found is told with the way to it.
- **A sense may act (since 2026-12-23):** a reading with property `do-<name>` does to what it found what the base ability
  of that name does (`Sense.Act`, `Surroundings.act`). Effects that can be borrowed implement `abilities/effects/Lendable`;
  `AbilityRegistry` keeps one `Lender` per name and gives its `SenseEffect` the lookup, so a catalog without the ability
  lends nothing. `SenseMutation` is offered only the skills of the parent's abilities (`AbilityRegistry.skills`).
  `ServerSurroundings.act` asks for the base ability's permission and keeps to its reach (`Sense.Reach`): by itself an item
  acts only on its holder; a creature must be the one clicked (creature-click senses only); a block may be one found, on
  a click input only, never a mark, the remembered place or the clicked creature (`Reach.can`). A spectator's items do
  nothing (`MeasuredUtilityEffect.execute`). One firing
  does one act, and its ticks are added to the recovery (`Report.plus`). An act asked for by a click counts at once as
  `WORLD_INTERACTION`. See `docs/abilities-that-act.md`.
- **What counts as of use (since 2026-12-25; Claude's decision, the owner's to overturn).** `LocalEcosystem.observe`
  records an outcome at once only when its trigger is one the holder asks by (`AbilityTrigger.asked`: a click on a block
  or a creature, the ritual click, a jump pressed in the air). Every other outcome, from a base ability or an evolved
  one, goes to `FollowThrough` like a report and counts when the holder goes on with what it named. 28 of the 54 base
  abilities answer a happening by themselves and name nothing, so they are no longer counted and not selected for.
  Reason and numbers: `docs/open-ended-evolution.md`, "What counts, measured".
- **`FollowThrough`** holds each report for 600 ticks. It becomes a measured outcome when the holder clicks, breaks, hits or
  reaches something it named (`FollowThroughListener`, arrivals every 20 ticks). A shot of the holder's that strikes a
  creature is a hit (since 2026-12-25). Not credited: clicking the asked thing again,
  a punch that breaks nothing, a remembered place the holder already stands on, an item that changed hands.
- **Parent choice (since 2026-12-23):** `LocalInheritancePool.selectionCandidates` gives each kind of thing the holder deals with
  the same chance (`did` and `kindsOf`: acts within the evidence window, not saved) and shares it among the parents by the
  benefit measured on that kind. `ValidatedOutcomeClassifier` and its hand-written weights still feed the health census, usage
  profiles and reputation, not births.
  Moving (`none`) and returning to a place (`place`) are kinds everybody deals with. Of several outcomes with one observation
  key, only the first counts, so one thing is one use.
- **Marks (`ecology/Marks`, since 2026-12-23):** a block that a sense remembers bears a mark. `near:mark_of_<block>` finds marks
  from six times the range, without reading blocks except the marked one, and only in loaded chunks. A find by a mark credits
  the reader and the item whose mark was told (even if somebody marked the block anew since), unless that item's genes or
  abilities have changed. A mark stays until its block is broken, is found gone when somebody looks for it, or newer ones push
  it out. Saved by `LocalEcosystem.save` when changed: `marks.txt`, or record `marks` in
  `ecology_state`. Damaged marks stop the start. A mark tells the block and the place, never who left it.
- **Births** come from `LootInsertionListener`: chest loot, dispensed loot, enchanting, and since 2026-12-23 what
  monsters came with: `onMonsterDrops` only tags the drop (`monster-drop`), and the artifact is created and stored when a player
  picks it up or closes an inventory with it (`onPickup`, `onInventoryClosed`, for what a hopper collected).
- **The ecosystem's clock stands still while nobody is online** (`EngineScheduler.startEvolutionTask`), so evidence does not
  expire on an empty server.

## 3b. Evolved abilities that do things (round 6, 2026-12-24; on the branch, not merged)

The owner asked for abilities far beyond finding and telling; their words are in `decisions.md`. The design here is
Claude's. `docs/open-ended-evolution.md` ("The plan, and what is built") has the reasons and the known limits.

- **A `Sense` is now an occasion, a `Pace`, conditions and parts that tell or do.** `SenseMutation.INPUTS` lists twenty-one
  occasions. `AbilityRegistry.occasions(item)` leaves an item only those its kind can set off, and
  `AbilityRegistry.answering` narrows a catalog to the occasions a world brings about (the test world: five).
  `Sense.WORN` is the occasion of being worn: `SenseEffect` keeps its parts up through `passiveEffect().contributions`
  while the conditions hold.
- **`abilities/verbs`**: `Verbs` holds the ten `Verb`s (push, toss, put, swap, hold, view, size, give, show, sound). Each
  has dials (`Sense.Dial`: a range, or words), a reach and a cost in ticks (`verb_<name>` in the configuration).
  `GameWords` reads the words from the server's registries (particles without data, sounds that end, status effects
  except those that only move health, armor or damage) and falls back to short lists where there is no server. `Motion`
  works out throws. `Stage` is the one place that touches the server for them and undoes what it did: it is ticked by
  `EngineScheduler`, started in `ObtuseEngine`, stopped in `ObtuseLoot.onDisable`, and keeps what must survive a crash
  in the entities' own data (held creatures, the viewer's mode and place). Each verb has a permission,
  `obtuseloot.verb.<name>` (default true, `IntegrationSupport`).
- **Any line can come by any verb** (`AbilityRegistry.skills`, since the first server run): the verbs are offered to
  every `SenseMutation` beside what the line's own base abilities do. `withoutVerbs()` leaves them out for a world that
  cannot bring about what they do; `ModeledWorld` uses it until it models them.
- **What the test world lets the verbs do** (`ModeledWorld.verb`, test code; corrected 2026-12-29 after every act was
  read against the plugin and the game): push, toss, put, recall, lure, give, ride, view, follow and a hold on a
  creature can change a fight; soar, bounce, a lighter weight and what some creatures lend (mimic) a hard landing
  (`ModeledWorld.falls`); beacon shows the way to a wanted thing as words do (`ModeledWorld.shows`). A tie, a carry and
  a hang in the air earned safety there until that day which the game does not give. What the plugin refuses is not
  done there either (`refused`, and the test hook `fight`, a small script of steps, to look at a rule by itself).
  Times a holder is kept still are kept one by one (`Player.stills`): folded into one they got in each other's way.
  The other verbs are places on an item that do nothing it counts. A new verb is given what it physically does there
  when it is added, wherever the test world has the means, and that is written into `docs/open-ended-evolution.md` before the next registered run. A hard landing
  goes in the server's order there: what spares it first, then a waiting spring, then a ward, which if it takes the
  landing whole leaves nothing for anyone else to answer, and whatever an evolved ability does in answer comes too
  late for that landing (`ReactionAbilityListener.hurt`, `Stage.onSpring`, `ModeledWorld.input`). Have a new model
  read against the plugin's code before it is used, and undo each of its rules once to see its test fail: two
  readings of this one found eleven disagreements, and three checks that could not fail.
- **`AbilityRegistry.starters()`**: eighteen programs in the same grammar, the owner's four examples first.
  `AbilityInheritance.draw` draws from them as from any open template, for the kinds they fit (`Starter.fits`); a
  catalog without the sense template has none.
- **Pace.** `Sense.Pace(charges, by)`: zero charges means the item's shared recovery. Otherwise the ability holds its
  own charges (`Charge`, saved with the item per ability id) and neither waits for nor delays the item's other
  abilities (`Report.apart`). `Wait(away)` brings one back by the clock, or by time in play at twice the pace and per
  holder; `Deed(on, when)` by something the holder does (`EquipmentAbilityService.watches`, `SenseEffect.watched`;
  what a deed pays: `deed_<trigger>`). The time for one charge is what the ability costs (`Sense.price`), a fifth more
  for each charge beyond the first (`Pace.dearer`). It is not a dial of its own.
- **Seen, not told.** A verb returns an `Act` whose text is empty; `Sense.sense` does it, counts its part and adds no
  word. Only the charge count is written, above the hotbar, as a change of state. What a travelling sense tells now
  stands in a short-lived bar at the top of the screen (`Stage.notice`, owner's rule of 2026-12-24 for the line above
  the hotbar); answers to a click stay in chat.
- **Occasions on the server** (`ReactionAbilityListener`): `ON_BLOCKED` when the shield took the blow, `ON_SHOOT`,
  `ON_PROJECTILE_APEX` (`Stage.watch` follows a rising shot and calls `ShotHighestEvent`), `ON_PROJECTILE_LAND` (a block
  was hit), `ON_PROJECTILE_HIT` (a shot struck a creature and the server let it hurt), `ON_JUMP`, `ON_CRAFT`, `ON_EAT`, `ON_BLOCK_BREAK`,
  `ON_SLAY`, `ON_BREED`, `ON_NOTICED`. A spear's jab arrives as an ordinary blow.
- **Credit.** An act of an evolved ability that changed something counts at once when the holder asked for it by a click
  (`Sense.Report.asked`): on a click the game had no use of its own for whatever was done, on any other only what was
  done to the clicked thing itself, not to the holder with regard to it (`Act.toward`). A base ability on a click counts
  at once either way. Everything else counts when its holder goes on to deal with what it named; what is done on an
  occasion that is no click counts besides when trials have shown that it helps.
  Shows count for nothing and cost nothing. What is kept while worn earns nothing.
- **Kinds of doing** (`ActionTarget.of(trigger, event)`, used by `LocalInheritancePool.record` for every measured
  ability, base ones included): a click or a broken block is filed under the block, as before; a blow, a kill, a
  breeding or a creature's notice under the creature's kind; harm taken under who or what did it (`zombie`, `fall`,
  an effect's name); a meal or a crafted item under the item; a jump as `jump`, a sneak as `sneak`, everything about a
  shot as `shot`. `ReactionAbilityListener.react` notes each of these as something the player deals with
  (`LocalEcosystem.did`) before it asks whether any item listens. Parent choice gives each kind the same chance, so
  an ability competes with what else answers the same kind of doing. Only "moving about" and "a place returned to"
  are kinds everybody has without doing anything (`ActionTarget.EVERYONES`).
- **The moved view** makes the viewer a spectator for its length: unseen `ItemDisplay` eyes glide there and back, a
  `Mannequin` in copies of the viewer's gear stands in their place and passes a blow on. Sneaking, a blow, a teleport,
  a change of mode by anything else, leaving and a stop of the plugin all end it. Other plugins see the change of mode.

## 3c. Round 7: trials of what is done unasked, the gate, storage threads (2026-12-25 and 26; on the branch, not merged)

**What is done unasked is tried like a remedy** (`ecology/Fortunes`, `LocalEcosystem.holdsBack`,
`MeasuredUtilityEffect.execute`, `events/FortuneListener`; rule and cost in `docs/open-ended-evolution.md`, round 7).

- An ability about to act unasked (`!AbilityTrigger.asked()`, and its `Report` names a deed) is held back one time in
  `ecology.unasked-pass-one-in` (10; 0 or 1 turns trials off), silently and at no cost: the result is SUPPRESSED with
  reason `passed-for-comparison`.
- A deed is the occasion and one thing done, to whom and in which way (`Sense.deed`, "on_hurt: holder push up"); a
  hand-made ability's id is its deed. An ability that does several things tries each (`Fortunes.deeds`).
- The holder's health with absorption, food with saturation, experience and things picked up are taken at the
  occasion and 100 ticks later (`Fortunes.settle` from `LocalEcosystem.advanceTick`), put on one scale per occasion
  and kind, and pooled per deed for as long as the server runs. The pool is saved inside the ecology record as
  `trials` (the record's version is still 6) and halved past 4,096 trials in one measure.
- `Fortunes.worth(deed)` is what answered occasions went better by, beyond three standard errors, over the four
  measures, less what they are shown to go worse by; 0 until there are eight answered and eight passed. When an
  answer is not held back and its deed's worth is above 0, `LocalInheritancePool.proved` records a measured use
  (source `proof`), which competes for parenthood like any other.
- Since 2026-12-26 (`61c4e8a`): chance decides once for each deed on an occasion for everything the holder carries
  (`Open.passes`), the occasion counts once for the deed, an ability passes when any of its deeds does, and an
  ability asked twice in a tick is counted once (`Fortunes.Answer`). A deed that has been let pass 64 times
  (`KNOWN`) passes ten times more rarely (`RARER`), by count and never by result.

**The gate before every act on the world** (`protection/`: `Wardens`, `ServerWardens`, `Ask`, `Questions`, `Hook`,
`ArtifactActEvent`, `PlacedMarks`; `docs/protection.md`). Order: plain rules, the bypass permission
`obtuseloot.protection.bypass`, the plugin's own cancellable `ArtifactActEvent`, reflective hooks into WorldGuard,
GriefPrevention and GriefDefender (the last written from its jar's API and not yet run beside it), then a standard
event of the right kind that `Questions` cancels at MONITOR so nothing happens because of it.
`protection.ask-by-events` is true, false or a list of kinds. A hook that fails is dropped and questions by event
are then asked whatever the setting. A question by event can set other plugins off: a seat given on a use question
is undone and read as yes, and a mark that a build question leaves in AuraSkills' record of placed blocks is taken
off again (`PlacedMarks`, by reflection into AuraSkills' own region manager). A refusal is SUPPRESSED with reason `guard-refused` and costs nothing. Our own listeners skip events
that `Questions.asked` names.

**Movement** (`movement/Moved`, `movement/Thrown`, `integrations/AnticheatBridge`): every throw is capped at
`motion.max-speed`, never twice in two ticks, and marked, so that a configured anticheat flag event about a marked
player can be cancelled. Vulcan's `VulcanFlagEvent` and `VulcanSetbackEvent` are listed; their names are confirmed
from Vulcan 2.9.7.26 and they arrive off the server thread, which the bridge is safe for. On a sandbox beside Vulcan
the bridge did not bind at `61c4e8a` (fixed in `7b4dc27`); **it has not been seen taking a complaint back beside a
real anticheat.**

**Storage threads** (`persistence/WriteBehind`, `StorageThreads`, `ReadAhead`, `StorageCounters`;
`obtuseengine/PeriodicSave`; `events/StoragePacingListener`; `docs/threading.md`). The server thread encodes and
hands over; one writer thread per store writes. One record waits per key, loads answer with what waits, a batch is
one transaction, a failed write is kept and retried. A new item is refused while writes fail or the writer has been
at one batch for five seconds (`writesFailing`). The periodic save runs in steps within 3 ms a tick. A player's own
records are read at pre-login, carried items' profiles after the join. `/ol debug persistence status` counts what
still reads storage on the server thread.

**Cheaper on the server thread** (2026-12-26): an item's identity is read from the stack's data view and not from a
copy of its meta (`ArtifactItemStorage.readStorageKey`); `HabitatContext.capture` reads nothing above the column's
highest block; `LocalInheritancePool.prune` runs once a tick.

## 3d. Where the later verbs keep what they do (rounds 9 to 14, 2026-12-27)

Section 3b describes round 6 and its counts are history. As of round 24 `Verbs` registers 54 verbs and
`AbilityRegistry.starters()` has 62 programs; the status file has each round. Most verbs added after round 6 are in
`abilities/verbs/MoreVerbs`. What they begin is kept by three classes, each written against a small `Server`
interface of its own so that it is tested without a server, and each implemented by `Stage`, which is still the
only class that touches the server for a verb:

- **`Bonds`**: what joins two things for a while (a carried creature, a ride, a line, a likeness, a shot and its
  holder's eyes) and what only one player is shown (light, flowers, an hour of the sky, and since round 14 the red
  edge of sight, which is a world border of the player's own lying where the world's does). Since round 16 also a
  dot on the player's own locator bar (`Bonds.Mark`: an armor stand only their game is told of, kept within reach of
  the bar by `Bonds.spot`) and walls they do not see (`Bonds.Pane`: block changes sent to one game, of blocks that
  are open on some side only, `Stage.wall`; the block a player is breaking is in `Stage.digging`).
- **`Aloft`** (round 13): a glide without wings and landings that throw back up. Also the fall that is spared to
  whoever leaves in the air: `Stage` writes it on the player (`obtuseloot:spared_fall`) and spares it when they are
  back (`Stage.seenAgain`).
- **`Measures`** (round 14): weight, hold on the ground and reach, as transient modifiers on the game's own
  attributes (`obtuseloot:weight`, `grip`, `reach`, `light_fall`). Nothing of it is saved with a body. Since round
  17 also how high a body steps (`Kind.STRIDE`, `obtuseloot:stride`), which is the body's own while a player
  crouches (`Measures.Server.crouched`, which reads what the player's game asked for, so that a crouch another plugin
  calls off counts). `Measures.tick` runs every tick, and what it changes leaves for the player's game in that tick;
  an extra answer on `PlayerInputEvent` was tried and taken out, because it reaches nobody sooner. A measure cues its
  beginning and its end only (`Lent.said`), never a crouch between them; an end without a cue (`own`, at a death or
  a world change) forgets what was said, so that what a worn item brings back is cued as a beginning.

Round 17 (stride, hush, bench) added four things that later verbs can use:

- **`Sense.Reach.ASKED`**: an act that is done only when its holder asked with a click on a block or a creature.
  `ServerSurroundings.act` gives it only then, and only when the click was not one the game had a use for
  (`AbilityRuntimeContext.taken`, set in `NonCombatAbilityListener` a tick after the click from the block, the block
  before the clicked face and both hands). `SenseMutation.settled` turns it to a plain reading on any other
  occasion. Both worlds choose the reach with the same line (`ServerSurroundings.own`). `taken` is worked out by
  `NonCombatAbilityListener.taken` from five facts (the block answers clicks, the player crouched with something in
  hand, something changed, a hand was used); `Hands` and `Met` hold what is compared across the tick, and `Leads`
  who tied or untied a lead since the click (from the game's own two events). Do not compare a pet's sitting pose
  across the tick: the game sets it when the pet next thinks, which is later. A click on one's own pet is the game's. An item whose
  every click the game takes (`AbilityActivationPolicy.asks` is false: bows, crossbows, tridents, spears, shields)
  is never offered an act that can only be asked for (`AbilityInheritance.skills`).
- **`Verb.once`** (asked in `Sense.sense` through `Surroundings.single`, which gives the name of what an act is one
  of): of such a verb one ability does one for one body at a time; a second is left undone and unpaid. Both worlds
  answer from `ServerSurroundings.single`. Acts are named `verb:Noun` in the test world, so ask by that helper and
  never by the act's name.
- **`SenseMutation.stood`**: for a new part only (`begin`). After an act is taken out because it cannot stand, a
  reading left as the bare holder is turned outward and settled again; `outward` alone can leave an act where it
  cannot be done. A birth (`change`) uses `settled` as it always did. Putting `stood` there changes what every act
  that cannot stand in a child becomes and every later draw of that birth, which a review caught; births are
  compared with an earlier build by the program noted in `docs/open-ended-evolution.md`. What begins a new part for
  an item is made in one place, `AbilityInheritance.fresh`.
- **A hush** is kept in `Bonds` (`hush`, `hushed`, `keepHush`, `died`) and applied in `Stage` by three listeners:
  `onHeard` (`BlockReceiveGameEvent`, for sculk and wardens only), `onTrodden` and `onTroddenBy` (a step on sculk).
  `Stage.unheard` says whose noise something is. Sounds the game puts down to nobody (a button springing back, TNT)
  cannot be told apart there and are heard. Do not cancel `GenericGameEvent` for it: that takes the telling
  from every other plugin and from allays, catalysts and advancements.
- **A bench** is opened by `Stage.bench`, which says whether it opened by what is open afterwards.
  `Bonds.grinds` closes a grindstone that was opened this way once its holder is `Bonds.GRINDS` blocks from where it
  opened, and `Bonds.stop` closes those still open. A stride is refused in `MoreVerbs.Stride.refused` (what hunts
  players, whatever it rides, what is after a player now, and every player but the holder; never the holder), and
  taken back in `Stage.onHunted` when its creature takes a player for its mark (`Measures.end`): a struck creature
  turns on whoever struck it only after the blow. `Stride.turned` leaves out the reason `TEMPT`: the game fires
  the same event for a cow that follows wheat. Do not ask the game what kind of creature may turn on somebody:
  on Purpur a cow has the attack-damage attribute and a target goal, and a chicken the goal to strike back.

Round 18 (vantage, gauge, douse):

- **Vantage** is one more `Measures.Kind` (`VIEW`, `obtuseloot:view`, the game's `CAMERA_DISTANCE`). Like a reach it
  is lent or kept and the further of the two has its way. It is the one measure for which nobody is told to
  expect a move (`Measures.tick` leaves `server.moved` out for it).
- **Gauge** is kept in `Bonds` (`mayGauge`, `gauging`, `gauge`, `gauges`), one per holder. `Stage` keeps the
  bar itself (`Gauged`, an Adventure boss bar under `Entity.name()`), beside the plugin's own notices, which are
  Bukkit bars. `Bonds.ended` and `Bonds.stop` take it down.
- **Douse** is the first verb that changes blocks. `Stage`'s `burning` looks only at loaded chunks and returns at
  most `Bonds.FIRES`; the verb asks `Ask.breaking` for each before anything is spent, and `douse` looks again at
  each block before it takes the fire away.
- **A block that is only taken away asks `Ask.breaking`, not `Ask.build`** (`Wardens.mayBreak`,
  `Hook.allowsBreaking`, a `BlockBreakEvent` through `Questions`). `Ask.build` asks about the block as placed
  where it is, and for a fire that is the question whether one may be lit. A listener of ours on
  `BlockBreakEvent` skips `Questions.asked(event)`.
- **The build question has four forms** (`ServerWardens.Form`; the fourth, `Ask.arrange`, is under round 23): `Ask.build` asks only whose ground it is, for an
  act that changes no block (lure, gather); `Ask.change` is a block changed as a hand would change it and is what
  `Deed.mayBuild` and Gentle Harvest ask; `Ask.breaking` is a block taken away. The last two are refused for a
  holder in adventure mode, as the game refuses their hand. A new act that changes a block asks `Ask.change` or
  `Ask.breaking`. The tests' stand-in for the guards (`DeedsTest`) records "build", "change" and "break", so an
  expectation there says which form an act asks. GriefPrevention is asked about a placement and a break with its
  own `allowBuild` and `allowBreak`, which say nothing to the player.
- **`Verb.once()` is true for every act that refuses while one of its own runs** or that a second of would find
  nothing left for: bench, hush, stride, weight, slide, reach, vantage, gauge, douse (`AskedReachTest` lists
  them). A new such verb says `once()` too, or an ability that names it twice pays for both.
- Before adding a verb, read the hand-made list in `AbilityRegistry` (`deed(...)`): two verbs written for this
  round were the same thing as Marking Strike and Nurture and were taken out.

Round 23 (court, skiff, pose):

- **`PlayerToggleSneakEvent` is told before the server marks the player as crouching.** In an act that a crouch set
  off, `Player.isSneaking()` is still false, and at the next tick the game has the player out of whatever they sit in
  and out of any eyes they look through. A test that sets the mark first shows nothing. `Bonds.board` therefore only
  notes that a boat is wanted (`launches`), and `boats` brings it in the first tick in which they do not crouch
  (in water a held crouch takes them down by a fifth of a block a tick, so `Bonds.SUNK` is allowed then);
  `Stage`'s ride and view take their holder for crouching until a tick has looked.
- **Two more questions for the guards.** `Ask.arrange` (`Wardens.mayArrange`, `Hook.allowsArranging`) is for a hand on
  an armor stand, which is no creature: `Ask.tend` refuses every one. `Ask.launch` (`Wardens.mayLaunch`,
  `Hook.allowsBoat`) is a seat and a boat set down there; the boat itself is announced with `EntityPlaceEvent`.
- **An entity of the plugin's that players can take through a portal is made anew by the game** in the other world,
  after its passengers have arrived and every listener of theirs has run, mark and all. `Stage.onBoatMade`
  (`EntityAddToWorldEvent`) takes away any marked boat that is not just being made. The first one must not be removed
  in between (from `PlayerChangedWorldEvent`, say): the new one goes on under the same `CraftEntity`, whose scheduler is
  retired by then, and removing it logs "Already retired". `Bonds.ended` puts it in `adrift` for the next tick.
- **`PlayerInteractAtEntityEvent` has no list of listeners of its own.** It shares that of `PlayerInteractEntityEvent`, so a
  method for the latter hears both, and a second method for the former is called for the same event again. In
  `Questions` the second heard an answer already taken back as a no: every armor stand was refused. On 26.2 the game
  announces every click on an entity as the former, once, so that is what `ServerWardens.handled` asks with. `ServerWardensTest.call` calls each method as the server does.
- **A pet clicked by its owner** is asked about with `Gestures.told`: what it did before the click, turned round.
- **`Stage.letGo(Entity)` is what `seenAgain` calls for a player** who hung in the air at a crash. An overload of it that
  takes a `Player` takes that call over without a word; R23-29 is the check.
- `Bonds.nearest` sorts and caps what `Stage` finds, so that unit tests hold which ones are taken.

Round 24 (ghost, model, ruins; `ImageVerbs`, state in `Images`, its `Server` in `Stage.shownSmall`):

- **What is shown is made of display entities,** not saved, invisible by default and shown viewer by viewer. A body
  (`Mannequin`) was considered for the ghost and left: it weighs down pressure plates.
- **A game shows a change of a display only from what it has seen before.** A piece is laid flat, and told to rise two
  ticks later; laid and told in one tick it would simply be there.
- **A player head in an `ItemDisplay`** hangs half a block below the entity, and looks back: the client turns every
  shown item about once. `Stage.head` turns it again and `EYES` lifts it. Read in the client of 26.2
  (`PlayerHeadSpecialRenderer`, `DisplayRenderer$ItemDisplayRenderer`, `items/player_head.json`).
- **A game told the same change of a display twice makes it twice:** the delay is sent even when the shape is the same, and
  the last move begins once more. `Images.stand` tells a figure only what is new.
- **`SkullMeta.setPlayerProfile` asks Mojang** for whoever has no skin, at every use, with a stack trace in the log when
  that fails. `Stage.headOf` sets the item's `PROFILE` component, which does not.
- **No display shows a fluid or a barrier.** `Stage.top` puts ice and magma in place of the first and looks under the second.
  What a slab, a carpet or powder snow lies on is not to be known from a model. The game's map of heights alone does not
  do: it leaves out powder snow, thin snow, carpets and repeaters (`Stage.covers`).
- **A block shown by its kind alone** is its default state: a wall is a post, a pane a stick. `Stage.whole` gives the block
  it is made of.
- **`Location.getWorld` throws once its world was unloaded.** What is kept for minutes keeps the world's number (`Images.Lost`).
- `Images.keepers` samples ways only for holders whose abilities name `.do-ghost-` (`Stage.has`, which `recall` uses too).
- `Images.lost` is fed by `BlockBreakEvent`, `EntityExplodeEvent` and `BlockExplodeEvent` at MONITOR, for everybody and all
  the time: at most 256 entries a player, dropped when they leave. It skips `Questions.asked(event)`.

Two rules that hold for all of them. A player whose movement the plugin changes is marked through
`movement/Moved.mark` for as long as it lasts, and that is all an anticheat is ever told (`docs/protection.md`).
What ends at a death ends in `Stage.onDied` (MONITOR, not for a death another plugin calls off); `Stage.onDeath`
runs for every death and must only do what is right for one that does not happen.

## 4. Ecology: niches, bifurcation, lineage, pressure

- **Parent niches are fixed.** They are values of the `MechanicNicheTag` enum. Only child niches (`<PARENT>_A<n>`/`_B<n>`) are created at runtime.
- **Bifurcation guards** (`NicheBifurcationRegistry.evaluateBifurcation`):
  - a pressure gate, with sustained pressure. The niche caps (8 global, 4 per parent) and the 60 s split cooldowns were **removed on 2026-10-26** (owner: splitting must be organic). A parent's split share and saturation exclude occupancy already absorbed into its children (relief). See `docs/organic-niche-splitting.md`.
  - **inference:** the effective gate is parent share >= 0.13 with 1 sustained window, and the specialization gate (>= 0.00) is vacuous.
  - **Share (2026-10-26):** every share reader divides rollup `occupancy` by total occupancy. Occupancy splits each artifact across its niches by utility mass (sums to one), and each signal's outcomes count only toward its own niches. Before this, an artifact counted fully in every niche it touched, which diluted share until no niche could split a second time (`docs/niche-split-gate-diagnosis.md`, `docs/niche-share-at-source.md`).
- **Evaluation timing.** Evaluation is throttled to 5,000 ms (100 ticks) of game time: `LocalInheritancePool.gameTimeMs` live, `SimulationClock.gameTimeMs` in the harness. Each evaluation is one "window" for grace, establishment, collapse and age.
- **Forced bifurcation (removed 2026-10-25).** `FORCED_BIFURCATION_WINDOW = 3` guaranteed one bifurcation per tracker instance whatever the pressure. It was removed with one-occupant reconciliation; see `docs/niche-scaffolding-ablation.md`. Evaluation, cooldown and age now read the registry's supplied clock (wall time by default).
- **Child-niche aids:**
  - forced displacement and migration (seeded `0xC0FFEE1234ABCDEFL`);
  - locks (x1.30 utility);
  - inversion multipliers (child x1.30, parent x0.88);
  - lineage affinity (+0.05 per outcome, x0.93 decay per window, max 0.90);
  - continuity reconciliation that restores exactly one occupant to protected children before collapse is counted. This satisfies the zero-share success metric by construction.
- **"Extinction" in the docs** means a child niche going vacant. **In no recorded run did a lineage arise or die, and the artifact population was constant.**
- **Environment pressure.** `EnvironmentPressureEngine` uses 4 hard-coded events (DriftStorm, PrecisionAge, SurvivalWinter, MobilityBloom) rotated by `Random(7331)`, lasting 2-5 seasons each, with no feedback from the ecosystem. It advances live every 24,000 ticks.
- **Self-balancing.** `ArtifactEcosystemSelfBalancingEngine.evaluate` consumes simulation metric types. Live code reads the guard multipliers. **inference:** the full evaluation is driven only by the harness.
- **Two pressure-engine instances.** Experience feedback advances one, and regulatory gating reads the self-balancing engine's instance.
- **Speciation constants.** `LineageSpeciationEngine` has compatibility 0.66 / strict 0.74, persistence 5 generations and 8 minimum observations. No doc covers it.

## 5. Metrics as actually computed

These come from `telemetry/ScheduledEcosystemRollups` and the aggregation buffer:

- `diversityIndex` = number of niche keys / active artifacts. The keys include dead and zero-population children, so the index is unbounded; 1.67 has been observed.
- `turnoverRate` = **cumulative** branch births plus collapses / active artifacts. It grows with run length.
- Child share is a share of 29-32 artifacts in the current harness runs, so one artifact is about 3.4%. Before 2026-03-18 it was computed over cumulative counts, so values across the docs are not comparable.
- `dynamicNichePopulation` holds event counts, not artifact counts.
- END and TNT are never defined in the docs. **inference:** from method names, `effectiveNicheDiversity` and `temporalNicheTurnover` in `EcosystemHealthGaugeAnalyzer`.

All of these are to be redefined (decisions.md). The open-endedness verdict is computed since 2026-12-22 (section 3a).

## 6. Scaffolding inventory (the removal list)

Agent C counted about 20 corrective layers in ability selection, added 2026-03-18 to 03-24, mostly to make top-share, top-3 or reachability numbers pass. Three of those passes ended FAILED and their layers were kept anyway.

### 6a. Owner-ruled: remove (2026-10-19), each behind an ablation test

| Area | Mechanism |
|---|---|
| Ability selection | Top-3 compression (`applyConditionalTopThreeCompression`, 0.55 -> 0.50); nonlinear normalization (gamma 2.50, mean anchor 0.35); soft top cap 1.28x; category-local cold balancing; small-category flattening (<= 6 templates); 12% unseen-template override; under-sampled applicability boost (<= 1.16); tail preservation (<= +10%); cold template boost (<= +22%); context-align dampening; novelty floor (dead); similarity penalty bands; recency bias; trigger and niche saturation penalties from static template counts; ecological-yield clamp; low-volume category boost; category exposure bias; niche weight applied twice |
| Ecology | Forced bifurcation (`FORCED_BIFURCATION_WINDOW=3`); one-occupant continuity reconciliation. **Both removed 2026-10-25** (`docs/niche-scaffolding-ablation.md`) |
| Process | ~~Analytics PROPOSED -> ACCEPTED human tuning loop~~ removed 2026-12-21 |
| Pressure | Fixed 4-template environment pressure (`Random(7331)`). This one is **replaced** by co-evolving pressure, not simply removed. |
| Config | ~~`analytics.ecology.*` block (never read live)~~ removed 2026-12-21 |

### 6b. Classified top-down by the ingest agents, NOT ruled by the owner: ask before removing

| Area | Mechanism |
|---|---|
| Ecology | ~~Bifurcation caps (8 global / 4 per parent)~~ and ~~split cooldowns~~ removed 2026-10-26 (owner ruling); forced displacement and soft migration (removal pending a corrected observed-membership design); ~~niche locks (x1.30)~~ and ~~inversion multipliers (child x1.30 / parent x0.88)~~ removed 2026-10-27. Note the owner did rule that timing moves to **game time** and state **persists**. |
| Safety | Production safety guards / dominance suppression (`safety.*`, combined floor 0.75). These came from the v0.9.41/42 "production hardening" work. |
| Progression | Fixed tier gates 10/25/45/70; archetype inertia 2.0 and switch margin 4.0; drift cap 0.40 |

**Outcome-driven inputs that exist today:**
- the utility-history blend;
- `ExperienceEvolutionEngine` feedback;
- lineage affinity from child-niche outcomes;
- reputation from real play.

These are the hooks to build on. Note that the acceptance probes never wire the experience engine or set utility history, so the existing distribution tests measure only the top-down layers.

## 7. Tooling: what runs the real engine and what doesn't

| Tool | Runs Java engine? |
|---|---|
| `WorldSimulationRunner` / `WorldSimulationHarness` (world-lab) | Yes |
| `OpenEndedEvolutionTest` (`scripts/run-open-endedness-test.sh`) | Yes: production senses, mutation, inheritance pool and births in a modeled world. Replaced `OpenEndednessTestRunner` 2026-12-22 |
| `AnalyticsCliMain` (analyze / run-spec) | Reads Java telemetry datasets; reports only, never proposes tuning |
| `TraitScoringBenchmarkMain` (`benchmark.yml`) | Yes |

The Python generator of synthetic rows, its three scripts and the keyword "authenticity" script were removed 2026-12-21. The
dashboard's `ecosystem-balance-data.json` now comes from `EcosystemBalanceData`: equipped items on a server, or a simulation's items.

## 8. Unverified inferences to settle

| Claim | Source | What settles it |
|---|---|---|
| **SETTLED 2026-12-22:** JDBC drivers (sqlite-jdbc, mysql-connector-j) are NOT in the plugin jar; the server supplies them. The official Purpur 26.2 build 2633 jar lists sqlite-jdbc 3.49.1.0 and mysql-connector-j 9.2.0 in `META-INF/libraries.list`. The providers load them by name and stop startup with that name if one is missing. | A, verified | Check the target server's bundled libraries |
| Root `obtuseloot.command` (op) blocks non-ops from help/info | A, B | Bukkit behavior on a test server, or read Paper's command permission handling |
| ~~Child niches and forced-bifurcation state reset on restart~~ (resolved 2026-12-21: persisted) | D | Read `RollupStateHydrator` and the registry/tracker init |
| Effective bifurcation gate is share >= 0.13 with one window; specialization gate vacuous | D | Unit test against `NicheBifurcationRegistry`; check whether `specializationScore` can go negative |
| Forced-probe shares come from correlated sequential-seed first rolls | C | JVM rerun with decorrelated seeds |
| Genome influences template choice only through the regulatory filter | C | Trace `genome` usage in `ProceduralAbilityGenerator` |
| Self-balancing `evaluate` is harness-only | D | Find all callers of `evaluate` |
| Sensing-probe flake source (16 vs 27 hits, same code) | baseline runs | Not needed if the floor is dropped (ask owner); otherwise run the class alone repeatedly with fixed UUIDs |

**2026-10-25 recovery and shared recovery:** parent fitness and per-target fitness are
total validated utility in the window; `AbilityPerformanceMeasurement.adjustUtility`
no longer divides by recovery. `Artifact.abilitiesReadyAt` is the latest entry in the
per-ability ready-time map; Material Insight, Gentle Harvest and native/modeled Double
Jump check it, so abilities on one item share recovery. Passive effects record no
outcomes and are not gated. Read [`docs/recovery-selection-research.md`](../../../docs/recovery-selection-research.md).
