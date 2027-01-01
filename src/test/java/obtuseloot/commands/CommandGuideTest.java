package obtuseloot.commands;

import obtuseloot.abilities.AbilityRegistration;
import obtuseloot.abilities.AbilityRegistry;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** The command guide once described permissions and output that had been gone for months. */
class CommandGuideTest {
    private final String guide;

    CommandGuideTest() throws Exception {
        guide = Files.readString(Path.of("commands and permissions.md")).replace("\\|", "|");
    }

    @Test
    void everyCommandIsListedWithItsPermission() {
        var console = (ConsoleCommandSender) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{ConsoleCommandSender.class},
                (proxy, method, args) -> method.getReturnType() == boolean.class ? true : null);
        for (String line : CommandHelp.linesFor(console, "ol")) {
            var entry = Pattern.compile("§7(/ol .+?) §8- .* §8\\[(.+)]").matcher(line);
            if (!entry.matches() || entry.group(1).startsWith("/ol debug ")) continue;
            assertTrue(guide.lines().anyMatch(row -> row.startsWith("| `" + entry.group(1) + "` |")
                    && row.endsWith("| `" + entry.group(2) + "` |")), "Missing or wrong: " + entry.group(1) + " " + entry.group(2));
        }
        assertEquals(CommandHelp.linesFor(console, "ol").stream().filter(line -> line.contains("§7/ol ") && !line.contains("/ol debug ")).count(),
                guide.lines().filter(row -> row.startsWith("| `/ol ")).count(), "the guide lists a command that doesn't exist");
    }

    @Test
    void thePermissionsAreTheOnesThePluginDeclaresAndChecks() throws Exception {
        var plugin = new YamlConfiguration();
        plugin.options().pathSeparator('/');
        plugin.loadFromString(Files.readString(Path.of("src/main/resources/plugin.yml")));
        Set<String> declared = new TreeSet<>(plugin.getConfigurationSection("permissions").getKeys(false));
        Set<String> written = Pattern.compile("`(obtuseloot\\.[a-z.]*[a-z])`").matcher(guide).results()
                .map(match -> match.group(1))
                .filter(node -> !node.startsWith("obtuseloot.ability.") && !node.startsWith("obtuseloot.verb.")) // one per ability and per act, registered at runtime
                .collect(Collectors.toCollection(TreeSet::new));
        assertEquals(declared, written);
    }

    @Test
    void everyAbilityAServerCanTurnOffIsListed() {
        String ids = guide.substring(guide.indexOf("Ability ids:"), guide.indexOf("## Acts of evolved abilities"));
        Set<String> written = Pattern.compile("`([a-z_.]+)`").matcher(ids).results().map(match -> match.group(1)).collect(Collectors.toSet());
        assertEquals(new AbilityRegistry().registrations().stream().filter(AbilityRegistration::implemented)
                .map(registration -> registration.template().id()).collect(Collectors.toSet()), written);
    }

    @Test
    void everyActAServerCanTurnOffIsListed() {
        String acts = guide.substring(guide.indexOf("## Acts of evolved abilities"), guide.indexOf("## Debug commands"));
        var written = Pattern.compile("(?m)^\\| `([a-z_]+)` \\|").matcher(acts).results().map(match -> match.group(1)).sorted().toList();
        var verbs = new AbilityRegistry().verbs().all();
        assertEquals(verbs.stream().map(verb -> verb.name()).sorted().toList(), written);
        assertTrue(acts.contains("these " + verbs.size() + " acts"), "the guide says how many there are");
    }
}
