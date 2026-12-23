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
    /** Lets other plugins refuse what is about to be done; false when one did. */
    boolean allowed(Event event);
    /** The player's attribute with that game name, or null. */
    AttributeInstance attribute(Player player, String name);
    /** Whether this stack is an artifact, which never changes hands by an ability. */
    boolean artifact(org.bukkit.inventory.ItemStack stack);

    DeedServer LIVE = new DeedServer() {
        @Override public boolean effect(LivingEntity on, String name, int ticks, int level) {
            var type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(name));
            if (type == null) return false;
            var held = on.getPotionEffect(type);
            if (held != null && held.getAmplifier() >= level && (held.isInfinite() || held.getDuration() >= ticks)) return false;
            return on.addPotionEffect(new PotionEffect(type, ticks, level, true, false, true));
        }
        @Override public void later(Runnable task) { Bukkit.getScheduler().runTask(ObtuseLoot.get(), task); }
        @Override public boolean allowed(Event event) {
            Bukkit.getPluginManager().callEvent(event);
            return !(event instanceof Cancellable refused && refused.isCancelled());
        }
        @Override public AttributeInstance attribute(Player player, String name) {
            var attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name));
            return attribute == null ? null : player.getAttribute(attribute);
        }
        @Override public boolean artifact(org.bukkit.inventory.ItemStack stack) {
            return ObtuseLoot.get() != null && ObtuseLoot.get().getArtifactItemStorage().readStorageKey(stack) != null;
        }
    };
}
