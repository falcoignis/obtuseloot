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
abstract class Deed extends MeasuredUtilityEffect {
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
        return new Report(definition.name() + ": " + told, definition.id() + ":" + subject, 1, type, act, () -> { });
    }
    protected static Report did(AbilityDefinition definition, AbilityEventContext context, String told, Runnable act) {
        return did(definition, told, String.valueOf(context.gameTick()), AbilityOutcomeType.WORLD_INTERACTION, act);
    }
    /** What happens to the holder goes above the hotbar, not into the chat. */
    @Override protected void tell(Player player, String text, AbilityEventContext context) { if (!quiet) player.sendActionBar(text); }

    static String named(Entity entity) { return entity instanceof Player player ? player.getName() : "the " + words(entity.getType().name()); }
    static String words(String name) { return name.toLowerCase(Locale.ROOT).replace('_', ' '); }
    static String count(int number, String one, String many) { return number + " " + (number == 1 ? one : many); }
}
