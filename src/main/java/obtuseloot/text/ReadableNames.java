package obtuseloot.text;

import java.util.Locale;

/** Turns identifiers such as {@code reaper-vow}, {@code DIAMOND_BOOTS} and {@code DriftStorm} into words for players. */
public final class ReadableNames {
    private ReadableNames() {
    }

    public static String words(String id) {
        return id.replaceAll("([a-z])([A-Z])", "$1 $2").replaceAll("[_\\-\\s]+", " ").trim().toLowerCase(Locale.ROOT);
    }

    /** "boots" for {@code diamond_boots}. A smithing upgrade changes the material but not the artifact's own record. */
    public static String kind(String equipmentId) {
        return equipmentId.substring(equipmentId.lastIndexOf('_') + 1).toLowerCase(Locale.ROOT);
    }

    /** Names that are already written for players, such as "Executioner's Oath", keep their words. */
    public static String title(String id) {
        StringBuilder title = new StringBuilder();
        for (String word : words(id).split(" ")) {
            if (word.isEmpty()) continue;
            if (!title.isEmpty()) title.append(' ');
            title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return title.toString();
    }
}
