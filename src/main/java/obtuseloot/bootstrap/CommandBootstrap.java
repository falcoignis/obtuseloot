package obtuseloot.bootstrap;

import obtuseloot.ObtuseLoot;
import obtuseloot.commands.DashboardCommandExecutor;
import obtuseloot.commands.ObtuseLootCommand;
import obtuseloot.dashboard.DashboardService;

public final class CommandBootstrap {
    private CommandBootstrap() {
    }

    public static void register(BootstrapContext context) {
        ObtuseLoot plugin = context.require(ObtuseLoot.class);
        DashboardService dashboardService = context.require(DashboardService.class);
        PluginPathLayout paths = context.require(PluginPathLayout.class);
        if (plugin.getCommand("obtuseloot") == null) {
            return;
        }
        ObtuseLootCommand command = new ObtuseLootCommand(plugin);
        DashboardCommandExecutor dashboardCommandExecutor = new DashboardCommandExecutor(plugin, command,
                dashboardService, paths);
        plugin.getCommand("obtuseloot").setExecutor(dashboardCommandExecutor);
        plugin.getCommand("obtuseloot").setTabCompleter(dashboardCommandExecutor);
    }
}
