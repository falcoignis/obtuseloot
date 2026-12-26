package obtuseloot.persistence;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** What is read ahead is bounded, used once, and never older than what was saved since. */
class ReadAheadTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }

    private final Map<RecordKey, Object> storage = new ConcurrentHashMap<>();
    private final StorageCounters counters = new StorageCounters();
    private final WriteBehind writer = new WriteBehind(new WriteBehind.Sink() {
        @Override public boolean transactional() { return false; }
        @Override public void storeTogether(List<WriteBehind.Write> writes) { writes.forEach(this::store); }
        @Override public boolean store(WriteBehind.Write write) {
            if (write.deletes()) storage.remove(write.key()); else storage.put(write.key(), write.payload());
            return true;
        }
    }, QUIET, "test-writer");

    private static RecordKey key(int id) { return new RecordKey(RecordKey.Kind.ITEM_PROFILE, "item-" + id); }

    @Test void itKeepsNoMoreThanItsLimitAndDropsWhatWasReadLongestAgo() throws Exception {
        var readAhead = new ReadAhead(8);
        var keys = new ArrayList<RecordKey>();
        for (int i = 0; i < 100; i++) { keys.add(key(i)); storage.put(key(i), "payload " + i); }
        readAhead.fetch(keys, writer, storage::get, counters).get(10, TimeUnit.SECONDS);
        assertEquals(8, readAhead.size());
        assertNull(readAhead.take(key(0)), "read first, dropped first");
        assertEquals("payload 99", readAhead.take(key(99)));
        assertNull(readAhead.take(key(99)), "taken once");
        assertEquals(7, readAhead.size());
        assertEquals(100, counters.snapshot(writer.counts(), readAhead.size()).fetched());
        assertEquals(2048, ReadAhead.WARM_RECORDS);
        readAhead.close();
        assertEquals(0, readAhead.size());
        readAhead.fetch(keys, writer, storage::get, counters).get(10, TimeUnit.SECONDS);
        assertEquals(0, readAhead.size(), "nothing is read ahead once it is closed");
        writer.close(1_000);
    }

    @Test void aRecordSavedWhileItWasBeingReadIsNotKept() throws Exception {
        var readAhead = new ReadAhead(8);
        storage.put(key(1), "old");
        var reading = new CountDownLatch(1);
        var mayFinish = new CountDownLatch(1);
        var fetched = readAhead.fetch(List.of(key(1)), writer, key -> {
            Object old = storage.get(key);
            reading.countDown();
            try { mayFinish.await(10, TimeUnit.SECONDS); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            return old; // what storage held before the save below
        }, counters);
        assertTrue(reading.await(10, TimeUnit.SECONDS));
        // What a store does when a record is saved: hand it over, then throw away what was or is being read.
        writer.submit(WriteBehind.Write.put(key(1), "new"));
        readAhead.invalidate(key(1));
        writer.drain(5_000);
        mayFinish.countDown();
        fetched.get(10, TimeUnit.SECONDS);
        assertNull(readAhead.take(key(1)), "the old record must not be answered after the new one was saved");
        assertEquals("new", storage.get(key(1)));
        writer.close(1_000);
    }

    @Test void aRecordThatWaitsToBeWrittenIsNotReadAndAMissingOneIsRemembered() throws Exception {
        var readAhead = new ReadAhead(8);
        var reads = new AtomicInteger();
        writer.suspend();
        writer.submit(WriteBehind.Write.put(key(1), "waiting"));
        readAhead.fetch(List.of(key(1), key(2)), writer, key -> { reads.incrementAndGet(); return storage.get(key); }, counters)
                .get(10, TimeUnit.SECONDS);
        assertEquals(1, reads.get(), "only the record nothing waits for was read");
        assertNull(readAhead.take(key(1)));
        assertSame(ReadAhead.ABSENT, readAhead.take(key(2)), "storage was asked and has none: that is an answer too");
        // A read that fails keeps nothing and does not stop the others.
        readAhead.fetch(List.of(key(3), key(4)), writer, key -> {
            if (key.equals(key(3))) throw new IllegalStateException("unreadable");
            return "four";
        }, counters).get(10, TimeUnit.SECONDS);
        assertNull(readAhead.take(key(3)));
        assertEquals("four", readAhead.take(key(4)));
        writer.resume();
        writer.close(1_000);
    }
}
