package obtuseloot.persistence;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The one thread that writes for a store. The server thread decides what is saved and encodes it, hands the record
 * over here and goes on; nothing in here touches the server or the plugin's own collections.
 *
 * <p>What it keeps to:
 * <ul>
 * <li>One record waits per key. A newer one replaces an older one that is not written yet, so a key is never written
 * in the wrong order and the memory in use is bounded by the number of different keys.</li>
 * <li>{@link #peek} answers with what waits, so a read never returns what storage held before.</li>
 * <li>Records handed over together are stored as one transaction where storage has transactions.</li>
 * <li>A record that cannot be stored is kept and tried again: after {@link #RETRY_AFTER_NANOS}, when it is handed
 * over again, when {@link #retryFailed} is called and when the store closes.</li>
 * <li>{@link #close} stops the thread and stores what is left on the thread that closes.</li>
 * </ul>
 */
final class WriteBehind {
    /** How a record is to be stored. */
    enum Mode {
        /** Replace whatever is there. Without a payload: remove it. */
        PUT,
        /** A record that must not exist yet. If one does, this one is refused and the other is left as it is. */
        CREATE,
        /** The payload is what storage is believed to hold already. It is written only if the record is gone. */
        ENSURE
    }

    /** A record as it was handed over. The payload is immutable; null removes the record. */
    record Write(RecordKey key, Object payload, Mode mode) {
        static Write put(RecordKey key, Object payload) { return new Write(key, Objects.requireNonNull(payload), Mode.PUT); }
        static Write delete(RecordKey key) { return new Write(key, null, Mode.PUT); }
        boolean deletes() { return payload == null; }
    }

    /** What waits for a key. Null in place of this means nothing waits and storage holds the truth. */
    record Pending(Object payload) {
        boolean deleted() { return payload == null; }
    }

    /** Where records go. Called by the writer thread and, once the store is closed, by whoever saves. */
    interface Sink {
        /** Whether {@link #storeTogether} stores all of its records or none of them. */
        boolean transactional();
        void storeTogether(List<Write> writes) throws Exception;
        /** Returns false when storage already held the record and nothing had to be written. */
        boolean store(Write write) throws Exception;
        /** Called once a record is stored, before it stops counting as waiting. */
        default void stored(Write write) { }
        /**
         * A new record whose writing was given up while it was under way: storage may hold it or not. A newer record
         * for the same key follows, and must not be refused because of it.
         */
        default void mayBeStored(Write write) { }
    }

    /** Storage could not be reached at all, so the next record would only fail in the same way. */
    static final class Unavailable extends IllegalStateException {
        Unavailable(String message, Throwable cause) { super(message, cause); }
    }

    @FunctionalInterface interface IoStep { void run() throws Exception; }

    record Counts(long stored, long batches, long failedAttempts, int waiting, int failed, int longestQueue, long longestWaitNanos) { }

    /** A record that could not be stored is tried again by itself after this long. */
    static final long RETRY_AFTER_NANOS = TimeUnit.SECONDS.toNanos(30);
    /** A writer that has been at one batch for this long counts as stuck. A save of thousands of items took four seconds on a test server. */
    static final long STUCK_AFTER_NANOS = TimeUnit.SECONDS.toNanos(5);
    /** After the time given to {@link #close}, the writer is interrupted and given this much longer to stop. */
    private static final long STOP_GRACE_MILLIS = 2_000;

    private enum State { WAITING, IN_FLIGHT, FAILED }

    private static final class Entry {
        Write write;
        final long sinceNanos;
        State state = State.WAITING;
        int attempts;
        long retryAtNanos;
        Throwable failure;
        /** It only must not exist yet because the record it replaced was still being created. */
        boolean createInherited;
        /** That record, for as long as its fate is open. */
        Write inheritedFrom;
        Entry(Write write, long sinceNanos) { this.write = write; this.sinceNanos = sinceNanos; }
    }

    private final Sink sink;
    private final Logger logger;
    private final String threadName;
    private final long retryAfterNanos;
    private final long stopGraceMillis;
    private final Object lock = new Object();
    /** Guarded by {@link #lock}. In the order the keys were first handed over. */
    private final LinkedHashMap<RecordKey, Entry> pending = new LinkedHashMap<>();
    /** Records that wait or are being written, among them those replaced by a newer one while being written. */
    private int unsettled;
    private Thread thread;
    private boolean closing;
    private boolean closed;
    private boolean suspended;
    private long stored;
    private long batches;
    private long failedAttempts;
    private long longestWaitNanos;
    private int longestQueue;
    private volatile boolean failing;
    /** Guarded by {@link #lock}. When the writer took up the batch it is at; 0 while it is at none. */
    private long busySinceNanos;
    private long stuckAfterNanos = STUCK_AFTER_NANOS;
    /** For tests. */
    void stuckAfter(long nanos) { synchronized (lock) { stuckAfterNanos = nanos; } }
    /** Held for the one step that makes a write take effect: a rename, a commit. */
    private final Object commitLock = new Object();
    private boolean abandoned;

    WriteBehind(Sink sink, Logger logger, String threadName) {
        this(sink, logger, threadName, RETRY_AFTER_NANOS, STOP_GRACE_MILLIS);
    }

    WriteBehind(Sink sink, Logger logger, String threadName, long retryAfterNanos, long stopGraceMillis) {
        this.sink = sink;
        this.logger = logger;
        this.threadName = threadName;
        this.retryAfterNanos = retryAfterNanos;
        this.stopGraceMillis = stopGraceMillis;
    }

    void submit(Write write) {
        submitTogether(List.of(write));
    }

    /**
     * Hands over records that are to be stored as one transaction where storage has transactions. Once the store is
     * closed this stores them at once, on the calling thread, and throws if that fails.
     */
    void submitTogether(List<Write> writes) {
        if (writes.isEmpty()) return;
        synchronized (lock) {
            if (!closed) {
                long now = System.nanoTime();
                for (Write write : writes) enqueue(write, now);
                longestQueue = Math.max(longestQueue, pending.size());
                if (!closing) ensureThread();
                lock.notifyAll();
                return;
            }
        }
        storeNow(writes);
    }

    private void enqueue(Write write, long now) {
        RecordKey key = write.key();
        Entry old = pending.get(key);
        if (old == null) {
            pending.put(key, new Entry(write, now));
            unsettled++;
            return;
        }
        // The same payload again is nothing new, unless the one that waits is only written when the record is gone.
        boolean same = Objects.equals(old.write.payload(), write.payload())
                && !(old.write.mode() == Mode.ENSURE && write.mode() == Mode.PUT);
        boolean creating = old.write.mode() == Mode.CREATE;
        switch (old.state) {
            case WAITING -> {
                if (same) return;
                if (creating && write.deletes()) { pending.remove(key); unsettled--; return; } // never stored: nothing to remove
                old.write = creating ? new Write(key, write.payload(), Mode.CREATE) : plain(write);
            }
            case IN_FLIGHT -> {
                if (same) return;
                // The one being written is not touched; this one is written after it.
                Entry next = new Entry(creating && !write.deletes() ? new Write(key, write.payload(), Mode.CREATE) : plain(write), now);
                next.createInherited = creating && !write.deletes();
                if (next.createInherited) next.inheritedFrom = old.write;
                pending.put(key, next);
                unsettled++;
            }
            case FAILED -> {
                if (creating && write.deletes()) { pending.remove(key); return; }
                if (!same) old.write = creating ? new Write(key, write.payload(), Mode.CREATE) : plain(write);
                old.state = State.WAITING; // handed over again: tried again now
                unsettled++;
            }
        }
    }

    /** Something else waited for the key, so storage cannot be assumed to hold this payload. */
    private static Write plain(Write write) {
        return write.mode() == Mode.ENSURE ? Write.put(write.key(), write.payload()) : write;
    }

    private void storeNow(List<Write> writes) {
        int written = 0;
        try {
            if (writes.size() > 1 && sink.transactional()) {
                sink.storeTogether(writes);
                written = writes.size();
                for (Write write : writes) sink.stored(write);
            } else {
                for (Write write : writes) {
                    if (sink.store(write)) written++;
                    sink.stored(write);
                }
            }
        } catch (RuntimeException | Error failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException(failure.getMessage(), failure);
        } finally {
            if (written > 0) synchronized (lock) { stored += written; batches++; }
        }
    }

    /** What waits for the key, or null when nothing does. */
    Pending peek(RecordKey key) {
        synchronized (lock) {
            Entry entry = pending.get(key);
            return entry == null ? null : new Pending(entry.write.payload());
        }
    }

    boolean waiting(RecordKey key) {
        synchronized (lock) { return pending.containsKey(key); }
    }

    /** True from a record's first attempt failing until something is stored again. */
    boolean failing() { return failing; }

    /**
     * True while the writer has been at one batch for longer than {@link #STUCK_AFTER_NANOS}: storage that neither
     * answers nor fails, as a database behind a dead connection does until its timeout. Nothing has failed yet, so
     * {@link #failing} does not say it.
     */
    boolean stuck() {
        synchronized (lock) { return longAtIt(); }
    }
    /**
     * With {@link #lock} held. A batch whose records are all settled is done, though the writer has not yet come back
     * to say so: without that, a writer just finished with a slow batch still counted as stuck for a moment.
     */
    private boolean longAtIt() {
        return busySinceNanos != 0 && unsettled > 0 && System.nanoTime() - busySinceNanos > stuckAfterNanos;
    }

    /** What {@link #failing()} or {@link #stuck()} is about, in words for the log. */
    String trouble() {
        synchronized (lock) {
            if (longAtIt())
                return "the writer has been at one batch for " + TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - busySinceNanos) + " ms";
            return failing ? "the last write failed and is being tried again" : "nothing is wrong now";
        }
    }

    boolean closed() {
        synchronized (lock) { return closed; }
    }

    boolean onWriterThread() {
        synchronized (lock) { return Thread.currentThread() == thread; }
    }

    Counts counts() {
        synchronized (lock) {
            int failed = 0;
            for (Entry entry : pending.values()) if (entry.state == State.FAILED) failed++;
            return new Counts(stored, batches, failedAttempts, pending.size() - failed, failed, longestQueue, longestWaitNanos);
        }
    }

    /** Tries the records that could not be stored again now, not after their wait. */
    void retryFailed() {
        synchronized (lock) {
            if (closing) return; // whoever closes stores them
            for (Entry entry : pending.values()) {
                if (entry.state != State.FAILED) continue;
                entry.state = State.WAITING;
                unsettled++;
            }
            lock.notifyAll();
        }
    }

    /**
     * Waits until nothing waits to be written or is being written, for at most the given time. Returns true when
     * everything handed over is stored; false when the time ran out or records that could not be stored are kept.
     */
    boolean awaitIdle(long millis) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis);
        synchronized (lock) {
            while (unsettled > 0 && !closed) {
                long left = deadline - System.nanoTime();
                if (left <= 0) return false;
                try {
                    lock.wait(Math.max(1, TimeUnit.NANOSECONDS.toMillis(left)));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return false;
                }
            }
            return pending.isEmpty();
        }
    }

    /** For tests: like {@link #awaitIdle}, but a record that could not be stored is thrown as its failure. */
    void drain(long millis) {
        if (awaitIdle(millis)) return;
        Throwable failure = null;
        synchronized (lock) {
            for (Entry entry : pending.values()) if (entry.state == State.FAILED) { failure = entry.failure; break; }
        }
        if (failure instanceof RuntimeException unchecked) throw unchecked;
        if (failure instanceof Error error) throw error;
        if (failure != null) throw new IllegalStateException(failure.getMessage(), failure);
        throw new IllegalStateException("The storage writer did not finish within " + millis + " ms");
    }

    /** For tests: while suspended the writer starts nothing new. */
    void suspend() {
        synchronized (lock) { suspended = true; }
    }

    void resume() {
        synchronized (lock) { suspended = false; lock.notifyAll(); }
    }

    /**
     * Runs the one step that makes a write take effect. The writer thread is refused once {@link #close} has given up
     * on it: from then on whoever closed stores what was left, and an older record arriving late would undo that.
     */
    void commit(IoStep step) throws Exception {
        synchronized (commitLock) {
            if (abandoned && onWriterThread()) throw new IllegalStateException("The storage writer was stopped; the store wrote what it held");
            step.run();
        }
    }

    private void ensureThread() {
        if (thread != null && thread.isAlive()) return;
        thread = new Thread(this::run, threadName);
        thread.setDaemon(true);
        thread.start();
    }

    private void run() {
        List<Entry> fresh = new ArrayList<>();
        List<Entry> retries = new ArrayList<>();
        while (true) {
            fresh.clear();
            retries.clear();
            synchronized (lock) {
                while (true) {
                    if (closed) return;
                    long now = System.nanoTime();
                    long nextRetry = Long.MAX_VALUE;
                    if (!suspended) for (Entry entry : pending.values()) {
                        // While closing, what failed is left for whoever closes: one more attempt, not two.
                        if (entry.state == State.FAILED && !closing) {
                            long due = entry.retryAtNanos - now;
                            if (due > 0) { nextRetry = Math.min(nextRetry, due); continue; }
                            entry.state = State.WAITING;
                            unsettled++;
                        }
                        if (entry.state == State.WAITING) (entry.attempts > 0 ? retries : fresh).add(entry);
                    }
                    if (!fresh.isEmpty() || !retries.isEmpty()) break;
                    if (closing) return;
                    try {
                        if (nextRetry == Long.MAX_VALUE) lock.wait();
                        else lock.wait(Math.max(1, TimeUnit.NANOSECONDS.toMillis(nextRetry)));
                    } catch (InterruptedException stop) {
                        if (closing) return;
                    }
                }
                for (Entry entry : fresh) entry.state = State.IN_FLIGHT;
                for (Entry entry : retries) entry.state = State.IN_FLIGHT;
                busySinceNanos = System.nanoTime();
            }
            // An entry is not changed while it is being written: a newer record for its key becomes a new entry.
            storeFresh(fresh);
            // What failed before is tried by itself, so that it cannot take a whole transaction down with it again.
            storeOneByOne(retries);
            synchronized (lock) { busySinceNanos = 0; }
        }
    }

    private void storeFresh(List<Entry> fresh) {
        if (fresh.size() > 1 && sink.transactional()) {
            List<Write> writes = new ArrayList<>(fresh.size());
            for (Entry entry : fresh) writes.add(entry.write);
            try {
                sink.storeTogether(writes);
                settle(fresh, null, fresh.size());
                return;
            } catch (Unavailable down) {
                settle(fresh, down, 0);
                return;
            } catch (Throwable together) {
                // None of it is stored. One by one, a record that cannot be written holds up only itself.
                logger.log(Level.WARNING, "[Persistence] Could not store " + fresh.size() + " records together; storing them one by one: " + message(together));
            }
        }
        storeOneByOne(fresh);
    }

    private void storeOneByOne(List<Entry> entries) {
        Unavailable down = null;
        for (Entry entry : entries) {
            Throwable failure = down;
            boolean written = false;
            if (failure == null) {
                try {
                    written = sink.store(entry.write);
                } catch (Unavailable unavailable) {
                    failure = down = unavailable;
                } catch (Throwable refused) {
                    failure = refused;
                }
            }
            settle(List.of(entry), failure, written ? 1 : 0);
        }
    }

    private void settle(List<Entry> entries, Throwable failure, int written) {
        if (failure == null) {
            for (Entry entry : entries) {
                try { sink.stored(entry.write); }
                catch (RuntimeException | Error exception) { logger.log(Level.WARNING, "[Persistence] Could not note " + entry.write.key() + " as stored", exception); }
            }
        }
        RecordKey firstNew = null;
        int newFailures = 0;
        int repeated = 0;
        List<String> recovered = null;
        synchronized (lock) {
            if (closed) return; // whoever closed has taken over everything that was left
            long now = System.nanoTime();
            if (written > 0) { batches++; stored += written; }
            for (Entry entry : entries) {
                unsettled--;
                RecordKey key = entry.write.key();
                Entry current = pending.get(key);
                if (failure == null) {
                    longestWaitNanos = Math.max(longestWaitNanos, now - entry.sinceNanos);
                    if (current == entry) {
                        pending.remove(key);
                    } else if (current != null && current.createInherited) {
                        current.write = new Write(key, current.write.payload(), Mode.PUT); // it exists now, and it is ours
                        current.createInherited = false;
                        current.inheritedFrom = null;
                    }
                    if (entry.attempts > 0) {
                        if (recovered == null) recovered = new ArrayList<>();
                        recovered.add(key + " after " + entry.attempts + " failed attempt(s)");
                    }
                } else {
                    failedAttempts++;
                    if (current != entry) continue; // a newer record waits for this key and is tried next
                    entry.state = State.FAILED;
                    entry.failure = failure;
                    entry.retryAtNanos = now + retryAfterNanos;
                    if (++entry.attempts == 1) { newFailures++; if (firstNew == null) firstNew = key; } else repeated++;
                }
            }
            // One record that cannot be written is not storage failing: only a record's first attempt says so, and
            // anything stored says otherwise.
            if (failure == null) failing = false;
            else if (newFailures > 0) failing = true;
            lock.notifyAll();
        }
        if (newFailures > 0) {
            logger.log(Level.SEVERE, "[Persistence] Could not store " + firstNew
                    + (newFailures > 1 ? " and " + (newFailures - 1) + " more record(s)" : "")
                    + "; kept in memory and tried again: " + message(failure), failure);
        }
        if (repeated > 0) {
            logger.warning("[Persistence] " + repeated + " record(s) still cannot be stored; kept in memory and tried again: " + message(failure));
        }
        if (recovered != null) logger.info("[Persistence] Stored " + String.join(", ", recovered) + ".");
    }

    private static String message(Throwable failure) {
        Throwable cause = failure.getCause() != null ? failure.getCause() : failure;
        return failure.getMessage() + (cause != failure && cause.getMessage() != null ? " (" + cause.getMessage() + ")" : "");
    }

    /**
     * Stops taking records for the writer thread and lets it finish for at most {@code waitMillis}. What is left then,
     * because the writer did not get to it or could not store it, is stored here on the calling thread. From now on
     * every record handed over is stored at once by whoever hands it over. Returns false when something was lost.
     *
     * <p>Nothing here waits for the server thread, so it may be called from it while the plugin is disabled.
     */
    boolean close(long waitMillis) {
        Thread writer;
        synchronized (lock) {
            if (closed) return true;
            closing = true;
            writer = thread;
            lock.notifyAll();
        }
        boolean inTime = true;
        if (writer != null && writer != Thread.currentThread()) {
            inTime = join(writer, waitMillis);
            if (!inTime) {
                writer.interrupt();
                join(writer, stopGraceMillis);
            }
        }
        // From here on the writer can no longer make anything take effect, so what it still holds can be stored
        // here without an older record of its arriving afterwards.
        synchronized (commitLock) { abandoned = true; }
        List<Write> left = new ArrayList<>();
        List<Write> fateOpen = new ArrayList<>();
        synchronized (lock) {
            closed = true;
            failing = false; // from here on a save that cannot be stored throws where it is made
            for (Entry entry : pending.values()) {
                left.add(entry.write);
                if (entry.inheritedFrom != null) fateOpen.add(entry.inheritedFrom);
            }
            pending.clear();
            unsettled = 0;
            lock.notifyAll();
        }
        // The writer was given up while it created these. Whether it got that far or not, what follows them is ours.
        for (Write write : fateOpen) sink.mayBeStored(write);
        if (!inTime) {
            logger.warning("[Persistence] The storage writer did not finish within " + waitMillis + " ms; storing the remaining "
                    + left.size() + " record(s) directly.");
        }
        return storeLeft(left) == 0;
    }

    private int storeLeft(List<Write> left) {
        if (left.isEmpty()) return 0;
        if (left.size() > 1 && sink.transactional()) {
            try {
                sink.storeTogether(left);
                for (Write write : left) sink.stored(write);
                synchronized (lock) { stored += left.size(); batches++; }
                return 0;
            } catch (Unavailable down) {
                // Storage that does not answer will not answer for the next record either: every further try would
                // hold the stopping server for one whole timeout, to lose the record all the same.
                synchronized (lock) { failedAttempts += left.size(); }
                logger.log(Level.SEVERE, "[Persistence] Storage cannot be reached while closing; " + left.size() + " record(s) are lost: " + message(down), down);
                return left.size();
            } catch (Exception | Error together) {
                logger.log(Level.WARNING, "[Persistence] Could not store the remaining " + left.size() + " records together; storing them one by one: " + message(together));
            }
        }
        int lost = 0;
        Unavailable down = null;
        for (Write write : left) {
            if (down != null) { lost++; continue; }
            try {
                boolean written = sink.store(write);
                sink.stored(write);
                if (written) synchronized (lock) { stored++; batches++; }
            } catch (Unavailable unavailable) {
                down = unavailable;
                lost++;
                logger.log(Level.SEVERE, "[Persistence] Storage cannot be reached while closing; " + write.key() + " and every record after it are lost: " + message(unavailable), unavailable);
            } catch (Exception | Error failure) {
                lost++;
                synchronized (lock) { failedAttempts++; }
                logger.log(Level.SEVERE, "[Persistence] " + write.key() + " could not be stored while closing and is lost: " + message(failure), failure);
            }
        }
        if (down != null) synchronized (lock) { failedAttempts += lost; }
        return lost;
    }

    private static boolean join(Thread writer, long millis) {
        try {
            writer.join(Math.max(1, millis));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
        return !writer.isAlive();
    }
}
