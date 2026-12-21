package obtuseloot.commands;

import obtuseloot.ObtuseLoot;
import obtuseloot.analytics.InteractionHeatmapExporter;
import obtuseloot.bootstrap.PluginPathLayout;
import obtuseloot.analytics.TraitInteractionAnalyzer;
import obtuseloot.analytics.TraitInteractionReportWriter;
import obtuseloot.artifacts.Artifact;
import obtuseloot.dashboard.DashboardMetrics;
import obtuseloot.dashboard.DashboardService;
import obtuseloot.ecosystem.EcosystemHealthMonitor;
import obtuseloot.ecosystem.ProductionSafetySnapshot;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DashboardCommandExecutor implements CommandExecutor, TabCompleter {
    private final ObtuseLoot plugin;
    private final ObtuseLootCommand delegate;
    private final DashboardService dashboardService;
    private final PluginPathLayout paths;

    private static final String PERMISSION_INFO = "obtuseloot.info";
    private static final String PERMISSION_ADMIN = "obtuseloot.admin";

    private DumpCooldownTracker dumpCooldown = null; // lazily initialised after plugin config is available

    public DashboardCommandExecutor(ObtuseLoot plugin,
                                    ObtuseLootCommand delegate,
                                    DashboardService dashboardService,
                                    PluginPathLayout paths) {
        this.plugin = plugin;
        this.delegate = delegate;
        this.dashboardService = dashboardService;
        this.paths = paths;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        try {
            return dispatch(sender, command, label, args);
        } catch (obtuseloot.persistence.PlayerStateLoadException ex) {
            // The guard already logged the cause; abort without creating or replacing anything for that player.
            sender.sendMessage("§cArtifact data for that player can't be read right now, so nothing was changed. Try again shortly.");
            return true;
        }
    }

    private boolean dispatch(CommandSender sender, Command command, String label, String[] args) {
        if (isDebugDashboardCommand(args)) {
            return handleDebugDashboard(sender);
        }
        if (isEcosystemDump(args)) {
            // Writes a file on the server, so it is an admin action.
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                sender.sendMessage("§cYou do not have permission: " + PERMISSION_ADMIN);
                return true;
            }
            return handleEcosystemDump(sender);
        }
        if (isEcosystemResetMetrics(args)) {
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                sender.sendMessage("§cYou do not have permission: " + PERMISSION_ADMIN);
                return true;
            }
            return handleEcosystemResetMetrics(sender);
        }
        if (isDashboardCommand(args)) {
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                sender.sendMessage("§cYou do not have permission: " + PERMISSION_ADMIN);
                return true;
            }
            handleEcosystemHealth(sender, true);
            return true;
        }
        if (isEcosystemDashboardCommand(args)) {
            if (!sender.hasPermission(PERMISSION_INFO)) {
                sender.sendMessage("§cYou do not have permission: " + PERMISSION_INFO);
                return true;
            }
            handleEcosystemHealth(sender, canSeeServerPaths(sender));
            return true;
        }
        if (isEcosystemMapSummary(args)) {
            if (!sender.hasPermission(PERMISSION_ADMIN)) {
                sender.sendMessage("§cYou do not have permission: " + PERMISSION_ADMIN);
                return true;
            }
            sender.sendMessage("§dTrait interaction map: §f" + paths.traitInteractionHeatmap());
            return true;
        }

        return delegate.onCommand(sender, command, label, args);
    }

    private boolean handleDebugDashboard(CommandSender sender) {
        if (!DebugCommand.canUseDebug(sender)) {
            sender.sendMessage("§cYou do not have permission: " + DebugCommand.PERMISSION_DEBUG);
            return true;
        }

        try {
            regenerateHeatmapAndReport();
            Path output = dashboardService.regenerateDashboard();
            sender.sendMessage("§aDashboard regenerated at: §f" + output);
            sender.sendMessage("§aHeatmap regenerated at: §f" + paths.traitInteractionHeatmap());
        } catch (IOException exception) {
            sender.sendMessage("§cFailed to regenerate dashboard: " + exception.getMessage());
        }
        return true;
    }

    private boolean handleEcosystemDump(CommandSender sender) {
        EcosystemHealthMonitor monitor = plugin.getEcosystemHealthMonitor();
        if (monitor == null) {
            sender.sendMessage("§cEcosystem health monitor is not available.");
            return true;
        }

        if (dumpCooldown == null) {
            dumpCooldown = new DumpCooldownTracker(
                    monitor.guards().config().dumpCooldownMs(),
                    System::currentTimeMillis);
        }
        if (!dumpCooldown.tryExecute()) {
            sender.sendMessage(String.format(Locale.ROOT,
                    "§cEcosystem dump is on cooldown. Try again in %.1fs.",
                    dumpCooldown.remainingMs() / 1000.0));
            return true;
        }

        ProductionSafetySnapshot snap = monitor.captureSnapshot();
        String json = snap.toJson();

        // Write to analytics directory as well
        Path dumpPath = paths.safetyDumpPath();
        try {
            Files.createDirectories(dumpPath.getParent());
            Files.writeString(dumpPath, json);
            sender.sendMessage("§aSafety snapshot written to: §f" + dumpPath);
        } catch (IOException ex) {
            sender.sendMessage("§cFailed to write dump file: " + ex.getMessage());
        }

        // Send abbreviated output to chat (full JSON can be large)
        sender.sendMessage("§d=== Ecosystem Safety Dump ===");
        sender.sendMessage("§7Timestamp: §f" + java.time.Instant.ofEpochMilli(snap.timestampMs()));
        sender.sendMessage(String.format(Locale.ROOT, "§7Diversity Index: §f%.4f", snap.diversityIndex()));
        sender.sendMessage(String.format(Locale.ROOT, "§7Avg Pool Size:   §f%.2f", snap.averageCandidatePoolSize()));
        sender.sendMessage(String.format(Locale.ROOT, "§7Window Fill:     §f%d", snap.windowFill()));
        if (!snap.activeGuards().isEmpty()) {
            sender.sendMessage("§cGuards Active: " + String.join(", ", snap.activeGuards()));
        }
        if (!snap.activeFailureSignals().isEmpty()) {
            sender.sendMessage("§4Failure Signals: " + String.join(", ", snap.activeFailureSignals()));
        }
        sender.sendMessage("§7Full JSON: §f" + dumpPath);
        return true;
    }

    private boolean handleEcosystemResetMetrics(CommandSender sender) {
        EcosystemHealthMonitor monitor = plugin.getEcosystemHealthMonitor();
        if (monitor == null) {
            sender.sendMessage("§cEcosystem health monitor is not available.");
            return true;
        }
        monitor.resetMetrics();
        sender.sendMessage("§aEcosystem safety rolling metrics cleared.");
        return true;
    }

    private void regenerateHeatmapAndReport() throws IOException {
        List<Artifact> artifacts = new ArrayList<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            // Only artifacts already loaded: regenerating a report must never create one for a player.
            Artifact loaded = plugin.getArtifactManager().tryGet(player.getUniqueId());
            if (loaded != null) {
                artifacts.add(loaded);
            }
        }
        var matrix = new TraitInteractionAnalyzer().analyze(artifacts, plugin.getLineageRegistry().lineages().values());
        new InteractionHeatmapExporter().export(
                matrix,
                paths.traitInteractionHeatmap(),
                paths.traitInteractionMatrixCsv(),
                paths.traitInteractionMatrixJson()
        );
        new TraitInteractionReportWriter().write(paths.traitInteractionReport(), matrix);
    }

    /** Server file paths are shown only to the console and administrators. */
    static boolean canSeeServerPaths(CommandSender sender) {
        return !(sender instanceof Player) || sender.hasPermission(PERMISSION_ADMIN);
    }

    /**
     * Live health always comes from the in-process monitor. The offline balance report only exists where the
     * analytics pipeline has been run, so its metrics are shown when present and never treated as an error.
     */
    private void handleEcosystemHealth(CommandSender sender, boolean showPaths) {
        sender.sendMessage("§d=== ObtuseLoot Ecosystem Health ===");
        EcosystemHealthMonitor monitor = plugin.getEcosystemHealthMonitor();
        if (monitor == null) {
            sender.sendMessage("§7Live ecosystem health is not available yet.");
        } else {
            appendSafetySummary(sender);
        }

        Path balanceData = paths.ecosystemBalanceDataPath();
        if (!Files.exists(balanceData)) {
            if (showPaths) {
                sender.sendMessage("§8No offline analytics report has been generated (" + balanceData + ").");
            }
            return;
        }
        try {
            DashboardMetrics metrics = dashboardService.calculateMetrics();
            sender.sendMessage("§7Offline report: dominance §f" + format(metrics.dominanceIndex())
                    + "§7, branch entropy §f" + format(metrics.branchEntropy())
                    + "§7, trait variance §f" + format(metrics.traitVariance())
                    + "§7, lineage concentration §f" + format(metrics.lineageConcentration())
                    + "§7, collapse risk §f" + metrics.collapseRisk().name());
            if (showPaths) {
                sender.sendMessage("§8Report source: " + balanceData);
                sender.sendMessage("§8Dashboard file: " + dashboardService.dashboardFile());
                sender.sendMessage("§8Latest season snapshot: " + latestSeasonSnapshot());
            }
        } catch (IOException | RuntimeException exception) {
            plugin.getLogger().warning("Could not read the offline ecosystem report: " + exception.getMessage());
            sender.sendMessage("§cThe offline ecosystem report could not be read.");
        }
    }

    private void appendSafetySummary(CommandSender sender) {
        EcosystemHealthMonitor monitor = plugin.getEcosystemHealthMonitor();
        if (monitor == null) return;
        for (String line : monitor.formatSummary()) {
            sender.sendMessage(line);
        }
    }

    private String latestSeasonSnapshot() {
        for (int season = 3; season >= 1; season--) {
            Path snapshot = paths.seasonDashboard(season);
            if (Files.exists(snapshot)) {
                return snapshot.toString();
            }
        }
        return "not available";
    }

    private String format(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private boolean isDashboardCommand(String[] args) {
        return args.length == 1 && "dashboard".equalsIgnoreCase(args[0]);
    }

    private boolean isEcosystemDashboardCommand(String[] args) {
        return (args.length == 1 && "ecosystem".equalsIgnoreCase(args[0]))
                || (args.length == 2 && "ecosystem".equalsIgnoreCase(args[0])
                && ("health".equalsIgnoreCase(args[1]) || "dashboard".equalsIgnoreCase(args[1])));
    }

    private boolean isEcosystemMapSummary(String[] args) {
        return args.length == 2 && "ecosystem".equalsIgnoreCase(args[0]) && "map".equalsIgnoreCase(args[1]);
    }

    private boolean isEcosystemDump(String[] args) {
        return args.length == 2 && "ecosystem".equalsIgnoreCase(args[0]) && "dump".equalsIgnoreCase(args[1]);
    }

    private boolean isEcosystemResetMetrics(String[] args) {
        return args.length == 2 && "ecosystem".equalsIgnoreCase(args[0])
                && "reset-metrics".equalsIgnoreCase(args[1]);
    }

    private boolean isDebugDashboardCommand(String[] args) {
        return args.length >= 2 && "debug".equalsIgnoreCase(args[0]) && "dashboard".equalsIgnoreCase(args[1]);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> extra = new ArrayList<>(delegate.onTabComplete(sender, command, alias, args));
            if (sender.hasPermission(PERMISSION_ADMIN)) {
                addIfMissing(extra, "dashboard", args[0]);
            }
            if (sender.hasPermission(PERMISSION_INFO)) {
                addIfMissing(extra, "ecosystem", args[0]);
            }
            return extra;
        }

        if (args.length == 2 && "ecosystem".equalsIgnoreCase(args[0])) {
            List<String> merged = new ArrayList<>(delegate.onTabComplete(sender, command, alias, args));
            if (!sender.hasPermission(PERMISSION_INFO)) {
                return List.of();
            }
            addIfMissing(merged, "health", args[1]);
            addIfMissing(merged, "dashboard", args[1]);
            if (sender.hasPermission(PERMISSION_ADMIN)) {
                addIfMissing(merged, "dump", args[1]);
                addIfMissing(merged, "map", args[1]);
                addIfMissing(merged, "reset-metrics", args[1]);
            }
            return merged;
        }

        if (args.length == 2 && "debug".equalsIgnoreCase(args[0])) {
            if (!DebugCommand.canUseDebug(sender)) {
                return List.of();
            }
            List<String> merged = new ArrayList<>(delegate.onTabComplete(sender, command, alias, args));
            addIfMissing(merged, "dashboard", args[1]);
            return merged;
        }

        return delegate.onTabComplete(sender, command, alias, args);
    }

    private void addIfMissing(List<String> values, String candidate, String prefix) {
        if (candidate.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))
                && values.stream().noneMatch(entry -> entry.equalsIgnoreCase(candidate))) {
            values.add(candidate);
        }
    }
}
