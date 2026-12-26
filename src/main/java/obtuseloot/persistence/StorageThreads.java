package obtuseloot.persistence;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.logging.Logger;

/**
 * What the file store and the database store share: the writer thread, the records read ahead, the counters, and
 * the rules that tie them together.
 *
 * <p>A save hands its record to the writer and returns. A read asks, in this order, what waits to be written, what
 * was read ahead, and only then storage itself, on the thread that reads. So a read always returns the newest record
 * that was saved, whether or not it is stored yet.
 */
final class StorageThreads {
    /** How long {@link PlayerStateStore#flushPendingWrites} lets the writer finish before it stores what is left itself. */
    static final long CLOSE_WAIT_MILLIS = 10_000;
    /** How long a test waits for the writer in {@link PlayerStateStore#drain}. */
    private static final long DRAIN_MILLIS = 30_000;

    /**
     * The stores that are open. A server has one. Tests have many, and close through this what they left open, so
     * that no writer thread is still writing into a folder the test is done with.
     */
    private static final java.util.Set<StorageThreads> OPEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private final WriteBehind writer;
    private final ReadAhead readAhead = new ReadAhead();
    private final StorageCounters counters = new StorageCounters();
    private final WrittenPayloads storedProfiles = new WrittenPayloads();
    private final Logger logger;
    /** The saves the calling thread is collecting to hand over as one batch. */
    private final ThreadLocal<List<WriteBehind.Write>> collecting = new ThreadLocal<>();

    StorageThreads(WriteBehind.Sink sink, Logger logger) {
        this.logger = logger;
        this.writer = new WriteBehind(new WriteBehind.Sink() {
            @Override public boolean transactional() { return sink.transactional(); }
            @Override public void storeTogether(List<WriteBehind.Write> writes) throws Exception { sink.storeTogether(writes); }
            @Override public boolean store(WriteBehind.Write write) throws Exception { return sink.store(write); }
            @Override public void mayBeStored(WriteBehind.Write write) { sink.mayBeStored(write); }
            @Override public void stored(WriteBehind.Write write) {
                if (write.key().kind() != RecordKey.Kind.ITEM_PROFILE) return;
                if (write.payload() instanceof String payload) storedProfiles.remember(write.key().id(), payload);
                else storedProfiles.forget(write.key().id());
            }
        }, logger, "ObtuseLoot-Persistence");
        OPEN.add(this);
    }

    /** For tests: closes every store that is still open. */
    static void closeOpen() {
        for (StorageThreads open : List.copyOf(OPEN)) open.close();
    }

    WriteBehind writer() { return writer; }

    ReadAhead readAhead() { return readAhead; }

    StorageCounters counters() { return counters; }

    /** Hands the record to the writer, or adds it to the batch the calling thread is collecting. */
    void save(WriteBehind.Write write) {
        List<WriteBehind.Write> batch = collecting.get();
        if (batch != null) {
            batch.add(write);
            return;
        }
        handOver(List.of(write));
    }

    /**
     * Saves an item profile unless storage holds exactly this payload already. An unchanged item is saved from more
     * than one place, and a periodic save covers every loaded item. With {@code ensureStored} the writer still looks
     * whether the unchanged record is there, and writes it if it is gone.
     */
    void saveProfile(RecordKey key, String payload, boolean ensureStored) {
        if (!handedOver(key) && storedProfiles.holds(key.id(), payload)) {
            if (ensureStored) save(new WriteBehind.Write(key, payload, WriteBehind.Mode.ENSURE));
            return;
        }
        save(WriteBehind.Write.put(key, payload));
    }

    private boolean handedOver(RecordKey key) {
        List<WriteBehind.Write> batch = collecting.get();
        if (batch != null) for (WriteBehind.Write write : batch) if (write.key().equals(key)) return true;
        return writer.waiting(key);
    }

    private void handOver(List<WriteBehind.Write> writes) {
        // A closed store writes where the save is made. That is shutdown, which is not counted; should it ever be
        // the server thread in play, the counters must show it.
        if (writer.closed()) counters.io("write-after-close", () -> { writer.submitTogether(writes); return null; });
        else writer.submitTogether(writes);
        // After, not before: a read ahead that began earlier now finds either the record waiting or its own claim
        // gone, and in both cases keeps nothing older than this.
        for (WriteBehind.Write write : writes) readAhead.invalidate(write.key());
    }

    /**
     * Runs {@code saves} and hands over what they saved as one batch, which a database stores as one transaction.
     * If {@code saves} throws, nothing of it is handed over.
     */
    void asOneTransaction(Runnable saves) {
        if (collecting.get() != null) {
            saves.run();
            return;
        }
        List<WriteBehind.Write> batch = new ArrayList<>();
        collecting.set(batch);
        try {
            saves.run();
        } finally {
            collecting.remove();
        }
        handOver(batch);
    }

    /** Like {@link #asOneTransaction}, but what was saved before {@code saves} threw is handed over all the same. */
    void asOneBatch(Runnable saves) {
        if (collecting.get() != null || writer.closed()) {
            saves.run();
            return;
        }
        List<WriteBehind.Write> batch = new ArrayList<>();
        collecting.set(batch);
        try {
            saves.run();
        } finally {
            collecting.remove();
            handOver(batch);
        }
    }

    /**
     * The newest record for the key: what waits to be written, else what was read ahead, else what {@code storage}
     * reads now on the calling thread. Null when there is none, or when its removal waits to be written.
     */
    Object read(RecordKey key, String kind, Function<RecordKey, Object> storage) {
        List<WriteBehind.Write> batch = collecting.get();
        if (batch != null) {
            for (int index = batch.size() - 1; index >= 0; index--) {
                if (batch.get(index).key().equals(key)) return batch.get(index).payload();
            }
        }
        WriteBehind.Pending pending = writer.peek(key);
        if (pending != null) return pending.payload();
        Object warm = readAhead.take(key);
        if (warm != null) {
            counters.warmHit();
            return warm == ReadAhead.ABSENT ? null : warm;
        }
        return counters.io(kind, () -> storage.apply(key));
    }

    /** Reads one record ahead of its use on the calling thread, which must not be the server thread. */
    void fetchHere(RecordKey key, Function<RecordKey, Object> storage) {
        readAhead.fetchHere(key, writer, storage, counters);
    }

    /** Reads records ahead of their use on the loader thread. */
    CompletableFuture<Void> fetch(Collection<RecordKey> keys, Function<RecordKey, Object> storage) {
        return readAhead.fetch(keys, writer, storage, counters);
    }

    boolean awaitWrites(long millis) {
        return counters.waited(() -> writer.awaitIdle(millis));
    }

    void drain() {
        writer.drain(DRAIN_MILLIS);
    }

    StorageCounters.Snapshot snapshot() {
        return counters.snapshot(writer.counts(), readAhead.size());
    }

    /** Stores everything handed over, on the writer thread while it finishes in time and here for what is left. */
    void close() {
        OPEN.remove(this);
        readAhead.close();
        if (writer.closed()) return;
        if (writer.close(CLOSE_WAIT_MILLIS)) logger.info("[Persistence] Pending writes flushed successfully.");
        else logger.severe("[Persistence] Not everything could be stored while closing; see the records named above.");
    }
}
