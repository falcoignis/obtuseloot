package obtuseloot.ecology;

import obtuseloot.abilities.AbilityTrigger;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class ActionTargetTest {
    @Test void readsTheMeasuredBlockForEachEventKind() {
        var player = api(Player.class, null);
        assertEquals("stone", ActionTarget.of(new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null,
                api(Block.class, Material.STONE), BlockFace.UP, EquipmentSlot.HAND)));
        assertEquals(ActionTarget.NONE, ActionTarget.of(new PlayerInteractEvent(player, Action.RIGHT_CLICK_AIR, null,
                null, BlockFace.UP, EquipmentSlot.HAND)));
        // The broken block is already air when drops fire; its captured state is the harvested crop.
        assertEquals("wheat", ActionTarget.of(new BlockDropItemEvent(api(Block.class, Material.AIR),
                api(BlockState.class, Material.WHEAT), player, new ArrayList<>())));
        assertEquals("deepslate_iron_ore", ActionTarget.of(new BlockBreakEvent(api(Block.class, Material.DEEPSLATE_IRON_ORE), player)));
        assertEquals(ActionTarget.NONE, ActionTarget.of(null));
        assertTrue(ActionTarget.valid("deepslate_iron_ore")); assertTrue(ActionTarget.valid(ActionTarget.NONE));
        assertFalse(ActionTarget.valid("Stone")); assertFalse(ActionTarget.valid("")); assertFalse(ActionTarget.valid(null));
    }
    /** What is no click and no broken block is filed under what was done, and to what kind of thing where there is one. */
    @Test void filesADeedUnderWhatWasDoneAndToWhat() {
        var player = api(Player.class, org.bukkit.entity.EntityType.PLAYER);
        var cow = api(org.bukkit.entity.Cow.class, org.bukkit.entity.EntityType.COW);
        var zombie = api(org.bukkit.entity.Zombie.class, org.bukkit.entity.EntityType.ZOMBIE);
        var source = api(org.bukkit.damage.DamageSource.class, null);
        var attack = org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK;
        var blow = new org.bukkit.event.entity.EntityDamageByEntityEvent(player, cow, attack, source, 3);
        assertEquals("cow", ActionTarget.of(AbilityTrigger.ON_STRIKE, blow));
        var bite = new org.bukkit.event.entity.EntityDamageByEntityEvent(zombie, player, attack, source, 3);
        assertEquals("zombie", ActionTarget.of(AbilityTrigger.ON_HURT, bite));
        assertEquals("zombie", ActionTarget.of(AbilityTrigger.ON_BLOCKED, bite));
        assertEquals("fall", ActionTarget.of(AbilityTrigger.ON_HURT, new org.bukkit.event.entity.EntityDamageEvent(player, org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL, source, 3)));
        assertEquals("cow", ActionTarget.of(AbilityTrigger.ON_SLAY, new org.bukkit.event.entity.EntityDeathEvent(cow, source, new ArrayList<>())));
        // A deed without a thing is its own kind, and everything about a shot is one.
        assertEquals("jump", ActionTarget.of(AbilityTrigger.ON_JUMP, null));
        assertEquals("sneak", ActionTarget.of(AbilityTrigger.ON_SNEAK, new org.bukkit.event.player.PlayerToggleSneakEvent(player, true)));
        for (var shot : java.util.List.of(AbilityTrigger.ON_SHOOT, AbilityTrigger.ON_PROJECTILE_APEX, AbilityTrigger.ON_PROJECTILE_LAND)) assertEquals(ActionTarget.SHOT, ActionTarget.of(shot, null));
        // A click and a broken block stay what they were, whatever the occasion; so does what nothing is known about.
        assertEquals("stone", ActionTarget.of(AbilityTrigger.ON_BLOCK_INSPECT, new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null,
                api(Block.class, Material.STONE), BlockFace.UP, EquipmentSlot.HAND)));
        assertEquals("wheat", ActionTarget.of(AbilityTrigger.ON_BLOCK_BREAK, new BlockDropItemEvent(api(Block.class, Material.AIR),
                api(BlockState.class, Material.WHEAT), player, new ArrayList<>())));
        assertEquals(ActionTarget.NONE, ActionTarget.of(AbilityTrigger.ON_WORLD_SCAN, null));
        assertEquals(ActionTarget.NONE, ActionTarget.of(AbilityTrigger.ON_EAT, null));
        assertEquals(ActionTarget.NONE, ActionTarget.of(null, null));
    }
    private <T> T api(Class<T> type, Object material) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "getType" -> material;
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> type.getSimpleName() + " fixture";
            default -> throw new AssertionError("Unexpected API: " + method.getName());
        }));
    }
}
