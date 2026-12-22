package obtuseloot.persistence;

import org.bukkit.configuration.file.YamlConfiguration;

/**
 * The YAML player-file format version. No player data exists from earlier formats, so there are no migration
 * steps: a file in any other version is refused rather than reinterpreted.
 */
public final class PlayerDataFormat {
    public static final int CURRENT_DATA_VERSION = 3;

    private PlayerDataFormat() {
    }

    /** Returns null when the file is in the current format, otherwise why it was refused. */
    public static String refusalReason(YamlConfiguration yaml) {
        if (!yaml.isInt("dataVersion")) {
            return "it has no dataVersion";
        }
        int version = yaml.getInt("dataVersion");
        return version == CURRENT_DATA_VERSION ? null
                : "its dataVersion " + version + " is not the supported version " + CURRENT_DATA_VERSION;
    }
}
