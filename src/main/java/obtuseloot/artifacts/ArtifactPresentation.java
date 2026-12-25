package obtuseloot.artifacts;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.text.Look;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** The player-readable text written onto an artifact item. */
public final class ArtifactPresentation {
    /**
     * Prefix of every name ObtuseLoot wrote before names took the colour of their rarity. An item that has it and no
     * record of its written name was named by ObtuseLoot.
     */
    public static final String OLD_NAME_STYLE = "§d";
    /** An item's name as it is written wherever it stands: in the colour of its rarity. */
    public static String name(Artifact artifact) { return artifact.getRarity().color() + artifact.getDisplayName(); }
    /** Whether the name on an item is one ObtuseLoot wrote, given the name it recorded there, if any. */
    static boolean ours(String shown, String recorded) {
        if (shown == null) return true;
        return recorded == null ? shown.startsWith(OLD_NAME_STYLE) : plain(shown).equals(recorded);
    }
    static String plain(String text) { return text.replaceAll("§.", ""); }
    /** Minecraft never wraps item text, so a longer line runs off the screen. */
    static final int LINE_WIDTH = 40;

    private ArtifactPresentation() {
    }

    /** {@code hints} gives the text telling a player how to use an ability, by ability; it may return null. */
    public static List<String> loreLines(List<String> narrative, List<AbilityDefinition> abilities, Function<AbilityDefinition, String> hints) {
        List<String> lines = new ArrayList<>();
        for (String line : narrative) {
            if (line != null && !line.isBlank()) {
                lines.addAll(wrap(line, ""));
            }
        }
        lines.add("");
        if (abilities.isEmpty()) {
            lines.add(Look.TEXT + "No abilities have formed yet.");
            return lines;
        }
        lines.add(Look.TEXT + "Abilities");
        Set<String> seen = new LinkedHashSet<>();
        for (AbilityDefinition ability : abilities) {
            if (!seen.add(ability.id())) {
                continue;
            }
            lines.add(Look.NAMED + Look.ENTRY + ability.name());
            String hint = hints.apply(ability);
            if (hint != null && !hint.isBlank()) {
                lines.addAll(wrap(Look.TEXT + hint, "  "));
            }
        }
        return lines;
    }

    /**
     * Breaks a line between words into as few lines as fit, all about equally long. Each new line starts with the
     * indent and the formatting codes in force.
     */
    static List<String> wrap(String line, String indent) {
        String[] words = line.trim().split("\\s+");
        int[] lengths = new int[words.length];
        for (int i = 0; i < words.length; i++) {
            lengths[i] = visibleLength(words[i]);
        }
        int room = LINE_WIDTH - indent.length();
        int count = lineCount(lengths, room);
        while (count > 1 && lineCount(lengths, room - 1) == count) {
            room--;
        }
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        String style = "";
        int width = 0;
        for (int i = 0; i < words.length; i++) {
            boolean first = i == 0 || width + 1 + lengths[i] > room;
            if (first) {
                if (i > 0) lines.add(current.toString());
                current = new StringBuilder(style).append(indent);
            } else {
                current.append(' ');
            }
            width = first ? lengths[i] : width + 1 + lengths[i];
            current.append(words[i]);
            style = styleAfter(style, words[i]);
        }
        lines.add(current.toString());
        return lines;
    }

    private static int lineCount(int[] lengths, int room) {
        int lines = 1, width = lengths[0];
        for (int i = 1; i < lengths.length; i++) {
            if (width + 1 + lengths[i] > room) {
                lines++;
                width = lengths[i];
            } else {
                width += 1 + lengths[i];
            }
        }
        return lines;
    }

    private static int visibleLength(String word) {
        int length = word.length();
        for (int i = word.indexOf('§'); i >= 0; i = word.indexOf('§', i + 2)) {
            length -= Math.min(2, word.length() - i);
        }
        return length;
    }

    private static String styleAfter(String style, String word) {
        for (int i = word.indexOf('§'); i >= 0 && i + 1 < word.length(); i = word.indexOf('§', i + 2)) {
            char code = Character.toLowerCase(word.charAt(i + 1));
            // A color or reset clears earlier formatting; bold, italic and the like add to it.
            style = "klmno".indexOf(code) >= 0 ? style + "§" + code : code == 'r' ? "" : "§" + code;
        }
        return style;
    }

    /**
     * Replaces the lines ObtuseLoot rendered last time (the first {@code previouslyRendered} lines) and keeps any
     * lines after them, which other plugins or players added.
     */
    public static List<String> mergeLore(List<String> existing, int previouslyRendered, List<String> rendered) {
        List<String> merged = new ArrayList<>(rendered);
        if (existing != null) {
            int ours = Math.max(0, Math.min(previouslyRendered, existing.size()));
            merged.addAll(existing.subList(ours, existing.size()));
        }
        return merged;
    }
}
