package obtuseloot.telemetry;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Runs telemetry file writes in submission order.
 *
 * <p>The live plugin uses {@link #background}: ability, lineage and generation code records telemetry on the game
 * thread, so the disk work happens elsewhere and a failed write is logged and counted instead of thrown into that code.
 * Offline tools use {@link #direct}: writes finish before the call returns and a failure reaches the caller.
 */
public final class TelemetryWriteQueue implements AutoCloseable {
    private static final int MAX_QUEUED_WRITES = 256;

    private final ThreadPoolExecutor executor;
    private final Logger logger;
    private final AtomicLong failedWrites = new AtomicLong();

    private TelemetryWriteQueue(ThreadPoolExecutor executor, Logger logger) {
        this.executor = executor;
        this.logger = logger;
    }

    public static TelemetryWriteQueue direct() {
        return new TelemetryWriteQueue(null, null);
    }

    public static TelemetryWriteQueue background(Logger logger) {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(MAX_QUEUED_WRITES), task -> {
                    Thread thread = new Thread(task, "ObtuseLoot-telemetry");
                    thread.setDaemon(true);
                    return thread;
                });
        return new TelemetryWriteQueue(executor, logger);
    }

    void submit(String what, Runnable write) {
        if (executor == null) {
            write.run();
            return;
        }
        try {
            executor.execute(() -> {
                try {
                    write.run();
                } catch (RuntimeException ex) {
                    failed(what, ex);
                }
            });
        } catch (RejectedExecutionException ex) {
            failed(what, ex);
        }
    }

    /** Logs the first failure and then every hundredth, so a full disk cannot flood the server log. */
    private void failed(String what, RuntimeException cause) {
        long count = failedWrites.incrementAndGet();
        if (count == 1 || count % 100 == 0) {
            logger.log(Level.WARNING, "[Telemetry] Could not write the " + what + " (" + count
                    + " telemetry writes lost since startup). Gameplay is unaffected.", cause);
        }
    }

    public long failedWrites() {
        return failedWrites.get();
    }

    /** Waits for everything submitted so far; returns false if that takes longer than {@code timeoutMs}. */
    boolean await(long timeoutMs) {
        if (executor == null) {
            return true;
        }
        CountDownLatch reached = new CountDownLatch(1);
        try {
            executor.execute(reached::countDown);
            return reached.await(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (RejectedExecutionException ex) {
            return executor.isTerminated();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Finishes queued writes for up to {@code timeoutMs}, then stops; returns false if some were abandoned. */
    boolean close(long timeoutMs) {
        if (executor == null) {
            return true;
        }
        executor.shutdown();
        try {
            if (executor.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) {
                return true;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        int abandoned = executor.shutdownNow().size();
        logger.warning("[Telemetry] Stopped with " + abandoned + " telemetry writes still queued.");
        return false;
    }

    @Override
    public void close() {
        close(5_000L);
    }
}
