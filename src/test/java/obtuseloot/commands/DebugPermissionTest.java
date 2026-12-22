package obtuseloot.commands;

import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DebugPermissionTest {
    private static <T extends CommandSender> T sender(Class<T> type, boolean op, boolean hasDebugNode) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "isOp" -> op;
            case "hasPermission" -> args[0] instanceof String node && node.equals(DebugCommand.PERMISSION_DEBUG) && hasDebugNode;
            case "getName" -> "test";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> null;
        }));
    }

    @Test
    void consoleBypassesTheDebugNode() {
        assertTrue(DebugCommand.canUseDebug(sender(ConsoleCommandSender.class, true, false)));
    }

    @Test
    void operatorsNeedTheDebugNodeLikeAnyoneElse() {
        assertFalse(DebugCommand.canUseDebug(sender(Player.class, true, false)));
        assertTrue(DebugCommand.canUseDebug(sender(Player.class, false, true)));
    }

    @Test
    void debugTabCompletionIsHiddenWithoutTheNode() {
        DebugTabCompleter completer = new DebugTabCompleter();
        assertEquals(java.util.List.of(), completer.complete(sender(Player.class, true, false), new String[]{"debug", ""}));
        assertFalse(completer.complete(sender(Player.class, false, true), new String[]{"debug", ""}).isEmpty());
    }

    private static Player player(java.util.Set<String> nodes) {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
            case "isOp" -> false;
            case "hasPermission" -> args[0] instanceof String node && nodes.contains(node);
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> null;
        });
    }

    @Test
    void ecosystemMapIsOfferedToAdminsOnly() {
        ObtuseLootCommand command = new ObtuseLootCommand(null);
        Player infoOnly = player(java.util.Set.of("obtuseloot.info"));
        Player admin = player(java.util.Set.of("obtuseloot.info", "obtuseloot.admin"));
        assertFalse(command.onTabComplete(infoOnly, null, "ol", new String[]{"ecosystem", ""}).contains("map"));
        assertTrue(command.onTabComplete(admin, null, "ol", new String[]{"ecosystem", ""}).contains("map"));
        assertEquals(java.util.List.of("off"), command.onTabComplete(infoOnly, null, "ol", new String[]{"ecosystem", "map", ""}));
    }

    /** Seen on a real server: "/ol ecosystem map" alone printed a file path instead of starting the map. */
    @Test
    void everyFormOfTheMapCommandReachesTheLiveMap() {
        var reached = new java.util.ArrayList<String>();
        var command = new org.bukkit.command.TabExecutor() {
            @Override public boolean onCommand(CommandSender sender, org.bukkit.command.Command ignored, String label, String[] args) {
                return reached.add(String.join(" ", args));
            }
            @Override public java.util.List<String> onTabComplete(CommandSender sender, org.bukkit.command.Command ignored, String label, String[] args) {
                return java.util.List.of();
            }
        };
        var executor = new DashboardCommandExecutor(null, command, null, null);
        Player admin = player(java.util.Set.of("obtuseloot.info", "obtuseloot.admin"));
        var forms = java.util.List.of("ecosystem map", "ecosystem map species", "ecosystem map off");
        for (String form : forms) executor.onCommand(admin, null, "ol", form.split(" "));
        assertEquals(forms, reached);
    }

    @Test
    void pluginYmlGrantsDebugToNobodyAndDropsDeadNodes() throws Exception {
        YamlConfiguration pluginYml = new YamlConfiguration();
        pluginYml.options().pathSeparator('/'); // permission names contain dots
        pluginYml.loadFromString(Files.readString(Path.of("src/main/resources/plugin.yml")));
        assertEquals("false", String.valueOf(pluginYml.get("permissions/obtuseloot.debug/default")));
        assertFalse(pluginYml.contains("permissions/obtuseloot.inspect"), "obtuseloot.inspect is checked nowhere");
        assertFalse(pluginYml.contains("permissions/obtuseloot.command"), "the bare root node is checked nowhere");
        assertTrue(pluginYml.contains("permissions/obtuseloot.command.give"));
    }

    @Test
    void commandBlocksDoNotBypassTheDebugNode() {
        assertFalse(DebugCommand.canUseDebug(sender(org.bukkit.command.BlockCommandSender.class, true, false)));
        assertTrue(DebugCommand.canUseDebug(sender(org.bukkit.command.RemoteConsoleCommandSender.class, false, false)));
    }

    @Test
    void helpListsOnlyCommandsTheSenderMayRun() {
        java.util.List<String> playerHelp = CommandHelp.linesFor(player(java.util.Set.of("obtuseloot.help", "obtuseloot.info")), "ol");
        assertTrue(playerHelp.stream().anyMatch(line -> line.contains("/ol info")));
        assertTrue(playerHelp.stream().anyMatch(line -> line.contains("/ol ecosystem [health]")));
        assertFalse(playerHelp.stream().anyMatch(line -> line.contains("obtuseloot.")), "a player has no use for permission nodes");
        assertFalse(playerHelp.stream().anyMatch(line -> line.contains("map off")), "only administrators can start the map");
        assertFalse(playerHelp.stream().anyMatch(line -> line.contains("debug")));
        assertFalse(playerHelp.stream().anyMatch(line -> line.contains("addname")));

        java.util.List<String> adminHelp = CommandHelp.linesFor(player(java.util.Set.of("obtuseloot.info", "obtuseloot.admin", "obtuseloot.edit.prefixes")), "ol");
        assertTrue(adminHelp.stream().anyMatch(line -> line.contains("/ol reload") && line.contains("[obtuseloot.admin]")));
        assertTrue(adminHelp.stream().anyMatch(line -> line.contains("/ol ecosystem dump")));
        assertTrue(adminHelp.stream().anyMatch(line -> line.contains("/ol addname")));
        assertFalse(adminHelp.stream().anyMatch(line -> line.contains("/ol debug help")));

        assertTrue(CommandHelp.linesFor(sender(ConsoleCommandSender.class, true, false), "ol").stream()
                .anyMatch(line -> line.contains("/ol debug help")));
    }

    @Test
    void serverPathsAreShownOnlyToConsoleAndAdmins() {
        assertFalse(DashboardCommandExecutor.canSeeServerPaths(player(java.util.Set.of("obtuseloot.info"))));
        assertTrue(DashboardCommandExecutor.canSeeServerPaths(player(java.util.Set.of("obtuseloot.admin"))));
        assertTrue(DashboardCommandExecutor.canSeeServerPaths(sender(ConsoleCommandSender.class, false, false)));
    }
}
