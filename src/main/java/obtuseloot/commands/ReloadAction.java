package obtuseloot.commands;

import obtuseloot.ObtuseLoot;
import obtuseloot.config.ConfigReload;
import org.bukkit.command.CommandSender;

/** Shared by {@code /ol reload} and its {@code /ol debug reload} alias. */
final class ReloadAction {
    private ReloadAction() {
    }

    static boolean run(ObtuseLoot plugin, CommandSender sender) {
        ConfigReload.Result result = plugin.reloadRuntime();
        if (!result.applied()) {
            sender.sendMessage("§c" + result.error());
            plugin.getLogger().warning("[Reload] " + result.error());
            return true;
        }
        sender.sendMessage("§aObtuseLoot config reloaded. Loaded player state was kept.");
        if (!result.restartRequired().isEmpty()) {
            String changed = String.join(", ", result.restartRequired());
            sender.sendMessage("§eThese changed settings take effect after a server restart: §f" + changed);
            plugin.getLogger().info("[Reload] Changed settings that need a restart: " + changed);
        }
        return true;
    }
}
