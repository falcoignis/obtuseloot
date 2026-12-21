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
}
