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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Runs the inherited program of a sense. What it looks at and tells is decided there, not here. */
public final class SenseEffect extends MeasuredUtilityEffect {
    public static final String ID = "perception.sense";
    private final java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders;
    private final obtuseloot.abilities.verbs.Verbs verbs;
    private final Sense.Acts acts;
    public SenseEffect() { this(name -> null); }
    /** {@code lenders} are the base abilities whose acts a sense of this catalog may borrow, by name. */
    public SenseEffect(java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders) { this(lenders, null, Sense.Acts.NONE); }
    /** {@code verbs} are the plain things an evolved ability can do besides, and {@code acts} what the catalog knows of the cost of each. */
    public SenseEffect(java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders, obtuseloot.abilities.verbs.Verbs verbs, Sense.Acts acts) {
        this(lenders, verbs, acts, null);
    }
    /**
     * What a sense looks at when something sets it off. The server's own view cannot be stood in for without the game's
     * registries, so a test hands in a world of its own. {@code taken}: what other senses have put on the holder's line
     * at this moment.
     */
    interface Around { obtuseloot.abilities.sense.Surroundings of(Player player, AbilityEventContext context, ArtifactWaypoint mark, int taken); }
    private final Around around;
    SenseEffect(java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders, obtuseloot.abilities.verbs.Verbs verbs, Sense.Acts acts, Around around) {
        super("sense", 1, Sense.TICKS_PER_PART);
        this.lenders = Objects.requireNonNull(lenders); this.verbs = verbs; this.acts = Objects.requireNonNull(acts);
        this.around = around != null ? around : (player, context, mark, taken) -> new ServerSurroundings(player, context, mark, lenders, verbs).beside(taken);
    }

    /** What one charge of an ability costs, in ticks. */
    private long price(Sense sense) { return sense.pace().dearer(sense.price(acts::ticks, acts::show)); }
    /** The charges as they stand with the time that has passed counted, without writing that to the item. */
    private obtuseloot.abilities.sense.Charge settled(AbilityDefinition definition, obtuseloot.artifacts.Artifact item, Player player) {
        var sense = definition.sense();
        return item.abilityCharge(definition.id()).settled(sense.pace(), price(sense), System.currentTimeMillis(),
                player.getStatistic(org.bukkit.Statistic.PLAY_ONE_MINUTE), player.getUniqueId());
    }
    @Override public String heldCharges(AbilityDefinition definition, obtuseloot.artifacts.Artifact item, Player player) {
        var sense = definition.sense();
        if (sense == null || sense.pace().charges() == 0) return null;
        return definition.name() + " " + settled(definition, item, player).left(sense.pace()) + "/" + sense.pace().charges();
    }
    /** The charges of an ability as they stand now, with the time that has passed counted. */
    private obtuseloot.abilities.sense.Charge charge(AbilityDefinition definition, obtuseloot.artifacts.Artifact item, Player player) {
        var before = item.abilityCharge(definition.id());
        var now = settled(definition, item, player);
        if (!now.equals(before)) item.setAbilityCharge(definition.id(), now);
        return now;
    }
    private static String charges(AbilityDefinition definition, int left, int of) {
        return obtuseloot.text.Look.pair(obtuseloot.text.Look.NAMED, definition.name(), obtuseloot.text.Look.TEXT + left + " of " + of + (of == 1 ? " charge" : " charges"));
    }

    /** What an ability does while its item is worn: nothing sets it off, so it is looked at with the rest of what a player has on. */
    public obtuseloot.abilities.PassiveAbilityEffect worn() {
        return new obtuseloot.abilities.PassiveAbilityEffect() {
            @Override public Contribution contribution(Player player, obtuseloot.artifacts.Artifact artifact, AbilityDefinition definition) { return null; }
            @Override public java.util.List<Contribution> contributions(Player player, obtuseloot.artifacts.Artifact artifact, AbilityDefinition definition) {
                Sense sense = definition.sense();
                if (sense == null || sense.input() != Sense.WORN || player.getGameMode() == org.bukkit.GameMode.SPECTATOR) return java.util.List.of();
                return sense.keep(new ServerSurroundings(player, null, null, lenders, verbs)).stream().map(kept -> new Contribution("verb:" + kept.key(), kept.strength(),
                        kept.key() + "@" + kept.strength(), () -> { Runnable end = kept.begin().get(); return end::run; })).toList();
            }
        };
    }

    /** A charge that returns by something the holder does cares about that occasion although the ability answers another. */
    @Override public boolean watches(AbilityDefinition definition, AbilityTrigger occasion) {
        Sense sense = definition.sense();
        return sense != null && sense.pace().by() instanceof Sense.Deed deed && deed.on() == occasion;
    }
    @Override public void watched(AbilityDefinition definition, AbilityEventContext context, Player player) {
        Sense sense = definition.sense();
        if (!watches(definition, context.trigger()) || !player.hasPermission("obtuseloot.abilities")) return;
        var deed = (Sense.Deed) sense.pace().by();
        var item = context.artifact();
        var before = item.abilityCharge(definition.id());
        if (before.used() <= 0 || !Sense.holds(deed.when(), new ServerSurroundings(player, context, null, lenders, verbs))) return;
        var after = before.paid(sense.pace(), acts.pays(deed.on()), price(sense));
        item.setAbilityCharge(definition.id(), after);
        // A charge that is back is a change of state, which is what the line above the hotbar is for.
        if (after.left(sense.pace()) > before.left(sense.pace())) obtuseloot.integrations.StateLine.send(player, charges(definition, after.left(sense.pace()), sense.pace().charges()));
    }

    @Override public Set<AbilityTrigger> otherTriggers() { return Set.copyOf(SenseMutation.INPUTS); }

    @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
        Sense sense = definition.sense();
        if (sense == null || sense.input() == Sense.WORN) return null;
        var item = context.artifact();
        var pace = sense.pace();
        var charge = pace.charges() == 0 ? null : charge(definition, item, player);
        if (charge != null && charge.left(pace) < 1) return null;
        var line = deliberate(context) ? null : lines.get(player);
        var surroundings = around.of(player, context, item.abilityWaypoint(ID), line != null && line.tick() == context.gameTick() ? line.length() : 0);
        var report = sense.sense(surroundings);
        if (report == null) return null;
        // An ability that was to do something and was not allowed to has not been used: it tells nothing either, spends
        // no charge and costs no recovery. Had it done any of what it does, the rest that was refused is simply left out.
        if (obtuseloot.protection.Ask.refused() && !report.did()) return null;
        // What is only for show costs nothing, earns nothing and is not told.
        if (report.showOnly()) return new Report("", "", 0, AbilityOutcomeType.INFORMATION, () -> report.acts().forEach(act -> act.commit().run()), () -> { }).costing(0);
        // With no room left on the line it marked or did something without a word.
        String text = report.text().isEmpty() ? "" : definition.name() + ": " + report.text();
        var subjects = report.about().stream().map(Thing::id).toList();
        var marks = ObtuseLoot.get() == null || ObtuseLoot.get().getLocalEcosystem() == null ? null : ObtuseLoot.get().getLocalEcosystem().marks();
        if (marks != null) marks.found(item.getArtifactStorageKey(), definition.id(), report.about());
        Runnable acts = () -> {
            report.acts().forEach(act -> act.commit().run());
            if (charge == null) return;
            var spent = charge.spent();
            item.setAbilityCharge(definition.id(), spent);
            obtuseloot.integrations.StateLine.send(player, charges(definition, spent.left(pace), pace.charges()));
        };
        // What was asked for by a click counts at once. What an item does by itself, in answer to a jump or a blow or
        // while its holder travels, or to its holder on a click that fed a cow, counts like anything it tells: when the
        // holder goes on to deal with what it was done to. Whatever did something is said each time.
        boolean did = report.did();
        String key = did ? text + ":" + context.gameTick() : text;
        var asked = report.asked(context.trigger(), context.runtimeContext() != null && context.runtimeContext().taken(), surroundings::target);
        var kind = asked.isEmpty() ? null : AbilityOutcomeType.WORLD_INTERACTION;
        if (report.remember() == null) return new Report(text, key, 1, kind == null ? AbilityOutcomeType.INFORMATION : kind, acts, () -> { })
                .about(subjects).costing(report.parts()).plus(report.extraTicks()).apart(charge != null).doing(sense.deed(report.done()));
        var previous = item.abilityWaypoint(ID);
        var point = new ArtifactWaypoint(player.getWorld().getUID(), report.remember().x(), report.remember().y(), report.remember().z());
        return new Report(text, key, 1, kind != null ? kind : subjects.isEmpty() ? AbilityOutcomeType.MEMORY_MARK : AbilityOutcomeType.INFORMATION,
                () -> {
                    acts.run();
                    item.setAbilityWaypoint(ID, point);
                    // Tilling or stripping has changed the clicked block by now, and a mark on what is gone leads nobody.
                    if (marks != null && ArtifactStorageKeys.isItem(item.getArtifactStorageKey()) && Marks.canBear(report.remember())
                            && Boolean.TRUE.equals(ServerSurroundings.stands(player.getWorld(), report.remember()))) marks.leave(player.getWorld().getUID(), report.remember(), new Marks.Maker(item.getArtifactStorageKey(), context.genomeRevision(), definition.id()));
                },
                () -> { if (Objects.equals(item.abilityWaypoint(ID), point)) item.setAbilityWaypoint(ID, previous); }).about(subjects).costing(report.parts()).plus(report.extraTicks()).apart(charge != null).doing(sense.deed(report.done()));
    }

    /** A sense that can do what a base ability does waits for the item's recovery whatever its own parts are set to cost. */
    @Override protected boolean rests(AbilityDefinition definition) {
        Sense sense = definition.sense();
        // One that holds charges of its own pays with those, and one that is only for show has nothing to pay for.
        if (sense != null && (sense.pace().charges() > 0 || sense.tell().stream().allMatch(reading -> reading.act() != null && acts.show(reading)))) return false;
        return super.rests(definition) || sense != null && sense.tell().stream().anyMatch(reading -> reading.act() != null);
    }

    /** What an item last told a player without being asked, and since when. */
    record Line(long tick, String text, int length) { }
    private final Map<Player, Line> lines = new java.util.WeakHashMap<>();

    /**
     * What nobody asked for stays out of the chat, and off the line above the hotbar, which the owner keeps for changes
     * of state (2026-12-24): it stands at the top of the screen for a few seconds. A new line takes the place of the one
     * before, so what several worn items tell in the same tick is sent as one line; {@link Sense#LINE} saw to it that
     * it fits.
     */
    @Override protected void tell(Player player, String text, AbilityEventContext context) {
        if (deliberate(context)) { super.tell(player, text, context); return; }
        var before = lines.get(player);
        var line = joined(before != null && before.tick() == context.gameTick() ? before : null, text, context.gameTick());
        if (line == null) return;
        lines.put(player, line);
        var stage = obtuseloot.abilities.verbs.Stage.live();
        // Without a running plugin there is no top of the screen to write on, as in a test.
        if (stage != null) stage.notice(player, line.text()); else obtuseloot.integrations.StateLine.send(player, line.text());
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
