package obtuseloot.persistence;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PersistenceConfigPathTest {
    private final File dataFolder = new File("server/plugins/ObtuseLoot");

    @Test
    void defaultSqliteFileLivesInTheDataFolder() throws Exception {
        YamlConfiguration shipped = YamlConfiguration.loadConfiguration(
                Files.newBufferedReader(Path.of("src/main/resources/config.yml")));
        assertEquals(new File(dataFolder, "data/obtuseloot.db"),
                PersistenceConfig.from(shipped, dataFolder).sqliteFile());
        assertEquals(new File(dataFolder, "data/obtuseloot.db"),
                PersistenceConfig.from(new YamlConfiguration(), dataFolder).sqliteFile());
    }

    @Test
    void absoluteSqliteFileIsUsedAsGiven() {
        File absolute = new File("/srv/obtuseloot.db").getAbsoluteFile();
        YamlConfiguration config = new YamlConfiguration();
        config.set("sqlite.file", absolute.getPath());
        assertEquals(absolute, PersistenceConfig.from(config, dataFolder).sqliteFile());
    }
}
