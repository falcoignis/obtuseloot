package obtuseloot.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@code protection.ask-by-events} is true, false or a list of kinds of act. */
class AskByEventsSettingTest {
    private static Set<String> read(String yaml) throws Exception {
        var config = new YamlConfiguration();
        config.loadFromString(yaml);
        return RuntimeSettings.askByEvents(config);
    }

    @Test void trueIsAllFalseIsNoneAndAListIsWhatItNames() throws Exception {
        var all = Set.of("build", "use", "tend", "harm");
        assertEquals(all, read(""), "as it ships");
        assertEquals(all, read("protection:\n  ask-by-events: true\n"));
        assertEquals(Set.of(), read("protection:\n  ask-by-events: false\n"));
        assertEquals(Set.of("harm"), read("protection:\n  ask-by-events: [harm]\n"));
        assertEquals(Set.of("build", "harm"), read("protection:\n  ask-by-events: [ Harm, build, flying ]\n"), "names it does not know are left out");
        assertEquals(Set.of(), read("protection:\n  ask-by-events: []\n"));
    }
}
