package obtuseloot.commands;

import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** The /obtuseloot command reference, filtered to what the sender may run. */
final class CommandHelp {
    static final String PERMISSION_HELP = "obtuseloot.help";
    static final String PERMISSION_INFO = "obtuseloot.info";
    static final String PERMISSION_ADMIN = "obtuseloot.admin";
    static final String PERMISSION_EDIT = "obtuseloot.edit";

    private record Entry(String usage, String description, String node, Predicate<CommandSender> allowed) {
    }

    private static Entry node(String usage, String description, String node) {
        return new Entry(usage, description, node, sender -> sender.hasPermission(node));
    }

    private static final List<Entry> ENTRIES = List.of(
            node("help", "Show the commands you can use", PERMISSION_HELP),
            node("info", "Show the artifact you are holding and its abilities", PERMISSION_INFO),
            node("ecosystem [health]", "Show which artifacts and abilities are in use", PERMISSION_INFO),
            node("ecosystem environment", "Show which traits the current season favors", PERMISSION_INFO),
            node("inspect", "Inspect the held artifact's identity details", "obtuseloot.command.inspect"),
            node("dashboard", "Show ecosystem health and offline report locations", PERMISSION_ADMIN),
            node("ecosystem dump", "Write a JSON safety snapshot", PERMISSION_ADMIN),
            node("ecosystem reset-metrics", "Clear rolling safety metrics", PERMISSION_ADMIN),
            node("ecosystem map [lineage|species]", "Show live ecosystem hotspots", PERMISSION_ADMIN),
            node("ecosystem map genome <trait>", "Show genome trait hotspots", PERMISSION_ADMIN),
            node("ecosystem map off", "Stop the live ecosystem map", PERMISSION_ADMIN),
            node("refresh [player]", "Rebuild a player's held artifact text; its abilities stay", PERMISSION_ADMIN),
            node("reset [player]", "Save and reload a player's artifact data", PERMISSION_ADMIN),
            node("reload", "Reload config.yml; storage, paths, safety and cache size need a restart", PERMISSION_ADMIN),
            new Entry("addname <pool> <value>", "Add a name to a pool (prefixes/suffixes)", PERMISSION_EDIT, CommandHelp::canEditAnyPool),
            new Entry("removename <pool> <value>", "Remove a name from a pool", PERMISSION_EDIT, CommandHelp::canEditAnyPool),
            node("give <player>", "Generate and deliver a fresh artifact item", "obtuseloot.command.give"),
            node("give-specific <player> <archetype|family>", "Generate a constrained artifact", "obtuseloot.command.givespecific"),
            node("convert", "Turn held equipment into a fresh artifact", "obtuseloot.command.convert"),
            node("reroll", "Reroll the held artifact's identity", "obtuseloot.command.reroll"),
            node("force-awaken", "Force awakening on the held artifact", "obtuseloot.command.forceawaken"),
            node("force-converge", "Force convergence on the held artifact", "obtuseloot.command.forceconverge"),
            node("repair-state", "Rebuild the held artifact's derived state", "obtuseloot.command.repairstate"),
            node("debug-profile", "Show held artifact diagnostics", "obtuseloot.command.debugprofile"),
            node("dump-held", "Log a snapshot of the held artifact", "obtuseloot.command.dumpheld"),
            new Entry("debug help", "Debug, seed and simulation tooling", DebugCommand.PERMISSION_DEBUG, DebugCommand::canUseDebug)
    );

    private CommandHelp() {
    }

    static List<String> linesFor(CommandSender sender, String label) {
        List<String> lines = new ArrayList<>();
        lines.add(obtuseloot.text.Look.heading("ObtuseLoot commands") + obtuseloot.text.Look.DIM + ":");
        // Permission nodes help the people who hand them out and mean nothing to a player.
        boolean showNodes = sender.hasPermission(PERMISSION_ADMIN);
        for (Entry entry : ENTRIES) {
            if (entry.allowed().test(sender)) {
                lines.add("§7/" + label + " " + entry.usage() + " §8- §f" + entry.description()
                        + (showNodes ? " §8[" + entry.node() + "]" : ""));
            }
        }
        return lines;
    }

    static boolean canEditAnyPool(CommandSender sender) {
        if (sender.hasPermission(PERMISSION_EDIT)) {
            return true;
        }
        for (String pool : obtuseloot.names.NamePoolManager.allPoolNames()) {
            if (sender.hasPermission(PERMISSION_EDIT + "." + pool)) {
                return true;
            }
        }
        return false;
    }
}
