package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityExecutionResult;
import obtuseloot.abilities.AbilityOutcomeObservation;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.AbilityPerformanceMeasurement;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.abilities.sense.Parts;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.Artifact;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a report was of any use. Being told something is not an outcome in the world; clicking, breaking, hitting or
 * reaching the thing afterwards is. One act credits each ability once, for its latest report about that thing.
 */
public final class FollowThrough {
    /** Thirty seconds: long enough to walk to anything a sense can see. */
    public static final long WINDOW_TICKS = 600L;
    /** {@code makers} are those of the marks it named, as they were then: somebody may mark the block anew on the way. */
    private record Told(AbilityOutcomeObservation report, String asked, Set<String> subjects, long tick, Map<String, Marks.Maker> makers) { }
    private final Map<UUID, Deque<Told>> told = new HashMap<>();

    /** Reports are judged here; physical effects such as a replanted crop are outcomes already. */
    public static boolean isReport(AbilityOutcomeObservation observation) {
        return switch (observation.result().outcomeType()) {
            case INFORMATION, NAVIGATION_HINT, MEMORY_MARK -> true;
            default -> false;
        };
    }

    /** {@code asked} is the thing whose click or harvest caused the report, or null. */
    public void told(AbilityOutcomeObservation report, String asked, long tick) { told(report, asked, tick, Map.of()); }
    void told(AbilityOutcomeObservation report, String asked, long tick, Map<String, Marks.Maker> makers) {
        if (!report.liveMeasured() || report.result().subjects().isEmpty()) return;
        var recent = recent(report.result().holderId(), tick);
        recent.addLast(new Told(report, asked, new HashSet<>(report.result().subjects()), tick, makers));
    }

    /**
     * The outcomes earned by acting on {@code subject}, newest report first. Clicking a thing again is no sign that
     * hearing about it was of use, so {@code again} acts leave out reports asked for on that same thing.
     */
    public List<AbilityOutcomeObservation> acted(UUID holder, String subject, boolean again, WorldPosition where, long tick) {
        if (!told.containsKey(holder)) return List.of();
        var earned = new ArrayList<AbilityOutcomeObservation>();
        var credited = new HashSet<String>();
        String about = subject.startsWith(Thing.MARKED) ? subject.substring(Thing.MARKED.length()) : subject;
        for (var entries = recent(holder, tick).descendingIterator(); entries.hasNext(); ) {
            var entry = entries.next();
            if (entry.tick() >= tick || again && about.equals(entry.asked()) || !entry.subjects().remove(subject)) continue;
            var report = entry.report();
            if (!holder.equals(report.context().artifact().getOwnerId())) continue; // handed over since
            if (credited.add(report.context().artifact().getArtifactStorageKey() + "|" + report.definition().id())) {
                // An ability that read a mark of its own was of use by leaving it as well.
                var maker = entry.makers().get(subject);
                boolean own = maker != null && maker.item().equals(report.context().artifact().getArtifactStorageKey()) && maker.ability().equals(report.definition().id());
                var parts = report.result().parts().to(subject);
                var outcome = outcome(report, subject, where, own && report.definition().sense() != null ? parts.and(report.definition().sense().marking()) : parts);
                if (outcome.liveMeasured()) earned.add(outcome);
            }
        }
        return earned;
    }

    /** Whose mark first led this holder to {@code subject}, not counting items that found their own; asked before {@link #acted} settles it. */
    Marks.Maker leader(UUID holder, String subject, boolean again, long tick) {
        if (!told.containsKey(holder)) return null;
        String about = subject.substring(Thing.MARKED.length());
        for (var entry : recent(holder, tick)) {
            var maker = entry.makers().get(subject);
            var reader = entry.report().context().artifact();
            if (maker != null && entry.tick() < tick && entry.subjects().contains(subject) && !(again && about.equals(entry.asked()))
                    && holder.equals(reader.getOwnerId()) && !maker.item().equals(reader.getArtifactStorageKey())) return maker;
        }
        return null;
    }

    /** Remembered places the holder was pointed to and could still reach. */
    public Set<String> places(UUID holder, long tick) {
        var places = new HashSet<String>();
        if (told.containsKey(holder)) for (var entry : recent(holder, tick))
            for (String subject : entry.subjects()) if (subject.startsWith("place:")) places.add(subject);
        return places;
    }
    public Set<UUID> holders() { return Set.copyOf(told.keySet()); }
    public void forget(UUID holder) { told.remove(holder); }

    private Deque<Told> recent(UUID holder, long tick) {
        var recent = told.computeIfAbsent(holder, ignored -> new ArrayDeque<>());
        while (!recent.isEmpty() && recent.getFirst().tick() + WINDOW_TICKS < tick) recent.removeFirst();
        return recent;
    }

    /** Credit belongs to the genes and the trigger that told it, at the place and on the thing acted on. */
    private static AbilityOutcomeObservation outcome(AbilityOutcomeObservation report, String subject, WorldPosition where, Parts parts) {
        var told = report.result();
        return outcome(report.context(), report.definition(), told.performance() == null ? 0 : told.performance().recoveryTicks(),
                Objects.toString(told.outputText(), ""), "acted:" + subject, where, parts);
    }
    /** The source of an outcome that somebody else reached by an item's mark. */
    static final String BY_MARK = "mark";
    /** The one who left a mark did something for whoever found the thing by it. */
    static AbilityOutcomeObservation outcome(Artifact item, AbilityDefinition ability, String key, WorldPosition where) {
        var context = new AbilityEventContext(ability.trigger(), item, item.getItemReputation(), 1, BY_MARK, AbilityRuntimeContext.passive(AbilitySource.OTHER), null, true, where);
        return outcome(context, ability, ability.sense() == null ? 0 : (long) ability.sense().size() * Sense.TICKS_PER_PART, "", key, where,
                ability.sense() == null ? Parts.NONE : ability.sense().marking());
    }
    private static AbilityOutcomeObservation outcome(AbilityEventContext at, AbilityDefinition definition, long recovery, String text, String key, WorldPosition where, Parts parts) {
        var context = new AbilityEventContext(at.trigger(), at.artifact(), at.reputation(), at.value(), at.source(), at.runtimeContext(),
                null, true, where == null ? at.position() : where, at.activation(), at.genomeRevision(), at.gameTick());
        var result = AbilityExecutionResult.observed(definition, context, AbilityOutcomeType.INFORMATION, 1, null, text)
                .withObservationKey(key).withPerformance(new AbilityPerformanceMeasurement(1, recovery)).withParts(parts);
        return new AbilityOutcomeObservation(context, result, definition, 0);
    }
}
