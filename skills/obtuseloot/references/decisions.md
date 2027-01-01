# ObtuseLoot decision ledger

The project owner (falcoignis) made these decisions on 2026-10-19 after an ingest of all repo documentation at HEAD `fab9f2b`. They are authoritative. They override anything in the repo's own docs, CLAUDE.md, or historical reports. If a later conversation changes one, edit the entry and date the change. Don't leave two versions side by side.

## Core goal

**A truly emergent evolution engine.** "Emergent" counts as demonstrated only when all four of these hold:

1. **Survives ablation.** Niche and ability diversity persists with the top-down aids switched off. That means forced bifurcation, one-occupant reconciliation, top-3 compression and normalization floors.
2. **Lineage birth and extinction.** New lineages actually arise, and old ones actually die out. In every recorded run so far the lineage set never changed.
3. **Open-ended niches.** New niches can appear beyond the fixed `MechanicNicheTag` set and beyond binary A/B splits of existing parents.
4. **Driven by real outcomes.** What survives is decided by measured in-game outcomes of ability use, not by scoring weights.

**Owner emphasis, 2026-10-20:** the evolutionary algorithm is the main selling point. The owner wants a true functioning ecosystem. The four criteria above remain the acceptance standard; reproduction plumbing alone does not establish them.

**Second core goal (owner, 2026-10-19): a healthy ecosystem with a wide range of options and niches.** Open-ended, emergent evolution must not collapse into a few dominant templates or niches. Diversity is a goal in its own right. It should be **measured** (bounded per-window metrics over live niches) and **produced by emergent mechanisms**: selection from real outcomes, competition and niche partitioning. It should not be forced by quotas, floors or normalization. If emergent dynamics collapse diversity, that is a real defect to fix in the mechanisms, not something to accept or to paper over with a cap.

**Third requirement (owner, 2026-10-19): keep a random mutation chance that can disrupt otherwise deterministic outcomes.** This is designed randomness. Today `DriftEngine` already rolls `ThreadLocalRandom` (0.05 base chance). It is distinct from *accidental* nondeterminism, such as JVM-randomized `Map.copyOf`/`Set.copyOf` iteration order changing seeded genome mutation. Accidental nondeterminism is a bug (#401) and gets fixed. Designed mutation chance must be kept, and should be an explicit, measurable roll. Never remove or seed away the designed chance while fixing reproducibility. **Add a wild genome-mutation roll** (2026-10-19): a small true-random chance per evolution step to apply an extra, unseeded mutation, logged in telemetry so its effect is measurable. Simulations may inject the RNG to replay runs. Chance and magnitude are not decided yet; propose values and ask. **2026-10-20 follow-up:** the owner said "Hold wild mutation; do the test first". Wild mutation is deferred from PR #403; chance and magnitude remain undecided.

## Evolution design

**True open-ended evolution (owner, 2026-12-22):** "work on making sure we have a true proper open ended evolution going
on". The four criteria above are the acceptance standard. Implementation choices made under this request, not owner-confirmed
values: abilities pass from parent to child and mutate at the parent's own amplitude; senses are inherited programs without a
fixed length that cost one second of recovery per part (since 2026-12-23 only per part that had something to tell); a report earns credit only when its holder acts on it within 600
ticks; the evidence window is 24000 ticks. Wild mutation stays held. Read `docs/open-ended-evolution.md`.

**Windowed membership pre-registration (owner, 2026-11-27).** The owner approved
testing the one-interval membership rule against displacement on the repaired
partition, using fresh seeds 16–31. Adopt only if all 16 revised seeds hold the
25% paired Simpson guardrail, at least 12 show a post-shift populated collapse
(X is mandatory, “we want to make sure extinction is a thing”), and at least 12
show a post-shift populated birth or the pooled post-shift populated births per
seed equal or exceed control (R). The populated share of all births must also
equal or exceed control. Report the per-seed post-shift populated birth spread
without judging it. Seeds 0–15 were exploratory. See
[`docs/windowed-membership-prereg.md`](../../../docs/windowed-membership-prereg.md)
for the pinned arms and scoring protocol.

**Observed subniche partition repair (owner, 2026-11-27):** "impliment partition repair".
Port only the partition repair from `d9ee102` relative to `d137927`: freeze
distinct observed parent-subniche identities across both children, refuse splits
with fewer than two identities, and preserve the latest partition through sibling
retirement. Forced displacement and soft migration stay; the environment-shift
harness, workflows and membership-rule replacements are excluded. See
`docs/observed-subniche-partition.md` for the diagnosis and prior V2 sweep evidence.
Implementation only; no push, merge or live-deployment authorization.

**Outcome-evidence correction (owner, 2026-10-30):** "we gotta fix that", following
the generated-ability concentration check. Correct the mechanism behind the
dominant pair and measure the result; do not impose shares or tune coefficients
to pass. The reproduced empty-history NAVIGATION fallback is removed in the
follow-up, preserving outcome-derived roles and independent memory/lineage scoring.
Read `docs/outcome-evidence-niche-fix.md`. This request grants no merge or live-write
authority and does not establish a new balance target.

**Item uniqueness (owner, 2026-10-27):** "we want every single individual item to
be unique, or at least have a stupid low chance of ever being duplicated". Measure
duplication probability when changing generation, inheritance, genomes or abilities;
different invisible seeds alone do not establish distinct player-facing behavior.
On 2026-10-28 the owner requested implementing both proposed supporting changes:
small inherited-affinity drift at birth and broader names using existing name pools.
See `docs/item-affinity-name-variation.md` for the registered comparison and proposed
implementation scale. This is implementation authority, not merge authority.

**Additional abilities (owner, 2026-10-29):** "we need to impliment more abilities".
Continue the real noncombat-effects priority through the existing catalog. The next
implementation batch uses Footprint Memory, Weather Omen, Herd Instinct and Redstone
Sympathy with inherited output/recovery tradeoffs. The batch/defaults are implementation
choices for review, not a new owner-confirmed balance policy. Read
`docs/noncombat-ability-batch.md`. No merge or live-deployment authority.

| Topic | Decision |
|---|---|
| The ~20 corrective/top-down layers in ability selection and ecology (normalization, soft caps, top-3 compression, cold bootstrapping, applicability boosts, exposure rebalance, forced bifurcation, one-occupant reconciliation, etc.) | **Scaffolding to remove.** Replace with outcome-driven selection, then delete. **2026-10-21 follow-up:** after the top-three ablation, the owner approved removing gamma/mean score normalization next, with the soft cap evaluated separately afterward. |
| Distribution targets (top template share <= 50%, top-3 share near 0.50, every template reachable with minimum hit counts) | **Tuning artifacts, not design goals.** Tests should catch bugs, not shape outcomes. Templates may concentrate or go extinct. |
| Artifact identity | **Per-item.** Each physical item is its own evolving individual and keeps its history through trades. The old one-profile-per-player model is wrong. The local-inheritance follow-up introduces durable item keys, inherited genomes, item reputation and holder binding; see `docs/local-artifact-inheritance.md` for supported activation and validation limits. |
| Reproduction | **New loot inherits from successful local lineages, with variation** (owner approved the recommendation, 2026-10-20). Existing items retain identity/history and evolve through use. No arbitrary deletion of owned items to simulate extinction. |
| Heritable performance | **Inherited genes must change actual ability performance and tradeoffs** (owner, 2026-10-21). This resolves the earlier selection-only versus real-performance question. The owner approved the proposed shared trait system and first Double Jump tradeoff on 2026-10-21. The follow-up expresses kinetic bias as output versus recovery and feeds observed displacement/cost into feedback; its spreads and utility units are implementation defaults requiring validation, not separately owner-confirmed balance values. Fleetfoot expression remains future work. Read `docs/heritable-ability-performance.md` and refresh test/review state. |
| Durable live genes | **Owner approved implementing permanent live genetic evolution** (2026-10-21): commit once per actual state transition, retain genes and activation through saves/restarts/trades, use the same stored genome for selection and real effects, and never reroll genes during inspection or refresh. Wild mutation remains held. Read `docs/durable-genome-evolution.md`. |
| Revision-specific fitness | **Owner approved the proposed next step** (2026-10-22): attribute outcomes to the genome revision that produced them, preserve separate history, admit only the current genes for reproduction, and test selection across generations under different local conditions. Keep lifetime item history; do not add weights or quotas to manufacture a result. Read `docs/revision-specific-fitness.md`. |
| Blanket gene reinforcement | **Owner approved this next ablation** (2026-10-22, "merge first, then do it"): remove the direct aggregate-fitness factor that raises/lowers every gene, retain ordinary mutation and measured local reproduction, and compare paired multi-generation runs with environmental conditions swapped midway. Measure parentage, performance, cost and diversity without forcing preferred gene directions or distributions. Other existing context/environment biases remain in this implementation slice. Read `docs/blanket-gene-reinforcement-ablation.md`. |
| Ecological gene multiplier | **Owner approved the proposed next ablation** (2026-10-22, "do it"): remove the remaining blanket context multiplier, including its neutral 5% active-gene decay and latent-gene adjustment. Compare identical environmental swap/steady runs for parent selection, performance and founder diversity. Retain ordinary mutation, measured local selection and the separate environmental modifiers. Wild mutation stays held. This is a dependent follow-up to #417, not merge authorization. Read `docs/ecological-gene-multiplier-ablation.md`. |
| Ecosystem-health follow-up | **Owner requested ecosystem-health work** (2026-10-22). This first slice supplies current measured local diagnostics and a multi-seed neutral/separate/overlapping-habitat baseline. It keeps reproductive weights unchanged, distinguishes ancestry drift from useful specialization, and records the modeled habitat-mixing deficit. The initial diagnostics-first scope was an implementation choice; that slice adopted no habitat policy or diversity floor. The subsequently approved habitat-aware follow-up is recorded below; neither request grants merge authorization. Read `docs/local-ecosystem-health.md`. |
| Habitat-aware competition | **Owner approved this next change** (2026-10-22, "do it") after the overlapping-habitat baseline. The implementation captures overhead-column context and conditions current-revision measured competition on the nearest supported depth inside the existing chunk radius. Descriptor and nearest-observation estimator are implementation choices, not owner-confirmed niche boundaries. No quotas, floors, distribution tuning, extra wild mutation or merge authorization. Read `docs/habitat-aware-competition.md` for model limits and validation. |
| Native habitat validation | **Owner requested the next native-server step** (2026-10-23, "next"). Validation exposed actor-height aliasing in the first overhead descriptor. The implementation correction measures the column span between observed boundaries, preserving measured competition and ordinary mutation; version 5 rejects incompatible old units. This is a capture-frame correction, not a new owner-confirmed niche model, coefficient or merge authorization. Read `docs/native-habitat-validation.md`. |
| Soft-cap ablation | **Owner approved** (2026-10-25, "do 1, 2, and 3") removing the mean-relative soft cap on within-category template scores, the scaffolding layer kept by the score-normalization ablation. A test-only control restores it; there is no live flag. See `docs/soft-cap-ablation.md`. No merge authorization. |
| Local inheritance range | **Configure in chunks, default 20 chunks** (owner, 2026-10-20). Local means a range around the loot's actual generation position in the same world, not a whole map/server. Implementation uses a horizontal radius; only recent measured activity inside it qualifies. The evidence window (24000 game ticks since 2026-12-22, before that 6000) is an implementation default, not a separately confirmed owner value. |
| Real in-world ability effects | **Top priority** within the engine work. Implement a small set of real, measurable effects and feed their outcomes back into selection. **Owner focus, 2026-10-20:** keep combat effects minimal; prioritize social, interaction and exploration effects. The owner approved **Gentle Harvest** (replant a mature crop using an existing planting item, respecting protection checks) and **Material Insight** (information about the inspected block) as the first slice. |
| Noncombat evolution timing | **Effects and feedback first; noncombat timing next** (owner, 2026-10-20). Effects landed in #405. The owner then requested the timing follow-up. Its implementation uses a configurable 100-game-tick window, measured utility earning existing-family reputation with durable fractional credit/debt, and ordinary stage evaluation/subscription refresh. These defaults are implementation choices proposed during the follow-up, not separately confirmed owner values. Existing progression/awakening/convergence gates and designed drift remain unchanged. |
| Ability extensibility | **Make abilities easy to add/remove** (owner, 2026-10-20). One catalog registration owns metadata and its optional live handler, shared by selection and execution. Timing consumes generic measured outcomes without ability IDs. Live selection includes implemented entries; the complete catalog remains available offline. Unsupported variants retain their executable base effect and record that fallback. Catalog code changes require restart. |
| Equipment and passive abilities | **Support passive abilities, off-hand use, secondary click, armor and elytra** (owner, 2026-10-21). **Speed first, then double jump**: the owner approved a configurable 5% default and strongest-copy default, with an **additive stacking option**, not multiplicative artifact stacking. The equipment follow-up implements six-slot binding, item-specific credit and owned passive-effect lifecycle; the next Double Jump follow-up is an opt-in native-input slice, with per-player charges and shared per-item feedback. The 0.42 strength / 60-tick cooldown are configurable implementation defaults, not separately confirmed owner values. The owner selected a disposable local Purpur 26.2 server for validation; no live deployment is authorized. Read `docs/equipment-ability-activation.md` and current validation status. |
| Integrations and standalone operation | **Support PlaceholderAPI and LuckPerms; core must also work standalone** (owner, 2026-10-21). These are required supported integrations, not required runtime installations. **AuraSkills support when found at boot** was added by the owner, who explicitly required checking the local skill and official docs and **preserving normal AuraSkills XP gain**. Whether to add extra skill XP is unresolved. **PacketEvents is optional**, only when needed. Keep plugin compatibility in mind for every future ability/system change; read `docs/plugin-compatibility.md`. No live installation/deployment authority is granted. |
| Environment pressure | **Co-evolve** with the artifact population, replacing the 4 fixed templates rotated by `Random(7331)`. |
| Ecology timing | **Game time, not wall clock**, so simulation matches live. **Persist** ecology state (niches, child niches, registry) across restarts. |
| Analytics PROPOSED -> ACCEPTED tuning loop | **Remove it.** No external tuning. The engine adapts from in-game outcomes. |
| Open-endedness verdict | **Compute it from data,** using the four emergence criteria above. Done 2026-12-22: `OpenEndedness.judge` replaced the fixed sentences of `OpenEndednessTestRunner`. |
| `diversityIndex`, `turnoverRate`, END, TNT | **Redefine** as bounded, per-window measures over live niches, defined in one place. Examples: Shannon/Simpson diversity over non-zero niches, per-window births and extinctions. |

## Correctness and operations

| Topic | Decision |
|---|---|
| Signed seeds | Any non-zero `long` is a valid artifact seed. `0` is the non-artifact sentinel. Never mask, `abs`, or remap seeds. Doing so merges distinct identities. |
| Storage load failure | **Fatal at startup only.** If storage fails at boot, disable the plugin. At runtime, refuse to load or save that one player's artifact, log loudly, and retry later. Never treat a failure as "no record" and never regenerate an identity. (2026-10-19: first answered "always disable", then revised after the risk of a brief DB outage taking the plugin down server-wide was flagged.) |
| `storage.fallbackToYamlOnFailure` | **Remove the option** (2026-10-19). A startup storage failure always disables the plugin; never silently switch to an empty store. |
| Reputation load failure | **Same treatment as artifacts** (2026-10-19): never treat a failure as "no record", never overwrite the real row. |
| Save failures | **Report them** (2026-10-19). A failed save leaves the entry dirty so it retries on the next autosave. Included in the baseline PR. |
| Loot stamping | **Equipment only:** weapons, tools, armor, elytra. **Shields are included** (owner, 2026-12-21). Shears, fishing rods and brushes are not (owner declined them, 2026-12-21); other utility items stay excluded too. Pickaxes, shovels, hoes, copper gear, spears and the mace count as tools/weapons/armor. |
| Where artifacts come from | Generated chests, trial vaults and spawners, enchanting tables, and **monster drops** (owner, 2026-12-23: "allow mob drops to make equipment, but not villager trades or fishing"). **Villager trades and fishing stay ordinary.** Only what a monster came with counts: what it picked up, and what an animal, an allay or an armor stand held, belonged to somebody (implementation choice, so that crafted gear can't be turned into artifacts through a zombie). It becomes an artifact when a player takes it, so the drops of a farm that nobody picks up store nothing (implementation choice). |
| Root `obtuseloot.command` (op) gate | **Not intended.** Everyone can reach `help` and `info`. Every privileged subcommand keeps its own permission check. |
| `/ol reload` | **Full safe reload** of every section that can be reloaded safely. Merge `/ol debug reload` into it (confirmed). |
| Debug permission | Console may bypass. **OPs may not.** OPs must hold `obtuseloot.debug` like anyone else, since the server uses LuckPerms. |
| `analytics.ecology.*` config block | **Delete it** from `config.yml`. World-lab keeps its own settings. |
| Dashboard | **Remove the HTTP web server.** Static reports stay, fed by Java engine output rather than the Python pipeline (confirmed). |
| Existing player data | **None exists anywhere.** Break storage formats freely. No migration code. |

## Tooling and process

**Canonical skill location (owner, 2026-10-20):** `skills/obtuseloot/` in this GitHub repository. Installed Claude/Codex copies and external mirrors are noncanonical. Record decision changes here through repository commits and refresh installed copies after comparing them. This supersedes the earlier external-only placement decision.

| Topic | Decision |
|---|---|
| Python synthetic pipeline (`codex/run_internal_pipeline.py`, chaos/population/meta scripts, dashboard balance JSON) | **Rewire to Java** harness output. |
| Historical docs and committed `analytics/` | **History only.** Nothing counts as evidence unless it is re-run on current code and the run is recorded. |
| Stale repo docs (historical `CLAUDE.md` at `fab9f2b` with its sandbox Maven-proxy section, `NEWCOMER_GUIDE.md`, `EVOLUTION_FUSION_TABLE.md`, others listed in SKILL.md) | Treat as stale. Refresh or archive them via PR. |
| Generated `analytics/` (~299 MiB, 943 files) | **Untrack and gitignore** going forward. History keeps it. |
| Maven layout | **Two modules:** the plugin (including the engine) and offline tooling (simulation/analytics). Not three. |
| Sensing-probe `>= 18` floor (`IntraCategoryNormalizationProbeTest`) | **Remove that one assertion** in the baseline PR (2026-10-19). Leave the rest of the test for the scaffolding-removal work. |
| Probe-test randomness and reachability targets | **Both** (2026-10-19, after the PR #400 CI failure): probe tests derive owner UUIDs from the seed so results are repeatable, and `ColdTemplateBootstrappingProbeTest`'s reach / named-template / top-share targets are dropped; its novelty checks stay. |
| Distribution assertions in probe tests | **Drop all of them** (2026-10-19, after main went red on two after the #400 merge): every reach / top-share / top-3 / per-category-minimum target across the probe tests. Keep crash, wiring and novelty checks. Also drop the JSD / lineage-divergence floors. **Keep** checks of what a scaffolding layer does (they go when the layer goes) and static registry-composition counts. **Delete `LongHorizonSimulationTest`** (only targets, about 7 min). |
| Ecosystem health test | **Required before the probe-target drop PR is pushed.** Fixed-seed simulation, **relative-only** loss from early-run diversity; no absolute niche/template target. Owner ordered #401, metrics, health test, then push. PR #403 now contains this regression (32 artifacts, 12 windows, first 3 baseline); it uses the proposed **25% maximum relative loss** setting. Owner selected doing the test first while holding wild mutation (2026-10-20). No engine tuning to make the test pass. |
| Tests | **Fast and full tiers.** Tag long simulation tests so routine builds skip them, and run the full suite before each PR. Tests keep generating their reports, but **write them to `target/` or a temp dir**, never into tracked `docs/` files. |
| 10 unmerged remote branches (naming, convergence refactor, evolution-stability, old analytics) | **Review once,** salvage anything useful, then delete. |
| PRs | **Grouped PRs** (related fixes batched). **Ongoing merge permission (owner, 2026-12-22):** "you have ongoing permission for merges on this project". Claude merges a PR once its own build passes. This covers merges only, not release tags or live deployment; for test servers see the 2026-12-22 entry on standing permissions. It replaces the earlier rule, under which each merge needed its own approval; the scoped authorizations below are history. The 2026-10-20 authorization covered the effects batch and its prerequisites. **Scoped authorization, 2026-10-21:** during the local-inheritance continuation, the owner instructed "once you've finished make the merge". This authorizes merging the current completed, tested inheritance batch and its timing prerequisite #406; it is not standing authorization for future work. **Later scoped authorization, 2026-10-21:** the owner instructed "merge" after the tested score-normalization follow-up. This authorizes the completed #408–#412 dependency stack and its documentation closeout only; it grants no standing permission for future merges or live deployment. **Scoped authorization, 2026-10-22:** "merge first, then do it" authorized the completed/tested #413–#416 stack before implementing the blanket-reinforcement ablation. Those four PRs merged into main; future PR merges remain owner-controlled. **Scoped authorization, 2026-10-23:** "merge and then tell me whats next" authorized the tested #417–#420 stack. All four merged, ending at main `ead039dbab44aa7ac6f9858d856f239dd6ef83ea`; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-25:** "retarget and carry both, then merge" authorized retargeting #424 to main carrying #423 and merging it; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-25 (later):** "merge it all" authorized merging #425 (status refresh), the holder-specialization sweep and the soft-cap ablation, after their full suites passed; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-25 (evening):** "merge and yes" authorized merging the niche-scaffolding ablation PR (replayable niche ecology, forced bifurcation and one-occupant reconciliation removed) together with the status refresh for #425 to #427 and the GitHub-first test note, after its pull-request CI passes; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-25 (night):** "merge" authorized merging the niche split-gate diagnostic PR (read-only gate observations, `gates.csv`, diagnosis note) after its pull-request CI passes; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-26:** after the share-at-source comparison the owner chose utility-weighted occupancy ("A") and said "you merge once it's clean", which authorizes merging that PR after its pull-request CI passes; this grants no future merge or live-deployment permission. **Scoped authorization, 2026-10-26 (afternoon):** after the 72-window check the owner said "do it and merge" for the organic niche splitting PR (cooldowns and caps removed, parent relief), after its pull-request CI passes; this grants no future merge or live-deployment permission. |
| Working mode | **Keep the project moving (owner, 2026-12-21):** "you keep making decisions as long as they don't break any established guidelines or decisions I've already made. Keep this project moving and bring decisions that absolutely need me to my attention while you keep working on other parts." Decide implementation questions that follow from this ledger; surface only owner-level questions (new player-facing policy, engine selection or top-down rules, anything under "Still open") and keep working meanwhile. This does not change the diff-before-push rule, merge control or deployment authority. |
| Releases | **`v`-prefixed tags** through `release.yml`. The next release bumps the version and gets corrected release notes. Leave `0.9.50-beta` alone. |
| Nightly CI | **Leave disabled.** |
| Minecraft / Java target | **Target Minecraft 26.2** (owner, 2026-10-21), using the stable Purpur 26.2 API and **Java 25**. Align Maven, all Java CI jobs, plugin metadata and build instructions. This supersedes the old 1.21.1/Java 21 target; it does not authorize server upgrades or deployment. |

## Roadmap order

1. **Green build and safety fixes:** signed seeds, analytics fixtures, storage-failure handling (fatal at startup, per-player refusal at runtime), permissions.
2. **Real ability effects** with outcome feedback into selection.
3. **Per-item identity.**
4. **Remove scaffolding,** behind ablation tests.
5. **Tooling:** two-module split, Java-fed simulation and reports, redefined metrics, tracked-data cleanup.

## Still open (do not decide these yourself; ask)

- **Organic niche splitting (owner, 2026-10-26).** "I don't want the cooldown to set pace, it needs to be organic"; "we should probably get rid of niche caps too and let them set themselves organically somehow"; "we want as much of this to be organic evolution as possible". The split cooldowns and niche caps are removed; a split relieves its parent's pressure, so niche count and pace come from pressure and extinction (`docs/organic-niche-splitting.md`). Prefer outcome-driven mechanisms over fixed limits throughout.
- **Remaining niche-ecology rules (owner, 2026-10-26/27).** "Lets try to remove them all and make sure we retain a healthy ecology" (forced displacement and migration, niche locks, inversion multipliers). The owner chose children defined by observed behavior (option 2). After the 72-window comparison (`docs/organic-niche-membership.md`): niche locks, the continuity sticky lock and inversion multipliers are removed (all health rules held; #432 merged). Corrected per-parent-tag and recency arms also failed the registered extinction rules, including under environmental change (`docs/organic-niche-membership-v2.md`, `docs/organic-niche-environment-shift.md`). Those research arms were not adopted. Forced displacement and soft migration stay; no replacement policy was approved.
- **Top-down mechanisms not covered by the scaffolding ruling.** These are: forced displacement/migration (removal pending, see above), production safety guards / dominance suppression, progression tier gates, archetype inertia/switch margin, and the drift cap. For each one, ask: remove, replace, or keep as a game rule? (See engine-map.md section 6b.)
- **Additional AuraSkills XP:** preserving normal XP is required. Whether artifact outcomes should grant extra skill XP remains undecided; no extra awards are implemented.
- **Branch naming convention** for new work. History uses `codex/<task>` and `claude/<task>-<id>`.

- **HomesteadCraft test and deploy path.** Testing backends versus a local disposable server first. Not decided.

## 2026-10-23: second inherited ability tradeoff

- Owner approved the suggestion to give Material Insight more information per inspection versus longer recovery, and test it alongside Double Jump across generations and changing conditions ("do it").
- Precision affinity, four baseline facts/60 ticks and 0.5 expression spreads are implementation choices, not a new owner-approved balance target. Record actual applicable facts and recovery separately from jump meters.
- Keep the catalog-owned model and generic per-item timing extensible; ordinary mutation, measured current-revision reproduction, the configurable chunk radius and optional-plugin/XP requirements remain. Wild mutation stays held.
- Initial implementation approval did not authorize merging. The owner subsequently instructed "merge" on 2026-10-23, authorizing the completed/tested #421 prerequisite and this Material Insight follow-up after validation. #421 merged as `418807e45706b44e06eaf6697bb3b005d41dda08`. This is scoped to the current batch, not future merges or live deployment.

## 2026-10-23: independent ecosystem-condition experiment

- Owner approved crossing crop/stone targets independently of low/open ceilings, varying ability loadouts/opportunities and tracking output, recovery, parentage and diversity through environmental changes ("do it").
- This slice is a diagnostic experiment. Keep production selection and mutation unchanged; report limitations and measured deficits rather than forcing population distributions. Assigned loadouts and modeled jump physics do not establish natural ability selection or niches.
- Four sites, three input arms, separate birth-slot input streams, 12 rounds at 20 ticks and the generation-4 target/generation-6 ceiling changes are test-design choices, not production balance rules.
- The previous scoped merge authorization covered #421/#422 and has been consumed. This new experiment has no merge or live-deployment authorization. Wild mutation remains held; integration/XP coexistence requirements remain.

## 2026-10-24: holder target context

- After the #423 counterexample, the owner was offered three options: holder-activity context, per-target relative scoring, or recording the target only. The owner selected **holder-activity context** ("go with option 1"). An origin material descriptor was rejected first because birth origins (enchanting tables, loot locations) do not carry the targets evidence is measured on.
- Each sample records holder and exact block-material action target. Births weight current local parents by the receiving holder's recent attempt mix over targets the competing parents were measured on. No holder, or no overlap, keeps pooled fitness. Parents stay inside the configured chunk radius.
- **Changed on 2026-12-23 (implementation choice under the open-ended evolution request):** the holder's activity still decides,
  but every kind of thing they deal with counts the same, however often, and a parent's fitness is the measured benefit alone,
  without type weights or penalties. With no holder or no overlap every kind served nearby counts the same.
- Implementation choices, not owner-confirmed niche boundaries: the holder mix comes from the whole pool inside the outcome window; materials are exact and ungrouped; unmeasured targets contribute zero; health diagnostics stay holder-blind.
- No quotas, floors, boosts or distribution tuning. No merge or live-deployment authorization. Wild mutation remains held.

## 2026-10-24/25: recovery counting, extra abilities, plasticity scope

- The owner approved each pre-registered run in turn: larger populations, total-utility parent fitness ("try it"), counting recovery once ("do it"), shared recovery and holder-weighted competition, then the holder run ("try it").
- The owner asked for a downside to items having more abilities. Options offered: shared recovery, per-ability competition, averaging instead of summing, a shared gene budget, a fixed per-ability penalty. The owner chose **shared recovery** and **holder-weighted competition** ("i like 1 and 2"). Holder weighting was then found to add no cost to extra abilities; it is the crop/stone niche mechanism. The owner asked to resolve the shared-recovery gaps ("well figure it out").
- **Plasticity stays out of the PR** (owner choice, 2026-10-25): inherited target plasticity was not confirmed and remains research only.
- Adopting the formula changes is the owner's PR review decision; no merge authorization. No quotas, floors, boosts or distribution tuning. See `docs/recovery-selection-research.md`.

## 2026-11-01: Redstone Sympathy reads the clicked state

- Native validation showed the report described the block after vanilla's right-click change. The owner chose to report the state as clicked ("do 1"). The listener copies the clicked block data when the event fires; a material change before dispatch delivers nothing. No merge authorization.

## 2026-12-21: first social ability

- The owner chose the first social interaction: **"seeing" someone within the same chunk**. Another player in the holder's chunk (same world) is the social observation; no line-of-sight or targeting is required. It builds on the existing catalog and its trigger rather than a new invented one.

## 2026-12-21: convergence keeps the physical item

- **Convergence changes the artifact, never the item** (owner, "2" of three options). It reshapes name, story, genes and abilities; a bow stays a bow and nothing becomes netherite, a trident or an elytra. The recipe target survives only as the theme recorded in the convergence traces. Natural convergence, `/ol force-converge` and the simulation share this rule. No player data exists, so there is no migration.

## 2026-12-21: duplicated artifact items

- **One active copy, reported** (owner, "B" of four options). Copies made by an exploit or creative cloning carry the same storage key and share one identity, history, genes and recovery. The first equipped copy is active and every other copy is dormant until it is put away. The holder of a dormant copy is told, and the server log names both players. Nothing is deleted, stripped or forked. Detection needs both copies equipped at once. The one-second confirmation and five-minute repeat interval are implementation choices.

## 2026-12-22: names removed from the pools

- The owner dropped four built-in name parts that could upset players: "Xenophobic", "Xenocide", "of Xenophobia" and "of the Killing Fields". The suggestive ones stay. Don't add hate- or genocide-related names back.

## 2026-12-23: at least 50 base abilities, hardly any for combat

- "We need to have at least 50 possible base abilities with more through emergent open ended evolution" (owner). A base ability
  is one that works on a server, not a catalog entry without an effect. On that day 10 worked.
- "Keep in mind we want to avoid combat abilities as much as possible" (owner, same day), then corrected: **"combat abilities
  are fine as long as they're not just bonus armor or damage etc"**. So no plain stat bonuses; a combat ability has to do
  something of its own.
- Which abilities, and how they are built, are implementation choices. The registered open-endedness run waits for them.
- **Since `docs/abilities-that-act.md` (same day) 55 work, 54 by default.** A test fails below 50. Not ruled, to bring up with
  the owner: seven of them only add to a non-combat attribute (step height, reach, sneaking speed and the like), as the older
  Fleetfoot does. Read strictly as "no plain bonuses" they would not count, which leaves 48.
- **An ability without recovery of its own neither waits for the item's shared recovery nor starts it** (implementation
  choice, 2026-12-23, an interpretation of the owner's shared-recovery choice of 2026-10-25, not an owner ruling). Shared
  recovery is the cost of using an extra ability; "cactus does not hurt you" is not a use, and would stop holding whenever
  another ability of the item rests.
- **No ability hands an artifact to another player or shows a hidden player** (implementation choice, 2026-12-23): Open Hand
  refuses artifacts, and abilities that reach other players skip the invisible, spectators and players the holder cannot see.
- **"More through emergent open ended evolution" is built as: a sense may come to do what a base ability does**
  (implementation choices, 2026-12-23, not owner rulings). A line learns an act only from the abilities its parent carried;
  the act needs the base ability's own permission and passes its checks; its cost is added to the shared recovery; what was
  asked for by a click counts at once. **By itself an item does nothing to the world, only to its holder:** otherwise a
  holder who merely walks past would have other plugins asked for leave to build, and be told no, over and over.
  Nothing favours such parts: no added weight, no reserved share of births. Seven abilities lend what they do so far.
  **A spectator's items do nothing** (implementation choice, 2026-12-23): they tell nothing, do nothing and earn nothing.

## 2026-12-23: no alpha until open-ended evolution works

- "We don't qualify as alpha until we get open endedness working right" (owner). This withdraws the approval of the tag
  `v0.10.0-alpha`, which was never pushed. **Nothing is released until open-ended evolution holds up, and then the tag needs a
  new approval.** "Works" is measured as `docs/open-ended-evolution.md` registers it.
- **After the registered run** (2026-12-23, rows 1 to 4 passed everywhere, row 5 failed in the changing and the living
  world) the owner was asked: is this enough to call it an alpha and push the tag, or should growth (row 5) and the gap to
  the hand-made kit be worked on first? Answer: "I want both", and asked which of the two readings was meant: "The
  latter" (owner), that is, both growth and the gap to the kit, before any alpha. **No tag now. The alpha waits until
  growth goes on and evolution is no longer behind the hand-made kit, measured in a registered run, and then the tag
  needs a new approval.**
  Where that stands (2026-12-24, fifth registered run, seeds 701 to 712): evolution is ahead of the kit in all three
  worlds, on a state with the one line (decided by the owner later that day, see below) and with new searches at full
  reach, which the owner has not ruled on. Growth (row 5) fails in every world. What growth is to mean for the alpha
  has been put to the owner and is open.
- **What growth is to mean (owner, 2026-12-24).** Asked whether the alpha should keep waiting for abilities to keep
  growing, or whether it is enough that evolution keeps adapting without abilities getting larger, and told that
  "keep growing" meant abilities with ever more steps, conditions and marks, the owner answered: "Growth is desired, but
  too big would get unwieldy. we want to make sure we've got plenty of different abilities. is everything curently doing
  this scavenger hunt thing?" **So: growth is wanted as more different abilities, not as ever larger ones, and size is
  to stay manageable.** The reading is Claude's and was told to the owner. What follows from it, also Claude's reading:
  row 5 as registered (working parts per ability must keep rising and beat the arm that may not grow) asks for the thing
  the owner does not want without end, and it is Claude's own addition; it is reported as before and no longer stands
  between the project and an alpha by itself. What takes its place has to measure variety in what abilities do, and is
  to be fixed in writing before the next registered run. The answer to the owner's question, given the same day: what
  evolution makes new is all of one kind, a sense that finds the nearest thing and tells where it is; the 46 base
  abilities that act are inherited as they are; a sense can take on what a base ability does for 7 of the 53 and did so
  in none of the fifth run's trips; and the test world counts only trips led. **Variety in what evolved abilities do is
  therefore the work before an alpha.** A tag still needs the owner's approval.
- **How varied (owner, 2026-12-24, after that answer): "yeah, we want extremely varied abilities and we want to think
  way outside the box".** So evolved abilities are not to stay inside "find a thing and say where": evolution is to
  combine very different occasions, conditions and effects. What stays in force while doing so: no plain bonus to armor
  or damage; nothing in the world is changed without the holder's own act on it and the say of whoever guards it; no
  top-down control; wild mutation stays held; abilities stay easy to add and remove.
- **The owner's examples of what is meant (2026-12-24): "yeah, we want things like bows that pause the arrow at it's
  apex for ten seconds and transition the players camera to that spot for that time. javelins that allow you to vault
  overtop of enemies, etc".** These set the bar: abilities that belong to what the item is and how it is used (a shot,
  a thrust), and that do something to the projectile, to the holder's view or to the holder's own movement. Claude's
  reading: such things are to exist as abilities, and their parts (the occasion, what it is done to, what is done) are
  to be building blocks that evolution combines into further ones.
- **Two more examples from the owner (2026-12-24): "what about armor that changes the wearers size to a single block
  tall and another to three blocks tall".** Both are to exist, and changing the wearer's size is to be one of the
  building blocks.
- **How long effects last (owner, 2026-12-24): "effects can last a limited or unlimited ammount of time too with varied
  recharge rates".** So what an ability does may be over in a moment, last a set time, or last as long as the item is
  worn, and abilities are to differ in how long they take to recharge.
- **How it is to look (owner, 2026-12-24): "we can also do some cosmetic only stuff like particle effects on attack/block
  or constantly to show effects etc. everything should be visually apealing and use transition effects where possible
  etc".** So an ability may be for show alone, on an occasion or all the time, and whatever an ability does is to be
  seen to begin and to end, with a transition where the game allows one.
- **Charges and how they come back (owner, 2026-12-24), in three messages:** "maybe some effects with instant durations
  could carry a limited number of charges with varied recharge conditions from waiting a specified length of time to
  performing a specific action/crafting a specific item"; "killing a specific mob could also be a condiiton"; "waiting a
  length of time should allow for both keeping the timer running when a player is logged out and pausing the timer".
  So an ability may hold a limited number of charges, and a charge comes back by waiting (one kind of waiting goes on
  while the player is logged out, another stops then), by a certain action, by crafting a certain item or by killing a
  certain kind of mob.
- **Evolution is to come up with these itself (owner, 2026-12-24): "we want the plugin to come up with it's own
  conditions via evolution/mutation too"; "not just recharge conditions, but all inherited traits should get the same
  treatmenet".** So nothing an ability inherits is picked from a list written for the purpose: the occasion, what it is
  done to, what is done, how long it lasts, how many charges it holds, what brings a charge back and how it looks are all
  put together from parts that mutation recombines, using what the line's holders have met and what the game itself has.
- **One look for everything players see, with nothing to download (owner, 2026-12-24): "we also need to come up witha
  good consistent look for the player facing side of things. we don't want to require players download anythign
  specific, so no custom resource packs or anything, but we need nice looking player facing info showing item rarity
  and traits and name and lore etc".** So: no resource pack and no client mod, ever; one style for an item's name,
  rarity, traits and lore wherever a player meets them.
- **What was built for it (Claude's design, 2026-12-25; all of it open to the owner).** `docs/look.md` describes it.
  One palette, `text/Look`, for the item, chat, the line above the hotbar and the commands: a name in the colour of
  its rarity, gold for what the plugin names (an ability, a heading), dark aqua for a step in an item's own life, grey
  for what is told, white for what it is told about, dark grey for what holds a line together. An item's text reads:
  rarity with a sign and what the item is; three traits; awakened and converged when it is; its story; its abilities.
  Three choices in it are Claude's and not the owner's:
  1. **Rarity is how much an item tells or does, set beside the last 256 items the server made**, in the game's four
     rarities and colours (at most one in two is uncommon, one in eight rare, one in thirty-two epic; nothing is rare
     until 32 items were made). There was no rarity before, and the plugin has no drop table to take one from. It is
     worked out when an item's abilities are first known and when they change, and kept with the item, so it stays
     true in a chest. It is a label: no ability and no choice of a parent reads it, so it steers nothing. A rarity by
     how few items share an ability was considered and left, because every new line would start as the rarest thing
     there is and every proven one would be common.
  2. **"Traits" are the three inherited traits an item has most of**, in one word each. The owner's message names
     traits without saying which; the nine genes are the only inherited traits an item has.
  3. **The name an item was given by the plugin is recorded on the item**, since its colour now changes with its
     rarity and can no longer mark it. A name that reads otherwise was given in an anvil and is kept, as before.
- **The line above the hotbar is for changes only (owner, 2026-12-24): "the line above the hotbar should only be used
  to show state changes etc since we already use it for sontant health/mana info on the server".** So nothing stands
  there for long and nothing is repeated there: a brief word when something begins, ends, is spent or comes back.
  This narrows the decision for the one shared line of 80 characters taken earlier the same day: the limit and the
  sharing stay, and what a sense tells its holder while travelling is to move somewhere else.
- **Close integration with PlaceholderAPI, LuckPerms and AuraSkills (owner, 2026-12-24): "ok, we want to closely
  integrate with all three of those wherever possible. placeholderapi and luckperms can become ful dependencies if
  needed, but try to keep auraskills optional while still tightly integrating wherever you can".** This replaces the
  ruling of 2026-10-21 that the core must also work standalone: PlaceholderAPI and LuckPerms may be required where that
  buys something; AuraSkills stays optional and is used fully when it is there.
  What was built for it (implementation choices, 2026-12-25, open to the owner): none of the three became required,
  because nothing built so far needs one of them to work. PlaceholderAPI gets, for each slot, whether it is ready, how
  long it recovers, its charges, and whether it is awakened or converged. LuckPerms gets three contexts,
  `obtuseloot:equipped`, `obtuseloot:awakened` and `obtuseloot:converged`, so that a server can grant or refuse
  anything by them; the plugin still writes no permissions. With AuraSkills installed, everything the plugin puts
  above the hotbar is sent through AuraSkills, which holds its own health and mana line back for three seconds.
  **Not built, and the owner's to decide:** abilities that cost AuraSkills mana, and skill experience for using them.
  The compatibility contract in `docs/plugin-compatibility.md` forbids duplicating another plugin's rewards and
  replacing its accounting, and either coupling would touch that.
- **Sub-agents (owner, 2026-12-24): "make use of subagents to keep things moving along. be judicious about what type of
  agent since i've still got a 5 hourly limit to worry about".** A few at a time, the light read-only kind for
  surveys, full ones only for work that has to write or test.
- **What counts as of use (Claude's decision, 2026-12-25; the owner's to overturn).** What an ability does counts at
  once only when its holder asked for it: a click with the item on a block or a creature, or a jump pressed in the
  air. Anything else, told or done, counts when the holder goes on with what it concerned (breaks, clicks or strikes
  it; a shot that strikes counts as a strike). Until this day whatever a base ability did counted every time, and so
  did what evolved abilities did since 2026-12-24. Measured in the test world with deeds, any credit for what an item
  does by itself brought finding down to about a third of the hand-made kit's level (trips led 0.41 to 0.52 against
  1.34); with this rule it is level with the kit (1.40). It is also the owner's fourth requirement read strictly:
  survival by what is measured in the game, and an effect nobody asked for is not a measured wish. **What it costs,
  which is why it is the owner's to overturn:** the 28 base abilities that answer a happening by themselves (the
  replanting hoe, the magnet hands, the soft landing and the like) are no longer selected for, and neither is any
  evolved leap, shove or change of size that names nothing its holder then deals with. They vary by mutation and
  travel with items that earn their place by finding or by something asked for. Nothing in the plugin can tell a
  liked leap from an unwanted one. The alternative the owner may prefer is to count them and accept that they crowd
  out finding. Numbers and the other rules tried: `docs/open-ended-evolution.md`, "What counts, measured".
- **Row 5 in a world where abilities act (Claude's reading of the owner's answer on growth, 2026-12-25).** "Plenty of
  different things done" takes the place of growth: at least ten ways of doing in even use among a hundred abilities
  that do something, lasting, not owed to the aids, new ways still coming into use, and more acting abilities than
  random parents give. The threshold of ten is Claude's. Growth is printed and not judged. The sixth registered run
  is 24,000 turns long, a quarter of the earlier ones, because a turn in these worlds does several times as much.
- **After the sixth registered run (owner, 2026-12-25, later), in their words:** "unasked abilities should also be
  evolved/inherited/mutated. evolution needs to not level off,at least not too bad. we need to track down the cause of
  the failures and fix them. you need to have the script take screenshots or something so you can test tooltips etc.
  we need to make sure we listen to claims plugins and don't trigger anticheats, especially vulcan. as much of this
  should be multithreaded as possible to avoid bogging down minecrafts main thread (research best practices on this).
  10 blocks is fine." What follows from it:
  - **Unasked abilities are to be evolved, not only carried along.** This overturns the cost of Claude's counting rule
    of the same day: what an item does by itself must be selected for by something measured in the game. How is
    Claude's to work out and the owner's to judge.
  - **Evolution is not to level off, "at least not too bad".** What that is measured by is to be fixed in writing
    before the next registered run.
  - **The failed server checks (E5, and D23 once) are to be traced to their cause and fixed.** This is the owner's
    instruction to change product code or an expectation where the cause requires it; each change is recorded with
    its reason.
  - **Tooltips and the rest of what players see are to be looked at as pictures**, made by the test kit.
  - **Claims plugins are to be obeyed and anticheats not triggered, Vulcan above all.**
  - **As much work as possible off the server's main thread**, after research into best practice.
  - **New searches at a sense's full reach of ten blocks: ruled, stays** ("10 blocks is fine").
  - **More abilities (owner, the same day, later): "I need you to come up with some other interesting/unique
    abilities and get them in as well".** They follow the earlier rules: far outside the box, no plain bonus to
    damage or armour, visible starts and ends, inherited and open to mutation like the rest.
  - Claude's reading, not the owner's words: no alpha before these are done. The owner did not answer the question
    about an alpha and listed these instead.
- **How what is done unasked is selected for (Claude's decision, 2026-12-25; the owner's to overturn).** It is tried
  the way a remedy is tried. One occasion in ten that an ability would answer unasked passes unanswered, at random,
  and nothing is said (`ecology.unasked-pass-one-in`, 0 turns it off). The game counts four things for every player:
  health, food, experience and what they pick up. Five seconds after each occasion these are compared between the
  answered occasions and the passed ones. What is tried is a deed: the occasion and one thing done on it, to whom and
  in which way, apart from how strongly, under what condition and how often; an ability that does several things
  tries each at once, and a base ability is its own deed.
  Everybody's trials of a deed are added up for as long as the server runs, older ones fading. Once a deed is shown
  to help beyond three times what chance would show, each time an item does it is a measured use of that item, worth
  what the trials show, and it competes for parenthood like any other use. No deed is given a worth by hand and
  nothing knows what any deed does. **Why this and not something simpler:** comparing with how such occasions go for
  everybody was tried first and bred items that answered only "when health is below full", when health comes back by
  itself; only chance can pick occasions that differ in nothing but the answer. One item, and one exact ability, meet
  far too little in twenty minutes for anything to show. **What it costs, which is why it is the owner's to
  overturn:** every ability that acts unasked stays silent one time in ten, the hand-made ones included (a soft
  landing fails one fall in ten; a move set off by sneaking or by a shot does not come one time in ten). Dials and
  conditions inside a proven deed are not told apart; they are selected only by how often the deed gets done. Things
  done together are not told apart either while they are only done together. A deed
  that pleases players without moving any of the four counts is still not selected for. Proof is slow on a small
  server: a difference of half a standard deviation takes about four hundred occasions. The numbers that are
  Claude's: one in ten, five seconds, the four counts, three standard errors, 4,096 trials remembered. Details and
  what was measured: `docs/open-ended-evolution.md`, "Round 7".
- **Fewer sub-agents (owner, 2026-12-25): "reduce your use of sub-agents by 20-30%".** Said after the usage limit
  was reached during the work. **Relaxed later the same day:** "you can use more subagents, I just don't want to run
  out of usage too far before my reset". So: helpers for pieces that are truly independent (research, audits, a
  self-contained tool or change in its own worktree), cheaper models where they do, and no large fan-outs.
- The version is `0.10.0-dev` and the draft notes are in `releases/unreleased/` (implementation choice). The release workflow
  refuses any other tag. Merging into `main` no longer waits for a tag.

- **Items leave marks for each other** (implementation choice under "make your own decisions", 2026-12-23; not an owner ruling).
  Without something that evolution itself brings into the world, it only follows what the world supplies. It fits the owner's
  priority on social and exploration effects. Limits set on purpose: blocks only, never a creature or a player; the mark never
  says who left it or when; it shows within 60 blocks at most.
- **Marks don't fade with time.** "20 minute fade is dumb" (owner, 2026-12-23). A mark stays as long as its block, is saved, and
  goes only when the block is gone or broken, a newer mark takes its place, or more than 1,024 newer marks on that kind of block exist
  (65,536 in all, to bound memory; implementation choice).
- **What serves near by may be the new ability** (implementation choice, 2026-12-31; the owner's to overturn). A birth that
  draws a whole new ability has the evolved abilities that were of measured use around there in the draw too, each once. It
  stayed by a rule fixed before the twenty-third registered run and knows its price: on 72 new seeds a fifth more trips led,
  a tenth more newcomers served, 5 percent less health lost, and 8.4 percent fewer different ways of doing among 100
  abilities (a tenth was the line, set by hand). It is no cap, quota or favourite: it names no act and goes by what holders
  did. *Use it or lose it,* that what was of no use to the parent's holder is lost and changed first, was tried beside it
  and is not in the code: the two together cost 12.2 percent (twenty-second run).
- **How abilities vary at a birth** (implementation choices, 2026-12-23; edited the same day in the fourth round, after the
  owner asked for growth and the gap to the hand-made kit to be worked on). One change per birth on average for the whole
  item, shared over everything it holds (each ability and each part of each sense), more or less by the parent's genes.
  About four births in ten bring none: a child that is a copy of its parent is what a line of descent is made of. A change
  to a sense is first of all a whole reading that comes, goes or is replaced, each one time in four; the fourth time it is
  finer; one that cannot be made is drawn again. A reading that comes or takes another's place is as often fresh as it is
  a copy turned to something else the line's holders acted on, so that the way and the reach a line has found serve for
  the next thing too (2026-12-24; nothing comes from a list, the copy is of what the line carries). Earlier that day every part of a sense had the same chance to change (and
  half a change per birth in the first trials). For some hours in the fourth round one change was drawn for each sense at
  each birth: families born fell to a tenth and row 2 failed in two of six cases on the development seeds, so that was
  taken back. Kinds of change are judged by how often items lead players on the development seeds, never by diversity;
  the count of changes must also leave lines of descent, which is the owner's second condition. One change for each
  sense drawn so that four children in ten are still copies was measured on 2026-12-24: it leads more often where wants
  change if a message may tell everything, makes no difference under the one line, and halves the families born. It is
  not in the code and waits for the owner's decision about the line. A search that is new starts at the full reach of a
  sense, ten blocks, and no longer anywhere from two to ten (2026-12-24, after the fourth registered run found evolution
  behind the kit in the living world): reach was what the kit had, and where things lie far apart most credit is for what
  a holder uses in passing and cannot select for it. This is a starting point set by hand, the same as the kit's, and is
  said so wherever the kit is compared. Offspring may shorten reach as before, but such a change is rare and in the runs
  looked at reach stayed at ten: in effect it is no longer something evolution varies. Senses that act through a search
  act as far as it reaches, so new ones now do so at ten blocks as a rule. The owner ruled on 2026-12-25 that this
  stays ("10 blocks is fine"); it was merged in #450. Four changes to how credit is counted (nothing for what was at hand, only direct trips, by
  distance in two forms) were tried first and taken out, because none led players more often in every world on the
  development seeds. No cap, floor or target size exists; a sense of one reading can only grow, so
  length drifts upward even without selection, and that drift is not counted as growth. This is ordinary mutation; wild
  mutation stays held.
- **DECIDED (owner, 2026-12-24): above the hotbar one firing of a sense tells one line of 80 characters, its name
  included, and worn items that speak at the same moment share that line.** Asked: "Do you want the one-line limit of 80
  characters on messages above the hotbar, with items that speak at the same moment sharing that line, or should a sense
  keep telling everything it finds even though long lines run off the screen?" Answer: "80 cahracters" (owner). Claude
  read that as yes to the limit together with the shared line, said so, and proceeded on it. (Proposed by Claude in the
  fourth round, 2026-12-23, and kept as a separate commit until this answer.)
  What finds no room is not told, costs nothing and earns nothing, and nothing after it is told. What a sense does it does
  all the same. Senses that answer a click are told in chat and are not limited. Reason: that line does not wrap, and a
  grown sense told four and more things at once, which runs off both edges of the screen. **It is a bound set by hand and
  trades away some emergence:** what one message tells can no longer grow past a line. On the development seed everybody
  led players a third to a half less often with it, evolution and the hand-made kit alike.
  **Part of the same decision: the line is the holder's, so what several worn items tell in the same tick shares
  it,** joined by " · "; a later item gets what is left, and what finds no room is not told, costs nothing
  and stays ready. Reason: above the hotbar a new line takes the place of the one before, so of two items that answered
  one chunk crossing a player saw only the second, while both were charged and credited (shown on a server, check E11).
  In the model everybody then leads a quarter to a half less often again, the kit as well; the earlier numbers counted
  lines nobody saw. No item is put before another: the order of speaking is unchanged.

- **2026-12-26, known deeds are tried more rarely (Claude's decision, the owner's to overturn).** The server kit
  failed five checks of abilities that had each been let pass once. Once sixty-four occasions of a deed have been let
  pass on the whole server, one in a hundred passes and no longer one in ten. It goes by counts and never by results.
  Cost: a difference smaller than four tenths of a standard deviation is found ten times more slowly.
- **2026-12-26, from the owner, after the eighth registered run: "Don't worry about alpha, just keep going".** Asked
  whether the state after the eighth run (rows 1 to 7 hold, not behind the kit by the rule below, the limits named)
  should be called an alpha and tagged, the owner answered with those words. So: no tag, the question of an alpha is
  not to be raised again until the owner does, and work goes on from the roadmap. My reading, the owner's to correct:
  it is neither a yes nor a no to the alpha.
- **2026-12-31, decided by the owner: crouching out of a view that nobody asked for counts against the ability.** Asked
  "If the player crouches to get out of that view, should it count against the ability, so it gets passed on less? I
  recommend yes. The alternatives are to leave these views as they are, or to only start them when the player asks, which
  would end the bow that shows the view from its paused arrow", the owner answered: "yes, crouching out should count
  against it". So views that begin unasked stay, the bow's among them. How much one crouch counts was not said; what is
  built for it is Claude's choice and the owner's to change.
- **2026-12-26, decided by the owner: against the kit, finding and safety both count.** The seventh registered run:
  all seven rows pass in all three worlds, and by trips led the plugin with its aids is behind the hand-made kit in
  the changing and the living world, while its players lose a third less health than the kit's. The cause is this
  round's verbs that deal with attackers: items spend abilities on their holder's safety, and the kit is made only of
  abilities that find. Asked "count both finding and safety against the kit, keep finding alone and let items hold
  more abilities, or give the kit the new abilities too?", the owner answered "1": **count both**. The rule as
  written down before the next run (`OpenEndedness.against`): finding is trips led, safety is health lost, each the
  plugin less the kit, seed by seed in the last third, clear when more than twice its error from zero. Behind in one
  and not ahead in the other is behind; behind in one and ahead in the other is not behind. This is a little stricter
  than the sentence the owner was shown ("not behind on finding or, where it is, ahead on health kept"): it also
  calls the plugin behind when it loses clearly more health than the kit without finding clearly more. How much
  safety makes up for how much finding is not weighed; both shares are printed. The seventh run was judged by the
  old rule and stays so; the new rule decides from the eighth run on.

## 2027-01-01: say when it is an alpha

The owner: "tell me when you've got what you'd consider an alpha". Told the same day that the plugin as it stands would be one, with its
known limits. That is an opinion asked for and not a release: a tag still needs the owner's yes.

## 2026-12-22: the next release is an alpha, 0.10.0-alpha (withdrawn on 2026-12-23, see above)

- The owner approved ("yes, do all that") one pull request with the fixes from the second server run, its merge (#444, `bb39495`), and the tag `v0.10.0-beta` after a passing build of `main`. Before that tag was pushed the owner decided: "should we be calling this beta yet? I think we should call it an alpha". **`v0.10.0-beta` was never tagged;** the version is `0.10.0-alpha`.
- The alpha ships with the remaining selection aids on and says so in its notes. No live deployment is authorized.

## 2026-12-22: standing permissions for merges and test servers, and how many agents to use

- "you have ongoing permission for merges on this project" (owner): see the PRs row above for what it covers.
- The owner first invited more sub-agents, then stopped it: "Whoa, way too many, now you're blowing through my 5 hours limit".
  Later the same day: "Continue making use of sub agents wherever it makes sense, just keep in mind my 5 hourly limit". So:
  a few sub-agents where they clearly help, and no large multi-agent run without asking.
- "You always have permission for temp servers and accepting eula" (owner): a temporary test server needs no question. It
  stays isolated, as `server-tests/release-readiness/README.md` describes. Live servers and release tags still need approval.
- "Just keep the latest server so you don't have to keep remaking it from scratch. Just turn it off when not in use" (owner):
  keep the prepared server files after a run, and leave nothing running. In a cloud session they last only as long as its machine.
