package obtuseloot.obtuseengine;

import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The periodic save, a little each tick. Deciding what to save and encoding it has to happen on the server thread,
 * because that is where the state lives; done all at once it held the thread for as long as every loaded item took
 * to encode. A round is therefore a list of small steps (one item, one lineage, one state record), and each tick runs
 * steps only until {@link #TICK_BUDGET_NANOS} is used up. What a step saves goes to the store's writer thread, so no
 * tick waits for a disk either.
 *
 * <p>A round that was started is always finished: by later ticks, or at once by {@link #finish} when the scheduler
 * stops. The saves that must be complete when they return (shutdown, a player leaving) do not go through here.
 */
final class PeriodicSave {
    /**
     * The most time one tick gives to the periodic save: 3 of the 50 milliseconds a tick has. Small enough not to be
     * felt on a server that is otherwise keeping up, large enough that a round over many loaded items still ends long
     * before the next one is due. A step is not interrupted, so a tick can go over by what its last step takes: the
     * encoding of one item, lineage or state record. Not a setting: it is a share of the tick, which is the same
     * everywhere.
     */
    static final long TICK_BUDGET_NANOS = 3_000_000L;

    private final long intervalTicks;
    private final Supplier<List<Runnable>> plan;
    private final Consumer<Runnable> together;
    private final LongSupplier nanoClock;
    private final Logger logger;
    private final ArrayDeque<Runnable> steps = new ArrayDeque<>();
    private long ticksSinceStart;
    private long rounds;

    /**
     * @param intervalTicks ticks from the start of one round to the start of the next
     * @param plan what a round saves, asked when the round starts
     * @param together runs one tick's steps so that what they save is handed to the store as one batch
     */
    PeriodicSave(long intervalTicks, Supplier<List<Runnable>> plan, Consumer<Runnable> together, LongSupplier nanoClock, Logger logger) {
        this.intervalTicks = Math.max(1L, intervalTicks);
        this.plan = plan;
        this.together = together;
        this.nanoClock = nanoClock;
        this.logger = logger;
    }

    /** Once a tick. Starts a round when one is due and none is running, then works on the running round. */
    void tick() {
        ticksSinceStart++;
        if (steps.isEmpty()) {
            if (ticksSinceStart < intervalTicks) return;
            // A round that takes longer than the interval is not started again while it runs.
            begin();
        }
        if (!steps.isEmpty()) together.accept(this::runWithinBudget);
    }

    private void begin() {
        ticksSinceStart = 0;
        rounds++;
        try {
            steps.addAll(plan.get());
        } catch (RuntimeException exception) {
            logger.log(Level.SEVERE, "[Persistence] Could not plan the periodic save; everything stays in memory for the next one", exception);
        }
    }

    private void runWithinBudget() {
        long start = nanoClock.getAsLong();
        do {
            run(steps.poll());
        } while (!steps.isEmpty() && nanoClock.getAsLong() - start < TICK_BUDGET_NANOS);
    }

    /** Runs what is left of the running round now, however long it takes. */
    void finish() {
        if (steps.isEmpty()) return;
        together.accept(() -> {
            while (!steps.isEmpty()) run(steps.poll());
        });
    }

    private void run(Runnable step) {
        try {
            step.run();
        } catch (RuntimeException exception) {
            // What it meant to save is still in memory and still marked as unsaved where that is tracked.
            logger.log(Level.SEVERE, "[Persistence] A step of the periodic save failed; the others go on", exception);
        }
    }

    boolean running() { return !steps.isEmpty(); }

    int remaining() { return steps.size(); }

    long rounds() { return rounds; }
}
