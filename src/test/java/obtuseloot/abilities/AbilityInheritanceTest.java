package obtuseloot.abilities;

import obtuseloot.abilities.effects.SenseEffect;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.persistence.ArtifactProfileCodec;
import org.junit.jupiter.api.Test;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class AbilityInheritanceTest {
    private static final String SENSE = "on_world_scan when holder.time is day tell holder/near:wheat[age=7]:8.where";
    private final AbilityRegistry catalog = new AbilityRegistry().implementedOnly();
    private final AbilityInheritance inheritance = new AbilityInheritance(catalog);

    @Test void childrenMostlyKeepTheirParentsAbilitiesAndSometimesDoNot() {
        var parent = parent(EquipmentArchetype.IRON_PICKAXE);
        var born = parent.getAbilities().entries().stream().map(StoredAbilities.Entry::id).collect(Collectors.toSet());
        int kept = 0, changed = 0;
        for (int seed = 0; seed < 500; seed++) {
            var child = inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), new Random(seed));
            var ids = child.entries().stream().map(StoredAbilities.Entry::id).toList();
            assertFalse(ids.isEmpty());
            assertEquals(ids.size(), Set.copyOf(ids).size(), "never the same ability twice");
            if (Set.copyOf(ids).equals(born)) kept++; else changed++;
        }
        assertTrue(kept > 200 && changed > 25, kept + " kept, " + changed + " changed");
        assertNull(inheritance.inherit(item(EquipmentArchetype.IRON_PICKAXE), item(EquipmentArchetype.IRON_PICKAXE), new Random(1)), "nothing to inherit");
    }

    /**
     * Otherwise nothing complex could last: every birth would break some part of it. And a child that is just what its
     * parent was is what makes a line of descent; in the fourth round every sense changed at every birth for a while, and
     * lines of items with the same ability all but vanished from the experiment.
     */
    @Test void aBirthChangesAsMuchHoweverMuchThereIsToChange() {
        double small = changed("on_world_scan tell holder/near:wheat[age=7]:8.where");
        double large = changed("on_world_scan when holder.time is day & holder.food below 15 tell holder/near:wheat[age=7]:8.where"
                + " + holder/near:cow[]:8/near:wheat[]:3.where + holder/near:cow[baby=true]:6.where + holder/east/near:wheat[]:4.kind + holder/near:wheat[]:8.age");
        assertEquals(small, large, .12, "share of births with a change");
        assertTrue(small > .3 && small < .7, small + "");
    }
    private double changed(String program) {
        var parent = item(EquipmentArchetype.IRON_PICKAXE);
        parent.setAbilities(new StoredAbilities("test", List.of(StoredAbilities.entry(catalog.templateById(SenseEffect.ID), Sense.parse(program)))));
        parent.addExperience("wheat[age=7]"); parent.addExperience("cow[baby=true]");
        int changed = 0;
        for (int seed = 0; seed < 2000; seed++)
            if (!inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), new Random(seed)).entries().equals(parent.getAbilities().entries())) changed++;
        return changed / 2000.0;
    }

    /** Right-clicking puts a helmet on, so nothing a helmet inherits may need that click. */
    @Test void aHelmetNeverInheritsWhatOnlyAHeldItemCanUse() {
        var parent = parent(EquipmentArchetype.IRON_PICKAXE);
        for (int seed = 0; seed < 500; seed++) {
            var child = inheritance.inherit(parent, item(EquipmentArchetype.IRON_HELMET), new Random(seed));
            for (var entry : child.entries()) {
                var definition = StoredAbilities.definition(entry, catalog);
                assertTrue(definition.trigger() != AbilityTrigger.ON_BLOCK_INSPECT && definition.trigger() != AbilityTrigger.ON_ENTITY_INSPECT, definition.id() + " " + definition.trigger());
            }
        }
    }

    @Test void awakeningAddsAThirdAbilityAndKeepsTheOthers() {
        var item = parent(EquipmentArchetype.IRON_PICKAXE);
        var before = item.getAbilities().entries();
        var grown = inheritance.grow(item, new Random(3));
        assertEquals(3, grown.entries().size());
        assertEquals(before, grown.entries().subList(0, before.size()));
        item.setAbilities(grown);
        assertEquals(grown, inheritance.grow(item, new Random(4)), "three is enough");
    }

    @Test void aSenseAndWhatItsHoldersDidSurviveSaving() {
        var item = parent(EquipmentArchetype.IRON_PICKAXE);
        item.addExperience("wheat[age=3]"); item.addExperience("stone[]");
        assertTrue(item.addExperience("wheat[age=7]"), "seen in another state");
        assertFalse(item.addExperience("wheat[age=7]"));
        String saved = ArtifactProfileCodec.encode(item);
        var loaded = ArtifactProfileCodec.decode(item.getArtifactStorageKey(), saved);
        assertEquals(item.getAbilities(), loaded.getAbilities());
        assertEquals(List.of("cow[baby=true]", "stone[]", "wheat[age=7]"), loaded.getExperience());
        assertEquals(SENSE, loaded.getAbilities().entries().get(1).sense().encode());
        String damaged = saved.replaceFirst("(?m)^experience:\\n(- .*\\n)+", "experience: 5\n");
        assertThrows(obtuseloot.persistence.PlayerStateLoadException.class, () -> ArtifactProfileCodec.decode(item.getArtifactStorageKey(), damaged));
        String older = saved.replaceFirst("(?m)^experience:\\n(- .*\\n)+", "");
        assertNotEquals(saved, older);
        assertEquals(List.of(), ArtifactProfileCodec.decode(item.getArtifactStorageKey(), older).getExperience(), "saved before items remembered this");
    }

    private Artifact parent(EquipmentArchetype type) {
        var parent = item(type);
        parent.setAbilities(new StoredAbilities("test", List.of(StoredAbilities.entry(catalog.templateById("precision.material_insight")),
                StoredAbilities.entry(catalog.templateById(SenseEffect.ID), Sense.parse(SENSE)))));
        parent.addExperience("wheat[age=7]"); parent.addExperience("cow[baby=true]");
        return parent;
    }
    private static Artifact item(EquipmentArchetype type) {
        var item = new Artifact(new UUID(0, 1), type);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(12L);
        return item;
    }
}
