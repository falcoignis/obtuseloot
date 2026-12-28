package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.Locale;

/**
 * An ability that does something in the world instead of telling something. It counts as used only when it changed
 * something, and costs recovery only then: {@link #prepare} returns null whenever there is nothing to do.
 */
abstract class Deed extends MeasuredUtilityEffect implements Lendable {
    protected final DeedServer server;
    private final boolean quiet;

    /** A {@code quiet} deed happens too often to be told each time. */
    Deed(DeedServer server, String key, double output, long recovery, boolean quiet) {
        super(key, output, recovery);
        this.server = java.util.Objects.requireNonNull(server); this.quiet = quiet;
    }
    Deed(DeedServer server, String key, double output, long recovery) { this(server, key, output, recovery, false); }

    /** {@code act} runs once recovery is reserved. Two deeds on the same {@code subject} are one observation to scoring. */
    protected static Report did(AbilityDefinition definition, String told, String subject, AbilityOutcomeType type, Runnable act) {
        return new Report(definition.name() + ": " + told, definition.id() + ":" + subject, 1, type, act, () -> { }).doing(definition.id());
    }
    protected static Report did(AbilityDefinition definition, AbilityEventContext context, String told, Runnable act) {
        return did(definition, told, String.valueOf(context.gameTick()), AbilityOutcomeType.WORLD_INTERACTION, act);
    }
    @Override public boolean lends() { return false; }
    @Override public long ticks() { return Math.max(0, setRecovery()); }
    @Override public obtuseloot.abilities.sense.Sense.Reach reach() { return obtuseloot.abilities.sense.Sense.Reach.FOUND; }
    @Override public obtuseloot.abilities.sense.Sense.Act lend(AbilityDefinition own, AbilityEventContext context, Player player, obtuseloot.abilities.sense.Thing at, Object thing) { return null; }
    /** A deed as part of an evolved ability: the same words without the name, at its own recovery. */
    protected final obtuseloot.abilities.sense.Sense.Act lent(AbilityDefinition own, obtuseloot.abilities.sense.Thing at, Report report) {
        if (report == null) return null;
        String done = report.text().startsWith(own.name() + ": ") ? report.text().substring(own.name().length() + 2) : report.text();
        return new obtuseloot.abilities.sense.Sense.Act(AbilityDefinition.catalogId(own.id()), at, done,
                Math.max(0, setRecovery()), report.commit());
    }
    /** What happens to the holder goes above the hotbar, not into the chat. */
    @Override protected void tell(Player player, String text, AbilityEventContext context) { if (!quiet) obtuseloot.integrations.StateLine.send(player, text); }

    /** Whether {@code by} may know that {@code other} is there. Nobody learns of a hidden player through an ability. */
    static boolean seen(Player by, Player other) {
        return other.isOnline() && !other.isDead() && other.getGameMode() != org.bukkit.GameMode.SPECTATOR && !other.isInvisible() && by.canSee(other);
    }
    /** Whether whatever guards this ground lets the player change the block. */
    protected boolean mayBuild(Player player, org.bukkit.block.Block block) { return obtuseloot.protection.Ask.change(player, block); }
    /** Whether the player may use the block as a hand would: open it, switch it, look into it. */
    protected boolean mayUse(Player player, org.bukkit.block.Block block) { return obtuseloot.protection.Ask.use(player, block); }
    /** Whether the player may call or help a creature that may be somebody's. */
    protected boolean mayTend(Player player, Entity creature) { return obtuseloot.protection.Ask.tend(player, creature); }

    static String named(Entity entity) { return entity instanceof Player player ? player.getName() : "the " + words(entity.getType().name()); }
    static String words(String name) { return name.toLowerCase(Locale.ROOT).replace('_', ' '); }
    static String count(int number, String one, String many) { return number + " " + (number == 1 ? one : many); }
    /** More than one of a creature, by its English name: "cows", "wolves", "foxes", "sheep". */
    static String many(String creature) {
        if (creature.endsWith("sheep") || creature.endsWith("cod") || creature.endsWith("salmon") || creature.endsWith("fish")) return creature;
        if (creature.endsWith("wolf")) return creature.substring(0, creature.length() - 1) + "ves";
        if (creature.endsWith("x") || creature.endsWith("s") || creature.endsWith("ch") || creature.endsWith("sh")) return creature + "es";
        if (creature.endsWith("man")) return creature.substring(0, creature.length() - 2) + "en";
        return creature + "s";
    }
}
