package obtuseloot.obtuseengine;

import obtuseloot.abilities.genome.ArtifactGenome;
import obtuseloot.abilities.genome.GenomeTrait;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.persistence.ArtifactProfileCodec;
import obtuseloot.persistence.DatabaseManager;
import obtuseloot.persistence.JdbcPlayerStateStore;
import obtuseloot.persistence.SqlSchemaManager;
import obtuseloot.reputation.ReputationManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** The periodic save spends a bounded share of each tick and still finishes every round it starts. */
class PeriodicSaveTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }
    private static final long STEP_NANOS = 1_000_000L; // each step "takes" a millisecond of the test's clock

    private final AtomicLong clock = new AtomicLong();
    private final List<Integer> done = new ArrayList<>();
    private final AtomicInteger plans = new AtomicInteger();
    private final AtomicInteger batches = new AtomicInteger();
    private int stepsPerRound = 10;

    private PeriodicSave save(long intervalTicks) {
        return new PeriodicSave(intervalTicks, () -> {
            plans.incrementAndGet();
            var steps = new ArrayList<Runnable>();
            for (int step = 0; step < stepsPerRound; step++) {
                int number = step;
                steps.add(() -> {
                    clock.addAndGet(STEP_NANOS);
                    if (number == 4) throw new IllegalStateException("this step fails");
                    done.add(number);
                });
            }
            return steps;
        }, slice -> { batches.incrementAndGet(); slice.run(); }, clock::get, QUIET);
    }

    @Test void aRoundIsSpreadOverTicksWithinTheBudgetAndEveryStepIsRun() {
        assertEquals(3_000_000L, PeriodicSave.TICK_BUDGET_NANOS);
        var save = save(100);
        for (int tick = 1; tick < 100; tick++) save.tick();
        assertEquals(0, plans.get(), "nothing before the interval is over");
        assertFalse(save.running());
        save.tick(); // tick 100: the round starts and gets its first share
        assertEquals(1, plans.get());
        assertEquals(List.of(0, 1, 2), done, "three steps of a millisecond fill the budget of three");
        assertTrue(save.running());
        assertEquals(7, save.remaining());
        save.tick();
        assertEquals(List.of(0, 1, 2, 3, 5), done, "a step that fails is logged and the others go on");
        save.tick();
        save.tick();
        assertEquals(List.of(0, 1, 2, 3, 5, 6, 7, 8, 9), done);
        assertFalse(save.running());
        assertEquals(4, batches.get(), "what each tick saved was handed over as one batch");
        assertEquals(1, plans.get());
        // Nothing more until the interval, counted from the start of the round, is over again.
        for (int tick = 0; tick < 96; tick++) save.tick();
        assertEquals(1, plans.get());
        save.tick();
        assertEquals(2, plans.get());
        assertEquals(2, save.rounds());
    }

    @Test void aStepLongerThanTheBudgetStillMakesProgressAndARunningRoundIsNotStartedAgain() {
        stepsPerRound = 6;
        var save = new PeriodicSave(2, () -> {
            plans.incrementAndGet();
            var steps = new ArrayList<Runnable>();
            for (int step = 0; step < stepsPerRound; step++) {
                int number = step;
                steps.add(() -> { clock.addAndGet(10 * STEP_NANOS); done.add(number); });
            }
            return steps;
        }, Runnable::run, clock::get, QUIET);
        save.tick();
        save.tick(); // starts, one step
        assertEquals(List.of(0), done, "at least one step each tick, however long it takes");
        for (int tick = 0; tick < 4; tick++) save.tick(); // the interval of two ticks passes twice meanwhile
        assertEquals(1, plans.get(), "the round that is running is finished first");
        assertEquals(List.of(0, 1, 2, 3, 4), done);
        save.tick();
        assertEquals(List.of(0, 1, 2, 3, 4, 5), done);
        save.tick(); // and the next round starts at once, because it is overdue
        assertEquals(2, plans.get());
    }

    @Test void stoppingFinishesTheRoundAtOnce() {
        var save = save(1);
        save.tick();
        assertEquals(3, done.size());
        save.finish();
        assertEquals(List.of(0, 1, 2, 3, 5, 6, 7, 8, 9), done, "everything the round started is done before the scheduler stops");
        assertFalse(save.running());
        assertEquals(2, batches.get());
        save.finish(); // nothing is running: nothing happens
        assertEquals(2, batches.get());
        assertEquals(1, plans.get());
    }

    /**
     * The round the scheduler builds, over the real managers and a real database: spread over many ticks, it stores
     * exactly what saving everything at once would have, in at most one transaction a tick.
     */
    @Test void aRoundOverTheManagersStoresEverythingThatChangedInOneTransactionATick(@TempDir Path temp) throws Exception {
        var database = new DatabaseManager("jdbc:sqlite:" + temp.resolve("round.db"), null, null);
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        var store = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        var artifacts = new ArtifactManager(store);
        var reputations = new ReputationManager(store);
        var lineages = new LineageRegistry();
        lineages.setStateStore(store, QUIET);
        var items = new ArrayList<Artifact>();
        for (int i = 1; i <= 50; i++) {
            var item = item(i);
            item.setLatentLineage("line-" + (i % 7));
            artifacts.registerItem(item);
            lineages.assignLineage(item);
            items.add(item);
            if (i > 40) continue; // forty are held, ten lie somewhere and changed
            artifacts.activateItem(new UUID(5, i), item);
            reputations.bindItem(new UUID(5, i), item);
        }
        for (int i = 1; i <= 5; i++) reputations.get(new UUID(6, i)).setKills(i); // players without an item of their own
        store.drain();
        for (var item : items) {
            item.getItemReputation().setKills(3);
            item.addLoreHistory("used since it was born");
            artifacts.markDirty(item);
        }
        long storedBefore = store.storageCounters().stored();
        long transactionsBefore = store.storageCounters().batches();

        var save = new PeriodicSave(1, () -> {
            Set<Artifact> saved = Collections.newSetFromMap(new IdentityHashMap<>());
            var steps = new ArrayList<Runnable>(artifacts.saveSteps(saved));
            steps.addAll(reputations.saveSteps(saved));
            for (String lineageId : lineages.loadedLineageIds()) steps.add(() -> lineages.saveOne(lineageId, Set.of("line-1")));
            var timed = new ArrayList<Runnable>();
            for (Runnable step : steps) timed.add(() -> { clock.addAndGet(STEP_NANOS); step.run(); });
            return timed;
        }, store::handOverTogether, clock::get, QUIET);
        int ticks = 0;
        do { save.tick(); ticks++; } while (save.running());
        assertTrue(ticks >= 30, "about a hundred steps of a millisecond at three milliseconds a tick: " + ticks);
        store.drain();

        var stored = new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
        for (var item : items) {
            assertEquals(ArtifactProfileCodec.encode(item), ArtifactProfileCodec.encode(stored.loadArtifactProfile(item.getArtifactStorageKey())));
        }
        for (int i = 1; i <= 5; i++) assertEquals(i, stored.loadReputation(new UUID(6, i)).getKills());
        for (int line = 0; line < 7; line++) assertNotNull(stored.loadLineageState("line-" + line));
        assertEquals(List.of("line-1"), lineages.loadedLineageIds(), "stored, and dropped where no item of it is in play");
        assertEquals(50 + 5 + 7, store.storageCounters().stored() - storedBefore, "each record once, though a held item is saved from two places");
        long transactions = store.storageCounters().batches() - transactionsBefore;
        assertTrue(transactions <= ticks, transactions + " transactions in " + ticks + " ticks");
        assertEquals(0, store.storageCounters().waiting());

        // The next round finds the items and the lineage unchanged and stores none of them again.
        storedBefore = store.storageCounters().stored();
        do { save.tick(); } while (save.running());
        store.drain();
        assertEquals(5, store.storageCounters().stored() - storedBefore, "only the five reputations, which are written every time as before");
        store.flushPendingWrites();
    }

    private static Artifact item(long id) {
        var artifact = new Artifact(new UUID(5, id), "wooden_sword");
        artifact.setArtifactStorageKey("artifact:" + new UUID(0, id));
        artifact.setArtifactSeed(id);
        var traits = new EnumMap<GenomeTrait, Double>(GenomeTrait.class);
        for (var trait : GenomeTrait.values()) traits.put(trait, 0.23);
        artifact.setGenome(new ArtifactGenome(id, traits, traits, Set.of(GenomeTrait.RESONANCE)));
        return artifact;
    }

    @Test void aPlanThatCannotBeMadeLeavesEverythingForTheNextRound() {
        var fails = new AtomicInteger();
        var save = new PeriodicSave(1, () -> {
            if (fails.getAndIncrement() == 0) throw new IllegalStateException("cannot plan");
            return List.<Runnable>of(() -> done.add(1));
        }, Runnable::run, clock::get, QUIET);
        save.tick();
        assertFalse(save.running());
        save.tick();
        assertEquals(List.of(1), done);
    }
}
