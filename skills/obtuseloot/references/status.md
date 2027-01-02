# ObtuseLoot project status (volatile; dated entries)

## 2027-01-02: round 30: all the code that runs on a live server read through, and what that found

The owner asked for a complete code audit, done by the assistant itself and not handed to helpers. No tag. No act is added; the condition of the
twenty-first run is still not met. Nothing in how evolution selects is changed.

- **Read in full:** every package that runs on a live server, `plugin.yml`, `config.yml`, `pom.xml` and the workflows. **Only skimmed:** the offline
  tools in `simulation` and the parts of `analytics` no command uses. The compiler's full warnings and SpotBugs' notes were gone through as well.
- **Nothing was found that loses items or stored data, or lets a player do what they may not.**
- **Mended, seen by players:**
  - Another plugin that revives a dying player at the last moment left their items silent until they rejoined, changed world or died (R30-3).
  - Killing fast with single blows makes an item drift at about two kills in five, without end, and each time its holder read a chat line: 476 lines in
    1,200 kills one second apart. While the item is unstable in the same way already, nothing is said now. How often it drifts is unchanged.
  - Abilities that answer a hurt also answered good effects, such as a speed potion (R30-1).
  - A view ended when something tried to teleport its holder, even if another plugin refused the teleport (R30-2).
  - A death that another plugin calls off no longer costs the item its reputation, and is no longer learned from as a death; nor does such a kill count.
- **Mended, under the hood:** each part of a tick and each step of the shutdown is reached even if one before it fails; a second `/ol reload` still names what
  waits for a restart (R30-4); telemetry that cannot be restored no longer keeps the plugin from starting; an item's record keeps the fitness of its last 16
  gene revisions and not of all; what an item has met is saved even if only its circumstances were new; words are lowered the same on a server of any
  language; a text whose hash is the smallest number no longer fails; a few unused methods are gone.
- **Settings:** `ecosystem.parameters.lineageMomentumInfluence` and `safety.periodicConsoleLogIntervalTicks` did nothing and are out of `config.yml`.
- **Known and left:** a lineage's record grows with every birth in it (5,000 births take 11 ms to encode at a save, 20,000 take 46 ms, one lineage a tick).
- **Open for the owner:** the other end of the drift question of 2026-12-22. With the default settings drift stops for who needs several blows a kill and
  never stops for who needs one.
- **State:** quick tier 1,377 tests, 5 skipped as before, no failure; slow tier 56, 8 skipped as before, no failure. Server kit: the scenarios the changes touch
  (loot, transformation, wards, strikes, views, death, camp, crouch, R30), 101 of 101 and 8 of 8 after the restart; storage on files, SQLite and MySQL;
  `companions` 9 of 9 and 8 of 8; `guards` beside WorldGuard 72 of 72 and 8 of 8 and beside GriefPrevention 69 of 69 and 8 of 8. R30-1 to R30-4 fail on the build
  before. The whole kit in one go was last run in round 26 and is due on the build that is released.

## 2027-01-01: round 29: release notes for a first alpha, checked against the code, and two small faults found by it

No tag; whether and when is the owner's to say. No act is added; the condition of the twenty-first run is still not met. Nothing
that bears on evolution is changed.

- **The draft release notes are written anew** for what the plugin does today (57 base abilities, 54 acts, claims, anticheats, threads,
  known limits), and were then read line by line against the code by a second reader. Some twenty-five places were wrong or said too
  little and are corrected, there and in the README, the command guide and the comment on claims in `config.yml`.
- **Warnings that were missing:** abilities stay silent now and then, Feather Landing among them; what an ability may do to a player after a
  blow; a view makes its holder a spectator; acts that may cross a server's rules (`stash`, `camp`, `window`, `bench`).
- **Fault: the placeholders `rarity` and `traits` were never answered.** They were worked out and then refused, so a server saw the bare
  placeholder. Mended; checked beside PlaceholderAPI 2.12.3 (X9), where the build before fails.
- **Fault: `/ol reload` did not say that `ecology.unasked-pass-one-in` needs a restart.** It does now.
- **The command guide lists all 54 acts** with their permissions, and a test holds it to that and to every placeholder field.
- **State:** quick tier on this tree 1,366 tests, 5 skipped as before, no failure. Server kit: the `companions` scenarios alone, 9 of 9 and 8 of 8 after
  the restart. The slow tier and the whole kit were last run in round 26; the plugin code differs from that by the two mended faults only.

## 2027-01-01: round 28: new parts from what serves near by do not make further acts cheaper (a development look)

No tag. No act is added; the condition of the twenty-first run is still not met. **No plugin code is changed:** documents and data only. The code is
that of round 26. No registered run was made, for nothing came out that would go on to one.

- **What was asked:** most of what the 37 idle acts cost comes from the draw of new parts. Would more parts from abilities of measured use near by, a source
  thought not to thin out with every act, make them cheaper? Three ways, with 54 and with 17 acts, three worlds, 72 development seeds, 1,728 jobs.
- **No.** The 37 acts cost 12.6 ± 1.2 percent today and 14.2, 13.3 and 14.5 under the three ways. To go on, one had to be lower by a quarter and past two errors. What is
  taken from near by as it is leads players to less and serves fewer kinds of thing.
- **Seen on the side:** a copy of a near-by part turned to something else leads players a little more (trips +5 percent, just past two errors), with few acts as with
  many, and with slightly fewer ways of doing. In the living world that is seen with few acts only. It is no part of the plugin.
- **A mistake in starting the run** gave the machines the wrong shares of the jobs; what was left out was run in a second start before anything was read.
- **Seen again on 72 development seeds, 48 of them new:** the 37 idle acts cost the plugin 18 percent of the trips led and of the kinds of thing served, 13 percent of the newcomers served, and 18 percent more health lost.
- **Still open:** what makes an even draw dearer with every act added (there is no next candidate against it at the moment); finding in the living world, where the kit still leads more trips.
- **State:** quick tier on this tree 1,363 tests, 5 skipped as before, no failure. The slow tier and the server kit were run on the same plugin code in round 26 and not again.

## 2026-12-31: round 27: the crouch rule is measured, and row 4 holds in the living world (twenty-fourth registered run)

No tag. No act is added; the condition of the twenty-first run is not met and was not asked. **No plugin code is changed:** documents and data only. The code is
that of round 26.

- **Row 4 in the living world holds,** on 72 new seeds (2801 to 2872; 546 jobs in all): wants met +0.70 ± 0.06 over random parents and
  +0.60 ± 0.06 over redrawn abilities, trips led far more. It had failed on twelve seeds in the twenty-third run, which stays failed
  as it was. Whether the plugin got better since or those twelve were unlucky is not known.
- **With the aids rows 1 to 7 pass in all three worlds,** and by the rule the plugin is ahead of the kit in all three. **In the living world
  that is likely luck:** the kit's twelve seeds are the plugin's best dozen of six; over all 72 it leads 17 percent fewer trips than the kit and is
  not behind only for its safety. Without the aids row 6 failed in the changing world (1.9 errors where two are asked), and in the living
  world 31 percent fewer trips are led than by the kit.
- **The crouch rule works.** Where one unasked view in ten is crouched out of, 55 percent fewer begin than if that is ignored, and 2.5 percent more wants are met.
  Health lost goes up by some 4 percent (2.47 errors; the line was 2.5), likely because players are in the game for more of the time. Variety is not shown
  to change. One crouch weighing as much as one plain use is not too little.
- **Evolution does favour views nobody asked for** where nobody leaves them (+3.3 ± 0.6 points of the time over random parents, living
  world). Where one in ten is left that is not shown any more.
- **Not known:** how often real players crouch out. In the test world everybody leaves the same share, which is assumed.
- **Still open:** finding in the living world, where the kit still leads more trips; what makes an even draw dearer with every act added, which
  is what holds up new acts.
- **State:** quick tier on this tree 1,363 tests, 5 skipped as before, no failure. The slow tier and the server kit were run on the same plugin
  code in round 26 and not again.

## 2026-12-31: round 26: crouching out of a view nobody asked for counts against it, and time out of the game earns nothing

No tag. No act is added; the condition of the twenty-first run is still not met. No registered run was made.

- **Crouching out counts against the ability** (owner). One crouch weighs as much as one plain use, which is Claude's choice and
  the owner's to change. Uses proven by trial can weigh less than a plain one, so against those a crouch weighs more. The players
  of the test world never crouch out, so what this does to evolution is not known; server check R26-1 shows that it works.
- **Time as a spectator counts for nothing in the trials.** Before, 63 of 415 deeds that look from elsewhere were shown to spare
  health; after, none of 370. **But the time in such views is not shown to go** (7.1 to 6.4 percent, -0.74 ± 0.52, 24
  development seeds), and nothing else is shown to change over the three worlds. It was expected to fall under 5. The change stays
  because the credit was wrong.
- **Still open:** what unasked views live on (most of them come along with an ability that also tells of something and is
  paid for that), row 4 in the living world (it holds since the twenty-fourth run, above), and what makes an even draw dearer with
  every act added.
- **Found by review and mended before the merge:** a blow that ends a view was taken for part of the absence, a death as a
  spectator for no loss, and, in the test world only, the blow that starts a view was taken out.
- **State:** the plugin code is that of `b6bbae1`: quick tier 1,363 tests, 5 skipped as before, no failure; slow tier 56 tests, 8
  skipped as before, no failure. The whole server kit on it: 528 checks in play and 9 after a restart on files, SQLite and
  MySQL each, storage on all three, and the guards beside WorldGuard (72 and 8) and GriefPrevention (69 and 8), no failure. The
  first go was cut off by its two-hour limit in the MySQL part, at 218 checks without a failure; that part was begun again.


## 2026-12-31: round 25: why the idle acts cost evolution something, one new rule of inheritance that goes by use, and the twenty-second and twenty-third registered runs

No tag. No act is added. The question about views is answered: crouching out of one that nobody asked for counts against the
ability (owner, 2026-12-31, in the decision ledger); it is built in the next round. The owner may also have the new rule taken
out again; its price is told below.

- **By what way the idle acts cost something** (development seeds, nothing shown): nearly all of what the 37 acts cost that
  nobody gains by in the test world comes from the draw of new parts. There are more things a new part may be, and so
  fewer that lead anywhere. What idle acts earn their item, and that they make it rest, is little or nothing.
- **Two rules were tried, both going by measured use and naming no act.** *Use it or lose it:* at a birth, what was of no use
  to the parent's holder is lost and changed first. *What serves near by may be the new ability:* a birth that draws a whole
  new ability may draw an evolved one that was of use around there.
- **The twenty-second registered run** (seeds 2601 to 2672, 882 jobs): both together make all four named measures better,
  trips led by 35 percent, and cost 12.2 percent of the different ways of doing among 100 abilities, where a tenth was the
  line fixed beforehand. **Both came out.** A look at each by itself on the same seeds chose the second as the candidate.
- **The twenty-third registered run** (seeds 2701 to 2772, 468 jobs): the second by itself leads 19 percent more trips, serves
  10 percent more newcomers and spares 5 percent of the health lost, all shown; wants met not shown. **Its price: 8.4 ± 1.3
  percent fewer different ways of doing among 100 abilities.** In the whole world at a time there are 5 percent more. By the
  rule fixed beforehand **it stays.** The first is not in the code.
- **A failed row:** row 4 in the living world, with the aids: on twelve seeds wants met are not shown to be more than with
  random parents or redrawn abilities. The same without the rule. Items lead to 0.97 more wants than redrawn abilities, and
  their holders come upon 0.85 fewer alone, 16 percent. **That loss has grown from run to run** (2 to 4 percent up to the
  fifteenth, 7 to 8 up to the twentieth, 12 in the twenty-second), and the new rule adds to it. Over all 72
  seeds more wants are met than with random parents (+0.50 ± 0.07).
- **Its cause, by a look at the same seeds: views nobody asked for.** The plugin's holders spend 12, 13 and 8 percent of their
  time (changing, living, steady) looking on from elsewhere, those with redrawn abilities 0.2. Where such views never begin,
  the loss in the living world is 4 percent and not 16, wants met are 0.88 ± 0.13 more than with redrawn abilities, and trips
  led go up by 10 percent over all worlds. Health lost goes up by 11 percent: nothing strikes a spectator, so **a part of the
  plugin's safety is time in which its holders are not in the game.** The test world's players never sneak out of a view.
- **Against the kit** ahead, not behind, ahead (changing, living, steady). The lead over random parents in the living world is
  shown in both runs (+0.31 and +0.35 newcomers served, each about ten errors).
- **The idle acts are not made cheaper.** The condition of the twenty-first run is not met, so no act is added until something
  that makes them cost less is shown, or the owner, told the price, wants more all the same.
- **Put right on the way:** an ability was paid by trial for things it could have done and did not do; of two marks left on a
  block in one tick the wrong maker could be thanked, or none; a click the game had a use for counted as asked for; the
  test world did on such clicks what no server does; random parents had fewer copies to draw from than the plugin. The
  storage checks had compared no reproductive evidence over a restart since 2026-12-22, and now do.
- **State:** the plugin code is that of `a2c9609`: quick tier 1,356 tests, 5 skipped as before, no failure; slow tier
  56 tests, 8 skipped as before, no failure. The whole server kit on the same classes: play 525 of 525 and after a restart
  9 of 9, on files, on SQLite and on MySQL each (three of the 525 are measurements of cost, two of them without a limit to
  fail at); storage passes on all three; beside WorldGuard 72 of 72 and 8 of 8, beside GriefPrevention 69 of 69 and 8 of 8.
  The workflow of the registered runs is taken out of the branch again; it stands in the commits the records name.
- **Next:** that a view earns nothing for keeping its holder out of the game, and what it takes from them, has to enter what
  is selected for. Crouching out of one is to count against it (decided by the owner). What makes an even draw dearer with
  every act added is still open too.

## 2026-12-30: the twenty-first registered evolution run: the lead over random parents is there, but the acts nobody gains by cost evolution something in all four named measures; no act is added

- **The run:** 72 new seeds, three worlds, 432 jobs, all ended cleanly. All 54 acts against the 17 by which a holder can
  gain something in the test world, and random parents in the living world. Documents and data only; no plugin code
  changed.
- **The lead over random parents in the living world is shown:** 0.41 newcomers served for each 1,000 turns against 0.16
  (+0.25 ± 0.03). The failed row of the twentieth run is most likely an unlucky draw of twelve seeds; it stays failed.
- **The 37 other acts, with their 40 starting abilities, together cost something, shown in all four named measures:**
  health lost 15 percent more (+10.7 ± 1.4), trips led 24 percent fewer (-1.54 ± 0.13), wants met 3 percent fewer (-0.60
  ± 0.15), newcomers served 21 percent fewer (-0.32 ± 0.04); in the living world trips led and newcomers served about 40
  percent fewer.
- **For each ten of them,** if all cost the same (the nineteenth run speaks against that for the six acts it asked
  about): 2.9 more health lost, 0.42 fewer trips led, 0.09 fewer newcomers served.
- **The runs that asked after three or six acts at a time could hardly have shown this.** "Not shown" was true where it
  was said and too weak a ground for going on. The fifteenth run had shown a cost, only just, and a look on development
  seeds on 2026-12-28 had warned of it; acts went on being added all the same.
- **Printed and deciding nothing:** more new working shapes come with 54 acts (92.9 against 55.8) and more ways of doing
  (31.2 against 28.9), as expected with more to do; the cost in health grows over the run.
- **By the rule fixed beforehand no further act of any kind is added** until something that makes them cost less has
  been found and shown on new seeds, or the owner, told the price, wants more all the same.
- **What it does not say:** that the 37 are worth nothing. The test world counts what is found and what hurts, not
  whether somebody likes what an ability does. Nor by what way they cost it; that is looked into next, on development
  seeds.

## 2026-12-30: the twentieth registered evolution run: the three newest acts are not shown to cost anything, but one row failed for the plugin as it runs, and a slow loss with more acts is asked about next

No tag. Two things wait on the owner: the question about views (the seventeenth run's entry), and what to do about the
failed row.

- **What:** the run fixed in writing beforehand (`d4335ce`), made once on the state with 54 acts: seeds 2401 to 2412 in
  three worlds with all arms, the long run on six of them, and 36 seeds with the three newest acts and without. 234 jobs,
  all ended cleanly. Record in `docs/open-ended-evolution.md` ("The twentieth registered run"), data in
  `docs/data/open-ended-evolution/registered-2026-12-30-twentieth/`.
- **Rows 1 to 6:** with the aids all pass in the changing and the steady world; **in the living world row 3 fails:** the
  plugin serves hardly more of the things that are new there than random parents do (0.26 against 0.22 for each 1,000
  turns, +0.04 ± 0.07). Without the aids all pass in all three worlds. Row 7 passes in the long run in all three.
- **Against the kit** with the aids: not behind, not behind, ahead (changing, living, steady).
- **How bad the failed row is:** there was much to serve on those seeds (the hand-made kit served 79, the tracker 169, the
  plugin 25, random parents 21), and all else that evolves did better on them (32 to 41). On 24 further seeds the same
  state served nearly twice as much. More likely than not the lead is there and small; it is not known.
- **The three newest acts,** 54 less 51: health lost -0.8 ± 1.7, trips led -0.25 ± 0.17, newcomers served -0.03 ± 0.06.
  None is shown. By the rule fixed beforehand acts may go on being added.
- **They do not, for now.** Over the thirteen registered runs in worlds with deeds, as the acts grew from 10 to 54, the
  plugin's lead in serving newcomers and the safety it buys have shrunk in the living world. A step of three acts is too
  small to show that. Much else changed between the runs, so it is no proof, and it is asked by itself.
- **Checked** by two independent readers before it was committed: the figures held but for three rounding slips; the
  first draft had put the failure down to the seeds too readily and left out most of what speaks against the plugin, and
  a part of the next run would have ended in an error. All put right.
- **Next:** the twenty-first registered run, fixed in the same document before it starts: 72 new seeds, all 54 acts
  against the 17 by which a holder can gain something in the test world, and random parents in the living world.

## 2026-12-30: round 24: a ghost that goes one's own way again, the land as a small model, and images of blocks that were lost

No tag. The one thing that waits on the owner is still the question about views (the seventeenth run's entry).

- **What:** three acts that show something, made of the game's own displays, with nothing changed in the world. `ghost`
  (starter "Pacemaker", boots, on a sneak): the holder's own head goes the way they went in the last 20 seconds, for
  their eyes alone. `model` (starter "World in Miniature", on a click on a block): the land within 32 blocks as a model
  that would stand on a table, with the holder's small head on it, for whoever is near. `ruins` (starter "Mason's
  Memory", a tool, on a click on a block): the blocks the holder broke or a blast took, half as big, where they stood,
  until they are set there again. 54 acts, 62 starters. In `Images` and `ImageVerbs`; described in
  `docs/abilities-that-act.md`.
- **How the heads stand** was read in the game's own drawing code (26.2) and not seen on a screen.
- **Reviews:** two readers before the first server run, and two more of what came of them. What they and a look at natural
  land found is told in `docs/abilities-that-act.md`; the gravest was that a model showed what lay under a slab, a chest
  or powder snow.
- **State:** quick tier 1,340 tests and slow tier 56, no failure. 30 server checks (R24), each written before its first
  run, all pass; eight of them fail on the builds before what they stand for was put right.
- **The whole kit on the final build:** play 523 of 523 on files, SQLite and MySQL, storage passed on all three, 72 of 72
  beside WorldGuard, 69 of 69 beside GriefPrevention, 8 of 8 after each restart. It took a second run on files and a
  second and third on MySQL: R16-26, R23-3 and four checks of round 17 had failed, by mistakes of the script and because a
  wandering trader walked through the test. The script is corrected. Which block had changed in R16-26 is not known.
- **For the owner to see:** nobody has looked at any of the three on a real screen. The models were drawn from the
  server's data with the game's textures, and can be read.

## 2026-12-30: the nineteenth registered evolution run: the six newest acts are not shown to cost anything on 144 new seeds; acts go on being added

No tag. The one thing that waits on the owner is still the question about views (the seventeenth run's entry).

- **What:** the run fixed in writing beforehand (`7fca25c`), made once: the plugin with its aids, 24,000 turns, the
  changing world, seeds 2201 to 2344, with the six newest acts and without. 288 jobs, all ended cleanly. Record in
  `docs/open-ended-evolution.md` ("The nineteenth registered run"), data in
  `docs/data/open-ended-evolution/registered-2026-12-30-nineteenth/`.
- **With the six less without, shown past 2.25 errors:** newcomers served +0.057 ± 0.060 (1.99 to 2.05), health lost +1.20
  ± 1.57 (81.1 to 82.3). **Neither is shown.** A drop in newcomers of more than 0.08, or a rise in health lost of more than
  4.7, is outside what the run leaves room for.
- **I now take what the eighteenth run read for newcomers served for chance,** though not a common one: the two runs are
  nearly three errors apart in this world. I had called it likely real and expected it to be shown here; that was wrong.
  Its figures stand as they are; the runs are not added up.
- **By the rule fixed beforehand** acts go on being added, and the question is not put again for these six. It says
  nothing of further acts, which add their own.
- **Checked** by an independent reader against the raw rows before it was committed: every figure held; what speaks
  against the conclusion was missing and one ground for it was overstated, both put right.
- **Next:** round 24, two or three more unusual abilities.

## 2026-12-30: the eighteenth registered evolution run: 51 acts are not shown to cost the plugin anything against 45, but one measure missed the line by a hair and is asked again

No tag. The one thing that waits on the owner is still the question about views (next entry).

- **What:** the run fixed in writing beforehand (`edbaff7`), made once: the plugin with its aids, 24,000 turns, seeds
  2101 to 2136, three worlds, three states (45, 48 and 51 acts). 324 jobs, all ended cleanly. Record in
  `docs/open-ended-evolution.md` ("The eighteenth registered run"), data in
  `docs/data/open-ended-evolution/registered-2026-12-30-eighteenth/`.
- **51 acts less 45, shown past 2.5 errors:** health lost +1.07 ± 1.75, trips led +0.11 ± 0.20, newcomers served -0.146 ±
  0.059 (2.49 errors). **None is shown,** and the +7.3 ± 2.9 health lost of the seventeenth run did not come again.
- **Newcomers served missed the line by less than a hundredth of it.** It is not shown and I think it likely. It sits in
  the changing world alone, in the last third (some 15 percent fewer), where health lost, parts in what works and the
  share of items with a proven deed are worse past two errors too (four of some 56 cells, about what chance gives).
- **The six newest acts are the whole difference** between the two states in the test world: today's code without them
  gives the very rows of the 45-act state (6 of 6 jobs tried). Four of the six do nothing there. By what way they would
  cost newcomers is not known; that fewer abilities tell of things because more act is not seen.
- **Checked** by an independent reader against the raw data before it was committed: every figure held; one ground was
  overstated and three things were missing or did not fit, all put right.
- **Next:** the nineteenth registered run, fixed in the same document before it starts: 144 new seeds in the changing
  world, with the six and without, newcomers served and health lost named. The rule of the eighteenth would let acts be
  added now; they wait for this answer all the same.

## 2026-12-30: the seventeenth registered evolution run: with the aids every row passes with 51 acts; without them rows 3 and 4 fail in the living world; a question for the owner

No tag. One thing waits on the owner (below); it blocks nothing else.

- **What:** the run fixed in writing beforehand (`adca0cb`), made once: the classes of `dcc6b0e` (51 acts), seeds 2001
  to 2012, three worlds, 24,000 turns; 72,000 turns on seeds 2001 to 2006 for row 7; and the 48-act state before on
  the same twelve seeds. 90 jobs, all ended cleanly. Record in `docs/open-ended-evolution.md` ("The seventeenth
  registered run"), data, the code's own verdict and the pairs in
  `docs/data/open-ended-evolution/registered-2026-12-30-seventeenth/`.
- **With the selection aids, as the plugin runs, rows 1 to 6 pass in all three worlds and row 7 in the long run.** The
  aids remain on, and a release must say so.
- **Without them, rows 3 and 4 fail in the living world,** the first of rows 1 to 4 to fail in a registered run since
  the sixth: newcomers served +0.14 ± 0.08 over random parents, wants met +0.29 ± 0.15 over redrawn abilities (two
  errors asked). I had expected both to pass. Everything else passes without them too.
- **Against the hand-made kit:** changing "not behind" (22% less found, 28% less health lost), living "not behind" (29%
  less found, 23% less health lost), steady "ahead" (21% more found, 23% less health lost).
- **The step from 48 acts to 51, same seeds:** by the reading fixed beforehand (with and without the aids averaged)
  health lost +2.7 ± 1.9 and trips led -0.21 ± 0.24, neither shown, nor both steps in this test world together (-0.3 ± 3.1
  and -0.43 ± 0.28). **But with the aids alone, as the plugin runs, health lost is +7.3 ± 2.9 (2.5 errors),** and
  newcomers served -0.24 ± 0.08. Both were picked after the fact and prove nothing; the eighteenth registered run,
  fixed in writing in the same document, asks them beforehand. **No more acts that earn nothing in the test world
  until it has answered.**
- **Looked into, on development seeds:** holders spend some 7 percent of their time, very different from seed to seed,
  looking on from elsewhere in views that began unasked, once in two to three minutes for some eleven seconds, and
  come upon less by themselves for it (0.8 percent for each hundredth of the time). Evolution favours such views,
  and the time they take is counted nowhere. They are a likely part of what row 4 lost, not a shown one; row 3 is not
  explained.
- **Checked** by an independent reader against the data before it was committed: every figure held, four conclusions
  said too much and were rewritten.
- **Waits on the owner:** whether sneaking out of a view that began unasked should count against the ability that began
  it (proposed), or views stay as they are, or begin only when asked for. Nothing of it is begun.
- **Next:** the eighteenth registered run, then, if it allows it, the next batch of unusual abilities.

## 2026-12-30: round 23: an animal in the mood, a boat where one swims, and armor stands that strike a pose; five reviews, and two faults only a server showed

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `court` (starter "Matchmaker", a tool, on a click at a creature): a grown animal, or
  it and the nearest other of its kind, is put in the mood to breed as if fed, only where the right food would do
  it. `skiff` ("Nutshell", on a sneak): a boat of the line's own wood under whoever swims, gone once they are out of
  it, never an item. `pose` ("Living Statues", on a click at a block): the armor stands nearby turn into the item's
  own inherited pose, one of 51,200, and stand as they did before at the next. 51 acts, 59 starters.
- **An old fault put right:** Pack Order left a pet that another plugin would not have sit with the order to sit.
- **Another, from round 6b:** a look from elsewhere that a crouch asked for was over a tick later, by that crouch.
- **Two faults only a server showed.** Every armor stand was refused: the server keeps one list of listeners for a
  hand on something and a hand at a spot on it, the plugin took them for two, and heard its own question taken
  back as a no. The unit test had called each listener by hand; it calls them as the server does now. And a boat
  taken through a portal was removed while the server was still moving it, which logged a fault.
- **Found by the fourth review:** other plugins were asked about a creature with an event that a guard listening only
  for a hand at a spot does not hear. They are asked with the event a click is now, in every act that tends one.
- **Checked:** five reviews by readers who had not written it, each finding held against the plugin's and the game's own
  code first; the last found no fault in the plugin. Unit tier 1,325 run, none failed (5 skipped as before); slow
  tier 56 run, none failed (8 skipped as before). On a server (Purpur 26.2, two protocol players) whole kit on the
  final build: play 493 of 493 on files, SQLite and MySQL, storage passed on all three, guards 72 of 72 beside
  WorldGuard and 69 of 69 beside GriefPrevention. The first whole run had two failures, both mistakes of the checks and
  reproduced on purpose before they were corrected: an armor stand of an earlier scenario still in the lane, and the
  sun wearing a zombie's helmet before it found a new one. (The second can happen in the game; the helmet is then an
  ordinary one.)
- **Known limits:** listed in `docs/abilities-that-act.md`. Nothing was seen on a real screen or beside an anticheat.
  None of the three does anything in the test world of the evolution runs.
- **Next:** the seventeenth registered run, seeds 2001 to 2012, on this state, with the 48-act state on the same
  seeds; fixed in writing first.

## 2026-12-29: the sixteenth registered evolution run, the first in the corrected test world: every row passes with 48 acts; not behind the kit in any world; the three newest acts are not shown to cost anything

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** the run fixed in writing beforehand (`e1de5ae`), made once: the classes of `8000715` (48 acts), seeds 1901
  to 1912, three worlds, 24,000 turns; 72,000 turns on seeds 1901 to 1906 for row 7; and the 45-act state before on
  the same twelve seeds in the same test world. 90 jobs, all ended cleanly. Record in
  `docs/open-ended-evolution.md` ("The sixteenth registered run"), data, the code's own verdict and the pairs in
  `docs/data/open-ended-evolution/registered-2026-12-29-sixteenth/`.
- **Rows 1 to 6 pass in all three worlds, with the selection aids and without; row 7 passes in the long run.** The
  aids remain on in the plugin, and a release must say so.
- **Against the hand-made kit (finding and safety both count):** changing "ahead" (finding 14% less, level by the
  rule; 31% less health lost), living "not behind" (55% less found, 27% less health lost), steady "ahead" (finding
  level, 26% less health lost).
- **The step from 45 acts to 48 on the same seeds:** health lost -2.9 ± 2.4, trips led -0.22 ± 0.16; neither is shown.
  The small cost in safety the fifteenth run showed for the three acts before these was not borne out by a second
  step; one step that shows nothing does not settle it either.
- **Weakest point, unchanged:** finding things in the living world, now measured without the credit the old test
  world gave.
- **Not comparable** with the fifteen runs before it: the test world was corrected in between (round 22).

## 2026-12-29: round 22: the test world of the evolution runs corrected against the plugin and the game, act by act; two small faults in the plugin found on the way

No tag. Nothing here was asked of the owner and nothing waits on them.

- **Why:** the reading announced under round 21 stood. The test world charged for acts the plugin refuses for
  nothing, counted a tied, carried or slowed creature and a holder hung in the air as out of the fight where the
  game does not, and gave whoever looked from elsewhere their walk as well. Those were modelling errors of mine
  from rounds 6 and 7, and the registered runs so far were made with them.
- **How:** what was to change, how it would be checked and how it would be measured was written down and pushed
  before anything was changed (`22e0797`). The change was reviewed three times by readers who had not written it;
  every finding was held against the plugin's and the game's own code before it was used. Seven tests hold the
  rules. Each of the 162 rules was undone in a copy, and every one is noticed by a test.
- **Two faults in the plugin, both the same kind (paid for, and nothing happened):** a ride on a shot asked for as
  the shot lands, and a hang in the air asked for on the ground. Both are now refused and cost nothing. Each has a
  server check that fails on the build before its fix and passes after (R22-1, R22-2). Given up with the second: a
  hang that begins as a blast or another player's blow throws its holder up.
- **Measured, as development only** (seeds 221 to 226, the same 48-act state in the old test world and the
  corrected one; the kit's rows identical to the last digit): **I expected the plugin's lead in safety over the
  hand-made kit to shrink, and that was not seen**: health lost is 22 to 37 percent below the kit's in every row,
  clearly. **What fell is finding:** without the aids clearly fewer trips led in the changing and the living world,
  and against the kit the plugin is now clearly behind at finding in those two (24 and 45 percent with the aids, 34
  and 58 without), level in the steady one. By the rule (both count) no world is "behind". Part of the fall is that
  whoever looks from elsewhere stands still meanwhile; that does not account for all of it, and what each rule
  costs was not measured. Nothing was tuned by it.
- **What it means for the earlier runs:** for safety against the kit no ground to doubt them; for finding against
  the kit they probably read too well. Runs before and after this are not comparable.
- **Checked, on the final state:** unit tier 1,316 run, none failed (5 skipped as before); slow tier 56 run, none
  failed (8 skipped as before). Whole kit on the final build: play 464 of 464 on files, SQLite and MySQL, storage
  passed on all three, guards 66 of 66 beside WorldGuard and 63 of 63 beside GriefPrevention.
- **Known limits:** listed in `docs/open-ended-evolution.md` (a foe is one creature that strikes from near; nobody
  in the test world ends a view by sneaking; nothing burns, drowns, is dark, raids or gets lost there). Nothing was
  seen on a real screen or beside an anticheat.
- **Next:** the sixteenth registered run, seeds 1901 to 1912, in the corrected test world, with the 45-act state on
  the same seeds; fixed in writing first.

## 2026-12-29: round 21: a young creature kept young, the ender chest anywhere, and the way back; reviewed three times before anything was run on a server

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `keep` (starter "Springkeeper", tools, on a click at a creature): a young
  creature is kept young as the game's golden dandelion keeps it, or lets one that is kept grow on, announced as
  the game announces its flower so that other plugins can call it off, and never for a monster. `stash` ("Deep
  Pockets", on a click only): the holder's own ender chest opens before them where they stand. `trail`
  ("Ariadne's Thread", boots, or for a time): the way the holder came is marked behind them with small lights for
  their eyes alone, 16 to 128 blocks of it. 48 acts, 56 starters.
- **Reviews before the first server run:** two readers (the plugin's code against the game's; the checks and the
  documents against the code), then a third on what the fixes changed. Found and put right: a timed trail beside
  boots that keep as much was paid for and changed nothing; a death another plugin calls off wiped the trail, and
  had ended a lantern and a sky of one's own since rounds 9 and 11; the brighter light was missing on a long
  trail; keep left out that the creature's youth begins again and that the game takes no second use for two
  seconds; the announcement carried the holder's live item; tadpoles could be kept and were not; one server check
  could not pass and half of another could not fail. **One fix I made on a reviewer's word was wrong** (leaving
  out sulfur cubes, which the flower does keep young); the third review caught it and I had not read the game's
  code myself. They are kept again.
- **Checked:** unit tier 1,309 run, none failed (5 skipped as before); slow tier 56 run, none failed (8 skipped as
  before). On a server (Purpur 26.2, two protocol players), every check written before its first run: first run
  of the three scenarios 21 of 21; beside WorldGuard and beside GriefPrevention G20 passed. Whole kit on the final
  build: play 462 of 462 on files, SQLite and MySQL, storage passed on all three, guards 66 of 66 beside
  WorldGuard and 63 of 63 beside GriefPrevention. Details in `docs/abilities-that-act.md` and the kit's README.
- **Set by me, for the owner to change:** keep for tools, asked about as tending a creature; the ender chest only
  ever on a click; a trail's light every two blocks, shown within 32 blocks, wiped by a jump of more than 64; the
  three costs (40, 200, 100 and one a second).
- **Known limits:** a keeping or an opening that another plugin calls off when the game announces it has been paid
  for (shown by two checks); both guards refuse a stranger's click on a farm animal themselves, so the plugin's
  own question about a calf is held by unit tests only; a trail across worlds is held by no check; nothing of it
  was seen on a real screen.
- **In the test world of the evolution runs** keep is never done; stash and trail are done, paid for and earn
  nothing. Thirty-five of the 48 acts earn nothing there. The fifteenth run (entry below) showed, only just, that
  the three acts before these cost a little measured safety; these three are of the same kind.
- **Next:** before the sixteenth registered run, the test world is checked against the plugin act by act. A first
  reading (one reader, the claims I have checked so far hold) says it does and charges for acts the plugin
  refuses for nothing (a light, a hush, a longer reach and others while they still run; a window where there is no
  wall), and that it counts a tied or carried creature, and a holder hung in the air, as out of the fight where
  the game does not. If that stands, part of the plugin's measured safety is credit the game would not give, and
  the measuring is corrected first, in writing and with both states measured.

## 2026-12-29: the fifteenth registered evolution run: every row passes with 45 acts; not behind the kit in any world; on the same seeds the three newest acts cost a little safety, shown only just

No tag. Nothing here was asked of the owner and nothing waits on them. Documents and data only.

- **What was run:** fixed in writing and pushed first (`b635c59`), then made once: on the classes of `e74b8e7`
  (round 20 on `main`) seeds 1801 to 1812 at 24,000 turns, three worlds, all eight arms (36 jobs), and seeds 1801
  to 1806 at 72,000 turns for row 7 (18 jobs); and, new with this run, the state before (the classes of `0bfeed6`,
  42 acts) on seeds 1801 to 1812, three worlds, with the aids and without (36 jobs). All 90 jobs ended cleanly.
  Rows and the rule against the kit are those of the seventh to fourteenth runs. Recorded in
  `docs/open-ended-evolution.md` ("The fifteenth registered run"), data, the code's own verdict and the pairs in
  `docs/data/open-ended-evolution/registered-2026-12-29-fifteenth/`.
- **Why:** round 20 gave evolution three more acts (`peal`, `rest`, `perch`: 45 acts, 53 starters), none of which
  earns anything in the test world; thirty-two of the 45 earn nothing there.
- **Result by the criteria fixed beforehand:** rows 1 to 6 pass in all three worlds, with the aids and without; row
  7 passes in the long run in all three (new working shapes in the last third: 146, 112 and 159 for each 1,000
  turns against 35, 30 and 43 with random parents). Against the kit with the aids: changing world "ahead" by the
  rule (finding 13 percent behind and just within twice its error, health lost 20 percent ahead), living world "not behind"
  (28 behind, 31 ahead), steady world "ahead" (17 ahead, 20 ahead). Players of the plugin die about half as often
  as the kit's.
- **The pairs, read as fixed beforehand (45 acts less 42, same seeds, the two arms of a seed averaged, 36
  differences):** health lost **+4.2 ± 2.0, shown**, only just (4.25 where the line lies at 4.09; in no one world
  alone); trips led -0.03 ± 0.26, not shown. I had expected neither to be shown. What it shows and no more: on
  these seeds the plugin with `peal`, `rest` and `perch` kept its players a little less safe than the plugin
  without them (about one part in twenty). It does not show that every batch costs safety: it is one step, the one
  other three-act step measured on the same seeds (36 to 39) showed none, counted as twelve seeds instead of
  thirty-six differences it is 1.9 errors, and one of two named measures passing by chance is about one in eleven.
  The plugin is still 20 to 31 percent ahead of the kit in safety. Taken at its face the step would use up that
  lead in five to eight more batches; with the step's own error, four to sixteen, and nothing says the steps are
  alike.
- **Printed and deciding nothing:** 2 of 42 other differences past twice their error, which is what chance gives.
  One of them (worn items that do unasked something shown to help, steady world with the aids, 17.8 to 8.4
  percent) goes with health lost seed by seed, a link made after the numbers that decides nothing.
- **A review of the record** (one reader, every number recomputed from the rows: none disagreed) found the first
  wording claimed more than one step shows ("each batch costs"), counted pairs as seeds, and left out the long
  run's health lost beside the fourteenth's; the record was rewritten to say what is above before it was
  committed.
- **Finding in the living world with the aids:** a fall not shown (0.99 ± 0.12 trips led).
- **Nothing was tuned, and nothing in selection is changed for this.** What follows from it: the sixteenth run
  measures round 21's step on new seeds and gives the sum of the steps with its error; and before it I look at
  whether the test world can be given what acts already there really do about harm in the game (phantoms kept
  away, fires put out, a shorter walk back after a death), as round 15 did for glides and bounces, fixed in writing
  first and counted as a change to the measuring.
- **Seeds 1801 to 1812 are used up. The next registered run starts at 1901.**

## 2026-12-29: round 20: nearby bells rung, sleeplessness taken off, and a seat where one stands; reviewed three times

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `peal` (starter "Tocsin", armour or a shield, when something takes notice of the
  holder): the bells within 4 to 16 blocks that hang still ring, the nearest first and at most eight, each asked
  about as a block the holder would use and rung the game's own way, so villagers take cover and raiders are
  shown. `rest` ("Nightcap", when the holder eats): one to three sleepless nights are taken off the game's count
  that brings phantoms; nothing from somebody awake for less than a day. `perch` ("Wayside Seat", on a click only):
  the holder sits down where they stand, on a seat of the plugin's own that is never saved, until they sneak, are
  hurt, or 30 seconds to 5 minutes pass. The grammar has 45 acts and 53 starters.
- **A seat has a question of its own** (`Ask.sit`, `docs/protection.md`): sitting down is nothing a hand does to a
  block, so no made-up click is sent to anybody. Only a guard with a rule of its own for getting onto something is
  asked, in that rule's terms. WorldGuard has two (may build, ride or interact there; may enter there) and is
  asked both, after its own exemptions (regions switched off in that world; whoever it lets pass everything).
  GriefPrevention has none and is not asked. Beside GriefPrevention a bell is asked about directly with the trust
  for chests, so nothing is written to the holder for a bell the ability leaves alone.
- **What the three reviews found** ("What the reviews found" in `docs/abilities-that-act.md`): the first, that a
  seat in a WorldGuard region was paid for and then called off in WorldGuard's words, that GriefPrevention wrote a
  line for every bell left alone, that a crawling holder or one in water would have their eyes in a block or under
  water, and five faults in the checks; the second, that my first fix (asking about the ground underfoot as a block
  used) was the wrong question in both directions; the third, that the right question refused every seat in a
  world with WorldGuard's regions off, left out WorldGuard's entry rule, was run by no unit test, and on a failure
  took the whole WorldGuard hook away. All fixed; a failed seat question now gives up only itself and says so.
- **Verified:** quick tier 1,306 tests, slow tier 56, both passing. On Purpur 26.2 with two protocol players:
  21 new checks alone (R20-1 to R20-21), G18 and G19 beside WorldGuard and GriefPrevention, all passing on the
  final build. The guard checks were also run on the two earlier builds and fail there exactly where the first and
  second review found the faults; the note-block check added after the third review fails on the build it was
  written against. The whole kit on the final build: files, SQLite and MySQL 442 of 442
  each with storage passing on all three, WorldGuard 63 of 63, GriefPrevention 60 of 60.
- **A limit of the kit, corrected:** the whole play run had outgrown its 40 minutes (round 19's took 2,308 seconds
  of 2,380) and the first whole run of round 20 was cut off seven checks before its end with none failed. The
  limit is 3,000 seconds now; the run takes 2,429. Nothing in the plugin and no expectation was changed for it.
- **Not verified:** how a seated player looks on a real screen; anything beside an anticheat or GriefDefender; a
  world with WorldGuard's regions off, a place where it denies entry, its watch on moving switched off, and a
  region that begins at the feet (unit tests against stand-ins with WorldGuard's names, and its code as read; no
  server run); the refusal of a seat while the holder's eyes are elsewhere (no check at all); a crawling holder and
  one in water (unit test only).
- **Set by me, for the owner to change:** peal at most eight bells and 16 blocks, asked about as a block used;
  rest one to three nights and nothing under a day; a seat for 30 seconds to 5 minutes, ended by the first hurt,
  asked about only of WorldGuard; the three costs.
- **Known limits:** a ringing or a seating that another plugin calls off when the game announces it has been paid
  for; whoever this plugin lets pass every guard (`obtuseloot.protection.bypass`) is not asked about, so beside
  WorldGuard such a holder pays for a seat WorldGuard then refuses in its own words (shown by a check); the same
  on a server with `protection.hooks` off, and beside a WorldGuard that cannot be asked this (named in the log at
  start).
- **In the test world of the evolution runs** peal and rest are never done; a seat is taken on a click by whoever
  stands on the ground, paid for, and earns nothing. Thirty-two of the 45 acts earn nothing there.
- **For the fifteenth registered run:** the first on a state with these three acts, seeds from 1801, and the first
  made with the state before it on the same seeds (see the fourteenth run's entry).

## 2026-12-29: the fourteenth registered evolution run: every row passes with 42 acts; not behind the kit in any world; a look on the same seeds shows the safety "drift" was mostly the seeds

No tag. Nothing here was asked of the owner and nothing waits on them. Documents and data only.

- **What was run:** fixed in writing and pushed first (`00e141f`), then made once on the classes of `0bfeed6`
  (round 19 on `main`): seeds 1701 to 1712 at 24,000 turns, three worlds, all eight arms (36 jobs), and seeds 1701
  to 1706 at 72,000 turns for row 7 (18 jobs). All 54 jobs ended cleanly. Rows and the rule against the kit are
  those of the seventh to thirteenth runs. Recorded in `docs/open-ended-evolution.md` ("The fourteenth registered
  run"), data and the code's own verdict in `docs/data/open-ended-evolution/registered-2026-12-29-fourteenth/`.
- **Why:** round 19 gave evolution three more acts (`soak`, `dye`, `camp`: 42 acts, 50 starters), none of which
  earns anything in the test world; twenty-nine of the 42 earn nothing there.
- **Result by the criteria fixed beforehand:** rows 1 to 6 pass in all three worlds, with the aids and without; row
  7 passes in the long run in all three (new working shapes in the last third: 130, 116 and 154 for each 1,000
  turns against 37, 28 and 41 with random parents). Against the kit with the aids: changing world "ahead" by the
  rule (finding 12 percent behind and within twice its error, health lost 21 percent ahead), living world "not
  behind" (39 behind, 32 ahead), steady world "ahead" (23 ahead, 24 ahead). Players of the plugin die about half
  as often as the kit's. Everything I had written down as expected came true.
- **The two named readings:** safety without the aids, drift not shown (above the thirteenth's in one world of
  three, past twice its error in none); finding in the living world, fall not shown (0.85 ± 0.11, no few seeds
  carrying it).
- **What the rule did not catch:** in the changing world alone, health lost rose over the last three registered
  runs (78.7, 83.4, 89.5 with the aids; 80.7, 88.1, 92.8 without), clear against the twelfth. I chose that
  comparison after seeing the numbers, so I ran a development look that decides nothing: the twelfth's and the
  thirteenth's classes on the fourteenth's seeds, and the fourteenth's on the twelfth's, changing world only (36
  jobs, `same-seeds-look/` beside the data). **With the aids the rise was almost all the seeds** (the twelfth's
  own classes lose 88.3 on the fourteenth's seeds). Pooled over both sets of seeds and both arms, the 42-act state
  loses 5.9 ± 2.9 more health than the 36-act state and leads 0.55 ± 0.24 more trips, each at about two errors: a
  possible small shift from safety toward finding, at the edge of what 48 pairs show. Nothing was tuned.
- **Changed in how the runs are made:** from the next registered run on, the state before is also run on the new
  seeds (every world, with the aids and without), and what is read from the pairs is fixed beforehand. A run set
  beside the last one on other seeds has twice sent me after what was mostly luck.
- **Seeds:** 1701 to 1712 are used up (and 1501 to 1512 were run once more under other classes for the look). The
  next registered run starts at 1801 and is the first with round 20's acts.

## 2026-12-29: round 19: farmland watered, a creature dyed, and a camp to wake at; reviewed twice before anything was run on a server

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `soak` (starter "Dew Step", boots, as the holder goes about): dry farmland
  within 1 to 4 blocks is watered, at most 24 plots, each asked about as a block changed by hand and announced as
  the game announces wet farmland. `dye` ("Shepherd's Mark", a tool, on a click): a sheep, or a wolf or a cat of
  the holder's own, takes one of sixteen colours, announced as the game announces a dyeing by hand. `camp`
  ("Wayfarer's Rest", on a click only): the holder makes camp where they stand, and should they die within 5 to 60
  minutes they wake there, once. The grammar has 42 acts and 50 starters.
- **How a camp treats other plugins** (`docs/abilities-that-act.md`, `docs/protection.md`): it stands in for the
  game's own place to wake and for no other. A plugin that names a place for the dead is obeyed whether it speaks
  before this plugin or after, and the camp is kept. It is asked about as something set down by hand, so none is
  made on somebody else's ground and none in adventure mode; nobody who dies in adventure mode is woken at one. A
  respawn anchor keeps its charge.
- **What the reviews changed beyond the three acts** ("What the reviews found" in the same document):
  - **No starting ability whose act is only ever asked for by a click is drawn for an item that cannot ask** (a bow,
    a crossbow, a trident, a spear, a shield). A review showed a bow drawing "Wayfarer's Rest". The rule is general
    (`AbilityInheritance.draw`); new parts and inheritance had it since round 17.
  - In the test world soak and dye are never done; a camp is made on a click by whoever stands on the ground, paid
    for, and earns nothing (`docs/open-ended-evolution.md`, the round-19 note).
- **Verified:** quick tier 1,301 tests, slow tier 56, both passing. On Purpur 26.2 with two protocol players: 22
  new checks alone (R19-1 to R19-22) and G15 to G17 beside WorldGuard and GriefPrevention, all passing on the final
  build; the three checks added with the first review's fixes (R19-20 to R19-22) each failed on the build before
  them. The whole kit on the final build: files, SQLite and MySQL 421 of 421 each with storage passing on all
  three, WorldGuard 51 of 51, GriefPrevention 55 of 55. `C3:entities`, the one failure of round 18's whole run,
  passed everywhere this time.
- **Script mistakes, written down in the kit's README:** three checks that could not have passed as written were
  corrected before their first run (found by the first review); R19-21 counted a death by a packet the server
  never sends when a plugin respawns at once, and was corrected after its first run; one run beside GriefPrevention
  is void because I left out the scenario that makes the claim. Nothing in the plugin was changed for any of them.
- **Not verified:** how any of it looks on a real screen; anything beside an anticheat or GriefDefender; a camp
  beside a real spawn, jail or arena plugin (only the kit's two stand-ins); a camp's time running out and its end
  when the holder leaves (unit tests only); a camp on a fence, on farmland beside water, or its refusal among kelp
  (from the game's code only).
- **Set by me, for the owner to change:** soak at most 24 plots, at most 4 blocks, to full wetness; dye only sheep
  and the holder's own wolves and cats; a camp for 5 to 60 minutes, once, ended by leaving the server, asked about
  as something set down, refused in adventure mode; the three costs. **And the one with a cost on some servers: a
  camp never overrules another plugin's place for the dead,** so beside a plugin that names a place at every death
  (a spawn plugin that sends everybody to the spawn or a home) no camp is ever woken at. The other way round it
  would take players out of arenas and jails. One condition in one listener (`Stage.onWake`).
- **Known limits:** a watering or dyeing that another plugin calls off when announced has been paid for; a plugin
  that makes up a respawn event for somebody dead only to read the place, and then respawns them, uses the camp up.
- **For the fourteenth registered run:** it would be the first on a state with these three acts and with the
  change to which starters a bow, crossbow, trident, spear or shield can begin with. Seeds from 1701. From the
  thirteenth: without the aids the plugin lost more health than in the twelfth in two worlds; look again.

## 2026-12-28: the thirteenth registered evolution run: every row passes with 39 acts; not behind the kit in any world; the slide in the living world did not go on

No tag. Nothing here was asked of the owner and nothing waits on them. Documents and data only.

- **What was run:** fixed in writing and pushed first (`e99077d`), then made once on the classes of `7089204`
  (round 18 on `main`): seeds 1601 to 1612 at 24,000 turns, three worlds, all eight arms (36 jobs), and seeds 1601
  to 1606 at 72,000 turns for row 7 (18 jobs). All 54 jobs ended cleanly. Rows and the rule against the kit are
  those of the seventh to twelfth runs. Recorded in `docs/open-ended-evolution.md` ("The thirteenth registered
  run"), data and the code's own verdict in `docs/data/open-ended-evolution/registered-2026-12-28-thirteenth/`.
- **Why:** round 18 gave evolution three more acts (`vantage`, `gauge`, `douse`: 39 acts, 47 starters), none of
  which earns anything in the test world; twenty-six of the 39 earn nothing there. And the plugin's finding in the
  living world had gone down in the two runs before (0.78, then 0.69 trips led), which this run was to watch.
- **Result by the criteria fixed beforehand:** rows 1 to 6 pass in all three worlds, with the aids and without; row
  7 passes in the long run in all three (new working shapes in the last third: 141, 113 and 160 for each 1,000
  turns against 35, 29 and 45 with random parents). Against the kit with the aids: changing world "not behind"
  (finding 12 percent behind, health lost 26 percent ahead), living world "not behind" (34 behind, 31 ahead),
  steady world "ahead" (finding 25 percent ahead, 23 ahead). Players of the plugin die about half as often as the
  kit's.
- **The watched cell:** not shown. Trips led in the living world with the aids are 0.99 ± 0.22, above the
  eleventh's 0.78. Three of twelve seeds carry that number (the middle of the twelve is 0.83), so it shows no rise
  either; without the aids 0.81, and 0.85 in the long run's last third. Nothing was tuned.
- **Against what I wrote down first:** all rows and the three words as expected. Three numbers are outside my
  ranges, all on the better side: living-world trips led 0.99 (I said 0.60 to 0.85), finding against the kit there
  34 percent behind (I said 40 to 58), and in the steady world 25 percent ahead (I said level to 20). Ways of doing
  are above the twelfth's in one world and below it in two (31.8 after 33.7, 35.3 after 36.8), neither past twice
  its error, which is the line I had drawn.
- **Beside the twelfth run (decides nothing; the seeds differ):** the kit found what it did before in every world.
  Past twice their error among 54 comparisons: without the aids the plugin lost more health in the changing and
  the living world (88.1 after 80.7; 84.7 after 71.0), and the steady world points the same way; with the aids
  nothing. Written down as something to look at in the next run.
- **Not judged on halves** of the seeds this time, as the plan said.
- **Seeds used up:** 1601 to 1612. The next registered run starts at 1701.
- **What stays:** finding in the living world is still clearly behind the kit's and the word there rests on
  safety. The row printed and not judged (growth in the size of an ability) fails as always. A model, not a
  player's game.

## 2026-12-28: round 18: a view from further back, a creature's health as a bar, and nearby fires put out; reviewed four times

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `vantage` (starter "Crow's Nest", helmet, worn): the holder's own view from
  behind stands 2 to 12 blocks further back, for a time or while worn. `gauge` ("Farrier's Eye", on a blow): the
  health of a creature the holder met stands as a bar at the top of the holder's own screen, never a player's.
  `douse` ("Cold Hearth", on being hurt): fires burning in the open within 2 to 6 blocks go out, at most 24, each
  asked about. The grammar has 39 acts and 47 starters. Two acts written first (an outline through walls, crops
  grown at a touch) were taken out as doubles of Marking Strike and Nurture.
- **What the reviews changed beyond the three acts** (`docs/abilities-that-act.md`, "What the reviews found"):
  - A block that is only taken away is asked about as **broken**, not placed (`Ask.breaking`): WorldGuard
    `testBlockBreak`, GriefDefender `canBreak`, GriefPrevention's own `allowBreak`, everybody else a
    `BlockBreakEvent` that is taken back. Before, douse asked whether the holder may light a fire.
  - **GriefPrevention is asked its own silent questions about a placement and a break.** Where it lets nobody
    build outside a claim, a refused ability no longer brings its red line into the holder's chat at every try.
    That fault was on `main` before this round for every ability that asks about building.
  - **In adventure mode no ability changes or takes away a block** (douse, Kindle, Nurture and the like), as the
    game refuses a hand there. This is new behaviour for abilities that were on `main` already. Acts that only ask
    whose ground it is (lure, gather) are not touched by it.
  - **Six more acts are one at a time** (`Verb.once`): weight, slide and reach from round 14 with vantage, gauge
    and douse. An ability that names one twice for the same body does and pays for the first only. Before, both
    were paid for and the second stood.
  - In the test world douse is never done (nothing burns there).
- **Verified:** quick tier 1,298 tests, slow tier 56, both passing. On Purpur 26.2 with two protocol players: 15
  new checks alone (R18-1 to R18-15) and G11 to G14 beside WorldGuard and GriefPrevention, all passing on the final
  build; every check added after a review (R18-11 to R18-15, G12 to G14) first failed on the build before its fix.
  The whole kit on the final build: files 399 of 399, MySQL 399 of 399, **SQLite 398 of 399**, storage passing on
  all three, guards 45 of 45 beside WorldGuard and 49 of 49 beside GriefPrevention.
- **One failed check, kept as a finding:** `C3:entities` on SQLite. One dropped item was in the world three and a
  half seconds after `/ol ecosystem map` that was not there before. The check counts every entity in the world and
  this run's world held four wild chickens; an egg is the likeliest cause and is not shown, because the list did
  not say what the item was. It does now. The expectation is unchanged, the same check passed on files and MySQL,
  and three reruns of the scenario by itself passed in a world without animals (the kit's README has it).
- **Not verified:** how any of it looks on a real screen; anything beside an anticheat, beside GriefDefender, or
  beside a plugin that acts on every block a player breaks (a break question is such an event until it is taken
  back; one case is written down from WorldGuard's code, with a setting that is not its default); Kindle,
  Nurture and gather in adventure mode on a server (unit tests only).
- **Set by me, for the owner to change:** vantage only further back; gauge creatures only, from no farther than 48
  blocks; douse at most 24 fires and leaves campfires, candles and lava; the three costs; adventure mode refusing
  every block-changing ability; the break question asked by event as well as directly.
- **For the thirteenth registered run:** it is the first on a state with these three acts, and the first where a
  second weight in one ability is left undone (`docs/open-ended-evolution.md`, the round-18 note). Seeds from 1601.

## 2026-12-28: the twelfth registered evolution run: every row passes with 36 acts; not behind the kit in any world; finding in the living world is 53 percent behind

No tag. Nothing here was asked of the owner and nothing waits on them. Documents and data only.

- **What was run:** fixed in writing and pushed first (`1b3de1e`), then made once on the classes of `5c96b34`
  (round 17 on `main`): seeds 1501 to 1512 at 24,000 turns, three worlds, all eight arms (36 jobs), and seeds 1501
  to 1506 at 72,000 turns for row 7 (18 jobs). All 54 jobs ended cleanly. Rows and the rule against the kit are
  those of the seventh to eleventh runs. Recorded in `docs/open-ended-evolution.md` ("The twelfth registered run"),
  data and the code's own verdict in `docs/data/open-ended-evolution/registered-2026-12-28-twelfth/`.
- **Why:** round 17 gave evolution three more acts (`stride`, `hush`, `bench`: 36 acts, 44 starters), none of which
  earns anything in the test world. Twenty-three of the 36 earn nothing there. The question was whether such acts
  crowd out the ones that do.
- **Result by the criteria fixed beforehand:** rows 1 to 6 pass in all three worlds, with the aids and without; row
  7 passes in the long run in all three (new working shapes still rising in the last third: 133, 118 and 163 for
  each 1,000 turns against 35, 29 and 49 with random parents). Against the kit with the aids: changing world "not
  behind" (finding 18 percent behind, health lost 30 percent ahead), living world "not behind" (53 behind, 34
  ahead), steady world "ahead" (finding level at +12 percent, 23 ahead). Players of the plugin die less than half
  as often as the kit's.
- **Against what I wrote down first:** all rows and the three words as expected. Two numbers in the living world are
  outside my ranges, in opposite directions: finding 53 percent behind (I said 35 to 50) and safety 34 percent ahead
  (I said 18 to 30). The cost in finding I expected in the changing world did not show (4.88 trips led after 4.77).
- **Beside the eleventh run (decides nothing; the seeds differ):** finding against the kit in the changing world 18
  percent behind after 20; in the living world 53 after 43, half of it the plugin (0.69 trips led after 0.78) and
  half the kit finding more on these seeds, neither past its error. The living world's trips led are lower in the
  long run and without the aids too: three readings one way, none past its error. It is the cell to look at first
  in the thirteenth run, which adds round 18's three acts. Ways of doing are up in every world.
- **Also written down:** I had the code judge each six seeds by themselves, which the plan did not ask for. With
  half the seeds row 6 fails twice and row 3 fails in the living world; with the twelve the rows are fixed for,
  they pass.
- **What stays as it was:** finding in the living world is far behind the kit's, as in every run since the seventh.
  This is a model; no player's game is in it.
- **Seeds used up:** 1501 to 1512. The next registered run starts at 1601.

## 2026-12-28: round 17: a higher step, a hush, and a bench wherever one stands; reviewed four times

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** three more plain acts. `stride` (starter "Goat Path", boots, on a jump): the body walks up ledges one to
  three blocks high for 5 to 60 seconds. `hush` (starter "Held Breath", boots or leggings, on a sneak): sculk
  sensors, shriekers and wardens do not hear what the holder does, for 5 to 120 seconds or for as long as it is
  worn. `bench` (starter "Journeyman's Bench", tools, on a click on a block): one of six of the game's benches opens
  before the holder wherever they stand. The grammar has 36 acts and 44 starters. Design, limits and what each
  review found: `docs/abilities-that-act.md` ("A higher step, a hush, and a bench wherever one stands").
- **New in the grammar:** a reach that has to be asked for (`Reach.ASKED`: done only on a click the game had no use
  for), and "one at a time" for acts a body can have only one of (`Surroundings.single`). Both are mirrored in the
  test world, from the same lines of code.
- **Set by me, the owner can change any of it:** the bench leaves out the anvil, the enchanting table and the ender
  chest; a grindstone opened this way closes six blocks from where it was opened; a bench is not offered to bows,
  crossbows, tridents, spears and shields; crouching, a click is the item's and not the block's, as the game has it;
  a hush can be worn; a stride is timed only, is the holder's own step while they crouch, is refused for every
  player but the holder, for what the game counts among the enemies of players and their mounts, and for a creature
  that is after a player, and is taken back from a creature that turns on one; a click on one's own pet never opens
  a bench.
- **Known limits, written down and not closed:** between a crouch and the server's answer the holder's own game
  still has the high step (a round trip); sculk still hears what the game puts down to nobody (a button springing
  back, TNT); a bench opens beside a few uses the look a tick later cannot tell (a book opened, a bundle emptied,
  creative mode); a goat that had already picked a player to ram when it is given a stride keeps it.
- **Reviews:** four, each reading the fixes of the one before: eleven findings, then fifteen, then ten, then three.
  All are listed with what was done in the design document. One fix of mine was wrong and was caught by a check
  that was already there: refusing a stride to every creature with the game's attack measure refused the cow of
  R17-5, because Purpur gives cows that measure. Do not ask the game what kind of creature may turn on somebody.
- **Evolution:** births and new parts are drawn exactly as on `main` wherever no bench is drawn (0 of 240,000 and 0
  of 200,000 differ, measured with the reviewers' programs). No registered run was made on this state; the next one
  starts at seed 1501 and is to be fixed in writing first.
- **Checked:** quick tier 1,294 tests and slow tier 56, none failing. Forty-three live checks for the three acts
  (R17-1 to R17-54 with gaps), each check of a fix first run on the build before the fix, where it failed. The whole
  kit on the final build: 384 of 384 and 8 of 8 after a restart on files, SQLite and MySQL; storage on all three;
  beside WorldGuard 42 of 42 and beside GriefPrevention 44 of 44. One slip of the test script was found by a
  control run and corrected (the warden checks asked for the very block the warden was made in).
- **Not checked:** how any of it looks or sounds on a real screen (no graphical client), and anything beside an
  anticheat. No Vulcan test bed exists here.

## 2026-12-28: the eleventh registered evolution run: every row passes; not behind the kit in any world; finding in the changing world is nearer the kit again

No tag. Nothing here was asked of the owner and nothing waits on them. Documents and data only.

- **What was run:** fixed in writing and pushed first (`4f20738`), then made once on the classes of `0dbed35`
  (round 16 on `main`): seeds 1401 to 1412 at 24,000 turns, three worlds, all eight arms (36 jobs), and seeds 1401
  to 1406 at 72,000 turns for row 7 (18 jobs). All 54 jobs ended cleanly. Rows and the rule against the kit are
  those of the seventh to tenth runs. Recorded in `docs/open-ended-evolution.md` ("The eleventh registered run"),
  data and the code's own verdict in `docs/data/open-ended-evolution/registered-2026-12-28-eleventh/`.
- **Why:** two things changed since the tenth run, and this run measures both at once: the test world is nearer to
  the plugin (round 15: three acts have their worth there and two old faults are gone), and evolution has two more
  acts (round 16; one of them, the dot on the locator bar, leads a holder in the test world as words do).
- **Result by the criteria fixed beforehand:** rows 1 to 6 pass in all three worlds, with the aids and without; row
  7 passes in the long run in all three (new working shapes still rising in the last third: 120, 112 and 149 for
  each 1,000 turns against 34, 32 and 44 with random parents). Against the kit with the aids: changing world "not
  behind" (finding 20 percent behind, health lost 30 percent ahead), living world "not behind" (43 behind, 28
  ahead), steady world "ahead" (finding level at +17 percent, 22 ahead). Players of the plugin die about half as
  often as the kit's.
- **Against what I wrote down first:** the three words and all rows as expected. Finding in the changing world is at
  the edge of the range I gave. Safety there I had wrong: I expected it ahead by 12 to 25 percent and it is 30.
- **Beside the tenth run (decides nothing; seeds and test world differ):** finding against the kit in the changing
  world was 4, 18 and 29 percent behind in the eighth, ninth and tenth runs and is 20 now; in the living world 48
  then and 43 now. In the changing world kinds of want served, ways of doing and new working shapes are up by more
  than twice their error. Health lost is a little better in one world and a little worse in two, none past twice
  its error.
- **What stays as it was:** finding in the living world is far behind the kit's, as in every run since the seventh.
  This is a model; no player's game is in it.
- **Seeds used up:** 1401 to 1412. The next registered run starts at 1501.

## 2026-12-28: round 16: a dot on one's own locator bar, and walls one sees through; two reviews, both changed the design

No tag. Nothing here was asked of the owner and nothing waits on them.

- **What:** two more plain acts, both shown to the holder alone and changing nothing in the world. `beacon`
  (starter "Hunter's Bearing", on striking a creature): a found thing, or a creature the holder met, is on the
  holder's own locator bar for 10 to 120 seconds, in one of eight colors, and goes with a creature. `window`
  (starter "Thin Walls", a helmet, on crouching): the holder does not see the walls before them, or behind a found
  thing, 3 to 12 blocks deep for 3 to 20 seconds, wide or narrow. The grammar has 33 acts and 41 starters; the
  hand-made base abilities are still 57. Written up in `docs/abilities-that-act.md` ("A dot on one's own locator
  bar, and walls one sees through").
- **How, in a line each:** the dot is an armor stand nobody sees, of which only the holder's game is told, so the
  game puts it on that one bar. The walls are shown to the holder's game as the game's unseen block (the barrier)
  and as themselves again afterwards; no block changes.
- **Changed before merge, by what a server and two reviews showed.** First run on a server: a thing inside a wall is
  never found (an item finds what its holder could see), so a window toward a found thing opens the walls behind it,
  not before it. My own reading: a game that believes a wall is glass breaks it in half a second, which is what an
  anticheat's fast-break check looks for; a game cannot break a barrier at all, so walls are shown as that and the
  color dial became a size dial. First review (two reviewers, eleven findings, all checked against the code and the
  server's jar): a marker left standing where the world only slept; a mark ending a few chunks from its thing; a
  hidden player (crouching, unseen, under a head, vanished) staying on the bar; taking a window back telling the
  holder's game what a server's ore hiding had kept from it; a block already being broken turning under the holder;
  a line aimed at a thing's foot; glass over what had become air. Second review of the fixes (seven findings): a
  thing farther than a dot shows from, while the world is awake there, showed nothing; a double slab counted as an
  open side beside a hidden block; three narrow races. All fixed, each with a unit test, and with a server check
  where a server can show it.
- **What a window does not do, on purpose:** a block with wall on every side is left alone, so a wall more than two
  blocks thick stays solid in its middle. That is the price of not undoing Paper's ore hiding: such blocks are the
  ones a server tells no game the truth of.
- **For whoever runs the server (in the document, and worth knowing):** with Paper's anti-xray engine mode 2 or 3
  the holder sees the server's false ore through a window (nothing true is told); a plugin that hides ore by line of
  sight is undone for the blocks of one window. The plugin cannot know of either setting. The remedy is the one that
  exists for every act: deny `obtuseloot.verb.window`, in one world if only one is so set.
- **Test world:** `beacon` toward a found thing leads a holder as words do (`ModeledWorld.shows`); `window` has no
  case there (no walls). Thirteen of the 33 acts earn something there. Nothing in selection changed. Written up in
  `docs/open-ended-evolution.md` before the next registered run.
- **Development seeds 221 to 226** (not a registered result; 12 of 12 jobs clean): in the changing world with the
  aids, trips led 3.72 before and 6.41 now (kit 5.75), wants met up, and health lost up from 74 to 87 (kit 112); six
  of 28 cells past twice their error. It reads like a second way to lead: more finding, and more harm because two
  more acts that protect nobody share the items. Not established; the eleventh registered run says.
- **Checks:** quick tier 1,278 tests, 0 failures, 0 errors, 5 skipped, on the final state. On a Purpur 26.2 server
  with files: 31 of 31 play checks (30 of them new, R16-1 to R16-16 and R16-20 to R16-32) and 8 of 8 after a
  restart, on the final jar. Every check that was new or changed after a review was first run on the build before
  its fix and failed there (12 after the first review, 2 after the second). One failure on the way was the script's
  (it expected six equipment slots; the game has eight) and is recorded with a dated note. The whole kit on the final jar: play 341 of 341 on files, SQLite and MySQL, storage runs passed on all three,
  42 of 42 beside WorldGuard and 44 of 44 beside GriefPrevention, 8 of 8 after a restart every time. Its first
  whole run on files gave 339 of 341: one more script mistake (a check that looks "where no wall is" met a block an
  earlier scenario leaves behind), corrected with a dated note. Slow tier 56 tests, 0 failures, 8 skipped. The
  fixes after the second review were checked by their tests and on a server, not by a third reviewer.
- **Not verified here:** how either looks on a real screen (no graphical client); anything beside Vulcan or any
  anticheat; anything on a server that hides ore. The reasoning for the last two is from the game's and Paper's own
  code, read by the reviewers and by me.
- **My decisions, the owner's to overturn:** a window asks no claims plugin, because it changes nothing (it does let
  its holder look into a room behind a wall, another player's included, for a few seconds); the unseen block in
  place of glass, so no colored windows; thick walls stay solid in their middle; a dot never shows a player the game
  itself would not show; the dot's shape is the game's second one ("bowtie") so it is not taken for a player; costs
  40 and 60 ticks, set by hand like the others; the next registered run is the eleventh, on seeds 1401 to 1412,
  fixed in writing first.

## 2026-12-28: round 15: the test world is given what three acts do about falls, and two faults in it since round 6 are corrected

No tag. Nothing here was asked of the owner and nothing waits on them. Test code and documents only: nothing the
plugin does is changed, and nothing in selection.

- **What:** the test world (`ModeledWorld`) now lets a glide, a lighter body and a spring take the harm out of a
  hard landing, each as the plugin has it and refused where the plugin refuses it. Twelve of the 31 acts earn
  something there now, nineteen nothing. Written up in `docs/open-ended-evolution.md` ("The test world is given what
  three acts do about falls") before the next registered run, which is made with it.
- **Two faults found on the way, older than this round:** since round 6 every hard landing in the test world was one
  occasion for every item at once. So slow falling given in answer to a fall spared that very fall, and an item
  answered a landing that a ward on another item had already taken whole. The plugin does neither: an evolved
  ability answers a hurt after it is settled, and not at all if a ward cancelled it (`ReactionAbilityListener.hurt`,
  `LiveAbilityEffect.amends`). Every registered run so far was made with both. They touched only the plugin's side
  (the kit has nothing that answers a hurt); the first flattered it in health lost by at most what hard landings
  take (about 24 points in 1,000 turns of the kit's 112). On development seeds nothing clearly changes with the
  corrections. The earlier runs stand as what that test world gave; the next one is made without the faults.
- **Reviewed before commit, twice:** one independent reviewer read the first version against the plugin's code and
  found six disagreements; a second read the corrections and found five more, smaller. I checked each against the
  code (and the game's fall damage against the server's jar: it rounds down, so a six-point landing spends two
  landings of a spring, not three); all eleven were real and are corrected. Both reviewers also found checks in the
  test that could not fail. So each of twelve corrections was undone in turn and the test run: it fails every time.
  The corrections after the second review were not reviewed a third time.
- **Checks:** quick tier 1,273 tests, 0 failures, 0 errors, 5 skipped, on the final state.
- **Development seeds 221 to 226** (not a registered result; 12 of 12 jobs clean; the kit identical to the last
  digit): nothing established and nothing worse; two of 28 cells past twice their error, no more than six seeds give
  by chance. How little six seeds say showed on the way: the version between the two reviews gave trips led in the
  changing world with the aids as 4.65, this one 3.72, and before the round it was 3.62.
- **My decisions, the owner's to overturn:** the next registered run comes with the next batch of acts, not now
  (seeds 1401 to 1412, fixed in writing first); earlier registered runs are not repeated on the corrected test world
  (their seeds are used up, and the rule is one run per seed).

## 2026-12-28: the tenth registered evolution run: every row passes; finding in a changing world is down by a fifth

No tag. Round 14 is on `main` since PR #460 (`0cf0724`). Nothing here was asked of the owner and nothing waits on
them. The owner's last word on the alpha stands ("Don't worry about alpha, just keep going", 2026-12-26).

- **Why the run:** rounds 13 and 14 put seven more acts into the grammar that births draw from (soar, bounce, flare,
  weight, slide, reach, tint: 31 acts, 39 starting abilities), and no run had measured evolution with them. The test
  world gives none of the seven any worth. Counted from its code, 22 of the 31 acts earn nothing there and nine do
  (the registration said twelve of 31, which counted only the acts added since the eighth run; corrected in the
  document).
- **How:** question, seeds, rows, the rule against the kit and what I expected were fixed in writing and committed
  (`b094cd6`) before it started. Seeds 1301 to 1312, 24,000 turns, three worlds, all eight arms; seeds 1301 to 1306,
  72,000 turns, the plugin and random parents. On the classes of `0cf0724`. Made once: 54 jobs, every one ended
  cleanly. Nothing tuned, nothing repeated.
- **By what was fixed beforehand it passes.** Rows 1 to 6 in all three worlds, with the selection aids and without.
  Row 7 (new kinds of ability keep coming) in the long run in all three worlds: new working shapes for each 1,000
  turns by thirds, changing 71.0, 107.3, 116.4; living 71.7, 87.7, 83.2; steady 76.0, 103.7, 120.7. Against the
  hand-made kit, by the owner's rule (finding and safety both count): **not behind** in the changing world, **not
  behind** in the living world, **ahead** in the steady world.
- **Beyond the criteria it shows a cost, and this is the finding of the round.** Read after the run, so it decides
  nothing, and the seeds differ from the ninth run's:
  - Finding against the kit, with the aids: changing world -4 percent in the eighth run, -18 in the ninth, **-29**
    now; living world -41, -42, **-48**. "Not behind" in both rests wholly on health spared (27 and 33 percent less
    lost than the kit's players; less than half as many deaths). The kit found what it did before, so it is the
    plugin's finding that fell (4.04 trips led against 4.83, 1.8 times the error of the difference).
  - Without the aids, six of 27 measures are worse than in the ninth run by more than twice the error, five of them
    in the changing world (variety worn, kinds of want served, worn items that help unasked, health lost, wants
    met). With the aids none is, but the same ones lean the same way.
  - New working shapes are up (steady world +26 percent with the aids, +18 without).
  - Where I was wrong beforehand: I put finding in the changing world 4 to 20 percent behind (it is 29) and about 40
    in the living world (it is 48), and said the long run's last third would be no lower than its middle third (in
    the living world it is 5 percent lower).
- **Measured again on the same seeds (development seeds 221 to 226, not a registered result):** the ninth run's
  classes (24 acts) and today's (31) side by side. What holds up both times is that finding in the changing world
  is down by about a fifth (together about 0.8 ± 0.4 trips fewer with the aids, 1.2 ± 0.4 without). What the
  registered comparison showed about health and about what is done unasked did not repeat (two of those went the
  other way), so that was most likely the seeds.
- **Where it comes from, read from the code:** every starting ability added is one more entry in the even draw an
  item makes when it has nothing to inherit, and every act added is one more entry in the even draw of what a new
  reading asks or does. This is the trade found once before, after the nine verbs of round 7 ("Why finding fell
  behind the kit"): what an item spends on one thing it does not spend on finding. The nine bought safety in the
  model; these seven buy nothing it can count. Making a new reading as often something done as something told was
  tried then and did not help.
- **What follows:** nothing in the plugin's selection is changed, and no quota or floor is added (`SKILL.md`). By the
  owner's rule the plugin is not behind; the word turns "behind" only if health spared stops being clearly ahead,
  which is far off (more than six times its error in every world). What goes down is finding itself, a little with
  each batch of acts the model cannot value.
- **My decisions, the owner's to overturn:** batches of acts go on, as the owner asked. From now on the test world
  is given what a new act physically does wherever it has the means, when the act is added; first, falls for a
  glide begun at a jump, landings that bounce and a lighter body, fixed in writing before the next registered run.
  Every registered run keeps printing finding against the kit, so the trade stays in view.
- **For the owner, as information, not a question:** more abilities that do things other than find, and finding as
  good as a kit made only of finders, pull against each other: about a fifth of the finding in a changing world for
  seven acts. If finding is to be held nearer the kit, the choices that would do it are theirs: how many abilities
  an item may hold, or fewer acts.
- **Seeds 1301 to 1312 are used up.** Next free: 1401.
- **Where it is written:** `docs/open-ended-evolution.md`, "The tenth registered run" and "What the seven acts
  cost, on the same seeds"; data, both verdicts as the
  code printed them and the comparison in `docs/data/open-ended-evolution/registered-2026-12-28-tenth/`.
- **Not verified, as before:** a model is not a server with players; the aids were on in what decides; "growth"
  (ever larger abilities) fails in every world and is not asked for.

## 2026-12-28: round 14: another weight, slick ground, longer arms, sight that reddens at its edges; two rounds of review

No tag. Round 13 is on `main` (`7276fd0`, PR #459); this round is three commits over that (the code is `db4f235`).
Nothing here was asked of the owner and nothing waits on them. The owner's last word on the alpha stands ("Don't worry
about alpha, just keep going", 2026-12-26).

- **Why:** the owner asked for more unusual abilities (2026-12-25, `references/decisions.md`). 31 acts and 39 starting
  abilities now; base abilities are unchanged at 57.
- **What the four have in common:** each changes one of the numbers the game itself keeps for a body and tells every
  game that sees it (how much it weighs, how well its feet hold, how far its hands reach), or one thing a single
  player is shown. Nothing here moves anybody: whoever is changed moves and clicks as their own game expects. Changes
  ease in and out over a little more than half a second. Nothing is saved with a body.
- **weight** (starting ability Moonstep, leggings, on crouching): a quarter, a third, half, double or triple the
  weight for 3 to 20 seconds, for the holder or a creature met. Lighter, no fall hurts while it lasts, and the fall
  begins anew when the weight is back.
- **slide** (Black Ice, on a blow, for whoever is struck): a body's feet hold the ground as on ice, slime or blue ice
  for 3 to 20 seconds.
- **reach** (Longarm, a chestplate, while worn): hands reach blocks 1 to 8 further, for 5 to 120 seconds or for as
  long as it is worn. It is the inheritable form of the hand-made Long Reach, and the two add up.
- **tint** (Wary Eye, a helmet, while worn where there is no light at all): the edges of the holder's own sight
  redden, faintly, clearly or deeply. It is the game's own warning of a world border near, shown through a border of
  the player's own that lies exactly where the world's does, so nothing stops them anywhere it did not.
- **Two rounds of independent review.** Two reviewers read the round: 11 findings, 9 different ones, of which 7 were
  real faults and are fixed and 2 are kept as design and written down (below). One more reviewer read only those
  fixes: 3 findings, all real, all fixed. What was fixed:
  1. A death that another plugin calls off (an arena) took a worn reach away for good and ended a lightness in
     mid-air. Now only a death that takes place ends anything.
  2. Whoever left the server, or was online when the plugin stopped, while lighter came back into a fall at full
     weight that nothing spared. Now what the lightness had left is kept as a spared fall, as round 13 does for a
     glider: as far as they would have come down in that time by the game's own arithmetic, from how fast they were
     coming down, and no further (the first form of this fix owed too much, up to some ninety blocks for a body at
     half its weight; the second review caught it).
  3. Weight and slick ground recovered faster than they lasted, which made one crouch every twenty seconds a standing
     excuse before an anticheat and a standing freedom from falls. They now cost 100 and 60 ticks and 20 more for
     every second, so the rest is always longer than the effect.
  4. A player riding a creature whose weight or hold is changed was not marked for anticheats, though it is their game
     that moves the creature. They are now.
  5. A tint that could change nothing was paid for: one no deeper than what a worn item keeps already, and one under a
     world border that is on the move. Both are refused before anything is spent.
  6. Our border hid a moving world border's own warning. While the world's border grows, shrinks or shifts, and for
     two seconds after, the holder is shown the world's and no tint. Each world's border is looked at once a tick.
  7. A heavier weight was called "Burden", which carrying a creature already is. It is "Ballast".
- **Verified on the final state:** both test tiers (1,272 tests with 0 failures and 5 skipped; the slow tier 56 with 0
  failures and 8 skipped). The whole server kit on the jar of that code, one run of each, nothing failed: play 311 of
  311 with 8 of 8 after a restart on files, on SQLite and on MySQL; the storage run on each; beside WorldGuard 42 of
  42 and beside GriefPrevention 44 of 44. Round 14 has 27 numbered checks (R14-1 to R14-24) and 4 beside each claims
  plugin (G10). Every check added after a review was first run on the build before its fix and failed there as meant.
  Script mistakes of mine are noted with their corrections (the test client speaks an older game through a bridge that
  drops the new measure of grip, so what a game is told of it is read from the server only; a cow that was to slide
  was knocked into the other test player; one check let its effects run into the next; and a new helper had the name
  of an old one, which stopped the first whole run). Runs, controls and corrections are in the kit's README.
- **Not verified:** how any of the four feels or looks in a player's own game (the test client has no body and no
  graphics): how a light body jumps, how slick ground slides under a player, whether the red edge shows on the fastest
  graphics setting. That a 26.2 game is told of the changed grip (read from the server; the bridge the test client
  uses drops it, and so slick ground does nothing for a player on an older game through such a bridge). Anything
  beside Vulcan or any other anticheat (no test bed). A rider on a creature made lighter (marked, on the server; how
  it rides is unseen). A real arena plugin (the test's own plugin calls the death off). A world border moved by
  another plugin (the console's command was used). Real players. The test world gives the four acts no worth.
  Selection aids remain on. No registered run measures the state with rounds 13 and 14 yet; seeds 1301 and up are
  free.
- **Known and left, written in `docs/protection.md`:** a worn reach is marked for an anticheat for two seconds at each
  change and not for as long as it is worn, since a mark takes back every complaint about a player and would be a
  standing excuse. An anticheat that does not read the game's own reach may complain about a far click; the remedy is
  to deny `obtuseloot.verb.reach` or exempt block reach there.
- **My decisions, the owner's to overturn:** the costs (weight 100 and 20 a second, slide 60 and 20 a second, reach 60
  and 2 a second, tint 40 and 1 a second) are set by hand; weight and slick ground are never worn; one change of each
  measure at a time for one body; reach adds to Long Reach; the three depths of the tint (three, five and a half,
  eight tenths); Wary Eye warns only where there is no light at all; a leaver's owed fall; a death that is called off
  ends nothing; the tint gives way to a moving world border; rain for one's own eyes was left out (the game lets a
  trident's Riptide launch on what the player's game believes about rain, and the server would disagree); a play run
  of the server kit is given 2,400 seconds (it takes just under 1,800).

## 2026-12-27 (round 13): a glide without wings, landings that throw back up, a burst in family colours; ten reviews, and a leaver's fall is kept as a number, not as an effect

No tag. Round 12 and the ninth run are on `main` (`c66a374`); this round is four commits over that (`ec0091f`).
Nothing here was asked of the owner and nothing waits on them. The owner's last word on the alpha stands ("Don't
worry about alpha, just keep going", 2026-12-26).

- **Why:** the owner asked for more unusual abilities (2026-12-25, `references/decisions.md`) and liked this batch
  when I named it. 27 acts and 35 starting abilities now; base abilities are unchanged at 57.
- **soar** (starting ability Open Arms, a chestplate, on crouching): the holder glides as on wings they do not have
  for 2 to 20 seconds and no longer than to the ground. Let go of in the air, they come down unhurt.
- **bounce** (Springheel, boots, on a jump): the next 1 to 5 landings that would hurt throw the holder back up by
  six tenths of the fall, within a minute. Crouching stays down, unhurt.
- **flare** (Signal Arrow, where a shot comes down): one of the game's fireworks in the item's own shape and
  colours, for show only. The server never bursts it: it is made, shown, told to burst in the players' games and
  taken away within one tick, so it hurts nothing, wakes nobody and is heard by no sculk.
- **Ten independent reviews: 49 findings confirmed and dealt with** (10, 10, 5, 4, 5, 5, 6, 3, 1), **and the tenth,
  of the last narrowed rule alone, found nothing.** Each review read the fixes for the one before, and a second
  reader checked every finding against the server's own code. The first two found what mattered most: the burst as
  first built took place on the server; a leaver came back into a fall nothing spared; a throw was answered as a
  jump. The later ones were mostly about two small mechanisms, each rebuilt several times:
  1. **A speed sent to a player can look like a jump to the server.** Settled form: an upward speed sent to a player
     (a throw of the plugin's, the knock of a blow, an explosion's push, a mace's smash) makes the first jump the
     server sees within four ticks plus the connection's delay (two seconds at most) not a jump, unless its first
     step is exactly a jump's and the speed was plainly another. Honey's half is a jump's step where honey is under
     them; a knock another plugin changed counts as changed, whatever order plugins are asked in. A push that is
     sent to nobody's own game, as a perched dragon's wing gives, does not count.
  2. **Whoever leaves in the air with a spared fall before them.** Five forms handed out the game's slow fall, and
     each review found new holes beside other slow-fall effects (potions cut short or replaced, effects left on or
     taken away early). **I dropped that design after the sixth review.** Now the number of blocks that was to be
     spared and the time it had left are written on the player as they go, and when they are back the plugin spares
     that fall itself, as it does for anyone who stays. No effect is given or touched. The time a fall is spared
     (twenty seconds) now runs only while the player moves, so one whose connection died, whom the server keeps
     hanging for half a minute, and one whose game is still loading the world, lose none of it; leaving and
     returning gains none. Nobody is taken for landed on the server's word alone: there must be no fall behind them
     and something under their feet.
- **Verified on the final state:** both test tiers (1,257 tests with 0 failures and 5 skipped; the slow tier 56 with
  0 failures and 8 skipped). The whole server kit on the jar of `ec0091f`, one run of each, nothing failed: play 284
  of 284 with 8 of 8 after a restart on files, on SQLite and on MySQL; the storage run on each; beside WorldGuard 38
  of 38 and beside GriefPrevention 40 of 40. Round 13 has 42 numbered checks in it (R13-1 to R13-43, one withdrawn
  with the design). Every check added after a review was first run on the build before its fix and failed there as
  meant; one such control passed where it should have failed, which was a mistake in the script and is noted with
  its correction. Runs, controls and corrections are in the kit's README.
- **Not verified:** how a glide steers and feels and how a burst looks and sounds in a player's own game, and
  whether a real client shows the burst at all (the test client has no graphics and no body: it reports the
  positions a game would); anything beside Vulcan (no test bed); a slow connection's jump window (unit tests, and
  the test client standing in for one); the knock of a creature's blow and the push of an explosion (the wiring for
  the explosion is untested on a server); a real dragon (the test's own plugin gives the push its wing would); a
  plugin that strikes a second player from inside a blow; a spring kept through a view (unit test only); a view that
  begins during a spared fall; a glide refused in water or on a ladder at its start (unit tests only); WorldGuard's
  own fall-damage flag; real players. Known and left: a jump made pressed against a slab or stair edge, or right
  after a move of less than a sixteenth of a block, within that short time after a speed was sent, is taken for the
  speed once; one who holds still off the ground (on a ladder, in a boat at rest) keeps a spared fall for as long as
  they do not move; a mark stays on a player if the plugin is switched off while the server runs on and they join
  meanwhile, and then comes to nothing unless they are in the air at their next join with it. The test world gives
  the three acts no worth. Selection aids remain on. No registered run measures this state yet.
- **My decisions, the owner's to overturn:** the costs of soar (200, and 20 a second) and bounce (100, and 40 a
  landing) are set by hand; a spring has the last word on a landing and takes only what everybody else let through,
  and a ward is not looked at for a landing a spring waits for; the jump rule above with its numbers; a spared
  fall's twenty seconds run only while the player moves; a view is refused to a glider; a spring's minute pauses
  during a view; a burst is shown to nobody further than 64 blocks; a play run of the server kit is given 2,100
  seconds (it takes about 1,650).

## 2026-12-27 (after round 12): the ninth registered run is made; rows 1 to 7 hold on the larger grammar; the plugin is not behind the kit

No tag. Round 12 is on `main` since #457 (`2f6072d`). Nothing here was asked of the owner and nothing waits on them.

- **Why:** the eighth run measured the state before rounds 9 to 12. Since then evolution has five more acts, one
  more reading and five more starting abilities to draw from, none of which the test world gives any worth. The
  question, fixed in writing before the run (`docs/open-ended-evolution.md`): has that thinned out what was measured?
- **Made once, on the classes of `2f6072d`, nothing tuned, nothing repeated.** Short run: seeds 1201 to 1212, 24,000
  turns, three worlds with deeds, all eight arms, 36 jobs. Long run: seeds 1201 to 1206, 72,000 turns, the plugin
  and random parents, 18 jobs. Every job ended cleanly. Data and verdicts:
  `docs/data/open-ended-evolution/registered-2026-12-27-ninth/`.
- **Rows 1 to 6 passed in all three worlds, with the aids and without. Row 7 passed in the long run in all three**
  (new working shapes for each 1,000 turns, by thirds: changing 71.6, 102.0, 110.2; living 59.0, 73.5, 75.6; steady
  67.2, 97.9, 110.9).
- **Against the kit with the aids:** changing not behind (finds -18 percent, health lost -28 percent); living not
  behind (finds -42 percent, health lost -42 percent); steady ahead (finds +10 percent and not clearly, health lost
  -30 percent).
- **No cost of the new acts that the model can measure.** Set beside the seventh and eighth runs after the fact
  (decides nothing; other seeds): finds are where they were, and the changing world's -18 percent lies between the
  -20 and -4 of those two runs. Two cells of 54 are lower by more than twice the error (kinds of want served in the
  changing world with the aids, -17 percent; worn items that help unasked in the steady world without the aids, 10
  percent against 18), three are higher by as much. The changing world with the aids is the place to watch next.
- **Not shown:** anything about what the new acts are worth to players; anything with real players. The living
  world's gap at finding is unchanged. Selection aids remain on in what decides. "Not judged: growth" fails as
  before.
- **Seeds used up:** 101 to 106, 221 to 226 (development only), 301 to 306, 501 to 512, 601 to 612, 701 to 712, 801
  to 812, 901 to 912, 1001 to 1012, 1101 to 1112, 1201 to 1212. Next free: 1301.

## 2026-12-27 (late night): round 12: a ride on one's own shot, a creature's nature, an inherited tune; three faults fixed, one of them already on `main`

No tag. Round 11 is on `main` since #456 (`358ddc8`). Nothing here was asked of the owner and nothing waits on them.
The owner's last word on the alpha stands ("Don't worry about alpha, just keep going", 2026-12-26).

- **Why:** the owner asked for more unusual abilities (2026-12-25, `references/decisions.md`). These are the next
  three. 24 acts and 32 starting abilities now; base abilities are unchanged at 57.
- **hitch** (starting ability Parting Shot, on a shot loosed with less than 8 health): the holder sits on a shot of
  their own for up to 2 to 20 seconds or until it lands and is set down where their body last fitted. The fall after
  it never hurts, and the shot they rode never hurts them, by a hit or otherwise. A crossbow's rocket is a shot too.
  Guards are asked as for a thrown pearl: along the way, and where the ride ends the holder arrives as by a pearl or
  is back where they got on.
- **mimic** (Borrowed Nature, a click at a creature): one effect that is the creature's nature, for 5 to 60 seconds,
  by a table of kinds. Only what moves a body, lets it see or breathe, or shows it. I took haste out before the
  merge because it also quickens the arm. Never from a player; nothing is done to the creature.
- **tune** (Family Air, on a kill): five notes of the item's own as five dials over a scale without half steps, in
  one of nine voices. A birth moves one note or changes the voice, so kin can be told by ear. Costs nothing.
- **Three faults found and fixed, each with a failing run kept:**
  1. A rider who got off in mid-air was struck at once by the arrow they rode (R12-2, 3 damage). New code, found by
     the kit.
  2. **Already on `main`:** a blink refused by GriefPrevention handed out an ender pearl. `put` and `swap` ask to
     arrive as a pearl would, and GriefPrevention gives the pearl back when it refuses; none was thrown. Found by
     reading its code, confirmed by a control on the jar from before (G8: one pearl in hand). A pearl that appears
     during a refused arrival is now taken again.
  3. A rocket that carries a star hurt whoever rode it (control R12-6 on `1ffec50`: 5.65 health). Parting Shot
     answers a shot loosed with less than 8 health, so its holder could have died of their own way out. Found by
     reading the riding code again; a whole-kit run begun on `1ffec50` was stopped after three minutes for it.
- **The criteria of the ninth registered run are committed** (`docs/open-ended-evolution.md`), before any number
  exists: seeds 1201 to 1212, and 1201 to 1206 for a long run that decides row 7 on this larger grammar. The run is
  made on the merged state and recorded in its own change.
- **Verified on `781fb72`:** quick tier 1,233 tests, 0 failed, 5 skipped; slow tier 56, 0 failed, 8 skipped. New
  server checks on Purpur 26.2, all written down before their first runs: R12-1 to R12-6 (eleven) pass; G8 and G9
  pass beside GriefPrevention and beside WorldGuard. Three mistakes of the test script on first runs are corrected
  and recorded in the kit's README. Whole server kit on that state: play 234 of 234 and restart 8 of 8 on files, SQLite and MySQL; storage passed
  on all three; guards 38 of 38 beside WorldGuard and 40 of 40 beside GriefPrevention. The commit after
  `781fb72` changes documents and comments only: this entry, the kit's results, and the date of this round's
  notes, which I had written a day ahead.
- **Not verified:** how a ride, a borrowed effect or a tune look and sound in a player's own game (no graphical
  client); whether a real client's fall after a ride is spared as the test client's reported fall was; anything
  beside Vulcan; real players. The test world gives the three acts no worth. Selection aids remain on. No
  registered run measures this state yet.
- **My decisions, the owner's to overturn:** the costs of hitch (200, and 20 a second) and mimic (60, and 10 a
  second) are set by hand; what each creature lends is a table I wrote; a ride that ends where a pearl is not let in
  takes the holder back to where they got on; a sneak held from before the shot does not end a ride, as with a view.

## 2026-12-27 (night): round 11: eyes that go with a shot or a creature, a sky of one's own, how the holder stands; two faults of a view fixed

No tag. Round 10 is on `main` since #455 (`cda647c`). Nothing here was asked of the owner and nothing waits on them.

- **Why:** the owner asked for more unusual abilities (2026-12-25, `references/decisions.md`). These are the next two,
  with one new thing an ability can read about its holder.
- **follow** (starting ability Hawk's Eye): the holder's eyes go with a shot of their own, or with a creature they
  clicked, for up to 2 to 20 seconds and glide back. Never another player's eyes. Nothing is done to what is followed.
- **sky** (starting ability Noonday Helm): the holder alone is shown noon, dusk, midnight or dawn, while an item is
  worn or for 10 to 120 seconds. The sun slides there and back. The world's time does not change. A personal time
  another plugin already shows the player is left alone.
- **stance**: gliding, swimming, sneaking, sprinting or standing. Hawk's Eye answers only a shot loosed crouching.
  Evolution can put a condition on it as on the holder's other readings.
- **Two faults found on the way, both in what was already on `main`, both fixed with a control on the jar from
  before:** a view begun while its holder was sneaking ended at once (so the owner's own example, the bow that looks
  down from the arrow's highest point, was over at once for a crouching archer); and a trident with Loyalty was
  dropped where it lay, instead of coming back, when one of its own abilities had its owner looking on (possible
  since round 10 let a thrown trident answer for its landing). Now a sneak held from before is not a wish to leave,
  and a trident waits for its owner's eyes. Both are my decisions about what the plugin should do; the owner's to
  overturn.
- **Verified on `4a1a733`:** quick tier 1,231 tests, 0 failed, 5 skipped; slow tier 56, 0 failed, 8 skipped. New
  server checks R11-1 to R11-6 (thirteen) on Purpur 26.2: all pass on the new jar, five of them after mistakes of
  the script were corrected (recorded in the kit's README); R11-5 and R11-6 fail on the jar from before, as meant.
  Whole server kit on that state: play 223 of 223 and restart 8 of 8 on files, SQLite and MySQL; storage passed on
  all three; guards 36 of 36 beside WorldGuard and 38 of 38 beside GriefPrevention. The test world still runs with
  the new verbs in it (one short run on a development seed, as a check that nothing breaks, not as a measurement).
- **Not verified:** how any of this looks in a player's own game (no graphical client: the camera's flight, the
  sliding sun and whether the game draws the sky as told are known only from what the server sends); anything beside
  Vulcan; real players. Selection aids remain on. No registered run was made: the eighth measured the state before
  rounds 9 to 11, and these two verbs and two starting abilities are new things evolution can draw.

## 2026-12-27 (later): round 10: a thrown trident is its own shot; a decoy keeps what it drew; choosing abilities takes a quarter of the time; the whole kit passes on this state

No tag. Nothing here was asked of the owner and nothing waits on them.

- **A thrown trident is its own shot.** It has left the hand by the time it reaches its highest point, lands or
  strikes, so nothing a trident carried for its flight could ever answer, though its text promised it. Now the
  trident itself answers from where it flies; what it does to its holder is done to the thrower, and its recovery is
  on it when it is picked up. Checks R10-1 to R10-3; R10-1 fails on the jar from before and passes after.
- **A decoy keeps what it drew.** The first whole kit run with those checks failed N7-4 once on SQLite: half a second
  after the blow the zombie was after the holder, not the likeness. Cause: a creature looks for the nearest player at
  moments of its own, and one that was drawn could find the holder that way until the next half second turned it
  back. A plugin fault, fixed: such a finding is itself turned to the likeness while it stands. New checks N7-4b
  (what the zombie is after, thirty readings) and N7-4c (the look raised on purpose); N7-4c fails on the jar from
  before and passes after. Seen with a zombie only.
- **Choosing a new item's abilities takes 0.9 ms instead of 4.0 ms** on the server's main thread (one item, one
  thread, no players online). A server stall report in the kit pointed at it. The same 2,500 items are given the
  same abilities before and after, and a whole test-world run (living, 3,000 turns, seed 221) prints the same
  output; `AbilityChoiceCost` in the test sources measures both again. `docs/threading.md` now names this as work
  that stays on the main thread. Not measured with many players online.
- **The kit itself.** Two play runs were cut off by the kit's own time limit before their summaries (1,149 seconds
  of 1,150); a play run now has 1,500. R10-2 counted old arrows stuck in the ground as shots in the air (script
  mistake, corrected with a dated note). The probe writes down every change of a creature's target with its reason.
- **Verified on `5d5155a`:** quick tier 1,230 tests, 0 failed, 5 skipped; slow tier 56, 0 failed, 8 skipped. Server
  kit on Purpur 26.2: play 210 of 210 and restart 8 of 8 on files, SQLite and MySQL; storage passed on all three;
  guards 36 of 36 beside WorldGuard and 38 of 38 beside GriefPrevention. The same passed on `08a17dc` before the
  speedup.
- **Not verified:** anything beside Vulcan (no test bed); the decoy with creatures other than a zombie; a graphical
  client; real players. Selection aids remain on. The eighth registered run measured the state before rounds 9 and
  10: round 9 added one base ability (Wall Kick) to what items can be given; round 10 changes nothing that breeds
  or varies (the same items are given the same abilities as before it).

## 2026-12-27: round 9: clicks the game used, shots that belong to their bow, Wall Kick; the whole kit passes on this state

The owner said on 2026-12-26: "Don't worry about alpha, just keep going" (ledger). No tag, and the alpha is not asked
about again until the owner raises it. Work goes on from the roadmap.

- **A click the game used is the game's.** A right-click on a creature that opened a window or mounted the player no
  longer sets off what the item in hand does on a click. Seen on a server: a trade with a line in hand tied the
  wandering trader and dragged it. Check R9-1 fails on the old jar and passes on the new. My decision about what a
  click means; the owner's to overturn.
- **A shot belongs to what loosed it.** The whole kit on `4daa68c` failed the gather check on files and on SQLite
  (201 of 202) and passed on MySQL: an arrow of the check before it, still in the air, landed while the gather bow
  was in hand and set it off far away. A plugin fault, fixed: what the shooter had on at the loosing is noted and
  answers the shot's highest point, landing and hit. Check R9-3 fails on the old jar and passes on the new.
- **Wall Kick** (`mobility.wall_kick`) is built: 57 working base abilities, 41 of them deeds. Check R9-2.
- **Verified on `9f017ef`:** quick tier 1,227 tests, 0 failed, 5 skipped; slow tier 56, 0 failed, 8 skipped; the
  pull request's build passed. Server kit on Purpur 26.2: play 203 of 203 and restart 8 of 8 on files, SQLite and
  MySQL; storage passed on all three; guards 36 of 36 beside WorldGuard and 38 of 38 beside GriefPrevention.
- **Workflows** use action versions for the current runtime. `build.yml` ran with them. The release, nightly,
  benchmark, world-lab and open-endedness workflows were not run; their inputs were read against the new versions.
- **The living world's gap at finding** is not slowness: in the long run finding levels off near 1.0 trips while
  harm spared keeps improving (`docs/open-ended-evolution.md`). Nothing was changed. What would move it is the
  owner's: how many abilities an item may hold, or how a find is weighed against harm spared.
- **Not verified:** Wall Kick, Ground Slam, Slide, the double jump and the push-up boots beside Vulcan (only the
  vault spear's throw was ever seen beside it). The helper session that had Vulcan and GriefDefender reported on
  2026-12-26 that its arrangement was ended and its test servers removed, so those checks cannot be repeated from
  here. No graphical client, no real players. Selection aids remain on.

## 2026-12-26 (late night): the eighth registered run is made; rows 1 to 7 hold and the plugin is not behind the kit in any world, by the owner's rule

- **Not released, no tag.** Round 8 is on `main` since #453 (`8b18169`, 2026-12-26). Whether this is an alpha is the
  owner's to say; asked, not answered.
- **The owner decided (2026-12-26):** against the hand-made kit, finding and safety both count
  (`references/decisions.md`). The seventh run keeps its verdict under the old rule.
- **Result** (made once on `7b09b9a`, seeds 1101 to 1112, 24,000 turns, three worlds with deeds, all controls;
  `docs/data/open-ended-evolution/registered-2026-12-26-eighth/`): rows 1 to 6 passed in all three worlds, with the
  aids and without; row 7 stands from the seventh run's long run. Against the kit with the aids: **ahead in the
  changing world** (finding level, -4%; health lost -36%), **not behind in the living world** (finding 41% below the
  kit, health lost -35%), **ahead in the steady world** (finding +12%, health lost -35%). No "behind" anywhere.
- **Read it with care:** the living world's "not behind" rests wholly on health spared; the rule does not weigh one
  against the other. The changing world was clearly behind at finding on the seventh run's seeds and level on these.
  All of it is a model; nothing is measured with real players; the selection aids were on.
- **Since the run, on the branch (not what the run measured; none of it breeds, varies or is measured):** fixes from
  a helper session's sandbox run and a second reader (periodic save writes the trials; held animals are asked about;
  a tether asks again; the likeness's whole body is kept off plates; a swap asks about a higher place; an unreadable
  player folder is not a new player), and from the first server run of round 7's eleven new abilities.
- **Round 7's new abilities on a server** (helper's machine, Purpur 26.2, jar of `6105053`; kit checks N7-1 to
  N7-12): 23 of 25 passed. Guide never steered a shot (a loosed shot was answered before it was in the world) and
  strew showed nothing on grass (the game's list of dirt is short there). Both fixed in `bbd277c` and **run again on
  the kit's own server: both pass** (the guide check's script also had to be corrected: it never turned the player).
- **Beside Vulcan 2.9.7.26 (jar of `6105053`, a helper's test server):** complaints raised right after the vault
  spear's throw were taken back and the player was not pulled back; the same movement without an ability, or six
  seconds later, was complained about and pulled back. One move and one kind of movement tried, with a protocol client.
- **Beside other plugins on a sandbox:** GriefDefender's hook refuses build, use and harm in another's claim and
  **allows tending there, which is GriefDefender's own default** (checked without the plugin); GriefDefender 3.1.10 throws in its own listeners on a 26.3 server; the seat of GSit and
  the mark of AuraSkills are undone (`docs/protection.md`).
- **Checks:** quick tier on `bbd277c`: 1,219 tests, no failures, 5 skipped. The server kit's own runs were last made
  on `1519d46` (175 of 175 on files; guards 36 of 36 and 38 of 38); not repeated on this state here.
- **Unexplained:** one "Storage is refusing writes" in the helper's first run, not seen in six later ones; the
  refusal now names its cause.

## 2026-12-26 (night): the seventh registered run is made; rows 1 to 7 hold in all three worlds; finding is behind the kit in two

- **Not released, no tag.** Round 7 is on `main` since #452 (`320ee01`, 2026-12-26). The run measured `61c4e8a`.
- **Result** (seeds 1001 to 1012, 24,000 turns, three worlds with deeds, all controls; the long run 72,000 turns on
  seeds 1001 to 1006, made on the owner's machine by a helper session;
  `docs/data/open-ended-evolution/registered-2026-12-26-seventh/`): rows 1 to 5, row 6 ("what is done unasked is
  selected for") and row 7 ("new kinds of ability keep coming", by the long run) **passed in all three worlds, with
  the aids and without**. New working shapes of ability did not slow down over 72,000 turns. Players lose a third less
  health than with random parents and with the kit.
- **Against the hand-made kit by trips led, with the aids, which is what decides: behind in the changing world
  (-1.21 ± 0.33) and the living world (-0.64 ± 0.18), ahead in the steady world (+1.88 ± 0.55).** By the rule fixed
  beforehand the owner's two conditions for an alpha are not both met.
- **Why** (development seeds, not registered; `docs/open-ended-evolution.md`, "Why finding fell behind the kit"): the
  nine verbs added this round. An item holds two or three abilities; with verbs that deal with attackers, lines spend
  abilities on their holder's safety and not on finding. Without the nine verbs the plugin is level with the kit and
  its players lose as much health as the kit's. Four candidate changes were tried on development seeds; none brings
  finding back without giving something else up, and none is in the code.
- **Open for the owner:** whether the comparison with the kit should count what items spare their holders as well as
  what they find, or stay with finding alone. Nothing is changed until they decide.
- **In this round, built and tested:** the trial rule for what is done unasked (`ecology/Fortunes`); the gate before
  every act on the world, with hooks for WorldGuard, GriefPrevention and GriefDefender (`protection/`); announced
  movement and the anticheat bridge; storage on writer threads; pictures of what players see from the kit; nine verbs
  with starting abilities, Returned Fire, Ground Slam; a build question no longer leaves AuraSkills' placed-block mark.
- **Checks:** quick tier on the final state: 1,213 tests, no failures, 5 skipped. Server kit with two players, trials off: files,
  SQLite and MySQL each 175 of 175 and 8 of 8 after the restart, storage runs passed on all three; beside WorldGuard
  36 of 36, beside GriefPrevention 38 of 38. E5 and D23, round 6's open findings, pass.
- **Not shown:** the anticheat bridge beside a real Vulcan (it failed to bind on a sandbox at `61c4e8a`, fixed in
  `7b4dc27`, not seen since); the GriefDefender hook beside GriefDefender; the eleven new abilities on a server (a
  helper session is writing those checks); anything about real players. Wall Kick is not built.

## 2026-12-25 (night): the sixth registered run is made; all five conditions hold in all three worlds with deeds; not behind the kit

- **Not released, no tag.** Round 6 is on `main` since #451 (`5da2e13`, 2026-12-25). The run measured `a142901`.
- **Result** (seeds 801 to 812, 24,000 turns, three worlds with deeds, all controls;
  `docs/data/open-ended-evolution/registered-2026-12-25-sixth/`): rows 1 to 4 and the new row 5 ("plenty of different
  things done") **passed in all three worlds, with the selection aids and without**. Against the hand-made kit by
  trips led, with the aids, which is what decides: not behind in the changing world (+0.12 ± 0.42) and the living
  world (-0.10 ± 0.14), ahead in the steady world (+3.13 ± 0.65). Without the aids, reported only: not behind, **behind
  in the living world (-0.32 ± 0.10)**, ahead.
- **Not shown by it:** anything beyond 24,000 turns (a quarter of the earlier runs); that players like what abilities
  do (the test world values only finding); that what abilities do unasked is selected for (it is not; it varies by
  mutation and rides along); growth, which is no longer judged and would have failed again.
- **Whether this is an alpha is the owner's decision.** Their two conditions of 2026-12-23 and 2026-12-24, variety in
  place of growth and not behind the kit, are met by the rule fixed before the run.
- **Checks on the final state `8440790`:** quick tier 1,088 tests, no failures, 5 skipped. Server kit with two
  players: SQLite 164 of 165 and 8 of 8 after the restart (E5, the open finding); MySQL 163 of 165 and 8 of 8 (E5, and
  **D23 once**: a called cow stopped a block short; its scenario alone then passed twice on MySQL, cause not known,
  recorded in the kit's README); beside LuckPerms, PlaceholderAPI and AuraSkills 8 of 8 and 8 of 8. YAML ran on
  `a142901`: 163 of 165 and 8 of 8. Slow tier on `fa0b50e`: 56 tests, no failures, 8 skipped.

## 2026-12-25 (later): what counts as of use is narrowed; a measure of variety in what abilities do; one look for what players read; the sixth registered run is fixed in writing

- **Not released, no tag, nothing merged since #450.** On `claude/phase-8-3-release-readiness-snXk4`.
- **What counts (Claude's decision, the owner's to overturn; ledger).** What an ability does counts at once only when
  its holder asked for it by a click or by a jump pressed in the air. Anything else counts when the holder goes on
  with what it concerned; a shot of theirs that strikes a creature now counts as going on with it. Measured in the
  new test worlds with deeds, any credit for what items do by themselves brought finding to about a third of the
  hand-made kit's level; with this rule it is level with the kit. **The cost:** 28 of the 54 base abilities, and every
  evolved act that names nothing its holder then deals with, are no longer selected for; they vary by mutation and
  ride along.
- **Row 5 in worlds with deeds** is "Plenty of different things done" in place of growth, as the owner decided on
  2026-12-24; growth is printed and not judged. Definition and thresholds: `docs/open-ended-evolution.md`, "A measure
  of variety in what abilities do".
- **Development seeds 221 to 223, 24,000 turns, all controls** (`docs/data/open-ended-evolution/development-2026-12-25-deeds/`):
  rows 1 to 5 passed with the aids and without in the changing and the steady world with deeds. In the living world
  with deeds row 3 (new niches) **failed with the aids** and passed without. Against the kit by trips led: ahead in
  the steady world both ways; ahead with the aids and **behind without them** in the changing world; not behind in
  the living world. Three seeds; nothing was tuned on these.
- **The sixth registered run is fixed in writing** ("The sixth registered run: fixed before it starts"): three worlds
  with deeds, seeds 801 to 812, 24,000 turns, a quarter of the earlier length. **Not made yet at this entry; see above.** The
  test world gives what an ability does no value to players, so no run in it can show that players like the acts.
- **The look (Claude's design; all of it the owner's to change; `docs/look.md`).** One palette (`text/Look`). Four
  rarities, the game's own (Common, Uncommon, Rare, Epic), by how much an item tells or does compared with the last
  256 items made on the server; a label only, nothing reads it. The name has the rarity's colour; the first line of
  the item's text says rarity and what the item is; the second names its three strongest traits in words; abilities
  are listed in gold. A name a player gave on an anvil is kept. Awakening and convergence play a chime with sparks.
  New placeholders `%obtuseloot_<slot>_rarity%` and `_traits%`. Nothing to download.
- **Checks.** Quick tier: 1,088 tests, no failures, 5 skipped. Server kit on YAML with two players, the whole of it:
  163 of 165 and 8 of 8 after the restart. The two: E5, the open finding from before; and the new look check L1,
  which read the game's rarity wrongly (a script mistake, noted in the kit's README) and passed when its scenario was
  run again, 4 of 4 and 8 of 8. The checks rewritten for the counting rule (F1, F13) passed in their first run.
  SQLite, MySQL and the run beside the three other plugins were not repeated on this state.

## 2026-12-25: closer integration with PlaceholderAPI, LuckPerms and AuraSkills, seen beside all three

- **Not released, no tag, nothing merged since #450.** On `claude/phase-8-3-release-readiness-snXk4`.
- **What the three are given now.** PlaceholderAPI: `%obtuseloot_<slot>_ready%`, `_recovery`, `_charges`, `_awakened`
  and `_converged` for each of the six slots, beside the earlier ones. LuckPerms: the contexts `obtuseloot:equipped`,
  `obtuseloot:awakened` and `obtuseloot:converged`, true or false for each player, told to LuckPerms when they change.
  AuraSkills: every line the plugin puts above the hotbar goes through `StateLine`, which hands it to AuraSkills when
  that is installed, so that AuraSkills' own health and mana line does not overwrite it at once. All three stay
  optional (`softdepend`); without them the plugin behaves as before.
- **Checks.** Quick tier on this state: 1,083 tests, no failures, 5 skipped. On a server beside LuckPerms 5.5.95,
  PlaceholderAPI 2.12.3 and AuraSkills 2.4.2 (YAML, the companion scenarios alone): 8 of 8 and 8 of 8 after the
  restart; the new checks are X6 to X8 in `server-tests/release-readiness/README.md`. AuraSkills held its line back
  for 3.2 seconds after ours. The whole kit beside the three was not rerun on this state, and neither were SQLite and
  MySQL beside them.
- **Script mistakes corrected, listed in the kit's README:** twice in X7 (it counted AuraSkills' own line against
  ours, then read too late). The first run found LuckPerms and AuraSkills disabled because they fetch libraries when
  first started and the kit's server has no network; that is the kit's doing, not the plugin's.
- **Left to the owner:** mana costs and skill experience through AuraSkills (see the ledger).

## 2026-12-24 (late night): round 6 on the branch: evolved abilities do things; seen on a real server; no registered run yet

- **Not released, no tag, nothing merged since #450.** Round 6 is on `claude/phase-8-3-release-readiness-snXk4`.
  `main` is `0caa5c2`.
- **Owner's direction (2026-12-24), in the ledger:** abilities far beyond finding and telling (the bow whose arrow
  hangs while the shooter looks from there, the vaulting spear, armor that makes its wearer one or three blocks tall),
  effects that last a moment, a while or as long as worn, charges that come back by waiting or by a deed, effects for
  show alone, everything assembled by evolution from parts, one look for everything players see with nothing to
  download, the line above the hotbar for changes of state only, close integration with PlaceholderAPI, LuckPerms and
  AuraSkills, and sub-agents used sparingly.
- **Built (Claude's design; `docs/open-ended-evolution.md`, "The plan, and what is built"; engine map 3b):** an evolved
  ability is an occasion (twenty-one), a pace (shared recovery, or one to five charges that come back by the clock, by
  time in play or by a deed), conditions, and parts that tell or do. Ten plain verbs with dials: push, toss, put, swap,
  hold, view, size, give, show, sound. Words for particles, sounds and status effects come from the game's registries.
  Eighteen starting abilities in that grammar, the owner's four examples first; with the 54 base abilities a new item
  can start with 72 things. Any line can come by any verb. What a travelling sense tells stands in a short bar at the
  top of the screen; the line above the hotbar only shows a charge count when it changes.
- **Each use is filed under what was done** (`ActionTarget.of`): a jump competes with jumps, a blow on a cow with
  what else is of use on cows. Before, every new occasion would have fallen under "moving about". Base abilities are
  filed the same way.
- **Found on a real server and fixed:** an act that says nothing (every verb) never happened when it was on the
  holder, and left the thing's bare name as its report otherwise; a line that lost its only act could never act again.
- **Seen working on Purpur 26.2 with two test players.** Every check of the kit on YAML: 160 of 161 before the
  restart, 8 of 8 after, no unexpected log lines; the one failure is E5, the open finding from before this round. All
  twelve new checks (F1 to F12) passed there. The scripts for the new checks were corrected after each of their first
  three runs; every correction is listed with its reason in `server-tests/release-readiness/README.md`. The vault throws the striker up and over (a spear's jab
  arrives as an ordinary blow), both armors change the wearer's size with steps in between and give way under a low
  ceiling, the bow's arrow hangs for ten seconds while the shooter looks from it and falls afterwards, sneaking or a
  blow on the likeness ends the view, charges are spent and come back by the clock and by a kill, shows reach only
  those who can see the wearer, a creature is held, shrunk and swapped with, night vision is kept only at night, and
  the small wearer is small again after a restart. Of sixty offspring of the vault spear 37 kept it unchanged, 15 had
  another push, and 53 still did something.
- **Decisions Claude took, open to the owner:** the cost of a charge follows from what the ability does and is no
  dial of its own; an ability with charges neither waits for nor delays the item's others; another player is never
  held still, and is changed in size only by a blow the server let land; the view makes the viewer a spectator for its
  length (other plugins see the change of mode); verb costs and what deeds pay are set by hand (`config.yml` says
  how to change them); what is kept while worn earns nothing.
- **Not done:** the test world brings about five occasions and leaves the verbs out, so there is **no registered run
  for this round** and the fifth run's findings are about the state before it. A measure of variety is to be fixed
  in writing before that run (it replaces the growth row, owner 2026-12-24). The consistent look and the integrations are not
  begun. Quick tier: 1,077 tests, 0 failures, 5 skipped.
- **After the full run:** a bow had no occasion for the commonest thing a bow does, so a shot that strikes a creature
  became the twenty-first occasion (`ON_PROJECTILE_HIT`), and charges of abilities an item no longer has are dropped
  when its abilities are read. Its server check failed on the first run and rightly (the shooter was taken for the
  target), was fixed, and the new checks alone then passed on YAML, SQLite and MySQL: 32 of 32 and 8 of 8 on each.
  The full kit was not run again on this last state.

## 2026-12-24 (night): the owner decides for the one line; the server kit on SQLite and MySQL; the periodic save writes together

- **Not released, no tag.** Rounds four and five are merged: pull request #450, merge commit `0caa5c2` on `main`, after
  its own build passed (owner's standing permission for merges). The branch
  `claude/phase-8-3-release-readiness-snXk4` starts again from there.
- **Owner decision (2026-12-24): the one line of 80 characters above the hotbar, shared by the worn items that speak
  at the same moment.** Asked in full, answered "80 cahracters"; Claude read that as yes to the limit with the shared
  line and said so. In the ledger. So the fifth registered run counts for a state the owner has decided on, except for
  new searches at full reach, which is still not ruled on.
- **Owner on growth (2026-12-24): "Growth is desired, but too big would get unwieldy. we want to make sure we've got
  plenty of different abilities. is everything curently doing this scavenger hunt thing?"** Read by Claude, and told to
  the owner, as: growth means more different abilities, size kept manageable. In the ledger. Row 5 (ever more working
  parts) is reported as before and no longer stands in the way by itself; a measure of variety in what abilities do is
  to take its place, fixed in writing before the next registered run. No tag follows from anything here.
- **The answer to the owner's question, with what it rests on:** what evolution makes new is all one kind, a sense that
  finds the nearest thing and tells where it is. On development seed 221 (48,000 turns, with the aids) every trip an
  item led in the last third was of that shape in all three worlds; 64 to 95 in a hundred had two working parts, and
  the rest added a condition or a mark. Of the 54 base abilities one is the sense, 6 tell and 46 act; the 46 are
  inherited as they are. A sense can take on what a base ability does for 7 of them (Shepherd's Call, Soothing Hand and
  Mender's Touch on the creature clicked; Kindle, Nurture and Stoke on a block found; Night Eyes on the holder), and
  did so in none of the fifth run's trips. The test world counts trips led and has something to act on for two of the
  acting abilities, so everything measured so far is about the finding side. **Next: variety in what evolved abilities
  do (round 6).**
- **Server kit on SQLite and MySQL at `87d8346`:** 128 of 130 each, 7 of 7 after the restart. Beside E5, SQLite failed
  D36 once (the cow had strolled 9.54 of the 9.6 blocks the preparation wants; the ability worked) and MySQL failed E8
  once (no credit yet when asked after the walk back to the remembered place). Neither failed again in nine further
  full runs. No expectation was changed.
- **E8 is explained and shown:** the plugin's five-minute save fell into the walk and held the main thread. A save by
  itself loses no credit; with the server held 4.5 seconds on purpose E8 fails 3 of 3 the same way and the credit is
  there 1.5 seconds later. The check is right; what it found is the pause.
- **The pause, measured** (new `save-cost` in the kit, `AUTOSAVE=3600`; one save of everything an eleven-minute kit run
  changed, about 1,700 to 2,000 items, far more than play changes): 6.1 s on MySQL, 3.6 s on SQLite, 2.0 s on YAML, all
  on the main thread; the same save with nothing changed 6 to 9 ms. Every changed item and lineage was a transaction
  of its own.
- **Changed in the plugin:** a periodic save gives a database all changed items as one transaction and all changed
  lineages as another, with the old one-by-one way as the fallback (`engine-map.md`, "The periodic save writes
  together"). The same save then: 2.6 s on MySQL, 1.3 s on SQLite; YAML is not changed (2.5 s in its second run, which
  shows how much one run differs from the next). Timed outside the server on the same 1,729 items: 1,870 ms to 830 ms
  on SQLite, 2,360 ms to 1,490 ms on MySQL, of which about 700 ms each is turning the items into text.
- **An independent review of that change** (two reviewers, read-only) found one real gap and two smaller points, all
  corrected before the commit: a transaction ended by a Java `Error` was rolled back but its items still counted as
  written; a test whose name said more than it tested; and a store of files was tried "together" first, which on a
  failed write would have written files twice. Files are now never tried together.
- **Final state, the save every five minutes as shipped:** 130 of 131 on MySQL, SQLite and YAML (the one failure is
  E5), 7 of 7 after the restart. Quick tier 1,061 run, none failed, 5 skipped; slow tier 56 run, none failed, 8 skipped.
- **Not done, later work:** the save is still on the main thread, and what it costs in ordinary play (a few changed
  items for each player) is not measured; D36's preparation has a margin of a few hundredths of a block.

## 2026-12-24 (evening): the fifth registered run is made; four conditions hold; ahead of the kit in all three worlds; no growth

- **Not released, no tag, nothing of this round merged.** Branch `claude/phase-8-3-release-readiness-snXk4` on top of
  `ea24c58`.
- **The run** (96,000 turns, seeds 701 to 712, three worlds, plugin and model of `87d8346`, fixed in writing before it
  started, made once): table and limits in `docs/open-ended-evolution.md`, "The fifth registered run"; numbers in
  `docs/data/open-ended-evolution/registered-2026-12-24-fifth/`.
- **Rows 1 to 4 pass in all three worlds, with and without the aids,** for the third registered run in a row. The
  owner's four conditions hold in the model.
- **Row 5 (growth) fails in all six cases.** Say for every world: it keeps adapting and does not keep growing. The arm
  that may not grow past its first third leads about as often as the plugin everywhere (changing 9.27 against 8.99,
  steady 13.45 against 13.66, living 2.38 against 2.40).
- **Against the hand-made kit** (rule fixed before the fourth run; with the aids): **ahead in all three worlds, in every
  seed.** Changing +1.77 ± 0.17 of the kit's 7.22, steady +3.24 ± 0.34 of 10.42, living +0.61 ± 0.11 of 1.79. Without
  the aids also ahead in all three (+1.82 ± 0.23, +3.16 ± 0.15, +0.53 ± 0.12; the living world in 11 of 12 seeds).
- **So of the owner's two requirements for an alpha (2026-12-23):** not behind the kit is met in all three worlds in a
  registered run; growth is met in none. No alpha follows from this by itself, and a tag needs the owner's approval in
  any case.
- **What the result rests on, and the owner has ruled on none of it:** (1) the one line of 80 characters above the
  hotbar, shared by the worn items that speak at the same moment; (2) new searches start at a sense's full reach, ten
  blocks. Full reach is set by hand, as the kit's is; the gap of the fourth run was closed by that and not by selection
  finding reach, and in effect reach no longer varies. If the owner says no to either, this run does not count for what
  ships and that state needs a run of its own on unused seeds.
- **Open for the owner:** the line; what growth is to mean; and whether the full reach stays. Claude's view on growth,
  not measured and for the owner to judge: under one shared line there is little larger left to grow into that a holder
  could be told, so row 5 cannot tell "stopped growing" from "grew early to what one line holds" and is unlikely to
  pass with the aids. With the aids it has failed on every state that has the line. Without them it passed twice on the
  development seeds, barely, in the changing world, before the full reach.
- **Limits:** a model and not a server; selection aids on; the kit is one kit of six forms written by Claude, so being
  ahead of it does not show that nobody could write a better one. On a server E5 stays open, the cost of a chunk
  crossing in ordinary play is not measured, and the server kit ran on YAML only on this state (SQLite and MySQL
  since: see the entry above).
- Tests on this state (`87d8346`, nothing in the code changed since): quick tier 1,054 run, none failed, 5 skipped;
  slow tier 56 run, none failed, 8 skipped; server kit on YAML 129 of 130 with two players and 7 of 7 after the
  restart, the one failure being E5.
- Seeds used up: 101 to 106, 221 to 226 (development), 301 to 306, 501 to 512, 601 to 612, 701 to 712.

## 2026-12-24 (later): the fourth registered run is made; four conditions hold; behind the kit in one world of three; no growth (superseded above)

- **Not released, no tag, nothing of this round merged.** Branch `claude/phase-8-3-release-readiness-snXk4` on top of
  `ea24c58`.
- **The run** (96,000 turns, seeds 601 to 612, three worlds, plugin and model of `172a6af`, fixed in writing before it
  started): tables and caveats in `docs/open-ended-evolution.md`, "The fourth registered run"; numbers in
  `docs/data/open-ended-evolution/registered-2026-12-24/`.
- **Rows 1 to 4 pass in all three worlds, with and without the aids.** The owner's four conditions hold in the model.
- **Row 5 (growth) fails in all six cases.** Say for every world: it keeps adapting and does not keep growing.
- **Against the hand-made kit** (rule fixed before the run; with the aids): ahead in the changing world, only just
  (+0.39 ± 0.19); ahead in the steady world (+1.87 ± 0.24); **behind in the living world** (-0.28 ± 0.09 of 1.81, about
  a sixth). So of the owner's two requirements for an alpha (2026-12-23) neither is met in full: not behind the kit holds
  in two worlds of three, growth in none.
- **The state measured is the proposed one:** one line of 80 characters above the hotbar, shared by the worn items that
  speak at the same moment. The owner has not decided on it. If the answer is no, this run does not count for what ships.
- **Open for the owner:** the line; and what growth is to mean. Claude's view, for the owner to judge: row 5 asks for
  more size than a readable line can pay for, so it cannot pass on this design however well evolution works. (Worded
  too strongly: row 5 had passed twice without the aids on the development seeds. See the entry above.)
- **Found since (same day, development seeds only, nothing registered):** the kit's lead in the living world was its
  reach; selection did not lengthen reach, and most credit there (86 in 100 in the run looked at) is for things a holder
  uses in passing. Four changes to how credit is counted were tried and taken out: none led players more often in every
  world. **Adopted on the branch: a new search starts at a sense's full reach, ten blocks.** In effect reach is now set
  by hand: it hardly varies afterwards. Plugin alone on the development seeds: living 1.45 to 2.39, changing 7.37 to
  8.57, steady 11.46 to 13.45. **With all controls on the development seeds** (`a738f85`): rows 1 to 4 pass in all six
  cases, row 5 fails in all six; plugin less kit +1.69 ± 0.32 changing, +3.25 ± 0.27 steady, +0.31 ± 0.12 living (kit
  6.88, 10.20, 2.08). The living figure is the size of what another draw of the same kit gives (the kit moved by 0.28
  between commits), so it shows "no longer behind", not a lead; at 96,000 turns it is +0.41 ± 0.10. The frozen arm leads
  as often as the plugin, and in the changing world with the aids more often (0.44 ± 0.16). On the final state: quick
  tier 1,054 run, none failed, 5 skipped; slow tier 56 run, none failed, 8 skipped; server kit on YAML 129 of 130 with
  two players and 7 of 7 after the restart, the one failure being the known open E5. An independent review of the change and of every figure
  written about it found two wrong figures and several overstatements, corrected in the same commit, and that the
  server kit's figure for the cost of a chunk crossing never timed a search. **That figure (0.47 ms) is withdrawn.**
  Timed properly, the worst crossing that can be built took 9.5 ms in the median and 17 ms at most at ten blocks; the
  search was then made cheaper (a reading goes through the blocks of its kind only, a block's state is read once a
  tick) and the same crossing takes 6.5 ms and 10.8 ms at most. Cost in ordinary play is not measured. See
  `server-tests/release-readiness/README.md`, "What a search costs".
  Not yet done on this state: a registered run (needs unused seeds, 701 to 712). See `docs/open-ended-evolution.md`,
  "Why evolution stayed behind the kit in the living world" and what follows it.
- Seeds used up: 101 to 106, 221 to 226 (development), 301 to 306, 501 to 512, 601 to 612.

## 2026-12-24: fourth round on the branch; level with the kit with the aids; growth still fails (superseded above)

- **Not released, no tag, nothing of this round merged.** Branch `claude/phase-8-3-release-readiness-snXk4` on top of
  `ea24c58`. The owner's decision stands: growth (row 5) and the gap to the kit before any alpha.
- **What the round changed** (`docs/open-ended-evolution.md`, "Fourth round"): a change to a sense is first of all a whole
  reading that comes, goes or is replaced; a new reading is as often a copy of one the sense has, turned to another thing,
  as it is drawn from nothing; a birth brings one change on average for the whole item. A first version drew one change
  for each sense and left hardly any child a copy, so that lines of descent all but vanished; found by the experiment and
  corrected (`da0fb9f`).
- **Measured on the development seeds 221 to 226, 48,000 turns, all eight arms, on `605992c` with the one line** (no
  registered result): rows 1 to 4 pass in all six cases. With the aids, as the plugin runs, it is level with the hand-made
  kit in all three worlds within the error (plugin less kit -0.15 ± 0.28, +0.60 ± 0.38, -0.16 ± 0.16 trips per 1,000
  turns in the changing, steady and living world). Without the aids it is still behind in the living world (-0.66 ± 0.18 of
  2.97). **Row 5 fails in five of six cases.** The arm that may not grow leads as often and "still grows" by the row's own
  measure: under one line there is nothing larger to grow into, so the row cannot tell early growth from none.
- **Open for the owner:** (1) the one line of 80 characters above the hotbar (`947859f`, proposed, on the branch). Without
  it a server credits an item for things that ran off the screen. One change for each sense was measured and helps only
  without the line; it is not in the code. (2) What growth is to mean when a screen bounds what can be told: row 5 stands
  as registered and fails; changing it is the owner's decision, not Claude's.
- **Found and changed after that (on the branch, part of the same proposal):** several worn items that answered one
  event each sent a line above the hotbar in the same tick, and a player saw only the last; all were charged and credited.
  Shown on a server (check E11 against `605992c`). Now they share the one line, and what finds no room stays silent and
  ready. In the model everybody leads a quarter to a half less often again, the kit as well; the plugin is then ahead of
  the kit in the changing and the steady world and a fifth behind it in the living one with the aids (about twice the
  error). With all controls on the same seeds: rows 1 to 4 pass in all six cases, row 5 fails in five; in the steady
  world the arm that may not grow leads more often than the plugin, by twice the error.
- **The fourth registered run is fixed and started on this proposed state** (`172a6af`; seeds 601 to 612, 96,000 turns,
  the same five rows, and a rule for "not behind the kit" written down before it). If the owner decides against the line
  it does not count for what ships. Result: `docs/open-ended-evolution.md`, when it is in.
- **Tests on `605992c`:** quick tier 1,050, slow tier 56, no failures. Server kit on YAML: 126 of 127 play checks and 7 of
  7 after the restart; the one failure is the open finding E5. SQLite and MySQL were not run on this state, and the
  server's time per tick was not measured.
- **Next:** the result of the registered run, and the owner's word on the line and on what growth is to mean. Then the
  pull request and the merge. Seeds used up: 101 to 106, 221 to 226 (development), 301 to 306, 501 to 512, 601 to 612.

## 2026-12-23 (night): fourth round; the cause of the gap to the kit found (superseded above)

- **Not released, no tag.** The owner decided after the registered run: growth (row 5) and the gap to the hand-made kit are
  both to be worked on before any alpha (`decisions.md`). The entry below is superseded in its "Next".
- **Cause found: how a sense varied at a birth.** Every part had the same small chance to change. Most changes were small
  edits that broke a reading, and a longer sense lost readings faster than it gained them. Credit by coincidence, which
  looked like the cause first, was not it. Trials, numbers and what was left out: `docs/open-ended-evolution.md`, "Fourth
  round".
- **Changed on the branch (commit 1, not merged):** a change to a sense is first of all a whole reading that comes, goes or
  is replaced; a birth brings one change on average for the whole item, as before; the server reads the blocks around a spot once per tick for
  everything that asks; an item tells a long sense in short and `/ol info` lists it in full. On development seed 221
  (one run each, a counting tool, not the experiment) the plugin then led players 14.4, 28.6 and 7.1 times per 1,000
  player turns in the changing, steady and living world; the kit 14.8, 23.0 and about 4.4; the plugin before 8.8, 17.4, 2.0.
- **Proposed on the branch (commit 2, not merged, the owner decides):** above the hotbar one firing of a sense tells one
  line of 80 characters. Without it a grown sense tells four and more things at once and the line runs off the screen. It
  is a bound set by hand and trades away some emergence. With it everybody leads a third to a half less often: plugin 9.5,
  15.9 and 3.2, kit 10.3 in the changing world.
- **Not shown yet:** anything on registered seeds. Rows 1 to 5 with the controls on the development seeds were being run
  when this was written; the numbers above are single runs of a tool that is not the experiment. Length now drifts upward
  without selection, so length is no evidence of growth. The shared reading of blocks was tested as code, not timed on a
  server.
- **Tests on the state with both commits (`947859f`):** quick tier 1,049, slow tier 56, no failures. Server kit on YAML:
  126 of 127 play checks and 7 of 7 after the restart; the one failure is the open finding E5, unchanged. SQLite and MySQL
  were not run on this state.
- **Next:** the owner's word on the one line. Then the experiment on the development seeds for the state decided, merge,
  and the fourth registered run on unused seeds (not 101 to 106, 221 to 226, 301 to 306, 501 to 512), same five rows.

## 2026-12-23 (evening): the registered run is made; the owner's four conditions hold in the model, growth goes on in one world of three at most

- **Not released, no tag.** Whether this is enough for an alpha is the owner's decision; it has been put to them.
- **The one registered run** (96,000 turns, seeds 501 to 512, changing, living and steady world; plugin of `f1dc499`,
  model of `4c6f91c`): result, tables and caveats in `docs/open-ended-evolution.md` under "The registered run"; numbers in
  `docs/data/open-ended-evolution/registered-2026-12-23/`.
- **Rows 1 to 4 passed in all three worlds, with and without the selection aids:** diversity lasts, lineages are born and
  die, new niches, survival driven by outcomes. By the rule fixed before the run, the owner's four conditions hold in the
  model.
- **Row 5 (growth goes on), which Claude added, failed in the changing and the living world,** with and without the aids.
  For those worlds say: **it keeps adapting and does not keep growing.** It passed in the steady world with the aids and
  failed there without them. The rule fixed before the run allows "growing without end" for that world; Claude's
  recommendation, made after the result, is not to rest a claim on one pass of 2.6 standard errors among six
  comparisons. The owner decides.
- **Limits to state with any claim:** this is a model, not a server. The selection aids are on in the plugin. A kit of six
  ways made by hand leads up to three times as many trips as what evolution found. Senses that borrow an act were
  hardly taken up (with the aids 24 to 41 of the last 500 births of each of twelve runs per world, in one or two seeds). On a server E5 stays open.
- The run's first piece stopped on a mistake in the test model (it carried out a borrowed act before reading how the sense
  had led there); fixed in `4c6f91c`, plugin unchanged, piece started again. Recorded in the same document.
- PR #447 was a draft that could not be marked ready from the session; closed and replaced by #448, merged as `173c496`.
- **Next:** the owner's decision about the alpha. If more is wanted first: why growth stops (row 5) and why evolution
  stays below the hand-made kit.

## 2026-12-23 (later): 55 working abilities; senses can borrow an act (superseded above for the registered run)

- **Not released, no tag.** The owner's two conditions for an alpha: at least 50 working base abilities (met, see below) and
  open-ended evolution that holds up when measured (**at that time the registered run had not been made; see above**).
- **55 abilities work on a server, 54 by default** (Double Jump is off until switched on): the 10 from before and 45 that act
  on the world (`docs/abilities-that-act.md`). None only adds to armor or damage; `AbilityCatalogTest` fails if one does or
  if fewer than 50 work. Seven are plain additions to another attribute (walking speed and the like); whether the owner's
  rule covers those is the owner's call, and without them 48 remain.
- **A sense can use what a base ability does** (`engine-map.md` 3a, `Sense.Reach`): by itself only on its holder, on a
  creature only when clicked, on a block only on a click and with leave to build. Two independent reviews; what they found
  is fixed. **In trials evolution did not take it up:** no sense used a borrowed act in any run (changing world, 24,000
  turns, seeds 301 to 303), rows 1 to 4 passed with and without the aids and row 5 (growth goes on) failed.
  **Do not cite anything here as open-ended or emergent evolution.**
- **Shepherd's Call was broken by a timer fault:** `DeedServer.later(ticks, …)` ran everything on the next tick. Fixed; it was
  the only user of that delay.
- Quick tier 1,041 tests, slow tier 56 tests, no failures.
- **Purpur 26.2 build 2633, two players:** 126 of 127 checks on YAML, on SQLite and on MySQL, 7 of 7 after the restart on
  each. The failing one is E5, open since before: other artifacts that were of use nearby father part of the offspring.
  After the second review's fixes only the sense, ability and company scenarios were rerun, on YAML: 46 of 46. Three checks
  each failed once in earlier runs and never again, cause unknown (D32, E8, A3): `server-tests/release-readiness/README.md`.
- **Next:** the one registered run (96,000 turns, seeds 501 to 512, three worlds) on the merged commit, then the owner
  decides about the alpha.

## 2026-12-23: growth pays for senses; open-ended evolution not shown; 10 of 50 base abilities (superseded above)

- **Not released, no tag.** The owner requires open-ended evolution that holds up when measured, and at least 50 base abilities
  with hardly any for combat (`decisions.md`). 10 abilities work; the catalog's other 80 entries have no effect.
- Mechanism: `engine-map.md` section 3a. Everything measured, three reviews and the criteria: `docs/open-ended-evolution.md`.
- **The criteria are fixed and the run has not been made** (seeds 501 to 512 stay unused). It waits for the larger catalog.
  Two earlier tables were withdrawn after reviews showed that systems which cannot grow passed them. **Do not cite anything
  here as open-ended or emergent evolution.**
- **Holds in trials (seeds 221 to 226, not a registered result):** items lead players about twice as often as on the morning
  of that day (15.4 against 8.1 trips per 1,000 player turns in the steady world, 7.4 against 3.2 in the changing one), and
  more often than the same plugin with a ceiling on size in 6 of 6 seeds. A hand-made kit still leads more often.
- New that day: marks that items leave for each other (no fading), monster drops become artifacts when picked up, a sense
  tells the way to whatever it finds, only what is told costs recovery, one change per birth.
- Quick tier 832 tests, slow tier 56 tests, no failures.
- **Purpur 26.2 build 2633, YAML, SQLite and MySQL:** 86 of 87 checks with two players on each, 7 of 7 after the restart. The
  failing one, E5, stays open: other artifacts that were of use nearby father part of the offspring.

## 2026-12-22: awakening seen on a real server (0.10.0-alpha, not tagged)

- **Purpur 26.2 build 2633, plugin built from `5084a71` (#445).** New `fights` mode of `server-tests/release-readiness`: four
  players with a sword, a strong axe without armor, a weak sword and a bow fight zombies with attack and bow packets on YAML,
  SQLite and MySQL. The probe never touches an artifact's progress.
- **12 of 12 artifacts awakened and then converged after one boss kill,** each after 5 to 23 fights (2 to 9 minutes of
  fighting without a break). Messages, item text, `/ol info`, material, enchantments and storage key were right, and everything
  was the same after a restart.
- **Which awakening:** Executioner's Oath 7, Stormblade 3 (the fighter with many critical hits), Bulwark Ascendant 2 (the badly
  hurt fighter). Convergence: Reaper Vow 9, Horizon Syndicate 3 (every bow). The simulated fights had given mostly
  Stormblade, so the release note now follows the server.
- The two-player checks (73 of 73, then 5 of 5 after the restart) and the storage checks passed on all three storage types.
- Three faults were in the test kit, not in the plugin: the probe's own time limit ended the first fights early, a
  "player joined" line of the game counted as item text, and the restart check still expected root species of unused lineages,
  which are forgotten on purpose since #445.

## 2026-12-22: awakening and convergence in ordinary play (merged in #445, `5084a71`; not tagged)

- **Until this change no artifact could awaken in ordinary play.** Only a first kill was remembered, and awakening needs
  far more. The "natural awakening" of both native runs is wrong evidence: the probe's `history` request wrote the needed
  memories and reputation by hand. Those runs show only that the transition and its message work.
- **Now** the live listeners record what the simulator already did: a kill chain, three precise hits in a row, a fight of 30
  seconds, three targets at once, surviving while badly hurt (each once per fight), a first boss kill and each death.
  No awakening or convergence requirement and no weight changed. Two old faults also blocked it: every kill cleared the
  kill chain, and hits that other plugins cancelled still counted.
- **Measured through the live listeners** (`EveningOfPlayTest`, five scripted ways to fight, 12 seeds each, 100 fights):
  59 of 60 items awakened, mostly between fight 5 and 40; a boss kill afterwards leads to convergence. Later seen on a
  server, see above.
- **Little variety in these simulated fights, left alone:** four of the five ways to fight always ended in Stormblade, the
  fifth in Executioner's Oath. The server run above shows more. Every hit raises consistency, which favors the precise archetype. Changing that is an owner decision.

## 2026-12-22: release review of the whole plugin (merged in #445, `5084a71`; not tagged)

- 26 reviewers read the whole plugin and reported 175 findings, many of them the same fault seen from several sides. The
  run was stopped early at the owner's request: most findings got no second opinion, and the final gap check did not run.
- All findings marked as release blockers or "fix before release" are fixed. The fixes in live play, storage, telemetry,
  commands, abilities and the dashboard have tests. Many findings marked "later" remain for after the release.
- **Open for the owner:** with the default settings the drift chance reaches zero after about ten hits, because every hit
  raises consistency. A lower bound would be new behavior.

## 2026-12-22: 0.10.0-alpha instead of a beta (merged in #445, `5084a71`; not tagged)

- The owner chose to call the next release an alpha (see `decisions.md`). `pom.xml`, `plugin.yml`, `config.yml`, the README and
  `releases/v0.10.0-alpha/` say so. Nothing was ever published as `0.10.0-beta`; older entries below keep that name.

## 2026-12-22: second native run (PR #444, merged as `bb39495`)

- "yes, do it" (owner) approved merging #443 and one more disposable Purpur 26.2 build 2633 server, EULA included. #443 was
  merged at its tested head as `342805b`. The server had no network but loopback and was deleted afterwards.
- **Passed on YAML, SQLite and MySQL:** 78 of 78 checks each, now with trial vaults (ordinary and ominous), a trial
  spawner, and the texts of items, abilities, player commands, awakening and convergence; also the storage restart checks.
  Not repeated: LuckPerms, PlaceholderAPI, AuraSkills. Not seen on a server: the drift message, since nothing drifted.
- **Two texts fixed:** Material Insight said "light level 0" for every solid block and now reports the light on the clicked
  side; the operator map's action bar named a lineage id and now gives the distance. Findings and expectations:
  `server-tests/release-readiness/README.md`.
- The first build of `342805b` on GitHub stopped before compiling, because Maven Central refused a download (429). The same
  tree had passed as `3ed685c` (770 tests, 12 opt-in skips).
- Local, memory-capped, with the two fixes: quick tier 716 tests (4 opt-in skips), slow tier 56 tests (8 opt-in skips), no
  failures.

## 2026-12-22: what players see, version 0.10.0-beta (PR #443, merged as `342805b`)

- After "Merge it yourself and keep working. Make sure the player facing side of everything looks good" (owner), #442 was
  merged at its tested head and every text a player can read was rendered from the engine and reviewed.
- **Item text.** Story lines were up to 230 characters long, wider than a screen, and quoted engine records ("aegis wing
  harrow rite"). Now: what it is, what it awakened and converged into, one or two whole sentences, and each ability with
  how to use it, all at most 40 characters wide. Hints live in the catalog (`withPlayerHint`); `effectPattern` still feeds
  the similarity index and is unchanged.
- **Chat.** Sentences lost words to a repeated-word filter or stopped halfway at the word limit. Only whole sentences are
  sent now, and awakening, convergence and drift name the item and what it became. The word limits rose so the longer
  second sentences still fit.
- **Names were saved but never read back,** so every load composed them again: one `/ol addname` renamed every artifact on
  the server. Artifacts now keep their name. `repair-state` still rebuilds it.
- **`/ol ecosystem` always showed zeros on a server.** Only the offline simulator feeds the safety metrics, so the safety
  guards never act live either; `config.yml` and the README said they did. Players now see how many artifacts and which
  abilities are in use; administrators also see the metrics, marked as simulator-only.
- `/ol info` says where artifacts come from. Help, tab completion and permission text show players only what they can use.
  "commands and permissions.md" was rewritten from the code, and `CommandGuideTest` keeps it in step.
- **0.10.0-beta** is set in `pom.xml`, `plugin.yml`, `config.yml` and the README, with notes in `releases/v0.10.0-beta/`.
  They correct four claims of the 0.9.50-beta notes, among them trial vault artifacts, which did not exist. No tag.
- **Trial vaults and trial spawners** now give artifacts too (`BlockDispenseLootEvent`), as the owner's March change "add
  item discovery in chests and vaults" (#385) only documented. The owner dropped four name parts; see `decisions.md`.
- Run on a server afterwards; see the entry above.
- Local, memory-capped: quick tier 714 tests (4 opt-in skips), slow tier 56 tests (8 opt-in skips), no failures. The slow
  tier ran before trial vaults, the dropped names and the last changes to `/ol info`, tab completion and the version. The build of `cbd1080` passed.

## 2026-12-22: first native run of the release features (PR #442, merged as `cbd1080`)

- The owner approved one disposable Purpur 26.2 build 2633 server in the cloud workspace, EULA included. It ran without any
  network but loopback and was deleted afterwards. Probe, expectations and findings: `server-tests/release-readiness/`.
- **Storage** passed on YAML, SQLite and MySQL 8.0.46: 40 items, evidence, grown niches, lineages and species are identical
  after a restart, and each start used its own backend.
- **Six faults found and fixed,** each with a unit test. The serious one: every awakening and convergence since
  2026-10-21 was undone a moment later, because the equipment check saved the replaced identity over the new one. A new
  item also took a genetic step on its first use without any transition, against the 2026-10-21 durable-genes decision.
  The others: Witness Imprint missed people you walk up to; found items showed internal ids, and their text could change
  over a restart; awakened and converged items called themselves by another equipment type and showed internal records,
  against the 2026-12-21 convergence decision; `/ol ecosystem map` alone started nothing.
- The ecology studies take their genetic step explicitly, so the extra first step did not touch their results. The world
  simulation did take it: its older numbers are not comparable with new runs.
- **Two players** (protocol clients, with a restart): 60 of 60 checks on each of YAML, SQLite and MySQL. Found and enchanted
  items, Witness Imprint, duplicate copies, hand-over, recovery, the map, permissions, natural and forced awakening
  (natural: with a history written by the probe; see 2026-12-22, awakening in ordinary play).
- **With LuckPerms 5.5.95, PlaceholderAPI 2.12.3 and AuraSkills 2.4.2:** 64 of 64 checks on SQLite, at their default
  settings. Limits are in `docs/plugin-compatibility.md`.
- A melee hit with an artifact costs about 0.6 ms more main-thread time than one with an empty hand; a held-item switch 2.5 ms.
- The complete two-player runs used a jar that differs from the committed code only in a declared parameter type in the
  command classes. Storage on all three, and the command and restart checks on MySQL, were repeated with the final jar.
- Local, memory-capped: quick tier 705 tests (4 opt-in skips), slow tier 56 tests (8 opt-in skips), no failures.
- Not covered: a graphical client, claim and anticheat plugins, AuraSkills XP and mana abilities, long-running ecology.

## 2026-12-21: release readiness, phases 0 to 4 (PR #442, merged as `cbd1080`)

- Work follows an audit of main `b32d05f`, in five phases: blockers, operations, player-facing gaps, engine and
  telemetry correctness, tooling. The owner authorized merging #442 only. No deployment is authorized.
- **Engine and telemetry.** Restarts no longer add saved populations to live ones; archive writes happen off the game
  thread and rotate. Put-away items leave the niche ecology. Lineage ids are unique per seed and evolution choices no
  longer depend on JVM map order. Niches, lineage affinities, lineages and seasons run on the saved game tick and
  survive a restart. This closes the ledger item "game time, persisted ecology".
- **Abilities are chosen once per genome revision** and saved with the item (profile version 6). Before, every look at an
  item could re-roll them. Measured outcomes now act on the next revision's choice, not inside the current one.
- **Tooling.** `analytics/` is untracked; run configurations moved to `simulation/world-simulation-lab/scenarios/`.
  Tests write only to `target/`. Quick and full test tiers (`-Pfull`). The Python synthetic pipeline and the
  propose-and-accept tuning loop are removed. Workflows run the Java engine, nothing is scheduled.
- **Docs.** Everything last written before October 2026 is in `docs/archive/`. Release notes: see the
  2026-12-22 entry above.
- Running the simulation tools in a fresh clone found three more engine faults, all fixed. Awakening and convergence mixed a
  per-JVM hash into an item's new seed, so the same history could give a different item after a restart. Choosing abilities
  repeated the niche counts, support allocation and similarity checks for every candidate and wrote a telemetry record each
  time: 195,116 records and 72 seconds for a run that now takes 2,236 and 7, with the same choices. The world simulation used
  random ids, a randomly ordered player mix and unseeded drift; the same seed now gives the same events in separate JVMs.
- **Storage and hot paths.** Switching held items saved the same item from up to three places, each over a new SQL
  connection. An unchanged item is no longer written again, and one SQL connection is reused (the unused
  `mysql.connectionPool` settings are gone). A switch on a local MySQL took 4.4 ms and now takes 2.2; SQLite 2.2 and 1.7.
  Ability budgets forget entries idle for a minute, when they equal new ones; the YAML player cache is bounded and never
  drops unsaved state. An equipment check reads each slot once. Saves still run on the game thread, and a hit still checks
  equipment twice because another plugin may change the item between the two.
- **Database drivers.** Checked in the official Purpur 26.2 build 2633 jar without running it: the server supplies both
  drivers. `pom.xml` now tests with those versions, and a missing driver stops startup by name.
- Local validation of that code: quick tier 694 tests (4 opt-in skips, about 30 seconds) and slow tier 56 tests (8 opt-in
  skips, under 5 minutes), no failures. `MySqlBackendRoundTripTest` passes against MySQL 8.0.46, ecology and lineage tables
  included. Neither tier changes a tracked file. The world, multi-seed, open-endedness, benchmark and analysis tools were each
  run once at a small size.
- Open tooling work: two Maven modules, one turnover definition, branch cleanup. (The verdict is computed since 2026-12-22.)

## 2026-11-27: observed partitions and interval-measured membership merged

- The 2026-11-26 measured child-membership arms (run 45902238858) were not adoptable
  (R 1/16, X 1/16). Diagnosis: name hash parity left one child unreachable for
  single-subniche parents, so 98.3% of measured births had no eligible child.
- An exploratory sweep (runs 45914103866, 45932780597, 45941048059; seeds 0-15) varied
  one component at a time. Partition repair alone kept R/X near control with about half
  the empty child births; lifetime or since-birth memory suppressed the response; a
  one-interval window gave the most populated births. Results chose a direction only.
- #439 merged (`be03fed`): child niches come from a persistent partition of observed
  subniches; a parent with fewer than two observed subniches does not split.
- The owner approved a revised success rule (see `decisions.md`, 2026-11-27): guardrail
  unchanged, X mandatory at 12/16, R at 12/16 or a pooled rate at least control's,
  populated share of births at least control's.
- Pre-registered run 45959529970 on fresh seeds 16-31: ADOPT. Revised X 12/16 (control
  5/16), R 10/16 via pooled rate (18.31 vs 2.56 populated post-shift births per seed),
  populated share 79.84% vs 13.98%, guardrail held. Post-shift births are concentrated:
  5 of 16 seeds had none. The summarizer's fresh-seed check was corrected before the
  verdict (it compared literal indices with derived seed values); no rule changed.
- #440 merged (`390ae09`): interval-measured membership replaces forced displacement;
  the environment-shift harness is on main. Moving ecology to game time and persisting
  it remain open (decision ledger). No deployment is authorized.

## 2026-11-26: Redstone pre-click fix published; measured child-membership arms started

- The owner asked for pending work to be pushed and merged where possible. The Redstone
  Sympathy pre-click branch was rebased onto `59ddc7b` and published for merge with the
  normal PR suite; its native rerun (22/22) is unchanged.
- The measured child-membership branch is published so its pre-registered arms run on
  GitHub Actions. It is not proposed for merge until those results are read against the
  registered rules and the owner reviews them; its branch-pinned workflow is removed first.

## 2026-11-08: #436 merged; two owner-requested changes await review

- #436 (native utility-ability fixture and recorded results) is merged; main is
  `c926879`. PR CI run 41282452963 and main CI run 41284743422 passed. No
  deployment is authorized.
- Redstone Sympathy (open item in the 10-31 entry): on 2026-11-01 the owner asked
  for the report to describe the block as it was before the click. A local branch
  copies the clicked block state at event time; the native fixture rerun passed
  22/22 with the pre-click lever/repeater/wire state asserted while vanilla still
  changes the block. It is not yet published; the owner reviews the diff and
  result before any push. Comparators remain untested.
- Remaining top-down mechanism: on 2026-11-01 the owner chose to replace forced
  displacement and soft migration with a measured child-membership rule (an item
  joins a child niche only while it measurably does better there than in the
  parent), tested on the environment-shift harness plus the existing health
  checks on GitHub Actions, pre-registered first. A pre-registered implementation
  exists locally with only a one-seed wiring check; it is not published or
  measured. Until it merges, forced displacement and soft migration remain on
  main, and its decision-ledger entry travels with that branch.
- Wild mutation remains held. AuraSkills extra XP is undecided.

## 2026-10-31: #434/#435 merged; utility abilities validated natively

- #434 (ability replay inputs) and #435 (four utility abilities plus the
  unobserved-niche correction) are merged; main is `83d5753`. Main CI run
  41098665124 passed: 645 tests, zero failures/errors, 11 skips. The two entries
  below are historical review snapshots. No deployment is authorized.
- Owner selected native testing of the four abilities on a disposable local Purpur
  26.2 server. Fixture `server-tests/utility-abilities/`; results and limitations are
  in `docs/noncombat-ability-batch.md`. Final run: 22/22 cases, 18 reports, waypoint
  restart passed. An earlier run also passed but its restart stage was run by hand
  after launcher-script failures, and its permission case did not prove the crossing
  was dispatched; the final run added that check.
- Redstone Sympathy read blocks after vanilla's click change. Owner chose (2026-11-01)
  to report the clicked state; the follow-up snapshots the block data at event time and
  passed a registered native rerun (22/22). A lever or repeater is still toggled by the
  click itself; comparators were not tested.
- Wild mutation remains held. Remaining top-down mechanism: forced displacement/soft
  migration. AuraSkills extra XP is undecided.

## 2026-10-30: outcome-evidence correction in the abilities PR

- Owner requested fixing concentration after run 40999403843. Three failing
  witnesses reproduced an invented NAVIGATION role for items without outcomes,
  including niche weights 2.2 (Fleetfoot) versus 0.693 (Redstone Sympathy).
- The correction keeps the classifier's unobserved GENERALIST role and reuses the
  outcome-derived profile in unseen-template qualification. Actual memory and
  measured-role behavior remain; no numeric selection coefficient changes.
- Focused checks: 22 tests, zero failures/errors, one research skip. The complete
  ability-set diagnostic exposes secondary abilities hidden by dominant-tag ties.
- Registered source `c623783`, Actions run 41010363869, crosses baseline/corrected
  source with eligible-neutral/measured selection, plus paired birth measurements
  and the full package. Use that run and PR #435 for terminal validation and review
  state; the versioned numerical report is on `fix/generated-ability-concentration`.
- No merge or deployment is authorized. #434 remains a prerequisite while open.
  Installed skill mirrors have not been refreshed from this unreviewed change.

## 2026-10-29: four implemented utility effects (review work)

- Owner request: implement more abilities. This branch follows open PR #434
  (`3030d74`, replay correction, both study and PR CI passed); it does not merge it.
- Footprint Memory, Weather Omen, Herd Instinct and Redstone Sympathy use the existing
  catalog, measured outcomes and inherited performance models. Default selectable
  implemented templates grow from three to seven; Double Jump stays opt-in.
- Per-item codec format 5 persists waypoints through save/load and trades; giving the
  item away shares its saved return point. New offspring start without waypoints or
  recovery/fitness. No migration, live-server write, new dependency or wild mutation.
- Read `docs/noncombat-ability-batch.md` for proposed defaults, targeted validation,
  the registered two-seed/repeated birth comparison and API-double/native boundaries.
  Focused checks: 115 passed. Study run 40931547378 on `3cee188` passed all eight
  3,000-birth measurements and eight replay/input controls. Expanded samples reached
  17/18 sets versus 2/3, but Fleetfoot + Footprint Memory dominates 88.2%/88.9% and
  pair repetition worsened. This is birth reach, not balance or ecosystem health.
  Study full suite: 637 tests, one outdated fixed-performance assertion failed, zero
  errors, ten skips. The catalog test now checks all six inherited models; 115 focused
  tests pass with unchanged production code. Consult the final PR build for its full
  recheck. Owner review/merge required; installed mirrors have not been refreshed.

## 2026-10-29: ability replay identity inputs

- #433 is merged as `5bba50883710eec1698b38a20b65ef485eb9db56`.
  Its main CI run 40805111384 passed. The older draft-state entry below is history.
- The owner approved diagnosing the ability replay gap and rerunning the comparison.
  Founder lineage IDs used uncontrolled random storage UUIDs; ordinary lineage drift
  seeds on that ID. A package-private storage-key supplier lets tests control this
  input separately. Existing public constructors keep random UUIDs and unchanged
  ability selection, lineage drift, mutation and persistence behavior.
- Focused checks: 22 tests, zero failures/errors/skips. Uncontrolled replay differed
  in 3/400 ability sets; three controlled JVM replays matched every recorded column.
  Read `docs/ability-replay-inputs.md` for the mechanism and causal witness.
- Registered Actions confirmation 40831895982 on `f036274`: all ten measurement
  jobs and all 16 comparison checks passed. Five 3,000-birth arms each reproduce
  independently (30,000 births). Full `clean package`: 615 tests, zero failures/errors,
  10 opt-in skipped across 123 classes. All 12 artifact digests verified. The
  corrected first-seed arms share the same two ability sets row for
  row; the second seed has three sets. Name/affinity counts reproduce #433.
- This corrects the research inputs; historical uncontrolled ability comparisons
  remain uncertified. Live usefulness, ability variety and long-horizon evolution
  remain separate questions. No new merge or deployment authorization; wild
  mutation stays held. Installed skill mirrors have not been refreshed.

## 2026-10-28: item variation implementation and Claude continuation

- #432 is merged as `c7357f7cc159efc05617d5cf57dee0ada362aaed`; its PR CI
  and main run 40636492147 passed (GitHub checked 2026-10-28).
- The owner requested implementing both supporting uniqueness suggestions: inherited
  affinity drift and wider seeded names. See `docs/item-affinity-name-variation.md`.
  Focused Java 25 checks: 36 tests, zero failures/errors/skips. Optimized
  comparison/full-suite run 40792059771 on `f14668c` passed all six jobs: 612
  tests, zero failures/errors, 10 skipped. All five 3,000-birth measurement arms
  passed. Both combined samples have 2,988 distinct names and 3,000 distinct
  affinity vectors. No complete-profile duplicates observed, also true of the
  baseline. Existing name/ability repetition is reported separately.
- Full ability-set neutrality failed: even identical baseline code differs in
  16 of 3,000 rows between runs. Names/genomes/affinities and recorded birth
  inputs reproduce across all 15,000 births. Cause unconfirmed; ability-diversity
  attribution remains open. The summary check stays failing, and the review is
  a draft with this limitation explicit. The temporary workflow is removed.
- Recovered the unpushed v2/shift research documents and summarizers from archived
  research commit `caf9527`. Read `docs/organic-niche-membership-v2.md` and
  `docs/organic-niche-environment-shift.md`. Both corrected observed-membership arms
  failed the registered extinction rules. They were not adopted; displacement and
  migration stay. These are archived research results, separate from this item change.
- No new merge or live-deployment authorization. Wild mutation remains held.

## 2026-10-27 UTC: niche locks and inversion removed (historical pre-merge snapshot)

- Owner ruling: remove the remaining fixed niche-ecology rules while keeping the ecology healthy. Pre-registered 72-window comparison, GitHub Actions run 40449757912 (`docs/organic-niche-membership.md`). The control matched the #431 long relief run byte for byte (32/32 files).
- locks_off: guardrail held, Rules S 15/16, E 15/16, T (late birth and collapse) 13/16. Children born / collapsed 111.2 / 98.6 per seed, final Simpson 0.8643 vs 0.8748, live children rising slowly. Adopted in this PR: niche locks, the continuity sticky lock and inversion multipliers removed.
- observed (children budded from observed subniches): Rules E 4/16 and T 0/16 not shown (freeze). Implementation defect: the artifact-wide dominant subniche was used instead of the dominant subniche within the parent tag. Redo pending (per-parent subniche, with and without recency). Displacement and migration stay until then.
- No merge authorization recorded for this PR yet. Wild mutation remains held.

## 2026-10-26 UTC (afternoon): organic niche splitting (no cooldowns, no caps, parent relief)

- Owner rulings: the split cooldowns must not set the pace, the niche caps go too, and the ecology should be as organic as possible (decision ledger).
- 24-window comparison (GitHub Actions run 40273932781). The control matched the weighted-occupancy arm byte for byte. Splits per seed: control 2.81, no cooldowns 6.19, no caps 20.44, relief 16.25. Without cooldowns the caps set the pace (2,366 cap blocks); without caps only pressure blocks. Relief: Rule P 15/16, S 15/16, E 14/16; 32.5 births and 20.6 collapses per seed; Simpson 0.8753 vs 0.8638.
- 72-window check (run 40348984997): Rule B (no growth between halves) not shown (no caps 10/16, relief 11/16), but both plateau by about window 24, relief near 12 live children and no caps near 15. Relief has higher diversity (0.8748 vs 0.8575) and less churn.
- Adopted relief ("do it and merge"); the unread cap and cooldown constructor parameters are removed. Full suites passed on the arm heads (606 tests, 0 failures). The PR's CI covers the final head. No standing merge permission. Live play and the generator `variantFor` path remain untested.

## 2026-10-26 UTC: niche share at its source (utility-weighted occupancy)

- Pre-registered four-arm comparison on GitHub Actions (run 40269471357): control, signal attribution only, attribution plus count-once, attribution plus utility-weighted occupancy. The control matched the #429 outputs byte for byte. Splits per seed 0.56 / 0.62 / 3.00 / 2.81. Rule S (more than one split) 0, 0, 16 and 15 of 16; Rule E (a collapse) 2, 3, 16 and 11 of 16. Final Simpson 0.8518 / 0.8523 / 0.8516 / 0.8638, guardrail 0/16 everywhere.
- Owner chose weighted (option A). Count-once split on the 60 s global-cooldown clock in every seed; weighted keeps the pressure gate selecting (521 blocks vs 82). The global cooldown is now the main limit on splitting and has not been ruled on.
- Full suite on GitHub for the weighted head: 606 tests, 0 failures, 0 errors, 9 opt-in skipped. Merge authorized ("you merge once it's clean") after PR CI; no standing permission. See `docs/niche-share-at-source.md`.

## 2026-10-26 UTC: why no niche splits a second time (diagnostic)

- Branch `diag/second-split-gate` from main `c207c78`. The registry records the gate that decided each parent's latest evaluation (`lastGate`, read-only), and the niche harness writes it per window to `gates.csv`. No selection rule changes; harness windows and children outputs are byte-identical to #428's both_off arm.
- GitHub Actions run 40260927128: after each first split, cooldowns hold every niche for 9 windows, then every niche fails the pressure gate. Share is members over all memberships, and an artifact joins every niche its recorded signals touch, so memberships per artifact grow from 2.6 to 10.3 of 14 tags and top share falls from 0.131 to 0.096, below the 0.13 gate. Saturation is `clamp(share - 0.14)`, so it shares the cause. See `docs/niche-split-gate-diagnosis.md`.
- The same share feeds competition, support allocation and evolution feedback. Next proposed: a pre-registered comparison of count-once versus utility-weighted share, changed at its source. Not started.
- Full suite on GitHub at `319742d`: 606 tests, 0 failures, 0 errors, 9 opt-in skipped. Merge authorized ("merge") after PR CI; no standing permission.

## 2026-10-25 UTC (late): niche scaffolding ablation; #425 to #427 merged

- **#425, #426, #427 merged** under the scoped "merge it all" authorization: status refresh (`c6cac6c`), holder-specialization sweep (`ca49b37`; 75% own-site holders shown 12/16, 50% not, 1/16), soft-cap removal (`992c547`; capped 1.30% vs removed 0.00% largest relative diversity drop). Their branches were deleted.
- **Niche scaffolding ablation** (branch `refactor/ablate-forced-bifurcation`, from main `992c547`): the tracker, registry and usage tracker share one supplied clock, and child loops, signal snapshots and niche profiles iterate in a fixed order (`Set.copyOf`/`Map.copyOf` order is salted per JVM). Forced bifurcation and one-occupant reconciliation are removed; the sticky lock, grace periods, hysteresis, caps and migration are unchanged.
- Pre-registered three-arm run on GitHub Actions (run 40251774417; 16 seeds, 48 artifacts, 24 windows). Rule F not shown (9/16): in 7 seeds the only split was forced. Rule R not shown (0/16): reconciliation never acted (lineage-support bar never reached), though a unit witness shows it acted when reached. Final Simpson 0.8535 vs 0.8518, no seed past the guardrail. No seed split a second time in any arm; the gate is not identified. Seed 0 replays byte for byte across runners and matches a local run.
- Full suite on GitHub at `64e2c37`: 606 tests, 0 failures, 0 errors, 9 opt-in experiments skipped. Merge authorized ("merge and yes") after the PR's CI passes; no standing permission. Wild mutation remains held.
- Process: runs now go on GitHub Actions. A local 12-JVM run on 2026-10-25 froze the owner's server and lost the unpushed first build of this branch, which was rebuilt from the session record.

## 2026-10-25 UTC: recovery counted once, shared recovery, holder targets (merged)

- **Merged:** #424 merged into main as `397789ce61444c1f1f51a2199cbe85d7e3afe2d5` on 2026-10-25, carrying #423 (`eaafdc0`, marked merged by GitHub). Scoped owner authorization ("retarget and carry both, then merge"); no standing merge permission. CI passed on head `0e4b8df`.
- Branch `feat/shared-recovery-holder-context` from #423 head `eaafdc08817f59e1a7ee62df13f9a9839fa7c12f`; includes the held holder-context work with total per-target fitness. Plasticity is excluded (owner, 2026-10-25). No merge or live-deployment authorization.
- Parent and per-target fitness are total validated utility; recovery no longer divides a use's utility. Abilities on one item share recovery (`Artifact.abilitiesReadyAt`). See `docs/recovery-selection-research.md`.
- Results (16 seeds, 64 items per site, 40 generations): two-ability birth share 0.50 to 0.39 (16/16); per-site holders split crop/stone precision 0.56 / 0.23 (16/16), a shared holder does not (5/16). Founder Simpson 0.57 pooled, 0.60 shared holder, 0.47 per-site.
- The three runs reproduce the research outputs byte for byte without plasticity. Full clean Docker suite: **597 tests**, zero failures/errors, 5 skipped (opt-in `-Dobtuseloot.experiments=true` runs), exit 0, **41:15 min**. Five checks pinned to the recovery divisor were updated; each passed with it and failed without it.

## 2026-10-24 UTC: holder target context (superseded; merged through #424)

- The branch below was never published. Its change merged through #424 with total per-target fitness; the per-attempt numbers below are historical.
- Owner selected holder-activity target context ("go with option 1") after the #423 counterexample. Branch `feat/holder-target-context`, stacked on unmerged #423 head `eaafdc08817f59e1a7ee62df13f9a9839fa7c12f`. No merge or live-deployment authorization.
- Ecology storage version 6 records each sample's holder and exact action-target material. Births weight current local parents by the receiving holder's recent target mix; no holder or no overlap keeps pooled fitness. `MixedAbilityEvolutionTest` is pinned to pooled selection. See `docs/holder-target-context.md`.
- Witness: no-holder pooled weights stay **1.2 / 0.954545**; crop and stone holders receive exactly the crop-only **1.2 / 1.363636** and stone-only **1.2 / 0.545455** weights at the same origin, surviving encode/decode.
- Pooled experiment mode and the pinned mixed test reproduce the #423 archive byte for byte; the other historical report sets are unchanged. Steady stone/sky varied-opportunity Material Insight, measured/neutral: pooled **2.875 / 3.9375** facts, **68.42 / 44.31** ticks; shared holder **3.4375 / 3.9375**, **50.13 / 44.31**; per-site holders **3.9688 / 3.5000**, **43.03 / 52.42**. Each mode's neutral uses its own eligible list. Against the #423 pooled neutral (3.9375 facts, 44.31 ticks), per-site stone/sky is at parity: the deficit closes, it does not reverse (better on both in 2/4 seeds; 4/4 against the per-site neutral). A shared holder, closer to a player who works several targets, does not close it and worsens stone/low. Founder Simpson still drops under measured selection (per-site **0.588379 / 0.608398** vs per-site neutral **0.742676** and #423 neutral **0.713379**). Passives record no pool samples; Double Jump and other non-block actions share the `none` target.
- Focused ecology package: 58 tests passed. Full clean Docker package run 1: 588 tests, 1 error in `PlayerStateStoreFailureTest.yamlMissingFileIsNoRecord` (JUnit temp-dir cleanup, "playerdata" not empty; cause not identified, persistence code unchanged, 5/5 isolated reruns passed). Run 2: **588 tests across 116 classes**, zero failures/errors/skips, exit 0, **39:34 min**. All three experiment modes reproduced across three JVM runs. JAR SHA-256 `cbedcb8b3915be6760a3398528a72f7637748bfb3419c07840e56ce9467bbb29`. `ActionTargetTest` (interact, captured drop state, block event, no event) was added after run 2; see the PR for the final full-suite result. Action-target capture has no native-server run yet.

## 2026-10-23 UTC: independent targets, ceilings and opportunity diagnostic (local publication snapshot)

- Owner approved the next experiment: independently cross crop/stone targets and low/open ceilings, vary loadouts/opportunities and measure performance, recovery, parentage and diversity. Fresh GitHub clone of merged main `20454903671820ff2a407dbb75af1d6c21680a97`, branch `test/independent-ecosystem-conditions`. #421/#422 are merged; their scoped merge authorization does not cover this slice. No live deployment authority.
- Adds a test experiment, a CSV-only postprocessor and documentation. Four study seeds, three input arms, measured/neutral sampling and steady/changing conditions give **48 runs**, **24,576 births**, **1,536 generation/site rows** and **49,152 per-item activity rows**. Targets change at generation 4, ceilings at generation 6. Input streams are separately keyed to study/site/generation/birth slot; assigned loadouts and opportunities align across paired runs as parentage changes. Initial prototype inputs used item seeds and are retained separately.
- Actual inspection recovery is exercised at 20-tick intervals: six low-precision versus three high-precision successes over 12 rounds. API-double inspection and modeled jump/cooldown observations pass through unchanged revision fitness, current-parent selection, inheritance, ordinary mutation, codecs and expiry. Missing ability, no offer, suppression and measured execution are distinct; no artificial fitness for unobserved items, no forced population distribution. Actual procedural profiles, native equipment activation and player opportunities remain outside this model.
- Inspection-only counterexample: crop-only weights are **1.2 / 1.363636**, stone-only **1.2 / 0.545455** for precision 0/1. Pooling both at the same column height returns **1.2 / 0.954545** at both origins. This records loss of target context, not a desired behavior contract.
- All paired pre-change births match. Measured parent choices differ by **262/316/329 of 512** after target change and **295/421/406 of 512** after both changes for both/regular, varied/regular, varied/opportunities. Neutral changes none. The last column includes earlier target history and is not an isolated ceiling treatment.
- Final steady stone/sky varied-opportunity cell: measured versus neutral delivers **2.875 / 3.9375 facts per observed item**, commits **68.4239 / 44.3095 ticks** mean recovery and yields **81 / 99** distinct per-item report keys. Offers (354) and missing-ability counts (108) match. Every seed pair has fewer facts and longer recovery under measured selection; unique reports are lower in three pairs, equal in one. Other cells differ; this does not isolate causes among context aliasing, mixed utility units, repeat penalties and genetic linkage, nor prove every cross-target parent unsuitable.
- Mean last-generation varied-opportunity newborn founder Simpson is **0.547363 / 0.580078** for measured steady/changing, versus neutral **0.713379** in both. No fresh-founder fallback births occur. Raw gene variation, parentage, activity availability and actual output/cost are separate; no overall health, natural extinction or open-endedness claim.
- Initial three-case prototype passed, exit 0, 1:41. Final focused Docker package: **18 tests across four classes**, zero failures/errors/skips, exit 0, **2:05**. All **542 frozen source/resource/pom inputs** match; all other 541 committed inputs and all **575 packaged entry contents** equal merged #422, and its mixed reports reproduce. Complete clean Docker package: **586 tests across 116 classes**, zero failures/errors/skips, exit 0, **37:14 min**. All 575 archive-entry contents match the focused package and merged #422. The five historical report sets, prior mixed experiment and new independent-condition reports reproduce across JVMs. The CSV postprocessor reproduces the same aggregates and verifies paired input alignment; its recorded source hash matches. Java 25 major 69/API 26.2 and exclusion of test classes verified. JAR SHA-256 `c4394381df711a12e414bafb2eba24d78ef06b1dafcad7ae6e43c86ffc0c3985` (1497841 bytes). No new native-server run is needed for unchanged runtime bytes; new scenario observations are modeled, not native telemetry. See `docs/independent-ecosystem-conditions.md`.
- Production source, coefficients, config, formats (item 4/ecology 5), APIs and integrations/normal XP flow remain unchanged. Wild mutation held. Installed mirrors remain at merged main until reviewed canonical changes merge.

## 2026-10-23 UTC: Material Insight inherited depth/recovery (local/native publication snapshot)

- Owner approved the second inherited effect and mixed-generation test. Fresh GitHub clone based on #421 head `88fcad70747159d81996c0b83fc2016df58dd97c`, branch `feat/material-insight-performance`. #421 passed CI at that exact head. The owner then instructed "merge": #421 merged as `418807e45706b44e06eaf6697bb3b005d41dda08`; the current Material Insight follow-up is authorized for merge after validation. No future merge or live-deployment authority. The follow-up can target main without changing its tested source.
- Precision affinity controls the actual applicable fact budget and recovery through the shared catalog model. Defaults are 4 facts/60 game ticks and 0.5 expression spreads (implementation choices): endpoint budgets 2/6 and recovery 30/90. No filler, forced niche, new mutation roll or fitness-coefficient change. Generic executor/model dispatch and ID-keyed item recovery keep catalog add/remove independent of timing and persistence.
- Per-item profile format **4** requires complete recovery state, preserving deadlines across owner/slot/configuration/genome changes and unknown ability IDs. Newborns start with empty recovery/fitness. Game-clock/revision snapshots, denial checks, failed-delivery rollback and zero-recovery reentrancy are covered. Ecology remains format 5; no migration because no real player data exists.
- Initial red model test failed as intended on unchanged #421. Corrected focused package: **60 tests**, zero failures/errors/skips, exit 0, **35.319 seconds**. Final mixed test with producing-revision experience feedback: **1 test**, exit 0, **39.791 seconds**, independent replay exact. 4 pairs x measured/neutral x steady/swap x 8 generations x 2 sites x 16 births = **4,096 births / 256 generation-site rows**. In each selection mode, all 512 pre-swap choices match; 130/512 later measured-parent choices change, neutral changes none. Steady sparse inspection recovery is **39.546875 vs 61.8125 ticks** with 2 delivered facts; units remain separate from modeled jump meters. Fixed cohorts/opportunities and ancestry reduction do not establish ecosystem health.
- Native standalone boot, six click/denial cases, offhand before/after recovery and standalone restart passed. Low/high crop deliver 2/5 facts at 30/90 ticks, plain stone 2 facts at 90 ticks; five raw chat reports delivered, no crop mutation, no measured credit under either denial or OP permission veto. Final corrected-package deadline 329 survives clock 245 -> 246 with optional integrations absent. Native client is controlled protocol 26.1 through official ViaVersion/ViaBackwards 5.12.1; no graphical 26.2 or actual plugin-combination certification.
- Superseded failures retained: unsupported pickaxe test archetype (corrected to existing axe), premature probe compilation, missing client-loaded acknowledgement and reconnect permission attachment ownership. Production protection handling was unchanged to obtain native success. Existing missing-dashboard-data warning remains. Pickaxe archetypes remain a catalog gap.
- Complete clean Docker run: **583 tests across 115 classes**, 582 passed and one obsolete catalog assertion still required Material Insight to be fixed; exit 1, **34:24 min**. Only that test expectation changed afterwards. Its five-case class rerun/package passed, exit 0, **9.512 seconds**. Current case reports cover all 583 cases without failures/errors/skips across those runs. A final single-run GitHub full suite is required before the authorized merge; this is a publication-time snapshot, not a claim that the original local run was green.
- Lifecycle review had separately found same-item identity replacement lost recovery: a regression reproduced 190 -> 0. Same-identity transitions now continue the deadline map and active lease; distinct identities start empty. The earlier partial full run was stopped and archived at exit 143. The corrected package passed **62 tests**, exit 0, **41.386 seconds**, plus **25** real genome/convergence/subscription lifecycle tests, exit 0, **3.382 seconds**; the final corrected catalog class adds five more distinct focused cases (**92 total**).
- All **541 recorded final source/resource/pom inputs** match; 540 match the complete-run snapshot and the sole later change is the catalog test expectation. All **572 production entries** match the native-tested package: 559 unchanged from #421, 13 changed including configuration and switch helpers. No ecology/evolution source change. All five historical generation-report sets reproduce exactly, and the new mixed reports match across independent JVMs. Five fixture files match their recorded hashes; an independent source rebuild matches the native-tested probe class byte for byte (its final source manifest was recorded after compilation). Java 25 major 69/API 26.2 and exclusion of probes/tests/optional APIs verified. JAR SHA-256 `dc3441058cc8bb806b105f655fac7f94778ad14315fe2f52c27939013363f3d7` (1497841 bytes). Read `docs/material-insight-performance.md` and `server-tests/material-insight/README.md`.

- Standalone core, effective permissions, PAPI/LuckPerms support and normal AuraSkills XP coexistence remain requirements; no new optional runtime dependency, XP interception or live write. Wild mutation held. Installed mirrors were not refreshed.

## 2026-10-23 UTC: native habitat validation and capture-frame correction (tested, prepared for review)

- Owner requested the next native Purpur 26.2 Docker validation step. Fresh clone of merged main `ead039dbab44aa7ac6f9858d856f239dd6ef83ea`, branch `test/native-habitat-selection`. #417–#420 are merged and main's checks passed at that head, verified before publication. No authorization to merge this new follow-up or deploy it live.
- The unchanged #420 native counterexample produced equal 0.0784-block low-room outcomes at 30/90-tick recovery, but actual vanilla chest equipment inherited from the neighboring higher-ceiling item. Airborne contexts were 1/2 while the low chest context was 2. Baseline standalone boot/restart passed, preserving the erroneous evidence. Two regression tests failed as intended against unchanged production code.
- Capture now measures the vertical column span between observed lower/upper passability boundaries around an excluded reference cell. Actor elevation and translated altitude no longer change the same cavity's descriptor; ground-block sources reference the space above the block. Missing support/unloaded columns are explicit unknown, without loading the chunk; open sky remains explicit. Data format **5** requires `habitat.column-height-blocks`, rejects old/malformed units and adds no migration. No real player data exists. Source bodies for recording/scoring/selection/pruning remain exact; no genetic transform, parent-weight coefficient, niche quota or mutation change.
- Corrected native standalone boot, **four movement cases**, **three vanilla-loot controls**, a roof change and a standalone restart all passed, with successful process exits and no final failure files. Captured heights are 3/4/sky. Low-only and overlapping low-room births chose a low-room parent; raising the birth column's roof selected the matching neighbor's evidence without rewriting old samples. Parent genes, evidence and all three newborn parent key/seed/revision records survived restart (clock 2912 -> 2952). Native client is controlled protocol 26.1 with official ViaVersion/ViaBackwards 5.12.1; boot/restart plugin inventories contain only core and probe.
- Final equal-response measured weights were 0.03725568 (30 ticks) / 0.01693440 (90 ticks), ratio 2.2; the costlier parent happened to win both low-room draws. No best-parent or distribution threshold is imposed. The first corrected run had valid parentage but an incorrect equal-activation-height fixture assertion; those positions actually left 0.46415936 / 0.0784 headroom. The fixture now checks each response against its own geometry and checks recovery-only ordering only for equal measured responses. Failed/superseded evidence is preserved separately.
- Focused Docker package: **88 tests**, exit 0, **2:44**. Final four-case frame suite passed separately: **90 distinct focused cases across 10 classes** in total. Full clean Docker package: **573 tests across 112 classes**, zero failures/errors/skips, exit 0, **54:17**. All **537** frozen source/resource/pom inputs and three executable fixture inputs match. All **572** production entries match the focused/native-tested build; exactly four classes differ from main, with 568 entries unchanged. All five archived generation-report sets reproduce exactly, and focused/full reports match across JVMs. Java 25 major 69/API 26.2 and exclusion of probes/tests/optional APIs verified. JAR SHA-256: `0ba81417ba6aa00b8e825885617b6401279aad7462c299c4a426a7294901e59c` (1492943 bytes).
- Final startup sampling P95: 5.511 / 3.015 microseconds for roofed columns, 61.369 microseconds for sky; 1000 captures per point after warm-up, while Maven ran concurrently. Raw distributions are recorded, with no production TPS or before/after optimization claim. Sampling a distant unloaded column left it unloaded. Purpur build 2633 matched its published MD5; both adapters matched published GitHub SHA-256 digests. Read `docs/native-habitat-validation.md` and `server-tests/habitat-selection/README.md`.
- Generated tracked reports restored. The descriptor remains one coarse column with its reference cell excluded, not full room geometry, player usefulness, natural niche formation or ecosystem-health certification. Graphical 26.2 and actual AuraSkills/claims/anticheat combinations remain unverified. No optional runtime dependency, ability effect, permission bypass, XP interception, extra wild mutation or live deployment is added. Canonical skill changes are in the review branch; installed mirrors were not refreshed in this task.


## 2026-10-23 UTC: habitat-aware local competition (tested, prepared for review)

- Owner approved the next habitat-aware competition change after the #419 diagnostic baseline. Fresh clone of #419 head `731f4536a0ced77f11556f7f09112360cef01660`, branch `feat/habitat-aware-competition`. Prerequisite #419 remains open with CI passing at that head, verified before publication. No merge authorization.
- Captures overhead-column structure with each producing genome revision and birth location. Current-revision evidence from the nearest supported overhead depth competes inside the unchanged configurable same-world chunk radius/window. Existing measured utility, repeat/failure penalties and ordinary mutation remain; no multiplier, quota, variance floor, rare-habitat bonus or prescribed gene direction. Open sky and unknown are explicit. Context is frozen before effect callbacks/delayed observations. No chunk-load request or native event modification.
- Staff health diagnostics retain the whole local gene/activity census but report the actual conditioned breeding probabilities and supporting item/attempt counts. The descriptor is one coarse column, not exact collision clearance or a complete habitat model. Ecology format is version 4; incomplete/old context fails closed, with no migration because no player data exists. Read `docs/habitat-aware-competition.md`.
- First focused prototype: **84 tests**, exit 0, 2:41. Final focused Docker package: **86 tests across 9 classes**, zero failures/errors/skips, exit 0, **2:45**. All **536** frozen source/resource/pom inputs match. Final full clean Docker package: **569 tests across 111 classes**, zero failures/errors/skips, exit 0, **34:09**. The **572** production entries match the focused build: one new habitat descriptor, 17 existing entries changed, 554 #419 entries unchanged. Java 25 major 69/API 26.2 and exclusion of tests/optional APIs verified. JAR SHA-256: `94e2b0557fe433dd6c6220745e39c6324d3197dfe50e14a240cc53de1f485126` (1492817 bytes).
- Eight-seed modeled overlapping low-ceiling recovery improves **63.683875 to 37.035250 ticks**, with the same 0.0784-block benefit; local utility improves 0.035531 to 0.050155. All eight pairs improve. Separate-control rows reproduce exactly; unconditioned control reproduces all **24,576** archived #419 births. New reports match across focused/full JVMs, and all four prior generation-report sets match the archived control. Measured overlapping founder Simpson falls 0.643555 to 0.496582: no claim of health from ancestry counts or of naturally emerged niches.
- Generated tracked reports restored. No new server run, movement effect, plugin dependency, integration/XP policy or live deployment. Native descriptor sampling/overhead and multi-plugin certification remain unverified. Installed mirrors stay at merged main; wild mutation stays held.


## 2026-10-22 UTC: local ecosystem-health diagnostics (tested, prepared for review)

- Owner requested ecosystem-health work. Initial diagnostics-first scope is an implementation choice, not approval of a habitat-aware competition policy. Fresh GitHub clone of #418 head `95bd182b90d6c9a37ceaf58098034ffc1fa6c559`, branch `test/local-ecosystem-health`; #418 CI passed at that head and remains open. No merge authorization.
- Adds `/ol debug ecosystem health [player]` behind the existing effective debug permission gate. The read-only census uses the configured chunk radius/window and reports current measured item/revision eligibility, observed lineage/gene variation, nominal reproductive concentration and measured utility/benefit/recovery. It has no overall healthy verdict, profile writes, clock advance or RNG draws. Old revisions, failed current evidence, unavailable/non-finite values and profile failures are distinct. No storage format, config, ability effect, integration/XP policy or selection-weight changes.
- Eight seed pairs compare neutral/fitness reproduction with separate or overlapping habitats. Overlap gives modeled low-ceiling recovery 63.68 versus 37.04 ticks, with equal 0.0784-block benefit and mean local utility 0.03553 versus 0.05016. Recovery is worse with overlap in all eight pairs; 30.25/32 last-round low-site births select open-site parents on average. Neutral ancestry also contracts, and separate low-site specialization improves utility while reducing founder/gene diversity. No distribution target or coefficient tuning was added. See `docs/local-ecosystem-health.md`.
- Initial baseline passed in 1:17; initial core checks: 28 passing tests. Final focused Docker package: **49 tests across 9 classes**, zero failures/errors/skips, exit 0, **1:43**. All **533** frozen inputs match. JAR: **571** production entries (eight new diagnostics classes, eight existing files changed, 555 existing entries unchanged). Sampler/recording/prune/storage source blocks match #418 exactly; prior three generation-report sets match archived #418 output.
- Initial baseline source-manifest omission was corrected with an isolated frozen control replay against #418: **531** inputs, all **530** original committed blobs verified. All **24,576** births and **768** shared generation rows match the diagnostics run; the two new census-only fields are unavailable in the old-code control. Neutral quantile-grid test confirms equal chances through the actual production selector.
- Full clean Docker package: **557 tests across 109 classes**, zero failures/errors/skips, exit 0, **34:40**. All 533 frozen inputs and 571 production entries match the focused-tested build. Four generation-report sets reproduce across JVMs; every new birth record also matches the unchanged #418 control. Java 25 major 69/API 26.2 and exclusion of optional APIs/test controls verified. Final JAR SHA-256: `5f885743721fd4422fa68434a8198eec0c3745b390fb7b2bd1d7c9d128e267b9`. Generated tracked reports were restored.
- No new server run or live deployment; installed mirrors stay at merged main pending review. Wild mutation remains held. Habitat-aware competition and the older aggregate health-gauge classifications remain separate work. Preserve source/JAR, frozen control, raw reports and validation in a uniquely named checksum-verified private review archive before removing both disposable checkouts; retain the reusable Maven cache.

## 2026-10-22 UTC: ecological gene-multiplier ablation (tested, prepared for review)

- Owner approved the proposed remaining blanket context-multiplier ablation with "do it". Fresh GitHub clone based on #417 head `db1928072f7c861426ecab0abdd29a211ce2140f`, branch `refactor/ablate-ecological-gene-multiplier`. #417 CI passed at that exact head; it remains open. This follow-up has no merge authorization.
- Production removes only `ecoTraitBias` and its active/latent scaling from genetic feedback. Separate fixed environmental modifiers, ecological mutation/support controls, ordinary mutation, revision history and measured local reproduction remain. The removed #417 transform exists only as a test control. Shared historical and new swap experiments emit separate reports; original #417 CSVs match the archived output exactly.
- RED against unchanged #417: three tests, two intended failures (neutral 0.4 became 0.38; non-neutral 0.4 became 0.36). Focused Docker package: **49 tests across 12 classes**, zero failures/errors/skips, exit 0, **10:53**. All 530 executable inputs match the frozen snapshot. Of 563 production entries, 561 match the validated #417 JAR; the engine changes and its generated helper differs only in debug source-line metadata (166 to 159). The initial package check expected only the engine class, flagged the helper, and was corrected after Java 25 disassembly confirmed that difference.
- New paired modeled swap: all 384 pre-swap births match the steady control; 125/384 later parent seed/revision choices change, versus 116 with #417 scaling retained. Last swapped offspring founder Simpson diversity is **0.55664 / 0.75781**, versus **0.60742 / 0.77734** with the term retained. Both areas are lower in this run. This is not evidence of a healthier ecosystem; no distribution target, quota or coefficient tuning was added. See `docs/ecological-gene-multiplier-ablation.md` for protocol, measurements and limits.
- Full clean Docker package: **548 tests across 107 classes**, zero failures/errors/skips, exit 0, **30:31**. All 530 frozen inputs and 563 production entries match the focused-tested build. Three generation-report sets and both earlier selection-ablation reports match across JVMs. Java 25 class major 69/API 26.2, removed production bytecode and exclusion of test controls/optional API classes were verified. Final JAR SHA-256: `1ec0e02c458e0b730ef5c7bebd81a0f325b05788e4e1adee4a5ef45092263057`. Generated tracked reports were restored.
- No new movement/protection/permission/integration/XP behavior, server run or live deployment. Wild mutation stays held. Installed mirrors remain at merged main until reviewed canonical changes merge. Preserve a uniquely named, checksum-verified review archive with source bundle/patch, final JAR and validation/replay evidence before removing the task checkout; retain the reusable Maven cache.

## 2026-10-22 UTC: authorized merges and blanket-reinforcement ablation (tested, prepared for review)

- Owner instructed "merge first, then do it". Verified all four exact heads had successful CI, then merged #413, #414, #415 and #416 into main in dependency order. Merge commits: `d95bbd632bef5cf0960d6689661cea4366e0b8cf`, `879f92e59f3736eadce6ac5c7c9a89b5d258e799`, `3d09d8a6934318c8b954dc0dc8cdcbe2dfb768a7`, `c04a211e617c4d10d190f60a3abccb5f8fe0662f`. The final main tree exactly matches tested #416 head `ec0cb1a5b4248b715d4ad3b655ee271a316a72e2`. The post-merge main build also passed CI. This authorization covers that completed stack; future PR merges remain owner-controlled.
- Merge attribution correction: these four GitHub-generated merge commits used default messages and lack the required coauthor/session trailers. They were executed by Codex session `01a15543-02b7-7960-9b36-c1669e7235e7`; this record supplies the session mapping. Future agent-initiated merges must supply the same attribution through their merge-message body.
- Fresh clone from merged main, branch `refactor/ablate-blanket-gene-reinforcement`. Removes direct aggregate-fitness scaling of all expressed/latent genes. Retains ordinary variation, revision history, measured reputation/local reproduction and the other existing ecological/context/environmental adjustments. Public feedback signatures stay compatible. No runtime legacy toggle; the old transform exists only as a test control.
- Corrected RED regression: **3 tests, 2 intended failures**, proving both direct gene scaling and its effect on actual state transitions. The initial fixture's object-identity comparison was corrected to compare genome values. Final focused Docker run: **72 tests across 14 classes**. Full Docker `clean package`: **544 tests across 106 classes**, zero failures/errors/skips, Maven exit 0, **31:58**. All 528 frozen executable inputs and 563 production entries match the focused-tested build; Java 25/API 26.2, removed bytecode and exclusion of test controls/optional API classes were verified.
- Paired 12-round, two-area modeled swap/steady experiments use actual local parent draws, genetic transitions and codecs. Pre-swap ancestry matches; 116/384 post-swap parent draws differ from the steady control after ablation, versus 138/384 under the legacy transform. Both experiments replay exactly within/across focused/full JVMs. Remaining context bias affects absolute gene trajectories. Sampled founder diversity declines, with one swapped area lower after ablation; these results do not establish ecosystem health or natural niches. No distribution target or coefficient tuning was added. See `docs/blanket-gene-reinforcement-ablation.md`. New PR review/merge remains owner-controlled.
- Packaging comparison with the merged validated artifact changes only `ExperienceEvolutionEngine.class` and its generated enum helper; the other 561 production entries match. No new movement/event, permission/protection, storage format, integration or XP behavior. Wild mutation remains held. No new server run or live deployment in this slice.
- Compared all three installed/external skill mirrors: only older canonical versions were present, with no unique edits. Their 12 changed files were backed up and refreshed from merged main `c04a211`; full mirror contents were verified. Pending ablation guidance remains in the review branch.

## 2026-10-22 UTC: revision-specific measured fitness (merged; historical validation)

- Based on PR #415 head `1881cd70351d783a4099c89cb3185d6a63c7f147`, whose GitHub build completed successfully at 05:46 UTC. Owner subsequently authorized the #413–#416 merges recorded above.
- Captures producing seed/revision at invocation, preserves per-revision measured summaries and repeat/no-op windows through saves, restarts, trade and identity replacement, and uses producing-revision summaries for direct genetic experience fitness. Lifetime item history and existing macro ecology/lineage mechanisms remain separate.
- Local evidence is partitioned by item/seed/revision; only the current genotype enters reproduction. Newly evolved/reseeded genes need fresh evidence. Children save parental seed/revision and start without parental fitness. Shared YAML/SQL profile and ecology schemas are version 3, fail closed, and have no migration. Wild mutation remains held; no new distribution weights, quotas, integration hooks or XP behavior.
- Final focused Docker regression slice passed **113 tests**; full Docker `clean package` passed **540 tests across 104 classes**, zero failures/errors/skips, Maven exit 0, **30:33**. All **528 frozen inputs** and **563 production entries** matched the server-tested build, Java 25/API 26.2; no test probes or optional API classes were bundled. Eight-generation modeled response experiment changed actual parentage across conditions and replayed exactly within and across focused/full JVMs; see `docs/revision-specific-fitness.md`.
- Final standalone Purpur 26.2 build 2633 passed all three phases, including captured delayed results, current-only reproduction, next-penalty continuity, two actual restarts and trade. Controlled API/model observations do not establish native gameplay or all four emergence criteria. The existing dashboard-data startup warning remains. Branch: `feat/revision-specific-fitness`; merged as #416 in the authorized stack above.

## 2026-10-22 UTC: durable live genome evolution (merged; historical validation)
- Owner approved persisting live genetic changes once per actual transition, with no gene rerolls during inspection/refresh. Follow-up was based on then-open PR #414 at `d66c24c93785d622e7938ece5033ac60dc548e85`; its CI was verified passing. Subsequent owner-authorized merge is recorded above.
- Commits ordinary mutation, experience feedback and latent activation at explicit path/drift/awakening/convergence boundaries. Selection, real effects, spatial trait fields and trait reports read stored genes. Persisted revisions/state markers prevent replay after refresh failure, save/reload or trade. Identity replacement carries genes and uses the old item's measured experience before usage transfer. Explicit administrative baseline resets preserve genes/revision and permit a later return to the same path to evolve again.
- Removes lookup-time lineage genome substitution/activation. Lineage summaries observe committed genes without adding ancestry on repeated reads. Birth retains ordinary local parent inheritance. Per-item YAML/SQL profile format is version 2; missing/invalid receipts fail closed, with no migration because no player data exists. See `docs/durable-genome-evolution.md`.
- Final focused Docker slice: **93 tests across twelve classes, zero failures/errors/skips**, Maven exit 0. Final full Docker `clean package`: **532 tests across 102 classes, zero failures/errors/skips, Maven exit 0, 31:39**. All 521 source/resource/pom hashes matched the frozen manifest; all 560 packaged production entries matched the server-tested build. Java 25/API 26.2, exclusion of optional APIs/probes and restoration of generated tracked reports were verified. Expanded standalone Purpur 26.2 build 2633 validation passed all three process phases, including administrative reseeding/recreation, two actual restarts, ownership transfer and exact stored-genome/revision stability. Earlier builds are superseded and must not be cited as final evidence.
- No new performance model, probability roll, selection weights, integration hooks, XP behavior or live deployment. Double Jump remains opt-in and wild mutation remains held. At this commit, recent per-item reproductive fitness could still span genetic revisions; the revision-fitness follow-up above resolves that limitation. This does not demonstrate natural niche formation.

## 2026-10-21: heritable ability performance (merged; historical validation)
- Owner approved implementing the shared trait system and first Double Jump benefit/recovery tradeoff after resolving the requirement that inherited genes affect real performance. Fresh GitHub clone based on the pending decision PR #413 at `6d964e7e5fb5f2d149737f020f342cd2e0e89917`, branch `feat/heritable-ability-performance`. #413 CI passed and its head remained unchanged at publication preparation. Subsequent owner-authorized merge is recorded above.
- Catalog-owned models default to fixed performance; Double Jump expresses persisted kinetic bias as 0.75–1.25 output and 0.5–1.5 recovery multipliers. Midpoint genes preserve configured baselines. Spreads and response/recovery utility units are implementation defaults, not separately owner-confirmed balance values. Other effects remain fixed/configurable. Read `docs/heritable-ability-performance.md`.
- Captures genome/settings/cost before protection callbacks and retains player-owned charge/deadline across copies and swaps. A generic measurement carries actual short-window upward response and committed recovery into item utility, local reproductive fitness, telemetry and evidence persistence (ecology format version 2). A first-tick regression failed with expected 0.1 / actual 0.0 before sampling was corrected. Measured failure penalties remain; unchanged effects retain their prior utility behavior.
- Corrected focused Docker run: **79 tests across eight classes, zero failures/errors/skips**, Maven exit 0. Corrected full Docker `clean package`: **522 tests across 100 classes, zero failures/errors/skips, Maven exit 0, 33:09**. All 518 source/resource/pom hashes matched both checkouts; all 559 packaged production entries matched the corrected server-tested classes/resources. Java 25/API 26.2, soft dependencies only and exclusion of optional APIs/test probes were verified. Generated tracked reports were restored.
- Corrected standalone Purpur 26.2 boot passed with optional integrations absent. All **twelve** Docker protocol cases passed, including real low/high trait impulses (0.315/0.525), committed costs (30/90 ticks), early/late landing retries, equal low-ceiling response (0.0784 blocks), duplicate copies, permission/protection/native veto, gear removal, foreign flight and elytra reservation. Initial fixture assertions about suppressed records and exactly one native veto callback were corrected; the ceiling check exposed the real sampling defect above. Failed/superseded evidence is retained separately.
- Both earlier ablations passed and reproduced the 0.84% one-seed relative diversity-loss result; no selection weights were tuned. Physical response is not obstacle completion/player usefulness or proof of natural emergence. Recent item fitness may span genetic revisions; generation-time latent promotions remain transient. Graphical native 26.2 and actual AuraSkills/claims/anticheat combinations remain unverified. The existing dashboard-data startup warning remains recorded. Double Jump stays opt-in, wild mutation stays held, and live deployment is not authorized.

## 2026-10-21: owner resolves heritable performance
- Inherited genes must change actual ability performance and tradeoffs. The decision ledger now records this as a requirement rather than an unanswered question. This documentation update adds no runtime behavior; mappings, costs, ranges and validation are the next design/implementation work.

## 2026-10-21: authorized stack merge closeout
- The owner explicitly authorized merging the completed #408–#412 stack after the score-normalization results. This supersedes the historical lack of authorization recorded below for these follow-ups only; future merges still require owner authorization.
- #408, #409, #410 and #411 merged into `main`, in dependency order, with merge commits `5293f68465097a30e7160dc22a93e337f3dee962`, `19a1cb8084b20450da098d2b4e6da79d98a45499`, `d768825384bf21cd2f972329b3d8113d329aa5e7` and `551ed4e50cbbedb904b54cc8d219f39e53411fd3`. Their exact tested heads had successful CI before merging.
- #412 was retargeted to `main`; its tested head `998ac7e31f26c92601dcc0d1aa11fedeb6dd0559` also passed CI. This documentation closeout changes no executable inputs from that head, whose full Docker suite passed all 511 tests. Refresh GitHub for #412's final merge state and any subsequent CI result.
- No release or live deployment is authorized. Wild mutation remains held; the retained soft cap is the next separate ablation candidate.

## 2026-10-21: gamma/mean score-normalization ablation (tested, prepared for review)
- Owner approved this next ablation, keeping the soft cap for its own later comparison. Fresh clone of PR #411 at `6e886ec742c697af34d46b802c79095ff659014c`, branch `refactor/ablate-score-normalization`. #411 remains open at that same head with CI passing, verified before publication. No merge authorization for this follow-up.
- Removes the gamma curve and mean blending from within-category score preparation. A saved comparison verifies the soft-cap body and 1.28 constant against the prerequisite. Original-score mean and empty/singleton/uniform/nonfinite guards remain. The previous transform is restored only in a test control using the same production cap.
- The regression first failed as intended: score 1.0 was inflated to 2.05. Focused Docker test run: **43 tests across three classes, zero failures/errors/skips, Maven exit 0, 5:22**. All 514 source/resource/pom hashes matched the frozen snapshot afterward. Final full Docker `clean package`: **511 tests across 99 classes, zero failures/errors/skips, Maven exit 0, 29:00**. All 514 frozen hashes still matched; Java 25/API 26.2 packaging, retention of the soft cap and exclusion of both legacy test controls/optional APIs were verified. Generated tracked reports were restored.
- Focused/full paired outputs match exactly, including every occupancy window. Paired health: **8.02%** maximum relative diversity loss with legacy normalization, **0.84%** without it, both passing the existing 25% gate. The control changed scores at 960 preparation points and changed 364 generated profiles. Independently replayed occupancy windows and ordered ability/trigger/mechanic traces matched exactly. The earlier top-three ablation also passed in this new pipeline: 4.69% legacy / 0.84% ablated, with 354 changed weight arrays and 86 changed immediate choices. These are one-seed observations, not proof of general improvement or full emergence.
- Multiple-entry categories are affected, including mobility when Fleetfoot and opt-in Double Jump are both eligible. Generic catalog/slot/permission paths and effect execution remain; no ability-specific scoring rule, XP API, storage format, effect-strength change, server start or deployment is added. Wild mutation stays held. See `docs/score-normalization-ablation.md`; the full suite also reruns the earlier top-three ablation in this new surrounding pipeline.

## 2026-10-21: first selection-scaffolding ablation (tested, prepared for review)
- Fresh clone of Double Jump prerequisite #410 at `26c2f9816e1e1324ef3d176bcba8eead8974dd5e`, branch `refactor/ablate-top-three-compression`. #408, #409 and #410 were open; #410 CI passed when checked. This follow-up has no merge authorization.
- Removes the final top-three weight compressor and its two distribution targets. The ordinary sampler preserves supplied weights. Other aids remain; there is no live toggle restoring this layer. An exact legacy-policy test control exercises the same sampling boundary using the original single RNG draw, independent fixture state and the existing relative health settings.
- Regression first failed against old behavior (expected first candidate, got third). Initial focused pass: **38 tests across four classes**, Maven exit 0. Finalized control/current inheritance checks: **10 tests across two classes**, Maven exit 0. The first focused filter named an obsolete inheritance class; the second run used the verified current `LocalInheritancePoolTest`. Final full `clean package`: **507 tests across 98 classes, zero failures/errors/skips, Maven exit 0, 26:50**. All 513 source/resource/pom hashes matched the frozen manifest afterward. Java 25/API 26.2 packaging, exclusion of optional APIs/test controls and removal of the old compressor bytecode were verified. Generated tracked reports were restored.
- Focused/full paired outputs match exactly: legacy maximum relative loss **9.82%**, ablated **8.02%**, both under the existing 25% gate. The control altered weights at 141 sampling points and changed nine immediate choices. Treatment replay matched exactly. The final control preserves the former sequential summation order and shares health settings with the existing fixture.
- The current live pool has at most two implemented entries per category, so this layer was dormant there. This affects full-catalog simulations and future larger categories, not current live behavior. No engine-weight tuning, runtime integration/effect/permission/storage changes, server start or live deployment. This one-seed simulation is not proof of full emergence; wild mutation stays held. See `docs/top-three-compression-ablation.md`.

## 2026-10-21: opt-in native Double Jump (tested, prepared for review)
- Fresh clone of passing 26.2 prerequisite PR #409 at `e65e311e18624998d57614383fb12cac4ab3c87b`, branch `feat/native-double-jump`. #408 and #409 were open with passing CI when checked. No merge authorization for this follow-up.
- Adds one catalog-owned jump reaction, captured six-slot eligibility/effective permissions, per-player charge and game-tick cooldown, a protection veto, ordinary velocity/movement denial observation, and generic deferred measured feedback. It grants no flight, resets no fall distance and writes no XP/mana/stats. Wearing elytra reserves its jump input. Default disabled; .42 strength/60-tick cooldown are configurable implementation defaults.
- Review demonstrated a pending-history defect with a RED regression. The correction introduces generic `PENDING` status and records only the completed motion outcome. Final focused: 58 tests across six classes, zero failures/errors/skips, Maven exit 0. Final full `clean package`: **504 tests across 97 classes, zero failures/errors/skips, Maven exit 0, 20:29**. All 512 source/resource/build-file hashes and five server fixture hashes matched their tested manifests. All 556 production class/resource entries matched the server-tested build; only ZIP timestamps differ. Java 25/API 26.2 metadata, soft dependencies only and exclusion of optional APIs/probe classes were verified.
- Owner chose a disposable local Purpur 26.2 server. Java and protocol-client execution both use official Docker images. Corrected-build standalone boot passed without optional integrations. All eight protocol cases passed on Purpur build 2633 with a 26.1 client via checksum-verified ViaVersion/ViaBackwards 5.12.1 (client library lacks 26.2 support). One actual impulse, one completed attempt and one success across two copies/repeated input; denial, pre-event veto, native-velocity veto, deferred swap, foreign flight and elytra reservation produced no success. No production deployment.
- Native graphical 26.2, AuraSkills XP, claim-plugin and external-anticheat combinations remain unverified. The existing missing-dashboard-data startup warning is recorded, not hidden. See `docs/double-jump.md` and the excluded `server-tests/double-jump/` fixtures.

## 2026-10-21: Minecraft 26.2 target migration (tested, prepared for review)
- Owner selected Minecraft 26.2. Fresh clone of equipment PR #408 head `f2c56f8af50f347b59d49388909cfd9aa20cbe07`; #408 was open with CI passing when checked. This is a stacked follow-up, with no merge authorization.
- Pins stable Purpur API `26.2.build.2633-stable`, Java 25 compiler/toolchain, all seven Java CI jobs and plugin metadata. Updates current README and canonical guidance. Corrects the removed speed attribute name and adapts the test fixture for server-backed attribute registries.
- Final focused pass: 47 tests in five classes, zero failures/errors/skips, Maven exit 0. Full `clean package`: **493 tests in 96 classes, zero failures/errors/skips, Maven exit 0, 19:36**. All 505 source/resource/build-file hashes matched the frozen manifest. The JAR contains Java 25 bytecode, API 26.2 metadata and only soft plugin dependencies; optional API classes are not bundled. Generated tracked reports were restored. Both the official API and reviewed source JAR matched published SHA-256 digests.
- Double jump remains next; the exact 26.2 API includes native jump input. No PacketEvents dependency, skill XP hook, server deployment or runtime configuration change is included. See `docs/minecraft-26.2-target.md`.

## 2026-10-21: equipment/passive and optional integration follow-up (tested, prepared for review)
- Fresh clone from merged #407 at `4ea24fc4c2e72d8b007f69406c7425c6cee423d9`; its main CI subsequently passed. Branch `feat/equipment-ability-activation`. This batch has no merge authorization; #407's authorization ended with that completed batch.
- Implements six equipped slots (elytra shares chest), per-item subscriptions/evolution windows, captured deferred input identity, duplicate-hand callback handling, passive leases, shared reconciliation and eligible per-item credit. Existing combat/admin targeting remains main-hand based.
- Adds Fleetfoot, default +5%, strongest contributor by default, with owner-requested additive mode. Other movement/modifier owners remain untouched. No idle tick fitness/XP. Double jump remains the next separate slice.
- PlaceholderAPI expansion reads immutable slot snapshots. Effective server permissions support LuckPerms allow/deny/context changes without OP bypass. PAPI/LuckPerms/AuraSkills are soft dependencies; deliberate absent-API class-loader tests exercise standalone integration initialization and optional failure isolation.
- AuraSkills boot detection/coexistence baseline only: no XP listeners/awards, stat writes, mana changes or tracking removal. Official skill/API/source review records timing, right-click, item requirements, movement and crop XP/replant caveats in `docs/plugin-compatibility.md`. Normal AuraSkills XP must be preserved; extra XP coupling is unresolved.
- Final focused pass: **72 tests, 11 classes, zero failures/errors/skips**, Maven exit 0. The initial full run found a stale catalog inventory assertion (88 rather than 89). That check and the demonstrated disabled-index dispatch defect were corrected. Final full `clean package`: **493 tests across 96 classes, zero failures/errors/skips, Maven exit 0, 29:46**. All 505 source/resource/build-file hashes matched the verified manifest. The packaged JAR has only soft plugin dependencies and does not bundle optional API classes. Generated tracked reports were restored. No source weights or distribution targets tuned. No game server started/deployed; actual plugin compatibility tests remain pending.

## 2026-10-21: tested local inheritance foundation and equipment design
- Timing prerequisite #406 merged on 2026-10-21 at `daa58752ac1d2c870cc3981e8ae5ce565cdc1eae` after its passing CI. The inheritance follow-up is prepared for publication against `main`; refresh GitHub for its subsequent publication/merge state.
- Branch `feat/outcome-driven-ecosystem`, based on timing PR #406 source `87848ef9c1b2e306a67541249c7781b538491bf2`. At the start of this work #406 was open with CI passing. Refresh merge state before publishing/merging this follow-up. The owner subsequently authorized merging this completed/tested batch and its prerequisite on 2026-10-21; this is not standing merge permission.
- Owner emphasized a true functioning ecosystem as the main selling point, approved new loot inheriting from successful local lineages with variation, then specified **20 chunks** and **chunk-based configuration**. The implementation uses a same-world horizontal radius around actual loot generation. The 6000-game-tick recent-evidence window is an implementation default.
- Adds per-item profiles/genomes/reputation/ancestry, holder-safe activation/trades, and local mean-outcome-fitness parent sampling without whole-map fallback or niche-control bonuses. A memory cache bound does not delete durable items or limit the population. SQL/YAML share the artifact codec; the evidence clock/state persists and corrupt state is refused.
- Final full `clean package`: **469 tests across 91 classes, 0 failures, 0 errors, 0 skips**, Maven exit 0, **23:07**. All 487 source/resource/build-file hashes matched the tested manifest afterward. Focused checks: **91 passing**. Tests include causal outcome swaps, real loot events with API doubles, item conservation, held-item boss/death attribution, local range boundaries, persistence, corruption and save/load/cache failure. Tracked generated reports were restored.
- This is a reproduction foundation, **not proof of complete emergence**. Evidence expiry is reproductive inactivity, not lineage extinction. Heritable effect behavior is an unanswered owner question; current effects stay fixed. Dynamic niches, true lineage turnover, pressure replacement and scaffolding ablation remain. See `docs/local-artifact-inheritance.md`.
- Owner added passive abilities, off-hand/secondary click, armor and elytra requirements, with speed increases/double jump as examples. PlaceholderAPI and LuckPerms must be supported; PacketEvents is conditional on need. The next implementation design and acceptance checks are in `docs/equipment-ability-activation.md`. These features/integrations are not implemented in this batch.
- No server started or deployed. Current activation uses the main hand; worn/offhand parallel activation remains future work. Wild mutation stays held, and progression/awakening/convergence rules are unchanged.

## 2026-10-20: tested noncombat timing follow-up
- Branch `feat/noncombat-evolution-timing` builds on main `08738a365fd3ab8a31f3a3c94d3728b11e6db9d2`. Prerequisites **#403, #404 and #405 are merged** (verified through GitHub). Canonical skill retrieval is from `main`; the migration branch exception is finished. Older entries below describe historical states.
- Owner requested evolution timing and easy ability add/remove. Measured outcomes now earn existing-family reputation with durable fractional credit/debt and trigger ordinary stage evaluation plus ability refresh on configurable game-tick windows (default 100). The exact cadence/credit defaults were proposed implementation choices, not separately confirmed owner values. Idle windows do not reroll. Quit/shutdown flush stage evaluation before saves, and stale identities are rejected.
- One catalog registration binds metadata to an optional live handler. Live selection uses implemented entries; offline tooling keeps the full catalog. Removing an entry removes execution and selection together; code changes require restart. Unsupported variants retain executable originals with a recorded fallback. Actual outcome keys distinguish inspected blocks/states and paid harvest ticks; repeated unchanged reports retain existing scoring penalties.
- Existing stage thresholds, awakening/convergence gates, designed drift chance and scoring weights remain unchanged. Wild mutation stays held. Minimal combat/social-interaction-exploration priority remains in force.
- Full local `clean package`: **445 tests across 86 classes, 0 failures, 0 errors, 0 skips**, Maven exit 0, **21:45**. Focused verification: **60 passing**. The existing seeded ecosystem health test passed. Tracked test-generated reports were restored. See `docs/noncombat-evolution-timing.md` for lifecycle, persistence, catalog instructions and limitations.
- No live server or deployment. Fresh SQL schema required (no player-data migration by owner decision). Actual report usefulness, broad live diversity and comprehensive anti-farming behavior are unproven. This new work is outside the previous batch's merge authorization; owner review/merge is required unless separately authorized.

## 2026-10-20: first measured interaction effects
- Branch `feat/measured-ability-effects` builds on the baseline and canonical-skill PRs (#403 and #404). Refresh GitHub publication/merge state before acting. The owner explicitly authorized merging this current batch after completion and tests; this is not standing permission for future work.
- Gentle Harvest replants one mature crop with one existing matching drop, honoring drop cancellation, placement-plugin denial, soil and conservative spawn checks. Material Insight delivers material/light/growth information for the inspected block. Report delivery is measured; player benefit is not established.
- Live unimplemented effects and remapped mechanic/trigger variants return no-op. Offline classification remains explicit in telemetry. Utility-history snapshots and niche observations refresh immediately after outcomes instead of waiting for autosave/cache expiry.
- Full local `clean package`: **423 tests across 82 classes, 0 failures, 0 errors, 0 skips**, Maven exit 0, **21:32**. Focused checks: **35 passing**. Seeded health maximum relative diversity loss remains **2.12%**. No weights, distribution targets or progression gates changed.
- **Owner focus:** minimal combat effects; prioritize social, interaction and exploration. **Next: noncombat evolution timing**, deferred from this slice at the owner's request. Wild mutation stays held.
- No server started or deployed. Tests use stateful API doubles and real Bukkit event classes; actual server/protection-plugin validation is pending the owner's chosen destination. See repository `docs/measured-ability-effects.md`.

## 2026-10-20: canonical skill moves into this repository
- Owner requested the skill be copied into the repository and made canonical, with Claude informed. The source is now `skills/obtuseloot/`; root `AGENTS.md` and `CLAUDE.md` route here. Installed copies and external mirrors are noncanonical.
- Private workspace paths and host-access details were removed from the published copy; the original skill is preserved in a verified private backup. Historical evidence and owner decisions remain. This migration changes guidance only, not plugin behavior. Until the migration PR is merged, retrieve the canonical folder from branch `docs/canonical-obtuseloot-skill`; do not replace it from a `main` checkout that does not contain it yet.

## 2026-10-20: follow-up PR #403 OPEN (Codex continuation)
- **https://github.com/falcoignis/obtuseloot/pull/403**, branch `fix/drop-probe-distribution-targets`, tip `0237f1d558e165a2a5853ea5a4a0b892d43ea818`. Three commits on main `b00b412` (PR #402 merged). No duplicate seeded-owner cherry-pick. Owner reviews and merges; never merge automatically.
- Fixed JVM-dependent genome iteration with immutable enum-ordered snapshots. Also isolated probe population histories through the existing generator constructor: the original cold-bootstrap focused/full context difference disappeared. Final normalization and cold-bootstrap output match exactly across separate focused/full JVM runs. A regression checks fixture independence and absence of writes to the global population; mutation also matches across six separate JVMs.
- Shared occupancy metrics are used by scheduled rollups and the health gauge: bounded Gini-Simpson diversity, Shannon effective occupied niches, adjacent-window niche births/extinctions, and population-share change. Cumulative branch counters remain separate. Last-known telemetry occupancy and exact identity hydration remain outside this change.
- Added a fixed-seed real-generator/utility-feedback health scenario: 32 artifacts, 12 windows, first 3 baseline, 25% maximum relative diversity loss. Actual maximum loss **2.12%**; injected monoculture/empty controls fail. Outcomes are simulated; no Bukkit world effects or wall-clock bifurcation are exercised. No engine weights were tuned.
- Final `clean package`: **395 tests, 0 failures, 0 errors, 0 skipped**, Maven exit 0; 7 isolated focused tests passed. PR is OPEN/MERGEABLE; GitHub build subsequently completed successfully (verified 2026-10-20); PR remains open. Refresh PR state before acting.
- **Wild mutation is deferred from this PR**, per owner: "Hold wild mutation; do the test first". Chance and magnitude remain undecided.
- Verified backup, diff, review JAR and evidence: the owner's private review archive, with `README.md` and `SHA256SUMS`. Final backup `branch-0237f1d.bundle`; earlier `branch.bundle` is retained as a backup. Resume from a fresh GitHub clone/branch; the temporary task checkout and build output were removed. Existing `obtuseloot-m2` cache retained. No live deployment.


Point-in-time state. Re-verify before acting: `gh` for repo, CI and release facts, and a fresh clone for code facts. Add new dated entries at the top and keep the older ones as history.

## 2026-10-19 evening: PR #400 MERGED, main red, follow-up held
- The owner merged #400 at 18:18 UTC, before its CI finished. Main CI run 39301710859 failed on two flaky distribution asserts (cold-bootstrap Ritual reach 10/12; sensing top-3).
- `4088ada` (seed-derived owners) was pushed to the merged branch after the merge, so it is NOT on main. **Always check `gh pr view` state before pushing to a PR branch.**
- A new local branch `fix/drop-probe-distribution-targets` exists in the scratchpad clone (historical scratch checkout): `45fd158` (cherry-pick of 4088ada) and `c35254e` (drops all probe distribution/JSD targets, deletes LongHorizonSimulationTest). **HELD, not pushed:** the owner wants an ecosystem health test first. Order: #401 nondeterminism, then metrics, then the relative health test, then push. Backed up as a verified git bundle at a private archive named `fix-drop-probe-distribution-targets-c35254e.bundle` (sha256 51305ebd...). Restore with `git fetch <bundle> fix/drop-probe-distribution-targets:fix/drop-probe-distribution-targets` in a fresh clone.
- Issue #401 has a CI-evidence comment: Ritual was exactly 10/12 on both CI runs and 12/12 locally, which suggests an environment-dependent input (unverified).
- The old baseline checkout was clean and fully pushed; its machine-specific cleanup record is kept outside this repository.

## 2026-10-19 13:55 EDT: PR #400 open
- **PR https://github.com/falcoignis/obtuseloot/pull/400** (`fix/restore-green-baseline` -> `main`, 5 commits, pushed at owner's "Push"). The owner reviews and merges.
- Local full suite: 390/0/0. PR CI run 39300910009 **failed** on `ColdTemplateBootstrappingProbeTest` (Ritual reached 10 of 12; it passed locally twice).
- Fix commit `4088ada` was pushed to the PR (6 commits now). Probe helpers derive owners from seeds, and the cold-bootstrap reach, named-template and top-share targets were dropped. Probes are **still not repeatable**: Stealth and Defense counts differ across identical runs, source not found. Tracked in **issue #401** (https://github.com/falcoignis/obtuseloot/issues/401).
- After it merges, the next roadmap item is **2: real ability effects with outcome feedback**. Use fresh clones per task after preserving interrupted work.

## 2026-10-19 (late): baseline branch progress
- Commit `5e38780` (local only, on fix/restore-green-baseline): signed seeds and analytics fixtures. 24 targeted tests green.
- **Uncommitted, untested in the full suite:** storage-failure fix.
  - New `PlayerStateLoadException`/`PlayerStateSaveException`/`PlayerLoadGuard` (30 s per-player backoff).
  - JDBC and YAML stores throw instead of returning null. YAML parses strictly and retries failed async writes.
  - `ArtifactManager` and `ReputationManager` have `tryGet`, recovery listeners, and saves that keep data dirty on failure. Cache entries stay dirty and unevictable after a failed save.
  - Hot paths use `tryGet`. Commands catch at `DashboardCommandExecutor.onCommand`. Join wiring moved to `PlayerJoinLoadListener.completeLoad`, re-run on recovery.
  - `storage.fallbackToYamlOnFailure` removed (code, config.yml, README).
  - New tests: ArtifactManagerLoadFailureTest, ReputationManagerLoadFailureTest, PlayerStateStoreFailureTest. 18 targeted tests green.
- **Still to do on this branch:**
  1. Commit the storage fix.
  2. Remove the sensing `>= 18` assertion.
  3. Permission root-gate fix.
  4. Full suite (revert `analytics/` and the doc afterward).
  5. Show the owner the diff, then push and open the PR.
- **Update:** all 5 commits are in (`5e38780`, `69f0058` .gitignore anchor, `add0471` storage, `76b3f18` sensing assertion, `6a906b6` permissions). Full suite: **390 tests, 0 failures, 0 errors** (surefire reports). The first full run failed only at jar packaging, because Maven ran offline (`-o`) before the jar plugin was ever cached; an online `-DskipTests package` then succeeded. Lesson: don't use `-o` until a full online `package` has run once. Awaiting the owner's go to push and open the PR (draft body in the session scratchpad).
- The unanchored `artifacts/` rule in `.gitignore` silently ignored new files under `src/*/java/obtuseloot/artifacts/`. It is fixed on this branch; until it merges, `git add -f` any new file there on other branches.
- Found, not fixed: with `runtime.activeArtifactCache=false`, `ArtifactManager.unload` never saves, so a quit loses changes made since the last autosave.

## 2026-10-19

**Repo**
- `falcoignis/obtuseloot` is **PUBLIC**. Default branch is `main`, at `fab9f2b` ("Merge PR #399"), version `0.9.50-beta`.
- There are about 304 remote branches: about 247 `codex/<task>`, about 49 `claude/<task>-<5char>`, plus a few others. Ten are not merged into main. The decision is to review them once, then delete.
- Tracked generated `analytics/` is about 299 MiB across 943 files.

**CI**
- Main has been **red since PR #398** (2026-04-04, "Harden telemetry ingestion contracts"). The last green run was PR #397.
- Nightly Build has failed every run since then. GitHub shows it as `disabled_inactivity`, and the decision is to leave it disabled.

**Release**
- GitHub release `0.9.50-beta` is marked "Latest" with **zero assets**. Its tag has no `v`, while `release.yml` triggers only on `v*`.
- The tag points at `4c26d9c` (2026-03-24), which is 46 commits behind HEAD. HEAD still says `0.9.50-beta`.
- `RELEASE_NOTES.md` (edited 2026-03-26) claims loot stamping and the artifact command suite, but neither exists at the tag.

**Baseline build**
- Fresh clone `fab9f2b`, Docker `maven:3.9-eclipse-temurin-21`, 2026-10-19: 379 tests, 0 failures, **8 errors**, BUILD FAILURE.
  - 4 errors come from `WorldSimulationHarnessValidationProfileTest`: the telemetry layer rejects negative seeds (`Telemetry artifactSeed must be >= 0`).
  - 4 errors come from `AnalyticsOperationalCliTest` and `EcosystemAnalyticsRunnerTest`: their `ABILITY_EXECUTION` fixtures lack required fields. The field named in the error varies between runs, because the required set is an unordered `Set.copyOf`.
- `IntraCategoryNormalizationProbeTest` **passed** (sensing hits=27). On 2026-10-08 it failed (16 < 18) with the same code, so it is nondeterministic.
- `LongHorizonSimulationTest` alone took about 410 s. The full suite took more than 10 minutes.
- The test run **rewrites tracked `docs/deep-cold-completion-validation-final.md`**. Revert it after every run.

**Paused work: fix/restore-green-baseline**
- This branch is **uncommitted and untested**, in a historical local baseline checkout, and exists only on this machine. The owner said to keep it local until the work resumes.
- Changes so far:
  - Signed seeds. The `< 0` throws were removed in `TelemetryEventFactory` and `EcosystemTelemetryEvent`. `> 0` became `!= 0` in the factory (`artifact_seed`/`artifact_id`) and in `TelemetryAggregationBuffer` (2 sites). `<= 0` became `== 0` in `LineageRegistry`. `docs/telemetry-ingestion-contract.md` was updated.
  - Analytics fixtures were routed through `TelemetryFieldContract.normalize` with the real required fields (helper `abilityEvent` in both test classes).
  - Added `EcosystemTelemetryPipelineTest.signedArtifactSeedsRoundTripThroughArchiveAndAggregation`, covering `Long.MIN_VALUE`, `-1` and `Long.MAX_VALUE`.
- Next on that branch:
  - run the targeted tests, then the full suite;
  - ask the owner about the sensing `>= 18` floor;
  - add the storage-load-failure fix (fatal at startup, per-player refusal plus retry at runtime) and the permission root-gate fix (grouped PR);
  - show the diff, push, open the PR.
- After recovery, use fresh GitHub clones and remove only verified-disposable local workspaces.
- The Docker volume `obtuseloot-m2` holds a warm Maven cache from the baseline run. Remove it (`docker volume rm obtuseloot-m2`) once it is no longer wanted.

**Deployment**
- Not deployed anywhere. It is planned for HomesteadCraft, but the test and deploy path is undecided.

**Prior reviews**
- The owner's private 2026-10-08 audit archive (review.md, test-results.txt, build.log) is the Codex baseline audit.
- `ingest-2026-10-19-fab9f2b/` is the full documentation ingest.
