package obtuseloot.abilities.sense;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * A block, a creature or the holder, read once. Its kind and state use the game's own names, so whatever a server adds
 * can be sensed without a change here. {@code id} tells two things of one kind apart.
 */
public record Thing(String id, String kind, SortedMap<String, String> state, double x, double y, double z) {
    public static final String HOLDER = "holder";
    /** The kind of a mark on a block is this and the kind of the block; its id is {@link #MARKED} and the id of the block. */
    public static final String MARK_OF = "mark_of_", MARKED = "marked:";
    /** Only words like these can enter a sense; anything else is still readable, but never inherited. */
    private static final Pattern WORD = Pattern.compile("[a-z0-9_-]+");
    private static final Pattern WORDS = Pattern.compile("([a-z0-9_]+)\\[([a-z0-9_=,-]*)]");

    public Thing { state = Collections.unmodifiableSortedMap(new TreeMap<>(state)); }

    /** Kind and state as one line, for example {@code wheat[age=7]}. */
    public String words() {
        var text = new StringBuilder(kind).append('[');
        for (var entry : state.entrySet()) {
            if (entry.getKey().equals("name") || !WORD.matcher(entry.getKey()).matches() || !WORD.matcher(entry.getValue()).matches()) continue;
            if (text.charAt(text.length() - 1) != '[') text.append(',');
            text.append(entry.getKey()).append('=').append(entry.getValue());
        }
        return text.append(']').toString();
    }

    /** Reads {@link #words()} back; the result stands nowhere. */
    public static Thing parse(String words) {
        var match = WORDS.matcher(words);
        if (!match.matches()) throw new IllegalArgumentException("Not a thing: " + words);
        return new Thing("", match.group(1), state(match.group(2)), 0, 0, 0);
    }

    static SortedMap<String, String> state(String pairs) {
        var state = new TreeMap<String, String>();
        if (!pairs.isEmpty()) for (String pair : pairs.split(",")) {
            String[] parts = pair.split("=", -1);
            if (parts.length != 2 || parts[0].isEmpty() || parts[1].isEmpty() || state.put(parts[0], parts[1]) != null)
                throw new IllegalArgumentException("Not a state: " + pairs);
        }
        return state;
    }

    static String pairs(Map<String, String> state) {
        return String.join(",", state.entrySet().stream().map(entry -> entry.getKey() + "=" + entry.getValue()).toList());
    }

    private static final List<String> COMPASS = List.of("east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east");

    /** The way from one point to another, or an empty text when they are the same place. */
    public static String way(double dx, double dy, double dz) {
        double distance = Math.hypot(dx, dz);
        long climb = Math.round(dy);
        String along = distance < 1 ? "" : blocks(Math.round(distance))
                + COMPASS.get(Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8));
        String up = climb == 0 ? "" : blocks(Math.abs(climb)) + (climb < 0 ? "down" : "up");
        return along + (along.isEmpty() || up.isEmpty() ? "" : " and ") + up;
    }
    private static String blocks(long count) { return count + (count == 1 ? " block " : " blocks "); }
}
