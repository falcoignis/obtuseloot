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

    /**
     * Use it or lose it (2026-12-31): the changes of a birth fall first on what was of no use to the parent's holder.
     * There are as many of them as before, and when all of it was of use they fall on that.
     */
    @Test void whatWasOfUseGoesOnAndTheRestIsWhatChanges() {
        var parent = item(EquipmentArchetype.IRON_PICKAXE);
        var sense = StoredAbilities.entry(catalog.templateById(SenseEffect.ID), Sense.parse("on_world_scan tell holder/near:wheat[age=7]:8.where + holder/near:cow[]:8.where + holder/near:stone[]:8.where"));
        parent.setAbilities(new StoredAbilities("test", List.of(StoredAbilities.entry(catalog.templateById("precision.material_insight")), sense, StoredAbilities.entry(catalog.templateById("survival.weather_omen")))));
        parent.addExperience("wheat[age=7]"); parent.addExperience("cow[baby=true]"); parent.addExperience("stone[]");
        var cow = Sense.parse("on_world_scan tell holder/near:cow[]:8.where").tell().getFirst();
        var unknown = births(parent, Proven.NOTHING, cow);
        var known = births(parent, new Proven(Map.of("survival.weather_omen", Set.of(), sense.id(), Set.of(1))), cow);
        assertTrue(unknown.get("omen") > 60 && unknown.get("cow") > 300, "nothing known, anything may go: " + unknown);
        assertTrue(known.get("omen") < unknown.get("omen") / 5 && known.get("cow") < unknown.get("cow") / 5, known + " against " + unknown);
        assertTrue(known.get("insight") > unknown.get("insight") * 2, "it falls on what nobody had any use of: " + known + " against " + unknown);
        assertEquals(unknown.get("changed"), known.get("changed"), 200, "births with a change");
        var all = new Proven(Map.of("survival.weather_omen", Set.of(), "precision.material_insight", Set.of(), sense.id(), Set.of(0, 1, 2)));
        for (int seed = 0; seed < 4000; seed++) assertEquals(inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), new Random(seed)),
                inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), all, List::of, new Random(seed)), "with everything of use, everything is open to change just as before");
        // Saved before parts were kept: the ability was of use, by which part is not known.
        var older = births(parent, new Proven(Map.of(sense.id(), Set.of())), cow);
        assertTrue(older.get("cow") > 200, "any part may go: " + older);
        assertDoesNotThrow(() -> births(parent, new Proven(Map.of(sense.id(), Set.of(7))), cow), "a part it has not got");
    }
    /** A part that leads back to a place is of use only with the one that remembers it, and an occasion or a condition changes as ever. */
    @Test void whatALeadBackNeedsIsKeptWithIt() {
        for (String program : List.of("on_world_scan tell holder.remember + mark.where + holder/near:cow[]:8.where + holder/near:stone[]:8.where",
                "on_world_scan when mark.light above 3 tell holder.remember + holder.time + holder/near:cow[]:8.where + holder/near:stone[]:8.where")) {
            var parent = item(EquipmentArchetype.IRON_PICKAXE);
            var sense = StoredAbilities.entry(catalog.templateById(SenseEffect.ID), Sense.parse(program));
            parent.setAbilities(new StoredAbilities("test", List.of(sense)));
            parent.addExperience("cow[baby=true]"); parent.addExperience("stone[]");
            var remember = sense.sense().tell().getFirst();
            int unknown = births(parent, Proven.NOTHING, remember).get("cow"), known = births(parent, new Proven(Map.of(sense.id(), Set.of(1))), remember).get("cow");
            assertTrue(unknown > 300 && known < unknown / 4, program + ": the place is no longer remembered " + known + " times, and with nothing known " + unknown);
        }
        // Several changes in one birth: what comes in the first is as open to the second as what was of use.
        var three = Sense.parse("on_world_scan tell holder/near:cow[]:8.where + holder/near:stone[]:8.where + holder/near:wheat[]:8.where");
        var seen = List.of(obtuseloot.abilities.sense.Thing.parse("cow[baby=true]"), obtuseloot.abilities.sense.Thing.parse("stone[]"), obtuseloot.abilities.sense.Thing.parse("wheat[age=7]"));
        for (int seed = 0; seed < 2000; seed++) assertEquals(
                new obtuseloot.abilities.sense.SenseMutation(new Random(seed), .3, seen, obtuseloot.abilities.sense.SenseMutation.INPUTS).mutate(three),
                new obtuseloot.abilities.sense.SenseMutation(new Random(seed), .3, seen, obtuseloot.abilities.sense.SenseMutation.INPUTS).mutate(three, Set.of(0, 1, 2)));
    }

    /** What served around the birthplace is in the draw for a whole new ability, once each and only if the child can use it (2026-12-31). */
    @Test void whatServedNearbyMayBeTheNewAbility() {
        var senses = catalog.templateById(SenseEffect.ID);
        java.util.function.Function<String, StoredAbilities.Entry> evolved = program -> StoredAbilities.entry(senses, Sense.parse(program));
        var parent = item(EquipmentArchetype.IRON_PICKAXE);
        parent.setAbilities(new StoredAbilities("test", List.of(StoredAbilities.entry(catalog.templateById("survival.weather_omen")))));
        var digs = evolved.apply("on_block_harvest tell holder/near:cow[]:8.where"); var shoots = evolved.apply("on_projectile_land tell holder/near:cow[]:8.where");
        var insight = StoredAbilities.entry(catalog.templateById("precision.material_insight"));
        int asked = 0, got = 0, others = 0, births = 12_000; var calls = new java.util.concurrent.atomic.AtomicInteger();
        for (int seed = 0; seed < births; seed++) {
            int before = calls.get();
            var child = inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), Proven.NOTHING, () -> { calls.incrementAndGet(); return List.of(digs, shoots, digs, insight); }, new Random(seed)).entries();
            if (calls.get() > before) asked++;
            if (child.contains(digs)) got++;
            if (child.contains(insight)) others++;
            assertFalse(child.contains(shoots), "a pickaxe shoots nothing");
        }
        assertTrue(asked > births / 20 && asked < births * 9 / 10, "asked for only when an ability is drawn: " + asked);
        assertTrue(got > 40 && got < 3 * others && others < 3 * got, "as likely as any one of the others: " + got + " and " + others);
        // What is only ever done when asked for by a click is nothing to an item whose every click the game takes.
        var bench = evolved.apply("on_player_witness tell holder.do-bench-loom"); int offered = 0;
        for (int seed = 0; seed < 4000; seed++) {
            assertFalse(inheritance.inherit(parent, item(EquipmentArchetype.SHIELD), Proven.NOTHING, () -> List.of(bench), new Random(seed)).entries().contains(bench));
            if (inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), Proven.NOTHING, () -> List.of(bench), new Random(seed)).entries().contains(bench)) offered++;
        }
        assertTrue(offered > 3, "a pickaxe can be asked: " + offered);
    }

    /** Out of 4,000 births: how many lost the omen, the insight, the part about the cow, and how many are not what their parent was. */
    private Map<String, Integer> births(Artifact parent, Proven proven, Sense.Reading cow) {
        var lost = new TreeMap<String, Integer>(Map.of("omen", 0, "insight", 0, "cow", 0, "changed", 0));
        for (int seed = 0; seed < 4000; seed++) {
            var child = inheritance.inherit(parent, item(EquipmentArchetype.IRON_PICKAXE), proven, List::of, new Random(seed)).entries();
            if (child.stream().noneMatch(entry -> entry.id().equals("survival.weather_omen"))) lost.merge("omen", 1, Integer::sum);
            if (child.stream().noneMatch(entry -> entry.id().equals("precision.material_insight"))) lost.merge("insight", 1, Integer::sum);
            if (child.stream().noneMatch(entry -> entry.sense() != null && entry.sense().tell().contains(cow))) lost.merge("cow", 1, Integer::sum);
            if (!child.equals(parent.getAbilities().entries())) lost.merge("changed", 1, Integer::sum);
        }
        return lost;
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
