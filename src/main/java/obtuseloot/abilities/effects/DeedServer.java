package obtuseloot.abilities.effects;

import obtuseloot.ObtuseLoot;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.potion.PotionEffect;

/** What an ability needs from the server besides the things it acts on. Tests have no registries or scheduler and supply their own. */
public interface DeedServer {
    /** Gives the effect with that game name, unless the creature has it at least as strong for at least as long. */
    boolean effect(LivingEntity on, String name, int ticks, int level);
    /** Once the game has finished with the event at hand: the push of a blow, for one, is applied after it. */
    void later(Runnable task);
    /** After this many ticks. */
    default void later(int ticks, Runnable task) { if (ticks <= 1) later(task); else later(() -> later(ticks - 1, task)); }
    /** Whether the creature has the effect with that game name already. */
    default boolean has(LivingEntity on, String name) { return false; }
    /** Throws a gliding player forward as a rocket would; false when it could not. */
    default boolean boost(Player player) { return false; }
    /** Lets other plugins refuse what is about to be done; false when one did. */
    boolean allowed(Event event);
    /** The player's attribute with that game name, or null. */
    AttributeInstance attribute(Player player, String name);
    /** Whether this stack is an artifact, which never changes hands by an ability. */
    boolean artifact(org.bukkit.inventory.ItemStack stack);
    /** Whether consuming this is eating: a potion, milk or an ominous bottle is consumed just the same. */
    boolean food(org.bukkit.inventory.ItemStack stack);
    /** Has the creature walk to the player for that many ticks, until it is within three blocks. */
    default void summon(org.bukkit.entity.Mob mob, Player to, double speed, int ticks) { mob.getPathfinder().moveTo(to, speed); }

    DeedServer LIVE = new DeedServer() {
        @Override public boolean effect(LivingEntity on, String name, int ticks, int level) {
            var type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(name));
            if (type == null) return false;
            var held = on.getPotionEffect(type);
            if (held != null && held.getAmplifier() >= level && (held.isInfinite() || held.getDuration() >= ticks)) return false;
            return on.addPotionEffect(new PotionEffect(type, ticks, level, true, false, true));
        }
        @Override public boolean has(LivingEntity on, String name) {
            var type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(name));
            return type != null && on.hasPotionEffect(type);
        }
        @Override public boolean boost(Player player) {
            return player.isGliding() && player.fireworkBoost(new org.bukkit.inventory.ItemStack(org.bukkit.Material.FIREWORK_ROCKET)) != null;
        }
        @Override public void later(Runnable task) { Bukkit.getScheduler().runTask(ObtuseLoot.get(), task); }
        /** Not a chain of next-tick tasks: a task that a running task schedules for at once runs in the same tick. */
        @Override public void later(int ticks, Runnable task) { Bukkit.getScheduler().runTaskLater(ObtuseLoot.get(), task, ticks); }
        /**
         * A path alone does not hold: an animal that begins to stroll on the way takes its own path instead. So for these
         * ticks coming to the player is one of its goals, ahead of wandering. It ranks below sitting, breeding and, for most
         * animals, panic, so a pet can be told to sit at once and a frightened cow still runs.
         */
        @Override public void summon(org.bukkit.entity.Mob mob, Player to, double speed, int ticks) {
            var goals = Bukkit.getMobGoals();
            var key = com.destroystokyo.paper.entity.ai.GoalKey.of(org.bukkit.entity.Mob.class, new NamespacedKey(ObtuseLoot.get(), "called"));
            int until = Bukkit.getCurrentTick() + ticks;
            var coming = new com.destroystokyo.paper.entity.ai.Goal<org.bukkit.entity.Mob>() {
                private int next;
                @Override public boolean shouldActivate() {
                    return Bukkit.getCurrentTick() < until && to.isOnline() && !to.isDead() && mob.getWorld().equals(to.getWorld())
                            && mob.getLocation().distanceSquared(to.getLocation()) > 9;
                }
                @Override public void start() { next = 0; }
                @Override public void tick() {
                    if (Bukkit.getCurrentTick() < next) return;
                    next = Bukkit.getCurrentTick() + 10;
                    mob.getPathfinder().moveTo(to, speed);
                }
                @Override public void stop() { mob.getPathfinder().stopPathfinding(); }
                @Override public com.destroystokyo.paper.entity.ai.GoalKey<org.bukkit.entity.Mob> getKey() { return key; }
                @Override public java.util.EnumSet<com.destroystokyo.paper.entity.ai.GoalType> getTypes() {
                    return java.util.EnumSet.of(com.destroystokyo.paper.entity.ai.GoalType.MOVE);
                }
            };
            goals.removeGoal(mob, key);
            goals.addGoal(mob, 3, coming);
            later(ticks + 1, () -> { if (mob.isValid() && goals.getGoal(mob, key) == coming) goals.removeGoal(mob, key); });
        }
        @Override public boolean allowed(Event event) {
            Bukkit.getPluginManager().callEvent(event);
            return !(event instanceof Cancellable refused && refused.isCancelled());
        }
        @Override public AttributeInstance attribute(Player player, String name) {
            var attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
            return attribute == null ? null : player.getAttribute(attribute);
        }
        @Override public boolean food(org.bukkit.inventory.ItemStack stack) { return stack.hasData(io.papermc.paper.datacomponent.DataComponentTypes.FOOD); }
        @Override public boolean artifact(org.bukkit.inventory.ItemStack stack) {
            return ObtuseLoot.get() != null && ObtuseLoot.get().getArtifactItemStorage().readStorageKey(stack) != null;
        }
    };
}
