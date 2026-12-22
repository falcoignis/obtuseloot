package obtuseloot.ecosystem;

import obtuseloot.artifacts.Artifact;
import obtuseloot.equipment.EquippedArtifact;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The first native run showed operators "Hotspot: ecosystem:lineage-" and a UUID in the action bar. */
class EcosystemMapTextTest {
    @Test
    void theActionBarSaysWhereToLook() {
        World here = world(), elsewhere = world();
        Location viewer = new Location(here, 0, 64, 0);
        assertEquals("right here", EcosystemMapRenderer.whereIs(viewer, new Location(here, 1, 64, 1)));
        assertEquals("25 blocks away", EcosystemMapRenderer.whereIs(viewer, new Location(here, 0, 79, 20)));
        assertEquals("in another world", EcosystemMapRenderer.whereIs(viewer, new Location(elsewhere, 0, 64, 0)));
    }

    /** The map used to ask for "the player's artifact", which made one up for everybody who had none. */
    @Test
    void theMapShowsWhatPlayersHaveEquippedAndNothingElse() {
        Player armed = player(), bare = player();
        Artifact sword = new Artifact(armed.getUniqueId(), "iron_sword"), helmet = new Artifact(armed.getUniqueId(), "iron_helmet");
        Map<UUID, Map<EquipmentSlot, EquippedArtifact>> equipped = Map.of(armed.getUniqueId(), Map.of(
                EquipmentSlot.HAND, new EquippedArtifact(EquipmentSlot.HAND, sword),
                EquipmentSlot.HEAD, new EquippedArtifact(EquipmentSlot.HEAD, helmet)));
        var found = EcosystemMapRenderer.equippedArtifacts(List.of(bare, armed), equipped::get);
        assertEquals(2, found.size());
        assertTrue(found.stream().allMatch(entry -> entry.getKey() == armed));
        assertEquals(Set.of(sword, helmet), found.stream().map(Map.Entry::getValue).collect(java.util.stream.Collectors.toSet()));
        assertEquals(List.of(), EcosystemMapRenderer.equippedArtifacts(List.of(bare), equipped::get));
    }

    /** The collapse mode was the species mode with every score multiplied by one number from the last report. */
    @Test
    void everyModeShowsSomethingOfItsOwn() {
        assertEquals("[DEFAULT, LINEAGE, SPECIES, GENOME]", java.util.Arrays.toString(EcosystemMapRenderer.MapMode.values()));
    }

    private static Player player() {
        UUID id = UUID.randomUUID();
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
            case "getUniqueId" -> id;
            case "equals" -> proxy == args[0];
            case "hashCode" -> id.hashCode();
            case "toString" -> "player";
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        });
    }

    private static World world() {
        return (World) Proxy.newProxyInstance(World.class.getClassLoader(), new Class<?>[]{World.class}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "world";
            default -> throw new AssertionError("Unexpected API call " + method.getName());
        });
    }
}
