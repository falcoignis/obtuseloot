package obtuseloot.events;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import static org.junit.jupiter.api.Assertions.*;

/** A click on a creature that the game used for a trade or a mount asks nothing of the item in hand. */
class TakenClickTest {
    private static <T> T fake(Class<T> type, java.util.Map<String, Object> answers) {
        Object[] self = new Object[1];
        self[0] = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            default -> answers.get(method.getName());
        });
        return type.cast(self[0]);
    }
    /** {@code holder}: whose things the open window shows; null for the player's own pockets. */
    private static Player player(Object holder, Entity vehicle) {
        var answers = new java.util.HashMap<String, Object>();
        Player[] self = new Player[1];
        var top = new java.util.HashMap<String, Object>();
        answers.put("getVehicle", vehicle);
        self[0] = fake(Player.class, answers);
        top.put("getHolder", holder == null ? self[0] : holder);
        answers.put("getOpenInventory", fake(InventoryView.class, java.util.Map.of("getTopInventory", fake(Inventory.class, top))));
        return self[0];
    }

    @Test void aClickThatDidNothingInTheGameIsTheItems() {
        var cow = fake(Entity.class, java.util.Map.of());
        assertFalse(NonCombatAbilityListener.taken(player(null, null), cow), "only the player's own pockets are open");
        assertFalse(NonCombatAbilityListener.taken(player(null, fake(Entity.class, java.util.Map.of())), cow), "riding something else");
    }

    @Test void aClickThatOpenedATradeOrMountedTheCreatureIsNot() {
        var villager = fake(org.bukkit.entity.Villager.class, java.util.Map.of());
        assertTrue(NonCombatAbilityListener.taken(player(villager, null), villager), "a trade, or a mount's packs");
        assertTrue(NonCombatAbilityListener.taken(player(null, villager), villager), "on its back");
    }
}
