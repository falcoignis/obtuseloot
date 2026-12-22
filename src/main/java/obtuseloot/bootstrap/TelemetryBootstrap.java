package obtuseloot.bootstrap;

import obtuseloot.telemetry.EcosystemHistoryArchive;
import obtuseloot.telemetry.EcosystemTelemetryEmitter;
import obtuseloot.telemetry.RollupStateHydrator;
import obtuseloot.telemetry.ScheduledEcosystemRollups;
import obtuseloot.telemetry.TelemetryAggregationAnalytics;
import obtuseloot.telemetry.TelemetryAggregationBuffer;
import obtuseloot.telemetry.TelemetryAggregationService;
import obtuseloot.telemetry.TelemetryFlushScheduler;
import obtuseloot.telemetry.TelemetryRollupSnapshotStore;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.logging.Logger;

public final class TelemetryBootstrap {
    /** At most 80 MiB of event history: the current file and four older ones. */
    private static final long ARCHIVE_MAX_BYTES = 16L * 1024L * 1024L;
    private static final int ARCHIVE_OLD_FILES = 4;

    private TelemetryBootstrap() {
    }

    public static void initialize(BootstrapContext context) {
        Logger logger = context.require(Logger.class);
        obtuseloot.evolution.params.EcosystemTuningProfile tuningProfile =
                context.require(obtuseloot.evolution.params.EcosystemTuningProfile.class);
        PluginPathLayout paths = context.require(PluginPathLayout.class);
        TelemetryAggregationBuffer telemetryBuffer = new TelemetryAggregationBuffer();
        EcosystemHistoryArchive telemetryArchive = new EcosystemHistoryArchive(paths.telemetryArchivePath(), ARCHIVE_MAX_BYTES, ARCHIVE_OLD_FILES);
        ScheduledEcosystemRollups scheduledRollups = new ScheduledEcosystemRollups(telemetryBuffer, tuningProfile.telemetryRollupIntervalMs());
        TelemetryRollupSnapshotStore snapshotStore = new TelemetryRollupSnapshotStore(paths.telemetrySnapshotPath());
        RollupStateHydrator hydrator = new RollupStateHydrator(snapshotStore, telemetryArchive, tuningProfile.telemetryRehydrateReplayWindowEvents(), logger);

        TelemetryAggregationService aggregationService = new TelemetryAggregationService(
                telemetryBuffer,
                telemetryArchive,
                scheduledRollups,
                tuningProfile.telemetryArchiveBatchSize(),
                snapshotStore,
                hydrator,
                obtuseloot.telemetry.TelemetryWriteQueue.background(logger));
        aggregationService.initializeFromHistory();
        logger.info("[Telemetry] initialization mode=" + aggregationService.initialization().mode()
                + ", replayedEvents=" + aggregationService.initialization().replayedEvents()
                + ", durationMs=" + aggregationService.initialization().durationMs());

        EcosystemTelemetryEmitter emitter = new EcosystemTelemetryEmitter(aggregationService);
        TelemetryAggregationAnalytics analytics = new TelemetryAggregationAnalytics(scheduledRollups);
        context.register(EcosystemTelemetryEmitter.class, emitter);
        context.register(TelemetryAggregationAnalytics.class, analytics);
    }

    public static BukkitTask scheduleFlushTask(JavaPlugin plugin,
                                               EcosystemTelemetryEmitter ecosystemTelemetryEmitter,
                                               long flushIntervalTicks) {
        return plugin.getServer().getScheduler().runTaskTimerAsynchronously(
                plugin,
                new TelemetryFlushScheduler(ecosystemTelemetryEmitter),
                flushIntervalTicks,
                flushIntervalTicks);
    }

}
