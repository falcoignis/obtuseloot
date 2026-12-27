# Storage threading

During play, the server's main thread does not write files or database rows, and it reads them only in the few
cases listed under [What still runs on the main thread](#what-still-runs-on-the-main-thread). Startup and shutdown
may wait for storage and do.

Nothing about what is stored has changed: the files, tables, columns and payloads are the same as before. Only when
and on which thread they are written and read has changed.

Correctness comes before speed everywhere in this design. Where the two pulled apart, the slower choice was taken and
is named below.

## What runs where

| Thread | What it does |
| --- | --- |
| Server main thread | Decides what is saved, encodes it, hands the encoded record to the store. Decodes what is loaded. Everything that touches Bukkit. |
| `ObtuseLoot-Persistence` (one per store) | Writes files and database rows. Gets a key and an immutable payload, never a Bukkit object or a live collection. |
| `ObtuseLoot-Storage-Loader` (one per store) | Reads the profiles of the items a joining player carries, ahead of their first use. Keeps them as stored text; decoding stays on the main thread. |
| Paper's login threads | At `AsyncPlayerPreLoginEvent`, read the joining player's own records ahead of their first use. |
| `ObtuseLoot-telemetry` | Telemetry files. Unchanged and not part of this document. |

The code is in `obtuseloot.persistence`: `WriteBehind` (the writer), `ReadAhead` (records read ahead),
`StorageThreads` (what ties them to a store), `StorageCounters`. Both stores, `YamlPlayerStateStore` and
`JdbcPlayerStateStore` (SQLite and MySQL), are built on them and behave alike.

## Write-behind

A save encodes on the main thread exactly as before, hands the key and the encoded payload to the store's writer
thread and returns. This holds for every write of both stores: item profiles, lineages, the ecology pool, marks,
niches, the species registry, and the legacy per-player artifact and reputation records.

What the writer keeps to:

- **Order.** One record waits per key. Keys are written in the order they were first handed over. A record handed
  over while the same key is being written is written after it, never before.
- **Replacement.** A newer payload replaces an older one that is not written yet. So the queue holds at most one
  record per key, and its size is bounded by the number of different keys in use, not by how often they are saved.
- **Reads see what waits.** A load asks the writer first. If a record waits for the key, the load returns that
  payload; if its removal waits, the load returns "no record". A load never returns what storage held before a save
  that was already made.
- **Transactions stay transactions.** What was one transaction before is handed over as one batch and stored as one
  transaction: `inOneTransaction`, and each tick's share of a periodic save. If a batch cannot be stored together,
  its records are stored one by one, so a record that cannot be written holds up only itself. Files have no
  transactions and are written one by one, each through a temporary file and an atomic rename, as before.
- **A failed write is kept.** Its payload stays with the writer, is still what a load returns, and is tried again
  after 30 seconds, when the key is saved again, at every periodic save (`retryFailedWrites`) and at shutdown. A
  record that failed once is tried by itself from then on. The first failure of a record is logged at
  SEVERE with its key; repeats are logged at WARNING; the eventual success is logged at INFO.
- **A new item is never written over an existing record.** A birth is handed over as "must not exist yet". If a
  different record is stored under the key, the writer refuses, reports it, and refuses every later save of that
  item too. Keys are fresh random UUIDs, so this is a safeguard and not an expected event; if it ever happens, the
  refusal repeats in the log every 30 seconds until the server stops.
- **An unchanged item profile is not written again.** The store remembers the payload it last stored for each item.
  The file store still has the writer check that the file is there, and writes it if it is gone.

Because a save no longer fails where it is made, the managers no longer see a failed write as an exception; the
writer holds the payload instead. The managers' own "dirty" bookkeeping is unchanged and still applies to saves that
throw, which a store only does once it is closed.

### Databases

The writer has a connection of its own, the loader has another, and the one kept for readers is left to the main
thread. A read on the main thread therefore never has to open a connection because another thread holds the kept one.

SQLite is switched to a write-ahead log (`PRAGMA journal_mode=WAL`) on every new connection. With the default
journal, a commit locks the whole file and a reader waits for the writer's disk; with the log, readers go on reading
what was last committed while the writer commits. `synchronous` is left at its default, so a commit still waits for
the disk. The schema and startup code assume nothing about the journal mode.

The writer's SQLite transactions take the write lock when they begin (`transaction_mode=IMMEDIATE` on the writer's
connection only). A transaction that reads first and writes later, as a birth does when it looks whether the record
exists, is otherwise refused at once if anything else committed in between. Holding the lock from the start, it
waits its turn instead. Readers are not affected.

Two things to know:

- While the server runs, the newest data is in the `-wal` file next to the database. A copy of the database taken
  while the server runs must include the `-wal` file, or be made with SQLite's own backup.
- The status line of `/ol debug persistence status` shows the journal mode SQLite reported.

MySQL needs nothing: its readers and writers do not wait on each other in this way.

## The periodic save

The periodic save used to encode every loaded item, reputation, the ecology pool and every lineage in one tick. It
now builds a list of small steps when a round starts and runs them a few at a time: each tick it runs steps until
`PeriodicSave.TICK_BUDGET_NANOS` (3 ms) is spent, and at least one. A round that was started is always finished, and
a new round does not start while one is running. What one tick saves is handed to the writer as one batch.

Each step looks again when it runs: an item unloaded or replaced since the round was planned is skipped, and an item
changed since then is saved as it then is. A lineage is dropped from memory only on the word of that same tick.

Shutdown, commands and everything else that calls `saveAll()`, `save()` or `saveEvolutionState()` directly still do
the whole thing at once. `EngineScheduler.stopAll()` finishes a round that is under way before the final save.

What was left alone on purpose: the utility history is still encoded for every held item, the ecology pool is still
encoded every round, and every lineage is still encoded to find out whether it changed. Skipping any of them needs a
reliable "changed" signal that does not exist yet; the cost is now spread over ticks instead. One piece of repeated
work was removed: an item saved by its holder's step is not encoded again by that holder's reputation step in the
same round.

## Reading ahead

- At `AsyncPlayerPreLoginEvent` the player's own records are read on the login thread: the player file for the file
  store, the artifact and reputation rows for a database.
- At `PlayerJoinEvent` the storage keys of everything in the player's inventory are collected on the main thread,
  and their profiles are read on the loader thread, each followed by its lineage record. The player's abilities are
  wired when that read is done. If it takes longer than one second (`PlayerJoinLoadListener.ARRIVAL_WAIT_TICKS`),
  the join goes on and reads in place, as before.

What was read is kept as stored, in a cache bounded to `ReadAhead.WARM_RECORDS` (2,048) records; the least recently
read ones go first. A record leaves the cache when it is used, because the managers hold it from then on. A record
is never kept when a write waits for its key, and a save made while a record is being read throws that read away, so
the cache never answers with something older than a save. A read ahead that fails keeps nothing: the main thread
reads the record itself when it is needed and reports the failure as it always did.

The cache, like the managers' own caches, assumes that this server is the only writer of its storage.

## Births

A new item's profile used to be written, and storage read, inside the chest opening, trade or enchantment that
created it. It now goes through the writer like every other save, and `ArtifactManager.registerItem` returns before
it is stored.

That is safe because of what happens to a stamped item whose profile is missing when it is next resolved: the
resolve throws `PlayerStateLoadException`, which every caller treats as "this item cannot be used now". The slot
stays unbound, nothing is generated in its place, no other record is touched, and the load guard looks again every
30 seconds. So the worst case is one item that does nothing, and it can only arise if the server dies after the
world saved the item and before the writer stored its profile.

Three things keep that window small:

- The writer starts on a record as soon as it is handed over.
- Every `WorldSaveEvent` gives the writer up to one second to store what it holds
  (`StoragePacingListener.WORLD_SAVE_WAIT_MILLIS`). If that wait was in vain, the next world saves within ten
  seconds do not wait again, so a writer that cannot keep up costs at most one second per round of world saves and
  not one per world. Records that already failed are not waited for at all.
- While the store's writes are failing, nothing is born: `registerItem` throws, as it did when the write happened in
  place, and the caller leaves the generated item unstamped.

## Shutdown

`onDisable` saves everything through the immediate path and then closes the store (`flushPendingWrites`):

1. The writer stops taking new work for its thread and is given 10 seconds to finish what it holds.
2. If it has not finished, it is interrupted and given 2 more seconds. After that it can no longer make a write take
   effect, so an older record cannot arrive after a newer one.
3. Whatever is left, because the writer did not get to it or could not store it, is stored on the calling thread, as
   one transaction where that is possible and one by one where it is not.
4. The database connections are closed.

Nothing in this waits for the main thread, so it is safe to run from `onDisable`. On a normal stop nothing is lost.
A record that cannot be stored even then is named in the log at SEVERE.

A closed store keeps working: every save is then written before it returns, on the thread that saves, and throws
if it fails. `flushPendingWrites` is therefore a shutdown call. To wait for the writer without closing the store,
use `awaitWrites(millis)`; tests use `drain()`, which also throws a kept failure.

## What still runs on the main thread

During play, these are the only storage accesses left on the main thread. Each is counted, by kind.

| When | What is read | Why it stays |
| --- | --- | --- |
| An item is resolved that nobody loaded and nothing read ahead: picked up or moved into a slot after the join, a parent candidate near a birth, a command that names an item, the load guard's retry of an unreadable item | Its profile (`item-profile`) | The caller needs the item in the same tick. Making that asynchronous is a larger change to every caller and was left for later. |
| A lineage is first used and was not read ahead with its item | Its record (`lineage`) | Same. |
| A player's legacy record is needed and the pre-login read is gone or never ran | The player file (`player-file`), or the artifact and reputation rows (`player-artifact`, `player-reputation`) | Same. Normally answered from what was read at pre-login. |
| A carried item is used before its read ahead is done, or the read is not done one second after the join | The carried items' profiles | Neither the use nor the join may wait indefinitely for storage. |
| `/ol debug persistence test` | The niche record (`niche-state`) | It exists to test that storage answers. |
| The store was closed during play | Every save from then on (`write-after-close`) | Only happens if something calls `flushPendingWrites` outside shutdown. Nothing in the plugin does. |

A world save also makes the main thread wait for the writer, for at most one second. That is waiting, not storage
access, and is counted apart.

No write runs on the main thread during play.

### Work that is not storage: choosing a new item's abilities

Which abilities a new item gets is chosen on the main thread, once when the item is first resolved and once more
whenever its genome changes; the choice is then kept with the item. It reads the abilities of the items choosing
before it, which change on the main thread, so it stays there. What it costs was measured on 2026-12-27, after a
server's stall report pointed at it (the test kit's own search made thousands of items in one tick):

| State | One item, mean | 95th | 99th |
| --- | --- | --- | --- |
| before (`9bdf155`) | 4.0 ms | 4.5 ms | 5.7 ms |
| a template's hash is its id's | 3.7 ms | 4.1 ms | 5.3 ms |
| a template's words are kept and compared as numbers | 1.4 ms | 1.6 ms | 1.9 ms |
| each kind of ability in the pool is compared once | 0.9 ms | 1.2 ms | 1.4 ms |

One thread of a 4-CPU machine, 2,500 items of eight kinds, with no players online; each online player adds their
item's abilities to what is compared. The same 2,500 items are given the same abilities in all four states, and a
whole test-world run (living, 3,000 turns, seed 221, every arm) prints the same output before and after. Measure it
again with `java obtuseloot.abilities.AbilityChoiceCost 2500` (test classes on the class path): it prints the times
and a digest of what was chosen. Not measured: a server with many players online.

## Reading the counters

`/ol debug persistence status` prints four lines after the backend and status. The names and keys are stable so that
tools can read them. The first two lines count from the moment the plugin finished starting; the last two count
from the moment the store was opened, so they include what startup wrote.

```
mainThreadStorage: calls=3 totalMs=1.204 longestMs=0.611 kinds=item-profile:2,lineage:1
worldSaveWait: calls=12 totalMs=4.870 longestMs=1.932
writer: stored=1840 batches=96 failedAttempts=0 waiting=0 failed=0 longestQueue=212 longestWaitMs=38.114
readAhead: fetched=74 hits=61 warm=9
```

- `mainThreadStorage` is the number to drive down. `calls` are file or database accesses that ran on the main
  thread, `totalMs` and `longestMs` what they cost, `kinds` what they were. On a healthy server `calls` grows slowly
  and by `item-profile` and `lineage` only.
- `worldSaveWait` is how often and how long the main thread waited for the writer at a world save. `longestMs` near
  1000 means the writer did not finish in time; look at `writer`.
- `writer`: `stored` records in `batches` transactions (or single files). `waiting` is what is handed over and not
  stored yet; it should return to 0 between saves. `failed` is what could not be stored and is kept for another
  attempt; anything but 0 means storage is refusing writes, and the log names the records. `failedAttempts` counts
  every failed attempt. `longestQueue` is the most keys that ever waited at once, `longestWaitMs` the longest time
  from a save to its being stored.
- `readAhead`: `fetched` records were read ahead, `hits` loads were answered from them, `warm` are read and not
  used yet. `fetched` far above `hits` means work that nobody needed; `warm` cannot exceed 2,048.

## Limits

- A world save is not a perfect barrier. A server that also saves chunks and players a few at a time between full
  saves, as Paper is understood to do, does not announce those saves, and they do not wait for the writer. The window in which a crash can leave a stamped item without a profile is
  small, and its result is the inert item described under Births, but it is not zero.
- A database writer that hangs inside the driver at shutdown is bounded by the driver's own timeouts, not by the
  12 seconds above.
- A stop while the database cannot be reached tries it once and then gives up what was still queued. After a connect
  that failed slowly the next one is refused for ten seconds, so a stop inside those ten seconds gives the queue up
  even if the database is back by then.
- A file store whose rename hangs in the operating system (a dead network mount) holds the stop up for as long as it
  hangs; the timed waits of the shutdown do not cover it.
- A player's file that cannot be looked for, because its folder cannot be read at that moment, is reported as
  unreadable and the join fails; it is not taken for a new player, whose first save would have replaced the real file.
- Run on a server with a restart on files, SQLite and MySQL (the kit's play and storage runs, 2026-12-26).
