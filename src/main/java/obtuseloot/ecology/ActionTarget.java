package obtuseloot.ecology;

import obtuseloot.abilities.AbilityTrigger;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.BlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import java.util.Locale;

/** The exact kind of thing an action was measured on; no grouping or adjacency between kinds. */
public final class ActionTarget {
    /** A movement effect, such as a jump in the air. */
    public static final String NONE = "none";
    /** Reaching a remembered place. */
    public static final String PLACE = "place";
    /** Kinds that need no act on a thing: everybody moves and goes back to places. */
    static final java.util.Set<String> EVERYONES = java.util.Set.of(NONE, PLACE);
    private ActionTarget() { }

    /** Read when the observation is recorded, after the effect ran; a broken block is read from its captured state. */
    public static String of(Event event) {
        if (event instanceof PlayerInteractEvent interaction && interaction.getClickedBlock() != null)
            return key(interaction.getClickedBlock().getType().name());
        if (event instanceof BlockDropItemEvent drop) return key(drop.getBlockState().getType().name());
        if (event instanceof BlockEvent block) return key(block.getBlock().getType().name());
        return NONE;
    }
    /** What is done with a shot, from the release to where it comes down. */
    public static final String SHOT = "shot";

    /**
     * What an occasion was about, for everything that is not a click on a block or the breaking of one: the kind of
     * creature struck, slain, bred or met, what did the harm, what was eaten or made, and for what has no thing at all
     * the deed itself. A holder who jumps a thousand times has done one kind of thing, as with a thousand stones, so an
     * ability that answers a jump competes with others that do and not with one that answers a kill.
     */
    public static String of(AbilityTrigger trigger, Event event) {
        String block = of(event);
        if (!block.equals(NONE) || trigger == null) return block;
        String kind = switch (trigger) {
            case ON_JUMP -> "jump";
            case ON_SNEAK -> "sneak";
            case ON_SHOOT, ON_PROJECTILE_APEX, ON_PROJECTILE_LAND -> SHOT;
            default -> switch (event) {
                case EntityDamageByEntityEvent blow when trigger == AbilityTrigger.ON_STRIKE || trigger == AbilityTrigger.ON_PROJECTILE_HIT -> kind(blow.getEntity());
                case EntityDamageByEntityEvent blow -> kind(blow.getDamager() instanceof Projectile shot && shot.getShooter() instanceof Entity shooter ? shooter : blow.getDamager());
                case EntityDamageEvent harm -> key(harm.getCause().name());
                case EntityPotionEffectEvent effect when effect.getNewEffect() != null -> effect.getNewEffect().getType().getKey().getKey();
                case EntityDeathEvent death -> kind(death.getEntity());
                case EntityBreedEvent breed -> kind(breed.getEntity());
                case EntityTargetEvent met -> kind(met.getEntity());
                case PlayerItemConsumeEvent meal -> key(meal.getItem().getType().name());
                case CraftItemEvent craft -> key(craft.getRecipe().getResult().getType().name());
                case null, default -> NONE;
            };
        };
        return valid(kind) ? kind : NONE;
    }
    private static String kind(Entity entity) { return key(entity.getType().name()); }

    public static boolean valid(String target) { return target != null && target.matches("[a-z0-9_]+"); }
    private static String key(String material) { return material.toLowerCase(Locale.ROOT); }
}
