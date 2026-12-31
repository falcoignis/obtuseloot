package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/**
 * Whether what an item does unasked does its holder any good, found out the way a remedy is tried.
 *
 * <p>An ability that answers a click was wanted: somebody clicked. An ability that answers a blow, a fall or a broken
 * block fires whether or not anybody wants it, and counting each time it fired made whatever fires most the parent of
 * everything (measured on 2026-12-25). So such an ability counts only for the difference it can be seen to make. Now
 * and then, at random, an occasion it would have answered passes unanswered. The game counts four things for every
 * player: health, food, experience and what they pick up. Five seconds after an occasion each of them stands higher
 * or lower than before, and the occasions that were answered are compared with the ones that were let pass.
 *
 * <p>Comparing with how such occasions go for everybody is not enough, and was tried first: within one run of the test
 * world items appeared that answered only "when health is below full", when health comes back by itself, and others
 * were carried by players who fight little. Only occasions that differ in nothing but the answer can be compared, and
 * only chance can pick those.
 *
 * <p>What is tried is a deed: the occasion and one thing done on it, to whom and in which way, apart from how strongly,
 * under what condition and how often ({@link Trial#deed}). An ability that does several things on its occasion tries
 * each of them at once. One item meets far too little for anything to show, and so does one ability: with one
 * occasion in ten let pass, a difference of half a standard deviation takes about four hundred occasions to show.
 * Everybody's trials of the same deed are added up for as long as the server runs, older ones fading, and an item
 * earns by doing deeds that have been shown to help ({@link #worth}). Things done together are not told apart: where
 * one of two helps, both show it for as long as they are done together, and the other stops showing it once it is
 * also done alone.
 *
 * <p>The five seconds are five seconds in the game. A holder whose eyes are elsewhere is a spectator: nothing strikes
 * them, and they do nothing. Until 2026-12-31 that time counted like any other, so every view that began unasked was
 * shown to spare health, and items were made parents for having taken their holders out of the game. Now the clock
 * stands still for as long as they are away, and what changes meanwhile counts neither for the deed nor against it.
 *
 * <p>Nothing here knows what any deed does, and none is given a worth by hand. A leap that saves nobody from anything
 * shows no difference, however often it is made; one that keeps its holder out of the next blow does.
 */
public final class Fortunes {
    /** Five seconds: the next blows of a fight, a landing, what was dropped and picked up. */
    public static final long WINDOW_TICKS = 100L;
    /** Before anything can be said, so many occasions must have been answered and so many let pass. */
    public static final int ENOUGH = 8;
    /** One occasion counts for no more than this many standard deviations either way: one lucky find proves nothing. */
    static final double MOST = 2;
    /**
     * Past this many trials of a deed in one measure, what is known of it is halved, so that it can stop being true:
     * a world changes. With one in ten let pass this still shows a difference of a sixth of a standard deviation.
     */
    static final int REMEMBERED = 4096;
    /**
     * A deed of which this many occasions have been let pass is known well enough: from then on one occasion in
     * {@link #RARER} times as many passes. A holder pays for every passed occasion with an ability that did nothing,
     * so no more are spent than the answer needs. Sixty-four passed beside nine times as many answered show a
     * difference of four tenths of a standard deviation; a smaller one is still found, ten times more slowly. When
     * what is known is halved (past {@link #REMEMBERED}), a deed falls below this again and is tried at the full
     * rate for a while, so that what is known stays fresh.
     */
    public static final int KNOWN = 64;
    public static final int RARER = 10;
    /** Occasions of one holder that are watched at the same time; more than these are not watched. */
    private static final int WATCHED = 32;

    /** What the game counts for every player. */
    public enum Measure { HEALTH, FOOD, EXPERIENCE, THINGS }

    /**
     * How a player stands: health with absorption, food with saturation, all experience points, and how many things they
     * have picked up since they came.
     */
    public record Standing(double health, double food, double experience, double things) {
        double of(Measure measure) {
            return switch (measure) { case HEALTH -> health; case FOOD -> food; case EXPERIENCE -> experience; case THINGS -> things; };
        }
        /** The same, had all that changed between the two others been so before. */
        Standing moved(Standing from, Standing to) {
            return new Standing(health + to.health - from.health, food + to.food - from.food, experience + to.experience - from.experience, things + to.things - from.things);
        }
    }

    /**
     * One ability of one item with the genes it has now, about to answer an occasion of its holder. {@code deed} is what
     * it would do this time (a part that finds nothing to do is no part of it), apart from numbers, conditions and pace: the occasion, then each thing done, as
     * "on_hurt: holder push up + other hold", or the id of a hand-made ability, which is one deed. Abilities are tried
     * together in each deed they share.
     */
    public record Trial(Artifact item, GenomeRevision genome, AbilityDefinition ability, AbilityTrigger occasion, UUID holder, WorldPosition where, String deed) {
        boolean counts() {
            return deed != null && !deed.isBlank() && deed.indexOf('\t') < 0 && deed.indexOf('\n') < 0 && genome != null && where != null && holder != null
                    && ArtifactStorageKeys.isItem(item.getArtifactStorageKey());
        }
        String key() { return item.getArtifactStorageKey() + "@" + genome + "|" + ability.id(); }
    }
    /** The deeds in what an ability does: "on_hurt: holder push up + other hold" is two, on the same occasion. */
    static List<String> deeds(String deed) {
        int occasion = deed == null ? -1 : deed.indexOf(": ");
        if (occasion < 0) return deed == null || deed.isBlank() ? List.of() : List.of(deed);
        String on = deed.substring(0, occasion + 2);
        var all = new ArrayList<String>();
        for (String done : deed.substring(occasion + 2).split(" \\+ ")) if (!done.isBlank() && !all.contains(on + done)) all.add(on + done);
        return all;
    }

    /**
     * For looking at: one deed in one measure. How much better an answered occasion went than one that was let pass, in
     * standard deviations; how many of each; and what an answer is worth for it.
     */
    public record Tried(String deed, Measure measure, double better, int answered, int passed, double worth) { }

    private static final class Open {
        final AbilityTrigger occasion; final String kind; final long tick; Standing before;
        /** For how many ticks since the holder was not in the game. */
        long away;
        /** For each deed that came up, whether chance let it pass this time; drawn once for the occasion. */
        final Map<String, Boolean> passes = new LinkedHashMap<>();
        /** The deeds that were in fact done, and what each ability was told. */
        final Set<String> done = new HashSet<>();
        final Map<String, Boolean> told = new HashMap<>();
        Open(AbilityTrigger occasion, String kind, long tick, Standing before) { this.occasion = occasion; this.kind = kind; this.tick = tick; this.before = before; }
    }
    /**
     * How occasions of one kind went, answered or not: for each measure the mean change and how much it varies. It only
     * puts a blow from a zombie and the breaking of a stone on one scale; the comparison itself is between the answered
     * and the passed. Older ones fade.
     */
    private static final class Usual {
        long seen; final double[] mean = new double[MEASURES], squares = new double[MEASURES];
        void add(double[] change) {
            if (seen >= 512) { seen = 256; for (int i = 0; i < squares.length; i++) squares[i] /= 2; }
            seen++;
            for (int i = 0; i < change.length; i++) {
                double from = change[i] - mean[i];
                mean[i] += from / seen;
                squares[i] += from * (change[i] - mean[i]);
            }
        }
        double spread(int measure) { return seen < 2 ? 0 : Math.sqrt(squares[measure] / (seen - 1)); }
    }
    private static final int MEASURES = Measure.values().length;
    /** Everybody's trials of one deed. */
    private static final class Tally {
        final double[] sumAnswered = new double[MEASURES], sumPassed = new double[MEASURES];
        final double[] answered = new double[MEASURES], passed = new double[MEASURES];
        void add(int measure, boolean wasAnswered, double went) {
            if (answered[measure] + passed[measure] >= REMEMBERED) {
                sumAnswered[measure] /= 2; sumPassed[measure] /= 2; answered[measure] /= 2; passed[measure] /= 2;
            }
            if (wasAnswered) { sumAnswered[measure] += went; answered[measure]++; } else { sumPassed[measure] += went; passed[measure]++; }
        }
        double better(int measure) {
            return answered[measure] == 0 || passed[measure] == 0 ? 0 : sumAnswered[measure] / answered[measure] - sumPassed[measure] / passed[measure];
        }
        /**
         * What one answer is worth in this measure: how much better an answered occasion went than one let pass, beyond
         * three times what chance alone would show between as many of each; below zero when it went worse by more than
         * that. Fewer than {@link #ENOUGH} of either show nothing.
         *
         * <p>Three and not two, because every deed is tried at once and in four measures, and whichever passes makes
         * parents of the items that do it: at two, one look in forty passes by luck, at three about one in a thousand.
         * That is for one look. A deed is looked at every time it is done for as long as the server runs, so among
         * some hundreds of deeds a few stand above the line by luck at any time; what such a one earns is only what
         * it stands above the line by, which is little, and it falls back as more is learned.
         */
        double worth(int measure) {
            if (answered[measure] < ENOUGH || passed[measure] < ENOUGH) return 0;
            double better = better(measure), chance = 3 * Math.sqrt(1 / answered[measure] + 1 / passed[measure]);
            return better > chance ? better - chance : better < -chance ? better + chance : 0;
        }
        /** Over the four measures, what is shown to go worse taken from what is shown to go better. */
        double net() { double all = 0; for (int measure = 0; measure < MEASURES; measure++) all += worth(measure); return all; }
    }

    private final Map<UUID, Deque<Open>> open = new HashMap<>();
    /** Holders with something being watched who are not in the game just now: since when, and how they stood then. */
    private record Absence(long tick, Standing stood) { }
    private final Map<UUID, Absence> absent = new HashMap<>();
    private final Map<String, Usual> usual = new HashMap<>();
    private final Map<String, Tally> tried = new TreeMap<>();

    /**
     * An ability is about to answer, unasked, something that has just happened to its holder. Returns true when this
     * answer is held back for comparison. Either way it is watched from here how the occasion goes for the holder, who
     * stands as {@code now}. With {@code oneIn} below 2 nothing is tried.
     *
     * <p>Chance decides once for each deed on each occasion, one in {@code oneIn}, and for everything the holder
     * carries together: when a deed passes, no item of theirs does it this time, so that the occasion really went
     * without it; and an occasion counts once for a deed however many items share it. An ability passes when any of
     * its deeds does.
     */
    public boolean holdsBack(Trial trial, String kind, long tick, Standing now, int oneIn, RandomGenerator random) {
        return held(trial, kind, tick, now, oneIn, random) == Answer.PASSED;
    }
    /** What an ability is told: to pass, to answer, or the same answer as before in this tick. */
    public enum Answer { PASSED, ANSWERED, ANSWERED_BEFORE }
    public Answer held(Trial trial, String kind, long tick, Standing now, int oneIn, RandomGenerator random) {
        if (oneIn < 2 || now == null || !trial.counts() || !ActionTarget.valid(kind)) return Answer.ANSWERED;
        var watched = open.computeIfAbsent(trial.holder(), ignored -> new ArrayDeque<>());
        Open entry = null;
        for (var entries = watched.descendingIterator(); entries.hasNext(); ) {
            var one = entries.next();
            if (one.tick != tick) break;
            if (one.occasion == trial.occasion() && one.kind.equals(kind)) { entry = one; break; }
        }
        if (entry == null) {
            if (watched.size() >= WATCHED) return Answer.ANSWERED;
            watched.addLast(entry = new Open(trial.occasion(), kind, tick, now));
        }
        // Asked twice in one tick, it gets the answer it got.
        String key = trial.key();
        Boolean told = entry.told.get(key);
        if (told != null) return told ? Answer.PASSED : Answer.ANSWERED_BEFORE;
        var deeds = deeds(trial.deed());
        boolean passes = false;
        for (String deed : deeds) {
            Boolean drawn = entry.passes.get(deed);
            if (drawn == null) entry.passes.put(deed, drawn = random.nextInt(wellKnown(deed) ? (int) Math.min(Integer.MAX_VALUE, (long) oneIn * RARER) : oneIn) == 0);
            passes |= drawn;
        }
        if (!passes) entry.done.addAll(deeds);
        entry.told.put(key, passes);
        return passes ? Answer.PASSED : Answer.ANSWERED;
    }

    /**
     * Whether enough occasions of everything this answer does have been let pass for it to be tried more rarely from
     * here on. It goes by how often, never by how it went: stopping a trial by its result would bend the result.
     */
    public boolean known(String deed) {
        var deeds = deeds(deed);
        for (String one : deeds) if (!wellKnown(one)) return false;
        return !deeds.isEmpty();
    }
    private boolean wellKnown(String one) {
        var tally = tried.get(one);
        double passed = 0;
        if (tally != null) for (int measure = 0; measure < MEASURES; measure++) passed = Math.max(passed, tally.passed[measure]);
        return passed >= KNOWN;
    }

    /**
     * What one answer that does this is worth, over all its deeds and all four measures: what is shown to go better
     * less what is shown to go worse, and 0 when that leaves nothing. A deed that spares health and costs as much
     * experience is not shown to do its holder good.
     */
    public double worth(String deed) {
        double worth = 0;
        for (String one : deeds(deed)) { var tally = tried.get(one); if (tally != null) worth += tally.net(); }
        return Math.max(0, worth);
    }

    /**
     * Closes the occasions whose five seconds are over. {@code standing} says how a holder stands now, or null when
     * they are gone, and then nothing is learned from that occasion. {@code elsewhere} says whether a holder is a
     * spectator now; to be told in every tick, so that the time they are is left out.
     */
    public void settle(long tick, Function<UUID, Standing> standing) { settle(tick, standing, holder -> false); }
    public void settle(long tick, Function<UUID, Standing> standing, java.util.function.Predicate<UUID> elsewhere) {
        if (open.isEmpty()) return;
        for (var holders = open.entrySet().iterator(); holders.hasNext(); ) {
            var holder = holders.next();
            var watched = holder.getValue();
            Standing now = null; boolean asked = false;
            if (elsewhere.test(holder.getKey())) {
                if (!absent.containsKey(holder.getKey()) && standing != null) absent.put(holder.getKey(), new Absence(tick, standing.apply(holder.getKey())));
                continue;
            }
            if (absent.containsKey(holder.getKey())) {
                now = standing.apply(holder.getKey()); asked = true;
                if (!returned(holder.getKey(), watched, tick, now)) { holders.remove(); continue; }
            }
            while (!watched.isEmpty() && watched.peekFirst().tick + watched.peekFirst().away + WINDOW_TICKS <= tick) {
                if (!asked) { now = standing == null ? null : standing.apply(holder.getKey()); asked = true; }
                close(watched.removeFirst(), now);
            }
            if (watched.isEmpty()) holders.remove();
        }
    }

    /**
     * The holder is back in the game at this moment, and stands as {@code now}. To be told before anything else can
     * happen to them: a blow that ends an absence belongs to the time after it. Without this the next {@link #settle}
     * notices, and what happened in between is taken for part of the absence.
     */
    public void back(UUID holder, long tick, Standing now) {
        var watched = open.get(holder);
        if (watched != null && absent.containsKey(holder) && !returned(holder, watched, tick, now)) open.remove(holder);
    }
    /** Leaves the time away out of everything watched. False when nothing is known of how it went: they are gone, or were. */
    private boolean returned(UUID holder, Deque<Open> watched, long tick, Standing now) {
        var absence = absent.remove(holder);
        if (now == null || absence.stood == null) return false;
        for (var entry : watched) {
            entry.away += Math.max(0, tick - Math.max(absence.tick, entry.tick));
            entry.before = entry.before.moved(absence.stood, now);
        }
        return true;
    }

    /** The holder died: every occasion of theirs that is still watched ended with no health left. */
    public void died(UUID holder) {
        var watched = open.remove(holder);
        absent.remove(holder);
        if (watched != null) for (var entry : watched) close(entry, new Standing(0, entry.before.food, entry.before.experience, entry.before.things));
    }

    /** The holder left; what was still watched is not learned from. */
    public void forget(UUID holder) { open.remove(holder); absent.remove(holder); }

    private void close(Open entry, Standing after) {
        if (after == null) return;
        double[] change = new double[MEASURES];
        for (var measure : Measure.values()) change[measure.ordinal()] = after.of(measure) - entry.before.of(measure);
        var scale = usual.computeIfAbsent(entry.occasion + "|" + entry.kind, ignored -> new Usual());
        if (scale.seen >= ENOUGH) for (int measure = 0; measure < MEASURES; measure++) {
            double spread = scale.spread(measure);
            if (!(spread > 0)) continue;
            double went = Math.clamp((change[measure] - scale.mean[measure]) / spread, -MOST, MOST);
            // Once for each deed. One that chance let answer but that no ability got to do, because each ability
            // with it passed for another of its deeds, shows nothing either way.
            for (var drawn : entry.passes.entrySet()) {
                if (drawn.getValue()) tried.computeIfAbsent(drawn.getKey(), ignored -> new Tally()).add(measure, false, went);
                else if (entry.done.contains(drawn.getKey())) tried.computeIfAbsent(drawn.getKey(), ignored -> new Tally()).add(measure, true, went);
            }
        }
        scale.add(change);
    }

    /** Everything that has been tried, for looking at. */
    public List<Tried> tried() {
        var all = new ArrayList<Tried>();
        tried.forEach((deed, tally) -> {
            for (var measure : Measure.values()) {
                int at = measure.ordinal();
                if (tally.answered[at] + tally.passed[at] > 0)
                    all.add(new Tried(deed, measure, tally.better(at), (int) tally.answered[at], (int) tally.passed[at], tally.worth(at)));
            }
        });
        return all;
    }

    /** What has been learned of every deed, to be kept over a restart. Occasions still watched are not kept. */
    public String encode() {
        var text = new StringBuilder();
        tried.forEach((deed, tally) -> {
            for (int measure = 0; measure < MEASURES; measure++) if (tally.answered[measure] + tally.passed[measure] > 0)
                text.append(deed).append('\t').append(Measure.values()[measure]).append('\t').append(tally.sumAnswered[measure]).append('\t')
                        .append(tally.answered[measure]).append('\t').append(tally.sumPassed[measure]).append('\t').append(tally.passed[measure]).append('\n');
        });
        return text.toString();
    }
    /** A line that cannot be read is left out: what a deed is worth can be learned again. */
    public static Fortunes decode(String encoded) {
        var fortunes = new Fortunes();
        if (encoded != null) for (String line : encoded.split("\n")) {
            String[] cells = line.split("\t");
            if (cells.length != 6) continue;
            try {
                int measure = Measure.valueOf(cells[1]).ordinal();
                double sumAnswered = Double.parseDouble(cells[2]), answered = Double.parseDouble(cells[3]),
                        sumPassed = Double.parseDouble(cells[4]), passed = Double.parseDouble(cells[5]);
                if (!Double.isFinite(sumAnswered) || !Double.isFinite(sumPassed) || !(answered >= 0) || !(passed >= 0) || answered + passed > 2 * REMEMBERED
                        || Math.abs(sumAnswered) > MOST * answered || Math.abs(sumPassed) > MOST * passed) continue;
                var tally = fortunes.tried.computeIfAbsent(cells[0], ignored -> new Tally());
                tally.sumAnswered[measure] = sumAnswered; tally.answered[measure] = answered; tally.sumPassed[measure] = sumPassed; tally.passed[measure] = passed;
            } catch (IllegalArgumentException unreadable) { /* left out */ }
        }
        return fortunes;
    }
}
