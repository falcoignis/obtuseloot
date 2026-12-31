package obtuseloot.ecology;

import obtuseloot.abilities.genome.*;
import obtuseloot.artifacts.*;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.persistence.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class LocalEcosystemIntegrationTest {
    @TempDir Path temp;
    private final UUID owner = new UUID(0, 90);
    private final WorldPosition origin = new WorldPosition(new UUID(0, 10), 0, 0);

    @Test void measuredLocalSuccessProducesDistinctInheritedLootAndSurvivesRestart() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.WOODEN_SWORD, origin, new Random(1));
        var traits = new EnumMap<GenomeTrait, Double>(GenomeTrait.class);
        for (var trait : GenomeTrait.values()) traits.put(trait, 0.23);
        parent.setGenome(new ArtifactGenome(parent.getArtifactSeed(), traits, traits, Set.of(GenomeTrait.RESONANCE)));
        manager.saveItem(parent);
        ecosystem.observe(LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "local-use"));
        ecosystem.advanceTick(); ecosystem.save();
        store.drain(); // what is read after the restart is what storage holds
        var reopenedManager = new ArtifactManager(store);
        var reopened = new LocalEcosystem(store, reopenedManager);
        var child = reopened.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(2));
        assertNotEquals(parent.getArtifactStorageKey(), child.getArtifactStorageKey());
        assertNotEquals(parent.getArtifactSeed(), child.getArtifactSeed());
        assertEquals(parent.getArtifactStorageKey(), child.getParentStorageKey());
        assertEquals(parent.getLatentLineage(), child.getLatentLineage());
        assertEquals(1, child.getInheritanceGeneration());
        assertEquals(0, child.getItemReputation().getTotalScore());
        assertNotEquals(parent.getGenome().traits(), child.getGenome().traits());
        assertNotEquals(parent.getSeedPrecisionAffinity(), child.getSeedPrecisionAffinity());
        assertEquals(parent.getSeedPrecisionAffinity(), child.getSeedPrecisionAffinity(), 0.16D);
        store.drain();
        assertEquals(child.getSeedPrecisionAffinity(), store.loadArtifactProfile(child.getArtifactStorageKey()).getSeedPrecisionAffinity());
        assertEquals(parent.getSeedPrecisionAffinity(), store.loadArtifactProfile(parent.getArtifactStorageKey()).getSeedPrecisionAffinity());
        for (var trait : GenomeTrait.values()) assertTrue(Math.abs(child.getGenome().trait(trait) - parent.getGenome().trait(trait)) < 0.1);
        assertNotEquals(new GenomeResolver().resolve(child.getArtifactSeed()).traits(), child.getGenome().traits(), "Inherited genes must replace seed-only reconstruction");
        assertEquals(child.getGenome().traits(), store.loadArtifactProfile(child.getArtifactStorageKey()).getGenome().traits());
        assertEquals(parent.getGenome().traits(), store.loadArtifactProfile(parent.getArtifactStorageKey()).getGenome().traits());
        var model = new obtuseloot.abilities.AbilityRegistry().registrationById("mobility.double_jump").performanceModel();
        var childPerformance = model.express(child.getGenome());
        assertNotEquals(model.express(parent.getGenome()), childPerformance, "Ordinary inherited mutation changes physical performance");
        assertEquals(childPerformance, model.express(store.loadArtifactProfile(child.getArtifactStorageKey()).getGenome()));
        var replay = reopened.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(2));
        assertEquals(child.getGenome().traits(), replay.getGenome().traits());
        assertEquals(child.getSeedPrecisionAffinity(), replay.getSeedPrecisionAffinity());
        assertEquals(childPerformance, model.express(replay.getGenome()));
    }

    /**
     * An effect that came by itself is no sign that its holder wanted it. Counted each time, such effects took all
     * parenthood from the abilities whose use can be seen.
     */
    @Test void whatAnItemDoesUnaskedCountsOnlyWhenItsHolderGoesOnWithWhatItConcerned() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var item = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(4));
        manager.saveItem(item);
        long window = RuntimeSettings.get().inheritanceOutcomeWindowTicks();
        java.util.function.Supplier<Integer> uses = () -> ecosystem.pool().recentEvidence(origin, 8, window).stream().mapToInt(local -> local.individual().attempts()).sum();

        for (var unasked : List.of(obtuseloot.abilities.AbilityTrigger.ON_JUMP, obtuseloot.abilities.AbilityTrigger.ON_BLOCK_BREAK,
                obtuseloot.abilities.AbilityTrigger.ON_STRIKE, obtuseloot.abilities.AbilityTrigger.ON_HURT, obtuseloot.abilities.AbilityTrigger.ON_BLOCK_HARVEST))
            ecosystem.observe(did(item, unasked, List.of()));
        assertEquals(0, uses.get(), "a leap at every jump and a replanted crop at every harvest are nobody's request");

        ecosystem.observe(did(item, obtuseloot.abilities.AbilityTrigger.ON_STRIKE, List.of("creature:7")));
        assertEquals(0, uses.get(), "what was done to a creature counts for nothing yet");
        ecosystem.advanceTick();
        ecosystem.acted(owner, new obtuseloot.abilities.sense.Thing("creature:7", "zombie", new TreeMap<>(), 0, 64, 0), false, origin);
        assertEquals(1, uses.get(), "the holder went on to deal with it");

        ecosystem.observe(did(item, obtuseloot.abilities.AbilityTrigger.ON_BLOCK_INSPECT, List.of()));
        ecosystem.observe(did(item, obtuseloot.abilities.AbilityTrigger.ON_AIR_JUMP, List.of()));
        assertEquals(3, uses.get(), "a click and a jump pressed in the air ask for it");
    }
    private obtuseloot.abilities.AbilityOutcomeObservation did(Artifact item, obtuseloot.abilities.AbilityTrigger on, List<String> to) {
        var t = new obtuseloot.abilities.AbilityRegistry().templateById("mobility.double_jump");
        var definition = new obtuseloot.abilities.AbilityDefinition(t.id(), t.name(), t.family(), on, t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        var context = new obtuseloot.abilities.AbilityEventContext(on, item, item.getItemReputation(), 1, "test",
                obtuseloot.abilities.AbilityRuntimeContext.intentional(obtuseloot.abilities.AbilitySource.OTHER), null, true).withPosition(origin);
        var result = obtuseloot.abilities.AbilityExecutionResult.observed(definition, context, obtuseloot.abilities.AbilityOutcomeType.WORLD_INTERACTION, 1, null, "done")
                .withObservationKey(on + ":" + to).withPerformance(new obtuseloot.abilities.AbilityPerformanceMeasurement(1, 40)).withSubjects(to);
        return new obtuseloot.abilities.AbilityOutcomeObservation(context, result, definition, 0);
    }

    /** What the parent was measurably of use by goes on, and the changes of a birth fall on the rest (2026-12-31). */
    @Test void aBirthKeepsWhatItsParentWasOfUseBy() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(4));
        var catalog = new obtuseloot.abilities.AbilityRegistry();
        var used = LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "used");
        String id = used.definition().id();
        var idle = List.of("precision.material_insight", "survival.weather_omen", "social.witness_imprint").stream().filter(other -> !other.equals(id)).toList();
        var entries = new ArrayList<>(obtuseloot.abilities.AbilityChoiceFixture.base(catalog, id).entries());
        for (String other : idle) entries.addAll(obtuseloot.abilities.AbilityChoiceFixture.base(catalog, other).entries());
        parent.setAbilities(new obtuseloot.abilities.StoredAbilities("test", entries));
        manager.saveItem(parent);
        ecosystem.observe(used);
        int lost = 0, others = 0;
        for (int seed = 0; seed < 300; seed++) {
            var child = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(seed));
            assertEquals(parent.getArtifactStorageKey(), child.getParentStorageKey());
            var ids = child.getAbilities().entries().stream().map(obtuseloot.abilities.StoredAbilities.Entry::id).toList();
            if (!ids.contains(id)) lost++;
            for (String other : idle) if (!ids.contains(other)) others++;
        }
        assertTrue(others > 100 && lost < others / idle.size() / 5, id + " lost " + lost + " times, the idle ones " + others);
    }

    /** An evolved ability that served its holder can come up in the offspring of another item near by, and one that served nobody cannot (2026-12-31). */
    @Test void whatServedOneItemMayComeUpInTheOffspringOfAnother() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var catalog = new obtuseloot.abilities.AbilityRegistry();
        String[] programs = {"on_block_harvest tell holder/near:cow[]:8.where", "on_block_harvest tell holder/near:pig[]:8.where", "on_block_harvest tell holder/near:hen[]:8.where"};
        var items = new ArrayList<Artifact>(); var ids = new ArrayList<String>();
        for (int i = 0; i < 3; i++) {
            var item = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(4 + i));
            item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.sense(catalog, obtuseloot.abilities.sense.Sense.parse(programs[i])));
            manager.saveItem(item); items.add(item); ids.add(item.getAbilities().entries().getFirst().id());
        }
        // The first two were of use, the second far away.
        for (int i = 0; i < 2; i++) {
            var definition = items.get(i).getAbilities().ability(ids.get(i), catalog);
            var where = i == 0 ? origin : new WorldPosition(origin.worldId(), 5000, 0);
            var context = new obtuseloot.abilities.AbilityEventContext(definition.trigger(), items.get(i), items.get(i).getItemReputation(), 1, "test",
                    obtuseloot.abilities.AbilityRuntimeContext.intentional(obtuseloot.abilities.AbilitySource.OTHER), null, true, where);
            ecosystem.pool().record(new obtuseloot.abilities.AbilityOutcomeObservation(context, obtuseloot.abilities.AbilityExecutionResult.observed(definition, context,
                    obtuseloot.abilities.AbilityOutcomeType.WORLD_INTERACTION, 1, null, "").withObservationKey("use").withPerformance(new obtuseloot.abilities.AbilityPerformanceMeasurement(1, 0)), definition, 0), "cow", RuntimeSettings.get().inheritanceOutcomeWindowTicks());
        }
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(9));
        parent.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.base(catalog, LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "").definition().id()));
        manager.saveItem(parent);
        ecosystem.observe(LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "used"));
        var came = new int[3]; int children = 0;
        for (int seed = 0; seed < 6000; seed++) {
            var child = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_PICKAXE, origin, new Random(seed));
            if (!parent.getArtifactStorageKey().equals(child.getParentStorageKey())) continue;
            children++;
            for (int i = 0; i < 3; i++) { String id = ids.get(i); if (child.getAbilities().entries().stream().anyMatch(entry -> entry.id().equals(id))) came[i]++; }
        }
        assertTrue(children > 1000 && came[0] > 3, "of " + children + " it came up in " + came[0]);
        assertEquals(0, came[1] + came[2], "neither what served far away nor what served nobody");
    }

    @Test void noNearbySuccessCreatesFounderAndDistantSuccessCannotLeakIn() throws Exception {
        var store = store();
        var ecosystem = new LocalEcosystem(store, new ArtifactManager(store));
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(1));
        ecosystem.observe(LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "success"));
        var distant = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE,
                new WorldPosition(origin.worldId(), 321, 0), new Random(2));
        assertNull(distant.getParentStorageKey());
        assertEquals(0, distant.getInheritanceGeneration());
        assertNotEquals(parent.getLatentLineage(), distant.getLatentLineage());
    }

    /** A periodic save wrote the trials as of the last full save, so a crash took what had been tried since back to it. */
    @Test void aPeriodicSaveWritesTheTrialsAsTheyStand() throws Exception {
        var store = store();
        var ecosystem = new LocalEcosystem(store, new ArtifactManager(store));
        var item = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_BOOTS, origin, new Random(1));
        double[] health = {20};
        ecosystem.standings(holder -> new Fortunes.Standing(health[0], 20, 0, 0));
        var t = new obtuseloot.abilities.AbilityRegistry().templateById("survival.feather_landing");
        var definition = new obtuseloot.abilities.AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        var trial = new Fortunes.Trial(item, GenomeRevision.capture(item), definition, obtuseloot.abilities.AbilityTrigger.ON_HURT, owner, origin, "on_hurt: holder push up");
        var random = new Random(3);
        for (int occasion = 0; occasion < 40; occasion++) {
            health[0] = 20;
            ecosystem.holdsBack(trial, "zombie", ecosystem.pool().gameTick(), random);
            health[0] = 20 - 8 * random.nextDouble();
            for (int tick = 0; tick <= Fortunes.WINDOW_TICKS; tick++) ecosystem.advanceTick();
        }
        assertFalse(ecosystem.tried().isEmpty(), "the deed was tried");
        ecosystem.saveSteps().forEach(Runnable::run);
        store.drain();
        var reopened = new LocalEcosystem(store, new ArtifactManager(store));
        assertEquals(ecosystem.tried(), reopened.tried(), "what the periodic save wrote is what had been tried");
    }

    /** What an ability does together is tried together, but only the part whose own deed is shown to help was of use (2026-12-31). */
    @Test void ofWhatWasDoneTogetherOnlyWhatIsShownToHelpWasOfUse() throws Exception {
        var store = store();
        var pool = new LocalInheritancePool();
        pool.trials("on_hurt: holder push up\tHEALTH\t60.0\t60.0\t-60.0\t60.0\non_hurt: other toss up\tHEALTH\t-12.0\t60.0\t0.0\t60.0\n");
        var ecosystem = new LocalEcosystem(store, new ArtifactManager(store), pool);
        ecosystem.standings(holder -> new Fortunes.Standing(20, 20, 0, 0));
        ecosystem.passOneIn(0);
        var catalog = new obtuseloot.abilities.AbilityRegistry();
        var program = obtuseloot.abilities.sense.Sense.parse("on_hurt tell target.do-toss-up-3 + holder.do-push-up-3");
        var item = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_BOOTS, origin, new Random(1));
        item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.sense(catalog, program));
        String id = item.getAbilities().entries().getFirst().id();
        var genome = GenomeRevision.capture(item);
        long window = RuntimeSettings.get().inheritanceOutcomeWindowTicks();
        assertTrue(ecosystem.worth("on_hurt: holder push up") > 0 && ecosystem.worth("on_hurt: other toss up") == 0 && ecosystem.worth(program.deed(any -> false)) > 0, "one helps, one does not, together they do");
        var random = new Random(3);
        for (var parts : List.of(List.of(0), List.of(0, 1))) {
            var trial = new Fortunes.Trial(item, genome, item.getAbilities().ability(id, catalog), obtuseloot.abilities.AbilityTrigger.ON_HURT, owner, origin, program.deed(parts), parts);
            for (int tick = 0; tick <= Fortunes.WINDOW_TICKS; tick++) ecosystem.advanceTick();
            assertFalse(ecosystem.holdsBack(trial, "zombie", pool.gameTick(), random));
            assertEquals(parts.size() == 1 ? obtuseloot.abilities.Proven.NOTHING : new obtuseloot.abilities.Proven(java.util.Map.of(id, java.util.Set.of(1))), pool.proven(item.getArtifactStorageKey(), genome, window));
        }
    }

    /** One damaged record used to fail every chest, vault and enchantment near where that item was last used. */
    @Test void anUnreadableParentIsLeftOutAndNeverStopsOtherBirths() throws Exception {
        var store = store();
        var ecosystem = new LocalEcosystem(store, new ArtifactManager(store));
        var damaged = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(1));
        var missing = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(2));
        ecosystem.observe(LocalInheritancePoolTest.observation(damaged, origin, true, 1, 1, "damaged"));
        ecosystem.observe(LocalInheritancePoolTest.observation(missing, origin, true, 1, 1, "missing"));
        ecosystem.save();
        store.drain(); // the records must be stored before they are damaged behind the store's back
        var database = database();
        try (var connection = database.openConnection(); var damage = connection.prepareStatement("UPDATE artifact_profiles SET payload='damaged' WHERE storage_key=?");
             var delete = connection.prepareStatement("DELETE FROM artifact_profiles WHERE storage_key=?")) {
            damage.setString(1, damaged.getArtifactStorageKey()); damage.executeUpdate();
            delete.setString(1, missing.getArtifactStorageKey()); delete.executeUpdate();
        }
        var warnings = new ArrayList<String>();
        var logger = java.util.logging.Logger.getLogger("ObtuseLoot");
        var handler = new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord record) {
                if (record.getMessage().startsWith("[Ecology]")) warnings.add(record.getMessage());
            }
            @Override public void flush() { }
            @Override public void close() { }
        };
        logger.addHandler(handler);
        try {
            var reopened = new LocalEcosystem(store, new ArtifactManager(store));
            var founder = reopened.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(3));
            assertNull(founder.getParentStorageKey(), "Without a readable parent the item is a founder");
            reopened.observe(LocalInheritancePoolTest.observation(founder, origin, true, 1, 1, "readable"));
            for (int seed = 4; seed < 12; seed++) assertEquals(founder.getArtifactStorageKey(),
                    reopened.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(seed)).getParentStorageKey());
        } finally {
            logger.removeHandler(handler);
        }
        assertEquals(2, warnings.size(), "once per unreadable record: " + warnings);
        for (var key : List.of(damaged.getArtifactStorageKey(), missing.getArtifactStorageKey()))
            assertTrue(warnings.stream().anyMatch(warning -> warning.contains(key)));
        assertThrows(PlayerStateLoadException.class, () -> store.loadArtifactProfile(damaged.getArtifactStorageKey()), "the record stays as it was");
        assertNull(store.loadArtifactProfile(missing.getArtifactStorageKey()));
    }

    @Test void switchingMeasuredSuccessSwitchesInheritedLineageAtTheSameLocation() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var founders = new LocalEcosystem(store, manager);
        var left = founders.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(1));
        var right = founders.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(2));
        var firstEvidence = new LocalInheritancePool();
        firstEvidence.record(LocalInheritancePoolTest.observation(left, origin, true, 1, 1, "target-a"), 100);
        firstEvidence.record(LocalInheritancePoolTest.observation(right, origin, true, 0, -1, "target-b"), 100);
        var secondEvidence = new LocalInheritancePool();
        secondEvidence.record(LocalInheritancePoolTest.observation(left, origin, true, 0, -1, "target-a"), 100);
        secondEvidence.record(LocalInheritancePoolTest.observation(right, origin, true, 1, 1, "target-b"), 100);
        var firstChild = new LocalEcosystem(store, manager, firstEvidence)
                .createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(42));
        var secondChild = new LocalEcosystem(store, manager, secondEvidence)
                .createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(42));
        assertEquals(left.getArtifactStorageKey(), firstChild.getParentStorageKey());
        assertEquals(right.getArtifactStorageKey(), secondChild.getParentStorageKey());
        assertNotEquals(firstChild.getLatentLineage(), secondChild.getLatentLineage());
        assertEquals(0, left.getItemReputation().getKills());
        assertEquals(0, right.getItemReputation().getKills());
    }

    @Test void chunkRadiusReloadControlsActualParentEligibility() throws Exception {
        var previous = RuntimeSettings.get();
        try {
            var store = store();
            var ecosystem = new LocalEcosystem(store, new ArtifactManager(store));
            var parent = ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, origin, new Random(1));
            ecosystem.observe(LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "success"));
            var config = new YamlConfiguration();
            config.set("ecology.inheritance-radius-chunks", 1);
            RuntimeSettings.load(config);
            var nearby = new WorldPosition(origin.worldId(), 17, 0);
            assertNull(ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, nearby, new Random(2)).getParentStorageKey());
            config.set("ecology.inheritance-radius-chunks", 2); RuntimeSettings.load(config);
            assertEquals(parent.getArtifactStorageKey(), ecosystem.createEquipment(owner, EquipmentArchetype.IRON_AXE, nearby, new Random(2)).getParentStorageKey());
            config.set("ecology.inheritance-radius-chunks", 0);
            assertThrows(IllegalArgumentException.class, () -> RuntimeSettings.load(config));
            assertEquals(2, RuntimeSettings.get().inheritanceRadiusChunks());
        } finally {
            var field = RuntimeSettings.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, previous);
        }
    }

    @Test void evolvingRequiresNewEvidenceAndKeepsOldFitnessAcrossTradeAndRestart() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(1));
        var old = LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "old-target");
        var tracker = new obtuseloot.evolution.ArtifactUsageTracker();
        tracker.trackAbilityExecution(parent, old.context(), old.result(), old.definition());
        ecosystem.observe(old);
        parent.setEvolutionPath("strider-formed");
        new obtuseloot.evolution.GenomeEvolutionEngine().advance(parent);
        manager.saveItem(parent);
        assertNull(ecosystem.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(2)).getParentStorageKey(),
                "Old success cannot qualify new, untested genes");
        var current = LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "new-target");
        tracker.trackAbilityExecution(parent, current.context(), current.result(), current.definition());
        ecosystem.observe(current);
        manager.activateItem(new UUID(0, 91), parent);
        manager.saveItem(parent); ecosystem.save();
        store.drain();
        var reopened = new LocalEcosystem(store, new ArtifactManager(store));
        var child = reopened.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(3));
        assertEquals(parent.getArtifactStorageKey(), child.getParentStorageKey());
        assertEquals(parent.getGenomeRevision(), child.getParentGenomeRevision());
        assertTrue(child.getGenomeFitnessHistory().revisions().isEmpty(), "Children must earn their own fitness");
        var restored = store.loadArtifactProfile(parent.getArtifactStorageKey());
        assertEquals(new UUID(0, 91), restored.getOwnerId());
        assertEquals(parent.getGenomeFitnessHistory().revisions(), restored.getGenomeFitnessHistory().revisions());
        for (var revision : parent.getGenomeFitnessHistory().revisions())
            assertEquals(parent.getGenomeFitnessHistory().signals(revision), restored.getGenomeFitnessHistory().signals(revision));
    }

    @Test void reseededItemsCannotReusePreviousSeedsReproductiveEvidence() throws Exception {
        var store = store();
        var manager = new ArtifactManager(store);
        var ecosystem = new LocalEcosystem(store, manager);
        var parent = ecosystem.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(1));
        manager.activateItem(owner, parent);
        ecosystem.observe(LocalInheritancePoolTest.observation(parent, origin, true, 1, 1, "old-seed"));
        var replacement = manager.reseed(owner, -711L);
        assertNull(ecosystem.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(2)).getParentStorageKey());
        ecosystem.observe(LocalInheritancePoolTest.observation(replacement, origin, true, 1, 1, "new-seed"));
        var child = ecosystem.createEquipment(owner, EquipmentArchetype.ELYTRA, origin, new Random(3));
        assertEquals(replacement.getArtifactStorageKey(), child.getParentStorageKey());
        assertEquals(replacement.getGenomeRevision(), child.getParentGenomeRevision());
        assertEquals(-711L, child.getParentGenomeSeed());
        store.drain();
        assertEquals(child.getParentGenomeSeed(), store.loadArtifactProfile(child.getArtifactStorageKey()).getParentGenomeSeed());
        assertEquals(2, ecosystem.pool().candidates(origin, 20, 6000).size(), "Old evidence remains separately attributable");
    }

    private DatabaseManager database() { return new DatabaseManager("jdbc:sqlite:" + temp.resolve("ecosystem.db"), null, null); }
    private PlayerStateStore store() throws Exception {
        var database = database();
        try (var connection = database.openConnection()) { new SqlSchemaManager().ensureSchema(connection); }
        return new JdbcPlayerStateStore(database, null, JdbcPlayerStateStore.Dialect.SQLITE);
    }
}
