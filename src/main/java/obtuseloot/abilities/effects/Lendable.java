package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import org.bukkit.entity.Player;

/**
 * A base ability whose act an evolved ability can borrow: what it does to a block, a creature or the holder, without the
 * click that usually sets it off. Everything else stays the base ability's own: what it fits, what guards the ground,
 * its strength and its recovery.
 */
public interface Lendable {
    /** False for an ability that has nothing of the kind. */
    boolean lends();
    /** What it may be done to. */
    Sense.Reach reach();
    /** What doing it costs, in ticks of recovery. */
    default long ticks() { return 0; }
    /**
     * What it would do now to {@code thing}, a block, a creature or the holder; null when there is nothing to do or
     * whoever guards the thing says no. For a block that was not clicked the ability asks that itself.
     * {@code own} is the base ability, {@code at} the same thing as a sense sees it.
     */
    Sense.Act lend(AbilityDefinition own, AbilityEventContext context, Player player, Thing at, Object thing);
}
