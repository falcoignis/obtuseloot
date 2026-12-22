package obtuseloot.events;

import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.*;

class CraftingRepairListenerTest {
    private static final class Stack extends ItemStack { }
    private final ItemStack artifact = new Stack(), plain = new Stack(), result = new Stack();

    @Test void onlyARepairThatWouldConsumeAnArtifactIsBlocked() {
        assertNull(craft(true, null, plain, artifact));
        assertSame(result, craft(true, plain, plain, null));
        assertSame(result, craft(false, artifact, plain, null), "Other recipes are the player's choice");
    }

    private ItemStack craft(boolean repair, ItemStack... matrix) {
        var shown = new ItemStack[]{result};
        var grid = (CraftingInventory) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{CraftingInventory.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getMatrix" -> matrix; case "setResult" -> { shown[0] = (ItemStack) args[0]; yield null; }
            case "hashCode" -> 1; default -> throw new AssertionError(method.getName()); });
        var view = (InventoryView) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{InventoryView.class}, (proxy, method, args) -> grid);
        new CraftingRepairListener(item -> item == artifact).onPrepare(new PrepareItemCraftEvent(grid, view, repair));
        return shown[0];
    }
}
