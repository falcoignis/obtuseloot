package obtuseloot.bootstrap;

import obtuseloot.ObtuseLoot;
import obtuseloot.dashboard.DashboardService;

import java.nio.file.Files;

public final class DashboardBootstrap {
    private DashboardBootstrap() {
    }

    public static void initialize(BootstrapContext context) {
        ObtuseLoot plugin = context.require(ObtuseLoot.class);
        PluginPathLayout paths = context.require(PluginPathLayout.class);
        DashboardService dashboardService = new DashboardService(paths);

        context.register(DashboardService.class, dashboardService);
        if (!Files.exists(paths.ecosystemBalanceDataPath())) {
            plugin.getLogger().info("[Dashboard] No report yet. /ol debug dashboard writes one from the items in use.");
            return;
        }
        try {
            dashboardService.regenerateDashboard();
            plugin.getLogger().info("[Dashboard] Static dashboard generated to " + dashboardService.dashboardRoot() + ".");
        } catch (Exception exception) {
            plugin.getLogger().warning("[Dashboard] Failed to generate dashboard: " + exception.getMessage());
        }
    }
}
