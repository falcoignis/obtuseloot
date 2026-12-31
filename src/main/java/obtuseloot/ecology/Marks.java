package obtuseloot.ecology;

import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.ArtifactStorageKeys;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;

/**
 * What items leave for other items. A block that a sense remembers bears a mark, and any sense can look for marks the way
 * it looks for blocks. So items give each other something to live on that the world does not contain. A mark says what it
 * is on and where, not in what state that was and never who left it. It stays as long as the block does, also when the
 * server restarts, unless a newer mark takes its place.
 */
public final class Marks {
    /** The ability of an item that left a mark, and the genes the item had then. Never shown to anyone. */
    public record Maker(String item, GenomeRevision genome, String ability) {
        public Maker {
            ArtifactStorageKeys.itemId(item);
            Objects.requireNonNull(genome);
            if (ability.isBlank() || ability.contains(" ")) throw new IllegalArgumentException("Invalid ability");
        }
    }
    /** A block bears one mark, the latest. */
    public record Mark(UUID world, Thing thing, Maker maker) {
        Thing seen() { return new Thing(Thing.MARKED + thing.id(), Thing.MARK_OF + thing.kind(), new TreeMap<>(), thing.x(), thing.y(), thing.z()); }
    }
    /** Only to bound memory and the size of the save. The oldest marks go first. */
    static final int KEPT_PER_KIND = 1024, KEPT = 65_536;
    private final LinkedHashMap<String, Mark> all = new LinkedHashMap<>();
    private final Map<String, LinkedHashMap<String, Mark>> byKind = new HashMap<>();
    private boolean changed;
    /** Whose mark each ability has found in this tick, by item, ability and block: another may be there by the time it is noted. */
    private final Map<String, Maker> found = new HashMap<>();

    /** Creatures walk away and air is nothing to find, so only other blocks can bear a mark. */
    public static boolean canBear(Thing thing) { return thing.id().startsWith("block:") && !thing.kind().endsWith("air"); }

    public void leave(UUID world, Thing thing, Maker maker) {
        if (!canBear(thing)) return;
        remove(thing.id());
        var mark = new Mark(world, thing, maker);
        var marks = byKind.computeIfAbsent(thing.kind(), ignored -> new LinkedHashMap<>());
        marks.put(thing.id(), mark);
        all.put(thing.id(), mark);
        changed = true;
        if (marks.size() > KEPT_PER_KIND) remove(marks.firstEntry().getKey());
        if (all.size() > KEPT) remove(all.firstEntry().getKey());
    }

    /** The mark on that block, or null. */
    public Mark on(String block) { return all.get(block); }
    /**
     * This ability of this item is about to tell of these things. What it found is noted only after all abilities of the
     * item have done what they do, and by then it or another may have put a mark of its own in the place of the one it read.
     */
    public void found(String item, String ability, List<Thing> about) {
        for (var thing : about) if (thing.id().startsWith(Thing.MARKED)) {
            var mark = all.get(thing.id().substring(Thing.MARKED.length()));
            if (mark != null) found.put(item + " " + ability + " " + mark.thing().id(), mark.maker());
        }
    }
    /** Who left the mark that this ability of this item has found on that block in this tick, or else whose is there now, or null. */
    Maker read(String block, String item, String ability) {
        var maker = found.get(item + " " + ability + " " + block);
        var mark = maker != null ? null : all.get(block);
        return mark == null ? maker : mark.maker();
    }
    /** The tick is over: what was found in it is noted. */
    void settled() { if (!found.isEmpty()) found.clear(); }
    public void remove(String block) {
        var mark = all.remove(block);
        if (mark == null) return;
        changed = true;
        var marks = byKind.get(mark.thing().kind());
        marks.remove(block);
        if (marks.isEmpty()) byKind.remove(mark.thing().kind());
    }

    /**
     * The nearest fitting mark, except on the very place where the search starts. {@code there} tells whether a marked block
     * still stands: if not, its mark is removed on the way, and null means that nobody can know now, so nobody is sent there.
     */
    public Thing nearest(UUID world, Thing from, Sense.Nearest wanted, Function<Thing, Boolean> there) {
        Thing best = null;
        double closest = Double.MAX_VALUE;
        String kind = wanted.kind().name().substring(Thing.MARK_OF.length());
        var gone = new ArrayList<String>();
        for (var mark : byKind.getOrDefault(kind, new LinkedHashMap<>()).values()) {
            var thing = mark.thing();
            double x = thing.x() - from.x(), y = thing.y() - from.y(), z = thing.z() - from.z(), far = x * x + y * y + z * z;
            if (!mark.world().equals(world) || far == 0 || far >= closest || Math.max(Math.abs(x), Math.max(Math.abs(y), Math.abs(z))) > wanted.reach()) continue;
            var seen = mark.seen();
            if (!wanted.kind().fits(seen)) continue;
            Boolean stands = there.apply(thing);
            if (stands == null) continue;
            if (!stands) { gone.add(thing.id()); continue; }
            best = seen; closest = far;
        }
        gone.forEach(this::remove);
        return best;
    }

    // ------------------------------------------------------------------ saved with the ecosystem

    private static final String HEAD = "marks 1 ";
    boolean changed() { return changed; }
    void saved() { changed = false; }

    /** Plain lines, oldest mark first: an item often leaves many marks, so each maker is written once and then numbered. */
    String encode() {
        var makers = new LinkedHashMap<Maker, Integer>();
        var lines = new StringBuilder();
        for (var mark : all.values()) {
            var maker = mark.maker();
            Integer number = makers.get(maker);
            if (number == null) {
                makers.put(maker, number = makers.size());
                lines.append("maker ").append(maker.item()).append(' ').append(maker.genome().seed()).append(' ')
                        .append(maker.genome().revision()).append(' ').append(maker.ability()).append('\n');
            }
            lines.append(mark.thing().kind()).append(' ').append(mark.thing().id()).append(' ').append(number).append('\n');
        }
        return HEAD + all.size() + "\n" + lines;
    }

    /** Null means that nothing was ever saved. Damaged state throws instead of starting empty. */
    public static Marks decode(String encoded) {
        var marks = new Marks();
        if (encoded == null) return marks;
        try {
            String[] lines = encoded.split("\n");
            if (!lines[0].startsWith(HEAD)) throw new IllegalArgumentException("Unknown version");
            List<Maker> makers = new ArrayList<>();
            for (int i = 1; i < lines.length; i++) {
                String[] words = lines[i].split(" ");
                if (words[0].equals("maker") && words.length == 5) {
                    makers.add(new Maker(words[1], new GenomeRevision(Long.parseLong(words[2]), Long.parseLong(words[3])), words[4]));
                    continue;
                }
                String[] at = words.length == 3 ? words[1].split(":") : new String[0];
                if (at.length != 5) throw new IllegalArgumentException("Line " + (i + 1));
                var thing = new Thing(words[1], words[0], new TreeMap<>(), Integer.parseInt(at[2]) + 0.5, Integer.parseInt(at[3]), Integer.parseInt(at[4]) + 0.5);
                if (!canBear(thing) || marks.on(thing.id()) != null) throw new IllegalArgumentException("Line " + (i + 1));
                marks.leave(UUID.fromString(at[1]), thing, makers.get(Integer.parseInt(words[2])));
            }
            if (marks.all.size() != Integer.parseInt(lines[0].substring(HEAD.length()))) throw new IllegalArgumentException("Incomplete");
            marks.saved();
            return marks;
        } catch (RuntimeException exception) { throw new IllegalStateException("Unreadable marks; refusing a silent reset", exception); }
    }
}
