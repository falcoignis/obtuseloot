package obtuseloot.equipment;

import obtuseloot.integrations.ObtuseLootExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentPlaceholdersTest {
    @Test void expansionReadsImmutableSlotSnapshotsAndHandlesMissingOfflineOrUnknownValues() {
        var views = new EquipmentViews(); var owner = UUID.randomUUID();
        var item = EquipmentBindingsTest.artifact(owner, "elytra"); item.setDisplayName("A real item");
        views.publish(owner, Map.of(EquipmentSlot.CHEST, new EquippedArtifact(EquipmentSlot.CHEST, item)),
                Map.of(EquipmentSlot.CHEST, List.of("Fleetfoot")), Set.of(item.getArtifactStorageKey() + "@mobility.fleetfoot"));
        var expansion = new ObtuseLootExpansion(views, "test");
        var player = (OfflinePlayer) Proxy.newProxyInstance(OfflinePlayer.class.getClassLoader(), new Class<?>[]{OfflinePlayer.class},
                (proxy, method, args) -> { if (method.getName().equals("getUniqueId")) return owner; throw new AssertionError(method.getName()); });
        item.setDisplayName("Changed mutable profile");
        assertEquals("A real item", expansion.onRequest(player, "chest_name"));
        assertEquals("mobility.fleetfoot", expansion.onRequest(player, "chest_passives"));
        assertEquals("false", expansion.onRequest(player, "offhand_present"));
        assertEquals("0", expansion.onRequest(null, "equipped_count"));
        assertNull(expansion.onRequest(player, "invented_placeholder"));
        assertTrue(expansion.persist()); assertEquals("obtuseloot", expansion.getIdentifier());
        CompletableFuture.runAsync(() -> {
            for (int i = 0; i < 500; i++) assertEquals("A real item", expansion.onRequest(player, "chest_name"));
        }).join();
        assertEquals("true", expansion.onRequest(player, "chest_ready"));
        assertEquals("0", expansion.onRequest(player, "chest_recovery"));
        assertEquals("", expansion.onRequest(player, "chest_charges"));
        assertEquals("false", expansion.onRequest(player, "chest_awakened"));
        item.setAwakeningPath("some path"); item.setConvergencePath("some recipe");
        views.publish(owner, Map.of(EquipmentSlot.CHEST, new EquippedArtifact(EquipmentSlot.CHEST, item)), Map.of(), Set.of(),
                Map.of(EquipmentSlot.CHEST, new EquipmentViews.Status(21, List.of("Vault 1/2", "Leap 0/1"))));
        assertEquals("false", expansion.onRequest(player, "chest_ready"));
        assertEquals("2", expansion.onRequest(player, "chest_recovery"), "a started second counts as one");
        assertEquals("Vault 1/2, Leap 0/1", expansion.onRequest(player, "chest_charges"));
        assertEquals("true", expansion.onRequest(player, "chest_awakened"));
        assertEquals("true", expansion.onRequest(player, "chest_converged"));
        assertEquals("false", expansion.onRequest(player, "offhand_ready"));
        assertEquals("0", expansion.onRequest(player, "offhand_recovery"));
        assertEquals("", expansion.onRequest(player, "offhand_charges"));
        assertEquals("false", expansion.onRequest(player, "offhand_converged"));
        views.remove(owner); assertEquals("", expansion.onRequest(player, "chest_name"));
        assertEquals("0", expansion.onRequest(player, "equipped_count"));
    }

    /** Rarity and traits were worked out for every item and then refused to whoever asked, so a server saw the bare placeholder. */
    @Test void everyFieldTheGuideNamesHasAnAnswerWithAnItemAndWithout() throws Exception {
        var guide = java.nio.file.Files.readString(java.nio.file.Path.of("commands and permissions.md"));
        String list = guide.substring(guide.indexOf("- Fields:"), guide.indexOf("[what each gives]"));
        var fields = java.util.regex.Pattern.compile("`([a-z]+)`").matcher(list).results().map(match -> match.group(1)).toList();
        assertEquals(17, fields.size());
        var views = new EquipmentViews(); var owner = UUID.randomUUID();
        var item = EquipmentBindingsTest.artifact(owner, "elytra");
        views.publish(owner, Map.of(EquipmentSlot.CHEST, new EquippedArtifact(EquipmentSlot.CHEST, item)), Map.of(), Set.of());
        for (String field : fields) {
            assertNotNull(views.value(owner, "chest_" + field), field);
            assertNotNull(views.value(owner, "feet_" + field), field + " of an empty slot");
        }
        assertEquals(item.getRarity().word(), views.value(owner, "chest_rarity"));
        assertFalse(views.value(owner, "chest_traits").isEmpty());
        assertEquals("", views.value(owner, "feet_rarity"));
    }
}
