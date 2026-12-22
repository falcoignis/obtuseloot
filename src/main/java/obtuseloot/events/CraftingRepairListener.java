package obtuseloot.events;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Arrays;
import java.util.function.Predicate;

/** Two damaged items combined in a crafting grid make a new, plain one. An artifact must not be lost that way. */
public final class CraftingRepairListener implements Listener {
    private final Predicate<ItemStack> isArtifact;

    public CraftingRepairListener(Predicate<ItemStack> isArtifact) { this.isArtifact = isArtifact; }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepare(PrepareItemCraftEvent event) {
        if (event.isRepair() && Arrays.stream(event.getInventory().getMatrix()).anyMatch(isArtifact)) {
            event.getInventory().setResult(null);
        }
    }
}
