package obtuseloot.persistence;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/** The writer by itself, over storage that is a map and fails when the test says so. */
class WriteBehindTest {
    private static final Logger QUIET = Logger.getAnonymousLogger();
    static { QUIET.setUseParentHandlers(false); }

    /** What reached storage, in the order it did, and which thread brought it. */
    private static final class Storage implements WriteBehind.Sink {
        final Map<RecordKey, Object> records = Collections.synchronizedMap(new LinkedHashMap<>());
        final List<String> order = Collections.synchronizedList(new ArrayList<>());
        final List<List<RecordKey>> transactions = Collections.synchronizedList(new ArrayList<>());
        final List<String> threads = Collections.synchronizedList(new ArrayList<>());
        final List<WriteBehind.Write> acknowledged = Collections.synchronizedList(new ArrayList<>());
        volatile boolean transactional;
        volatile Predicate<WriteBehind.Write> refuses = write -> false;
        volatile Runnable beforeStore = () -> { };
        volatile Runnable afterStore = () -> { };
        final Map<RecordKey, Object> fateOpen = Collections.synchronizedMap(new LinkedHashMap<>());
        WriteBehind writer;

        @Override public boolean transactional() { return transactional; }

        @Override public void storeTogether(List<WriteBehind.Write> writes) throws Exception {
            for (WriteBehind.Write write : writes) if (refuses.test(write)) throw new IllegalStateException("refused " + write.key().id());
            beforeStore.run();
            writer.commit(() -> {
                for (WriteBehind.Write write : writes) apply(write);
                transactions.add(writes.stream().map(WriteBehind.Write::key).toList());
            });
        }

        @Override public boolean store(WriteBehind.Write write) throws Exception {
            if (refuses.test(write)) throw new IllegalStateException("refused " + write.key().id());
            beforeStore.run();
            if (write.mode() == WriteBehind.Mode.ENSURE && records.containsKey(write.key())) return false;
            if (write.mode() == WriteBehind.Mode.CREATE && records.containsKey(write.key())
                    && !records.get(write.key()).equals(fateOpen.get(write.key()))) {
                throw new IllegalStateException("exists " + write.key().id());
            }
            writer.commit(() -> {
                apply(write);
                transactions.add(List.of(write.key()));
            });
            afterStore.run();
            return true;
        }

        @Override public void mayBeStored(WriteBehind.Write write) { fateOpen.put(write.key(), write.payload()); }

        private void apply(WriteBehind.Write write) {
            threads.add(Thread.currentThread().getName());
            order.add(write.key().id() + "=" + write.payload());
            if (write.deletes()) records.remove(write.key()); else records.put(write.key(), write.payload());
        }

        @Override public void stored(WriteBehind.Write write) { acknowledged.add(write); }
    }

    private final Storage storage = new Storage();
    private WriteBehind writer;

    private WriteBehind writer(long retryAfterMillis) {
        writer = new WriteBehind(storage, QUIET, "test-writer", TimeUnit.MILLISECONDS.toNanos(retryAfterMillis), 200);
        storage.writer = writer;
        return writer;
    }

    @AfterEach void stop() {
        storage.refuses = write -> false;
        if (writer != null) writer.close(2_000);
    }

    private static RecordKey key(String id) { return new RecordKey(RecordKey.Kind.LINEAGE, id); }
    private static WriteBehind.Write put(String id, String payload) { return WriteBehind.Write.put(key(id), payload); }

    @Test void recordsAreStoredInTheOrderTheirKeysWereHandedOverAndANewerOneReplacesAnOlderOneThatWaits() {
        var writer = writer(60_000);
        writer.suspend();
        writer.submit(put("a", "1"));
        writer.submit(put("b", "1"));
        writer.submit(put("a", "2"));
        writer.submit(put("c", "1"));
        writer.submit(put("a", "3"));
        assertEquals(3, writer.counts().waiting(), "one record waits for each key");
        assertTrue(storage.order.isEmpty());
        writer.resume();
        writer.drain(5_000);
        assertEquals(List.of("a=3", "b=1", "c=1"), storage.order, "a kept its place and was written once, with its newest payload");
        assertEquals(3, writer.counts().stored());
        assertEquals(3, writer.counts().longestQueue());
        assertEquals(0, writer.counts().waiting());
        assertTrue(storage.threads.stream().allMatch("test-writer"::equals));
    }

    @Test void aWriterThatHasBeenAtOneBatchTooLongCountsAsStuckUntilTheBatchIsDone() throws Exception {
        var writer = writer(60_000);
        writer.stuckAfter(TimeUnit.MILLISECONDS.toNanos(20));
        assertFalse(writer.stuck(), "a writer with nothing to do is not stuck");
        var writing = new CountDownLatch(1);
        var mayFinish = new CountDownLatch(1);
        storage.beforeStore = () -> { writing.countDown(); await(mayFinish); };
        writer.submit(put("a", "1"));
        assertTrue(writing.await(5, TimeUnit.SECONDS));
        Thread.sleep(60);
        assertTrue(writer.stuck(), "storage has neither answered nor failed");
        assertFalse(writer.failing(), "and nothing has failed");
        mayFinish.countDown();
        writer.drain(5_000);
        assertFalse(writer.stuck());
        assertEquals("1", storage.records.get(key("a")));
    }

    @Test void aRecordHandedOverWhileItsKeyIsBeingWrittenIsWrittenAfterIt() throws Exception {
        var writer = writer(60_000);
        var writing = new CountDownLatch(1);
        var mayFinish = new CountDownLatch(1);
        storage.beforeStore = () -> { writing.countDown(); await(mayFinish); };
        writer.submit(put("a", "old"));
        assertTrue(writing.await(5, TimeUnit.SECONDS));
        writer.submit(put("a", "new"));
        assertEquals("new", writer.peek(key("a")).payload(), "a read meanwhile gets the newest");
        storage.beforeStore = () -> { };
        mayFinish.countDown();
        writer.drain(5_000);
        assertEquals(List.of("a=old", "a=new"), storage.order);
        assertEquals("new", storage.records.get(key("a")));
        assertNull(writer.peek(key("a")), "nothing waits once it is stored");
    }

    @Test void whatWaitsIsWhatAReadGetsAndARemovalWaitsTheSameWay() {
        var writer = writer(60_000);
        storage.records.put(key("gone"), "stored");
        writer.suspend();
        assertNull(writer.peek(key("a")), "nothing waits: storage holds the truth");
        writer.submit(put("a", "1"));
        writer.submit(WriteBehind.Write.delete(key("gone")));
        assertEquals("1", writer.peek(key("a")).payload());
        assertFalse(writer.peek(key("a")).deleted());
        assertTrue(writer.peek(key("gone")).deleted(), "the record is still in storage, but a read must not see it");
        assertEquals("stored", storage.records.get(key("gone")));
        writer.resume();
        writer.drain(5_000);
        assertFalse(storage.records.containsKey(key("gone")));
        assertNull(writer.peek(key("gone")));
        // Saved again after its removal: the newest thing said about a key is what happens to it.
        writer.suspend();
        writer.submit(WriteBehind.Write.delete(key("a")));
        writer.submit(put("a", "back"));
        writer.resume();
        writer.drain(5_000);
        assertEquals("back", storage.records.get(key("a")));
    }

    @Test void aWriteThatFailsIsKeptAndStoredOnceStorageTakesItAgain() throws Exception {
        var writer = writer(25);
        var attempts = new AtomicInteger();
        storage.refuses = write -> write.key().id().equals("a") && attempts.incrementAndGet() <= 2;
        writer.submit(put("a", "1"));
        writer.submit(put("b", "1"));
        // Nobody asks again: the writer tries by itself after its wait.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!storage.records.containsKey(key("a")) && System.nanoTime() < deadline) Thread.sleep(5);
        writer.drain(5_000);
        assertEquals("1", storage.records.get(key("a")));
        assertEquals("1", storage.records.get(key("b")), "the other record was not held up");
        assertEquals(3, attempts.get());
        assertEquals(2, writer.counts().failedAttempts());
        assertEquals(0, writer.counts().failed());
        assertFalse(writer.failing());
        assertEquals(2, storage.acknowledged.size(), "only what is stored is acknowledged");
    }

    @Test void aWriteThatKeepsFailingKeepsItsPayloadAndIsReportedAndTakesANewerPayload() {
        var writer = writer(60_000);
        storage.refuses = write -> write.key().id().equals("a");
        writer.submit(put("a", "1"));
        var failure = assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals("refused a", failure.getMessage());
        assertTrue(writer.failing());
        assertEquals("1", writer.peek(key("a")).payload(), "a read still gets what could not be written");
        assertEquals(1, writer.counts().failed());
        assertFalse(writer.awaitIdle(50), "not everything is stored");
        // Asked to try again, and handed a newer payload: each is one more attempt, and the newest payload is kept.
        writer.retryFailed();
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        writer.submit(put("a", "2"));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals("2", writer.peek(key("a")).payload());
        assertEquals(3, writer.counts().failedAttempts());
        assertTrue(storage.records.isEmpty());
        // Something else is stored meanwhile: one stuck record is not storage failing.
        writer.submit(put("b", "1"));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals("1", storage.records.get(key("b")));
        assertFalse(writer.failing());
        // Closing tries once more, and says that the record is lost when that fails too.
        assertFalse(writer.close(2_000));
        storage.refuses = write -> false;
    }

    @Test void recordsHandedOverTogetherAreOneTransactionAndFallBackToOneEachWhenItCannotBeKept() {
        var writer = writer(60_000);
        storage.transactional = true;
        writer.submitTogether(List.of(put("a", "1"), put("b", "1"), put("c", "1")));
        writer.drain(5_000);
        assertEquals(List.of(List.of(key("a"), key("b"), key("c"))), storage.transactions);
        assertEquals(1, writer.counts().batches());
        assertEquals(3, writer.counts().stored());
        // One of the next three cannot be written: none of the transaction is kept, then each is tried alone.
        storage.transactions.clear();
        storage.refuses = write -> write.key().id().equals("b") && write.payload().equals("2");
        writer.submitTogether(List.of(put("a", "2"), put("b", "2"), put("c", "2")));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals(List.of(List.of(key("a")), List.of(key("c"))), storage.transactions);
        assertEquals("2", storage.records.get(key("a")));
        assertEquals("1", storage.records.get(key("b")), "the refused record is unchanged in storage");
        assertEquals("2", storage.records.get(key("c")));
        assertEquals("2", writer.peek(key("b")).payload(), "and kept by the writer");
        // What failed is tried alone from then on, so it cannot take another transaction down with it.
        storage.transactions.clear();
        writer.submitTogether(List.of(put("a", "3"), put("b", "2"), put("c", "3")));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals(List.of(List.of(key("a"), key("c"))), storage.transactions);
        storage.refuses = write -> false;
        writer.retryFailed();
        writer.drain(5_000);
        assertEquals("2", storage.records.get(key("b")));
    }

    @Test void whenStorageCannotBeReachedTheOtherRecordsAreNotTriedOneAfterAnother() {
        var writer = writer(60_000);
        storage.transactional = true;
        var attempts = new AtomicInteger();
        storage.refuses = write -> { attempts.incrementAndGet(); throw new WriteBehind.Unavailable("down", null); };
        writer.submitTogether(List.of(put("a", "1"), put("b", "1"), put("c", "1")));
        assertThrows(WriteBehind.Unavailable.class, () -> writer.drain(5_000));
        assertEquals(1, attempts.get(), "one attempt showed that storage is down");
        assertEquals(3, writer.counts().failed());
        assertTrue(writer.failing());
        storage.refuses = write -> false;
        writer.retryFailed();
        writer.drain(5_000);
        assertEquals(3, storage.records.size());
        assertFalse(writer.failing());
    }

    @Test void aNewRecordIsNeverWrittenOverAnExistingOneAndWhatFollowsItIsHeldBackToo() {
        var writer = writer(60_000);
        storage.records.put(key("taken"), "someone else's");
        writer.submit(new WriteBehind.Write(key("taken"), "mine", WriteBehind.Mode.CREATE));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        writer.submit(put("taken", "mine, changed"));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        assertEquals("someone else's", storage.records.get(key("taken")), "a later save of the same item must not replace it either");
        // A new record that does go in is an ordinary record afterwards.
        writer.submit(new WriteBehind.Write(key("fresh"), "1", WriteBehind.Mode.CREATE));
        writer.submit(put("fresh", "2"));
        writer.awaitIdle(5_000);
        assertEquals("2", storage.records.get(key("fresh")));
        // A record believed to be stored is written only if it is gone.
        long stored = writer.counts().stored();
        writer.submit(new WriteBehind.Write(key("fresh"), "2", WriteBehind.Mode.ENSURE));
        writer.awaitIdle(5_000);
        assertEquals(stored, writer.counts().stored());
        storage.records.remove(key("fresh"));
        writer.submit(new WriteBehind.Write(key("fresh"), "2", WriteBehind.Mode.ENSURE));
        writer.awaitIdle(5_000);
        assertEquals("2", storage.records.get(key("fresh")));
    }

    @Test void closingStoresWhatTheWriterDidNotGetToOnTheThreadThatCloses() {
        var writer = writer(60_000);
        storage.transactional = true;
        writer.suspend(); // the writer gets to nothing
        writer.submit(put("a", "1"));
        writer.submit(put("b", "1"));
        writer.submit(put("a", "2"));
        assertTrue(writer.close(1_000));
        assertEquals(List.of("a=2", "b=1"), storage.order);
        assertEquals(List.of(List.of(key("a"), key("b"))), storage.transactions, "as one transaction");
        assertTrue(storage.threads.stream().allMatch(Thread.currentThread().getName()::equals));
        assertEquals(2, writer.counts().stored());
        // From then on a save is stored before it returns, and throws when it cannot be.
        writer.submit(put("c", "1"));
        assertEquals("1", storage.records.get(key("c")));
        assertNull(writer.peek(key("c")));
        storage.refuses = write -> write.key().id().equals("d");
        assertThrows(IllegalStateException.class, () -> writer.submit(put("d", "1")));
        assertThrows(IllegalStateException.class, () -> writer.submitTogether(List.of(put("e", "1"), put("d", "1"))));
        assertFalse(storage.records.containsKey(key("e")), "all or none");
        assertTrue(writer.awaitIdle(10));
    }

    /** A stopping server must not wait one timeout per record for storage that does not answer. */
    @Test void closingTriesStorageThatCannotBeReachedOnceAndNotOncePerRecord() {
        for (boolean transactional : new boolean[] {true, false}) {
            storage.records.clear();
            var writer = writer(60_000);
            storage.transactional = transactional;
            var attempts = new AtomicInteger();
            storage.refuses = write -> { attempts.incrementAndGet(); throw new WriteBehind.Unavailable("down", null); };
            for (String name : List.of("a", "b", "c", "d")) writer.submit(put(name, "1"));
            assertThrows(WriteBehind.Unavailable.class, () -> writer.drain(5_000));
            int before = attempts.get();
            assertFalse(writer.close(1_000), "the records are lost, and closing says so");
            assertEquals(1, attempts.get() - before, "transactional " + transactional + ": one try while closing");
            assertTrue(storage.records.isEmpty());
        }
    }

    @Test void closingStoresWhatFailedBeforeOnceMore() {
        var writer = writer(60_000);
        storage.refuses = write -> true;
        writer.submit(put("a", "1"));
        assertThrows(IllegalStateException.class, () -> writer.drain(5_000));
        storage.refuses = write -> false;
        assertTrue(writer.close(1_000));
        assertEquals("1", storage.records.get(key("a")));
    }

    @Test void aWriterThatHangsIsGivenUpAndCannotBringAnOlderRecordAfterwards() throws Exception {
        var writer = writer(60_000);
        var writing = new CountDownLatch(1);
        var mayFinish = new CountDownLatch(1);
        storage.beforeStore = () -> {
            if (!Thread.currentThread().getName().equals("test-writer")) return;
            writing.countDown();
            try { mayFinish.await(); } catch (InterruptedException ignored) { awaitUninterruptibly(mayFinish); }
        };
        writer.submit(put("a", "old"));
        assertTrue(writing.await(5, TimeUnit.SECONDS));
        writer.submit(put("a", "new"));
        writer.submit(put("b", "1"));
        long start = System.nanoTime();
        assertTrue(writer.close(100), "everything was stored, by the thread that closed");
        assertTrue(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start) < 3_000, "closing does not wait for the writer for good");
        assertEquals("new", storage.records.get(key("a")));
        assertEquals("1", storage.records.get(key("b")));
        // The writer wakes up at last. Its old record must not land on top of the new one.
        mayFinish.countDown();
        Thread.sleep(200);
        assertEquals("new", storage.records.get(key("a")));
        assertEquals(List.of("a=new", "b=1"), storage.order);
    }

    /** The writer stored a new record and hung before it could say so; a newer save of that item waited behind it. */
    @Test void aNewRecordWhoseWriterWasGivenUpDoesNotGetItsOwnLaterSaveRefused() throws Exception {
        var writer = writer(60_000);
        var storedIt = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        storage.afterStore = () -> {
            storedIt.countDown();
            try { release.await(); } catch (InterruptedException ignored) { /* stays hung for the test */ }
            try { release.await(20, TimeUnit.SECONDS); } catch (InterruptedException ignored) { }
        };
        writer.submit(new WriteBehind.Write(key("born"), "as born", WriteBehind.Mode.CREATE));
        assertTrue(storedIt.await(5, TimeUnit.SECONDS));
        storage.afterStore = () -> { };
        writer.submit(put("born", "after its first use"));
        // Someone else's record under a key is still never replaced, hung writer or not.
        storage.records.put(key("taken"), "someone else's");
        writer.submit(new WriteBehind.Write(key("taken"), "mine", WriteBehind.Mode.CREATE));
        assertFalse(writer.close(100), "the record that would replace someone else's is refused, and said to be lost");
        assertEquals("after its first use", storage.records.get(key("born")));
        assertEquals("someone else's", storage.records.get(key("taken")));
        release.countDown();
    }

    @Test void waitingForTheWriterIsBounded() throws Exception {
        var writer = writer(60_000);
        var mayFinish = new CountDownLatch(1);
        storage.beforeStore = () -> await(mayFinish);
        writer.submit(put("a", "1"));
        long start = System.nanoTime();
        assertFalse(writer.awaitIdle(100));
        long waited = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
        assertTrue(waited >= 90 && waited < 2_000, "waited " + waited + " ms");
        mayFinish.countDown();
        assertTrue(writer.awaitIdle(5_000));
        assertTrue(writer.counts().longestWaitNanos() >= TimeUnit.MILLISECONDS.toNanos(90));
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void awaitUninterruptibly(CountDownLatch latch) {
        while (true) {
            try {
                latch.await();
                return;
            } catch (InterruptedException again) {
                // keep waiting: this stands for a write the thread cannot be woken from
            }
        }
    }
}
