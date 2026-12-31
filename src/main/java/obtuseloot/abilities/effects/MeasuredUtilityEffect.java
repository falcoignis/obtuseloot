package obtuseloot.abilities.effects;

import obtuseloot.abilities.*;
import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.config.RuntimeSettings;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.Objects;

/** Delivery and owned-item state share one recovery reservation and rollback boundary. */
abstract class MeasuredUtilityEffect implements LiveAbilityEffect {
    private final String tuningKey;
    private final double defaultOutput;
    private final long defaultRecovery;

    protected MeasuredUtilityEffect(String tuningKey, double defaultOutput, long defaultRecovery) {
        this.tuningKey = tuningKey; this.defaultOutput = defaultOutput; this.defaultRecovery = defaultRecovery;
    }
    /** As the server has it set, before any item's genes. */
    protected final double setOutput() { return RuntimeSettings.get().utilityOutput(tuningKey, defaultOutput); }
    protected final long setRecovery() { return RuntimeSettings.get().utilityRecovery(tuningKey, defaultRecovery); }
    /** A report such as "Weather Omen: clear sky | no thunder" with its title and separators told apart by color. */
    static String chat(String report) {
        int title = report.indexOf(": ");
        return obtuseloot.text.Look.told(report);
    }
    protected record Report(String text, String key, double benefit, AbilityOutcomeType type,
                            Runnable commit, Runnable rollback, List<String> subjects, int parts, long extra, boolean apart, String deed) {
        protected Report(String text, String key, double benefit, AbilityOutcomeType type, Runnable commit, Runnable rollback) {
            this(text, key, benefit, type, commit, rollback, List.of(), 1, 0, false, null);
        }
        /**
         * It does something to the world or to somebody, and does not only tell: {@code deed} names what, apart from how
         * strongly, when and how often. Whether doing it unasked helps is tried under that name ({@link obtuseloot.ecology.Fortunes}).
         */
        protected Report doing(String deed) { return new Report(text, key, benefit, type, commit, rollback, subjects, parts, extra, apart, deed); }
        /** It pays for itself, with a charge of its own: the item's other abilities need not wait for it. */
        protected Report apart(boolean apart) { return new Report(text, key, benefit, type, commit, rollback, subjects, parts, extra, apart, deed); }
        protected Report(String text, String key, double benefit, AbilityOutcomeType type) {
            this(text, key, benefit, type, () -> { }, () -> { });
        }
        /** The blocks, creatures or places the text is about. The report earns credit when the holder acts on one. */
        protected Report about(List<String> things) { return new Report(text, key, benefit, type, commit, rollback, things, parts, extra, apart, deed); }
        /** Recovery is per part; only an ability made of parts has more than one. */
        protected Report costing(int parts) { return new Report(text, key, benefit, type, commit, rollback, subjects, parts, extra, apart, deed); }
        /** Recovery in ticks on top of the parts, whatever a part is set to cost. */
        protected Report plus(long ticks) { return new Report(text, key, benefit, type, commit, rollback, subjects, parts, ticks, apart, deed); }
    }
    protected static Report information(String title, List<String> facts, double output, String key) {
        return information(title, facts, facts, output, key);
    }
    protected static Report information(String title, List<String> facts, List<String> identities, double output, String key) {
        if (facts.size() != identities.size()) throw new IllegalArgumentException("Mismatched information identities");
        long budget = Math.max(1L, (long) Math.floor(output));
        var delivered = facts.stream().limit(budget).toList();
        if (delivered.isEmpty()) return null;
        String text = title + ": " + String.join(" | ", delivered);
        String identity = String.join(";", identities.stream().limit(budget).toList());
        return new Report(text, key + ":" + identity, delivered.size(), AbilityOutcomeType.INFORMATION);
    }
    /**
     * How long an unchanged report stays out of chat after it was last observed: 0 always announces (deliberate
     * input), Long.MAX_VALUE never repeats. Scoring is unaffected; it applies its own repeat penalty.
     */
    protected long repeatQuietTicks(AbilityEventContext context) { return 0L; }
    protected void tell(Player player, String text, AbilityEventContext context) { player.sendMessage(text); }
    private record Listener(String artifactKey, java.util.UUID holder, String ability) { }
    private record Announced(String reportKey, long gameTick) { }
    private static final int ANNOUNCED_LIMIT = 4096;
    private final java.util.Map<Listener, Announced> lastAnnounced = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<Listener, Announced> eldest) {
                    return size() > ANNOUNCED_LIMIT;
                }
            });
    @Override public final void forget(java.util.UUID holder) {
        lastAnnounced.keySet().removeIf(listener -> listener.holder().equals(holder));
    }
    private boolean shouldAnnounce(Listener listener, String reportKey, long gameTick, long quiet) {
        if (quiet <= 0L || listener.artifactKey() == null) return true;
        var previous = lastAnnounced.get(listener);
        return previous == null || !previous.reportKey().equals(reportKey) || gameTick - previous.gameTick() > quiet;
    }
    protected abstract Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output);

    /** Whether this ability waits for the item's shared recovery. One that never needs any does not. */
    protected boolean rests(AbilityDefinition definition) { return RuntimeSettings.get().utilityRecovery(tuningKey, defaultRecovery) > 0; }
    @Override public final AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context, int stage) {
        return execute(definition, context, stage, AbilityPerformance.FIXED);
    }
    @Override public final AbilityExecutionResult execute(AbilityDefinition definition, AbilityEventContext context,
                                                        int stage, AbilityPerformance performance) {
        if (!context.liveExecution()) return suppressed(definition, context, "live-context-required");
        if (!Bukkit.isPrimaryThread()) return suppressed(definition, context, "server-thread-required");
        if (!applicable(context)) return suppressed(definition, context, "input-not-applicable");
        Event event = context.liveEvent();
        if (event instanceof Cancellable cancelled && cancelled.isCancelled())
            return suppressed(definition, context, "event-denied");
        if (event instanceof PlayerInteractEvent interaction
                && (interaction.useInteractedBlock() == Event.Result.DENY || interaction.useItemInHand() == Event.Result.DENY))
            return suppressed(definition, context, "interaction-denied");
        EquipmentSlot hand = event instanceof PlayerInteractEvent interaction ? interaction.getHand()
                : event instanceof PlayerInteractEntityEvent interaction ? interaction.getHand() : null;
        if (hand != null && hand != (context.activation() == null ? EquipmentSlot.HAND : context.activation().slot()))
            return suppressed(definition, context, "input-hand-mismatch");
        Player player = event instanceof PlayerEvent playerEvent ? playerEvent.getPlayer()
                : Bukkit.getPlayer(context.artifact().getOwnerId());
        // A spectator is not there for anyone: their items tell nothing, do nothing and earn nothing.
        if (player == null || !player.isOnline() || player.isDead() || player.getGameMode() == org.bukkit.GameMode.SPECTATOR
                || !player.getUniqueId().equals(context.artifact().getOwnerId()))
            return suppressed(definition, context, "holder-unavailable");
        if (context.position() != null && !context.position().worldId().equals(player.getWorld().getUID()))
            return suppressed(definition, context, "world-changed");
        if (!player.hasPermission("obtuseloot.abilities") || !player.hasPermission("obtuseloot.ability." + definition.catalogId()))
            return suppressed(definition, context, "permission-denied");
        var artifact = context.artifact();
        if (context.gameTick() < 0 || !Objects.equals(context.genomeRevision(), GenomeRevision.capture(artifact)))
            return suppressed(definition, context, "stale-or-unclocked-context");
        // An ability that needs no recovery neither makes the item's others wait nor waits for them: "phantoms leave you
        // alone" has to hold while another ability of the item recovers.
        if (rests(definition) && context.gameTick() < artifact.abilitiesReadyAt())
            return suppressed(definition, context, "ability-recovering");
        if (!artifact.beginAbilityExecution(definition.id())) return suppressed(definition, context, "ability-in-progress");
        try {
            var settings = RuntimeSettings.get();
            double output = performance.output(settings.utilityOutput(tuningKey, defaultOutput));
            long recovery = performance.recoveryTicks(settings.utilityRecovery(tuningKey, defaultRecovery));
            obtuseloot.protection.Ask.begin();
            Report report = prepare(definition, context, player, output);
            // What a guard refused was not tried: it costs nothing and is no outcome for the item to learn from.
            if (report == null && obtuseloot.protection.Ask.refused()) return suppressed(definition, context, obtuseloot.protection.Ask.REASON);
            if (report == null) return AbilityExecutionResult.observed(definition, context,
                    AbilityOutcomeType.INFORMATION, 0, "utility-unavailable", null);
            // Nobody asked for what an item does by itself. So that it can be told whether it does its holder any good,
            // now and then an occasion passes unanswered, at random, and how the two kinds of occasion go is compared.
            // It costs the item nothing, and nothing is said.
            // A click that opened a door asked for that; what an ability did elsewhere on it came unasked, though it is not tried.
            boolean elsewhere = context.runtimeContext() != null && context.runtimeContext().taken() && report.type() != AbilityOutcomeType.WORLD_INTERACTION;
            var unasked = context.trigger().asked() && !elsewhere ? null : unasked(definition, context, player, report.deed());
            if (report.deed() != null && report.benefit() > 0 && !context.trigger().asked() && unasked != null && heldBack(unasked))
                return suppressed(definition, context, "passed-for-comparison");
            recovery = Math.addExact(Math.multiplyExact(report.parts(), recovery), report.extra());
            long previous = artifact.abilityReadyAt(definition.id());
            long readyAt = Math.addExact(context.gameTick(), recovery);
            var result = AbilityExecutionResult.observed(definition, context, report.type(), report.benefit(), null, report.text())
                    .withObservationKey(report.key()).withPerformance(new AbilityPerformanceMeasurement(report.benefit(), recovery));
            if (!report.apart()) artifact.setAbilityReadyAt(definition.id(), readyAt);
            try {
                obtuseloot.ecology.Unasked.during(unasked, report.commit());
                // Kept per holder: whoever takes the item over has not heard any of it yet.
                var listener = new Listener(artifact.getArtifactStorageKey(), player.getUniqueId(), definition.id());
                long quiet = repeatQuietTicks(context);
                if (shouldAnnounce(listener, report.key(), context.gameTick(), quiet)) {
                    // What is seen to happen needs no line of text.
                    if (!report.text().isBlank()) tell(player, chat(report.text()), context);
                    // Being at a place already is not going there.
                    result = result.withSubjects(report.subjects().stream().filter(subject -> !subject.startsWith("place:")
                            || !ServerSurroundings.arrived(player.getLocation(), subject)).toList());
                }
                if (quiet > 0L && listener.artifactKey() != null)
                    lastAnnounced.put(listener, new Announced(report.key(), context.gameTick()));
            } catch (RuntimeException | Error failure) {
                try { report.rollback().run(); } catch (RuntimeException | Error rollback) { failure.addSuppressed(rollback); }
                if (!report.apart() && artifact.abilityReadyAt(definition.id()) == readyAt) artifact.setAbilityReadyAt(definition.id(), previous);
                throw failure;
            }
            return result;
        } finally { artifact.endAbilityExecution(definition.id()); }
    }
    private static obtuseloot.ecology.LocalEcosystem ecosystem() {
        var plugin = obtuseloot.ObtuseLoot.get();
        return plugin == null ? null : plugin.getLocalEcosystem();
    }
    /** What is about to be done, as something nobody asked for; null where nobody keeps count of that. */
    private static obtuseloot.ecology.Unasked unasked(AbilityDefinition definition, AbilityEventContext context, Player player, String deed) {
        return context.position() == null || ecosystem() == null ? null : new obtuseloot.ecology.Unasked(new obtuseloot.ecology.Fortunes.Trial(context.artifact(),
                context.genomeRevision(), definition, context.trigger(), player.getUniqueId(), context.position(), deed),
                obtuseloot.ecology.ActionTarget.of(context.trigger(), context.liveEvent()), context.gameTick());
    }
    private static boolean heldBack(obtuseloot.ecology.Unasked what) {
        return ecosystem().holdsBack(what.trial(), what.kind());
    }
    private AbilityExecutionResult suppressed(AbilityDefinition definition, AbilityEventContext context, String reason) {
        return new AbilityExecutionResult(definition.id(), definition.mechanic(), context.trigger(),
                context.artifact().getArtifactStorageKey(), context.artifact().getOwnerId(), AbilityExecutionStatus.SUPPRESSED,
                AbilityOutcomeType.INFORMATION, false, reason, null);
    }
}
