package obtuseloot.combat;

import obtuseloot.ObtuseLoot;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.inventory.ItemStack;

import java.util.Objects;
import java.util.function.Function;

/** Only the main-hand item earns combat credit, and only for blows it dealt itself. */
public final class CombatCredit {
    private CombatCredit() { }

    /** The player whose main-hand item dealt this blow, or null. */
    public static Player attacker(Entity damager) {
        Player player = damager instanceof Player direct ? direct
                : damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter ? shooter : null;
        return player != null && dealtByHeldItem(player, damager) ? player : null;
    }

    /** The player whose held item made this kill, or null. */
    public static Player killer(org.bukkit.event.entity.EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        return killer != null && !killer.equals(event.getEntity())
                && dealtByHeldItem(killer, event.getDamageSource().getDirectEntity()) ? killer : null;
    }

    public static boolean dealtByHeldItem(Player player, Entity damager) {
        return dealtByHeldItem(player, damager, ObtuseLoot.get().getArtifactItemStorage()::readStorageKey);
    }

    /** False for a shot or throw whose weapon has left the main hand since. */
    static boolean dealtByHeldItem(Player player, Entity damager, Function<ItemStack, String> storageKey) {
        if (!(damager instanceof AbstractArrow arrow) || arrow.getWeapon() == null) return true;
        return Objects.equals(storageKey.apply(arrow.getWeapon()),
                storageKey.apply(player.getInventory().getItemInMainHand()));
    }
}
