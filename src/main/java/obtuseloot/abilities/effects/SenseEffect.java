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

import java.util.Objects;
import java.util.Set;

/** Runs the inherited program of a sense. What it looks at and tells is decided there, not here. */
public final class SenseEffect extends MeasuredUtilityEffect {
    public static final String ID = "perception.sense";
    public SenseEffect() { super("sense", 1, Sense.TICKS_PER_PART); }

    @Override public Set<AbilityTrigger> otherTriggers() { return Set.copyOf(SenseMutation.INPUTS); }
    @Override protected long parts(AbilityDefinition definition) { return definition.sense() == null ? 1 : definition.sense().size(); }

    @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
        Sense sense = definition.sense();
        if (sense == null) return null;
        var item = context.artifact();
        var report = sense.sense(new ServerSurroundings(player, context, item.abilityWaypoint(ID)));
        if (report == null) return null;
        String text = definition.name() + ": " + report.text();
        var subjects = report.about().stream().map(Thing::id).toList();
        if (report.remember() == null) return new Report(text, text, 1, AbilityOutcomeType.INFORMATION).about(subjects);
        var previous = item.abilityWaypoint(ID);
        var point = new ArtifactWaypoint(player.getWorld().getUID(), report.remember().x(), report.remember().y(), report.remember().z());
        var marks = ObtuseLoot.get() == null || ObtuseLoot.get().getLocalEcosystem() == null ? null : ObtuseLoot.get().getLocalEcosystem().marks();
        return new Report(text, text, 1, subjects.isEmpty() ? AbilityOutcomeType.MEMORY_MARK : AbilityOutcomeType.INFORMATION,
                () -> {
                    item.setAbilityWaypoint(ID, point);
                    // Tilling or stripping has changed the clicked block by now, and a mark on what is gone leads nobody.
                    if (marks != null && ArtifactStorageKeys.isItem(item.getArtifactStorageKey()) && Marks.canBear(report.remember())
                            && Boolean.TRUE.equals(ServerSurroundings.stands(player.getWorld(), report.remember()))) marks.leave(player.getWorld().getUID(), report.remember(), new Marks.Maker(item.getArtifactStorageKey(), context.genomeRevision(), definition.id()));
                },
                () -> { if (Objects.equals(item.abilityWaypoint(ID), point)) item.setAbilityWaypoint(ID, previous); }).about(subjects);
    }

    /** What nobody asked for stays out of the chat. */
    @Override protected void tell(Player player, String text, AbilityEventContext context) {
        if (deliberate(context)) super.tell(player, text, context); else player.sendActionBar(text);
    }
    @Override protected long repeatQuietTicks(AbilityEventContext context) { return deliberate(context) ? 0L : 600L; }
    private static boolean deliberate(AbilityEventContext context) {
        return context.trigger() == AbilityTrigger.ON_BLOCK_INSPECT || context.trigger() == AbilityTrigger.ON_ENTITY_INSPECT;
    }
}
