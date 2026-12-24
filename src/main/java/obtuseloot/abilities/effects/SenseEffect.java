package obtuseloot.abilities.effects;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.SenseMutation;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.ArtifactWaypoint;
import obtuseloot.ecology.Marks;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Runs the inherited program of a sense. What it looks at and tells is decided there, not here. */
public final class SenseEffect extends MeasuredUtilityEffect {
    public static final String ID = "perception.sense";
    private final java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders;
    public SenseEffect() { this(name -> null); }
    /** {@code lenders} are the base abilities whose acts a sense of this catalog may borrow, by name. */
    public SenseEffect(java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders) {
        super("sense", 1, Sense.TICKS_PER_PART);
        this.lenders = Objects.requireNonNull(lenders);
    }

    @Override public Set<AbilityTrigger> otherTriggers() { return Set.copyOf(SenseMutation.INPUTS); }

    @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
        Sense sense = definition.sense();
        if (sense == null) return null;
        var item = context.artifact();
        var line = deliberate(context) ? null : lines.get(player);
        var report = sense.sense(new ServerSurroundings(player, context, item.abilityWaypoint(ID), lenders)
                .beside(line != null && line.tick() == context.gameTick() ? line.length() : 0));
        if (report == null) return null;
        // With no room left on the line it marked or did something without a word.
        String text = report.text().isEmpty() ? "" : definition.name() + ": " + report.text();
        var subjects = report.about().stream().map(Thing::id).toList();
        Runnable acts = () -> report.acts().forEach(act -> act.commit().run());
        // What the holder asked for by a click counts at once, as a base ability's act does. What an item does to its
        // holder by itself is told like anything else, and nothing was asked for. Whatever did something is said each time.
        boolean did = !report.acts().isEmpty();
        String key = did ? text + ":" + context.gameTick() : text;
        var kind = did && deliberate(context) ? AbilityOutcomeType.WORLD_INTERACTION : null;
        if (report.remember() == null) return new Report(text, key, 1, kind == null ? AbilityOutcomeType.INFORMATION : kind, acts, () -> { }).about(subjects).costing(report.parts()).plus(report.extraTicks());
        var previous = item.abilityWaypoint(ID);
        var point = new ArtifactWaypoint(player.getWorld().getUID(), report.remember().x(), report.remember().y(), report.remember().z());
        var marks = ObtuseLoot.get() == null || ObtuseLoot.get().getLocalEcosystem() == null ? null : ObtuseLoot.get().getLocalEcosystem().marks();
        return new Report(text, key, 1, kind != null ? kind : subjects.isEmpty() ? AbilityOutcomeType.MEMORY_MARK : AbilityOutcomeType.INFORMATION,
                () -> {
                    acts.run();
                    item.setAbilityWaypoint(ID, point);
                    // Tilling or stripping has changed the clicked block by now, and a mark on what is gone leads nobody.
                    if (marks != null && ArtifactStorageKeys.isItem(item.getArtifactStorageKey()) && Marks.canBear(report.remember())
                            && Boolean.TRUE.equals(ServerSurroundings.stands(player.getWorld(), report.remember()))) marks.leave(player.getWorld().getUID(), report.remember(), new Marks.Maker(item.getArtifactStorageKey(), context.genomeRevision(), definition.id()));
                },
                () -> { if (Objects.equals(item.abilityWaypoint(ID), point)) item.setAbilityWaypoint(ID, previous); }).about(subjects).costing(report.parts()).plus(report.extraTicks());
    }

    /** A sense that can do what a base ability does waits for the item's recovery whatever its own parts are set to cost. */
    @Override protected boolean rests(AbilityDefinition definition) {
        return super.rests(definition) || definition.sense() != null && definition.sense().tell().stream().anyMatch(reading -> reading.act() != null);
    }

    /** What stands above a player's hotbar, and since when. */
    record Line(long tick, String text, int length) { }
    private final Map<Player, Line> lines = new java.util.WeakHashMap<>();

    /**
     * What nobody asked for stays out of the chat. Above the hotbar a new line takes the place of the one before, so
     * what several worn items tell in the same tick is sent as one line; {@link Sense#LINE} saw to it that it fits.
     */
    @Override protected void tell(Player player, String text, AbilityEventContext context) {
        if (deliberate(context)) { super.tell(player, text, context); return; }
        var before = lines.get(player);
        var line = joined(before != null && before.tick() == context.gameTick() ? before : null, text, context.gameTick());
        if (line == null) return;
        lines.put(player, line);
        player.sendActionBar(line.text());
    }
    /** The line with {@code text} added; null when there is nothing to add. */
    static Line joined(Line before, String text, long tick) {
        int length = text.replaceAll("\u00a7.", "").length();
        if (length == 0) return null;
        return before == null ? new Line(tick, text, length)
                : new Line(tick, before.text() + "\u00a78" + Sense.BETWEEN + text, before.length() + Sense.BETWEEN.length() + length);
    }
    @Override protected long repeatQuietTicks(AbilityEventContext context) { return deliberate(context) ? 0L : 600L; }
    private static boolean deliberate(AbilityEventContext context) {
        return context.trigger() == AbilityTrigger.ON_BLOCK_INSPECT || context.trigger() == AbilityTrigger.ON_ENTITY_INSPECT;
    }
}
