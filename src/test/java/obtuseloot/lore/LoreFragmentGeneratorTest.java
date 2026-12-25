package obtuseloot.lore;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.evolution.MechanicUtilitySignal;
import obtuseloot.evolution.UtilityHistoryRollup;
import obtuseloot.memory.ArtifactMemoryEvent;
import obtuseloot.names.ArtifactNameResolver;
import obtuseloot.reputation.ArtifactReputation;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class LoreFragmentGeneratorTest {
    private final LoreFragmentGenerator generator = new LoreFragmentGenerator();
    private final LoreEngine loreEngine = new LoreEngine();

    @Test
    void anItemSaysWhatItIsWhatItBecameAndALittleStory() {
        Artifact artifact = seeded(202L, EquipmentArchetype.DIAMOND_CHESTPLATE);
        List<String> fresh = loreEngine.buildLoreLines(artifact, new ArtifactReputation());
        assertEquals(3, fresh.size(), fresh.toString());
        assertEquals("§f◇ Common §8· §7Guarding chestplate", fresh.getFirst());
        assertTrue(fresh.get(1).matches("§8Traits §7[a-z]+ §8· §7[a-z]+ §8· §7[a-z]+"), fresh.get(1));
        assertEquals(LoreEngine.traits(artifact), LoreEngine.traits(artifact), "its own, so the same wherever it lies");
        assertTrue(fresh.getLast().startsWith("§7§o"), fresh.toString());

        artifact.setAwakeningPath("Executioner's Oath");
        artifact.setConvergencePath("reaper-vow");
        List<String> grown = loreEngine.buildLoreLines(artifact, new ArtifactReputation());
        assertEquals(List.of("§f◇ Common §8· §7Guarding chestplate", fresh.get(1), "§3Awakened: §fExecutioner's Oath", "§3Converged: §fReaper Vow"), grown.subList(0, 4));
        assertEquals(5, grown.size(), grown.toString());
        artifact.setRarity(obtuseloot.artifacts.Rarity.RARE, 4);
        assertEquals("§b✦ Rare §8· §7Guarding chestplate", loreEngine.buildLoreLines(artifact, new ArtifactReputation()).getFirst());
    }

    @Test
    void theStoryTellsWhatHappenedInPlainWords() {
        Artifact artifact = seeded(77L, EquipmentArchetype.DIAMOND_SWORD);
        assertEquals("", generator.loreFragment(artifact, null), "an unused item has no story to tell");
        artifact.addNotableEvent("memory.first_kill");
        artifact.addNotableEvent("drift.tempest");
        artifact.addNotableEvent("memory.low_health_survival");
        artifact.addNotableEvent("memory.low_health_survival");
        String lore = generator.loreFragment(artifact, null);
        assertTrue(lore.endsWith(" a narrow escape and a stormy turn."), lore);
    }

    /** Everything the engine can record is either told in words of its own or left out; none of it is quoted. */
    @Test
    void everyMemoryAndDriftHasWordsAndRecordsAreNeverQuoted() {
        for (ArtifactMemoryEvent event : ArtifactMemoryEvent.values()) {
            Artifact artifact = seeded(12L, EquipmentArchetype.ELYTRA);
            artifact.addNotableEvent("memory." + event.name().toLowerCase());
            boolean hasItsOwnLine = event == ArtifactMemoryEvent.AWAKENING || event == ArtifactMemoryEvent.CONVERGENCE;
            assertEquals(hasItsOwnLine, generator.loreFragment(artifact, null).isEmpty(), event.name());
        }
        for (var drift : obtuseloot.drift.DriftProfile.values()) {
            Artifact artifact = seeded(12L, EquipmentArchetype.ELYTRA);
            artifact.addNotableEvent("drift." + drift.name().toLowerCase());
            assertTrue(generator.loreFragment(artifact, null).endsWith(" turn."), drift.name());
        }
        Artifact artifact = seeded(12L, EquipmentArchetype.ELYTRA);
        for (String record : List.of("artifact-convergence:horizon-syndicate:aa44bb", "identity.replaced.123", "archetype.deadeye",
                "evolution.deadeye-formed", "awakening.executioners-oath", "convergence.variant.x-harrow-rite", "memory.unknown", "", "trace=debug")) {
            artifact.addNotableEvent(record);
        }
        artifact.addLoreHistory("Drift level increased to 3");
        assertEquals("", generator.loreFragment(artifact, null));
    }

    @Test
    void theCharacterSentenceIsShortStableAndVaried() {
        Set<String> seen = new LinkedHashSet<>();
        for (long seed = 1; seed <= 60; seed++) {
            for (EquipmentArchetype archetype : List.of(EquipmentArchetype.TRIDENT, EquipmentArchetype.DIAMOND_BOOTS,
                    EquipmentArchetype.SHIELD, EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.DIAMOND_AXE)) {
                Artifact artifact = seeded(seed, archetype);
                artifact.setSeedMobilityAffinity(0.3D);
                artifact.setSeedBrutalityAffinity(0.3D);
                if (seed % 3 == 1) artifact.setAwakeningPath("Stormblade");
                if (seed % 3 == 2) artifact.setConvergencePath("worldpiercer");
                String sentence = generator.epithetFragment(artifact, null);
                assertEquals(sentence, generator.epithetFragment(artifact, null));
                assertTrue(sentence.matches("[A-Z][^.]*\\."), sentence);
                assertTrue(sentence.split(" ").length <= 10, sentence);
                seen.add(sentence);
            }
        }
        assertTrue(seen.size() >= 20, seen.size() + ": " + seen);
    }

    /** Seen on a real server: "Its edge bends toward lineage 16c8 9d56." and "Species Root line". */
    @Test
    void generatedLineageAndSpeciesIdsNeverReachTheItemText() {
        for (long seed = 1; seed <= 200; seed++) {
            Artifact artifact = seeded(seed, EquipmentArchetype.DIAMOND_AXE);
            // Four-letter groups such as "face" and "dead" pass every word filter.
            String lineage = seed % 2 == 0 ? "lineage-aabbccdd-face-3dad-beef-abcdefabcdef" : "wild-1844674407370" + seed;
            artifact.setLatentLineage(lineage);
            List<String> before = loreEngine.buildLoreLines(artifact, new ArtifactReputation());
            artifact.setSpeciesId("species-root-" + lineage);
            artifact.setParentSpeciesId("none");
            assertEquals(before, loreEngine.buildLoreLines(artifact, new ArtifactReputation()), "joining a species renames nothing");
            artifact.setSpeciesId("species-aabbccdd-face-3dad-beef-abcdefabcdef");
            artifact.setParentSpeciesId("species-root-" + lineage);
            assertEquals(before, loreEngine.buildLoreLines(artifact, new ArtifactReputation()));
            String combined = String.join(" ", before).toLowerCase();
            for (String leaked : List.of("face", "3dad", "beef", "wild", "species", "root", "18446")) {
                assertFalse(combined.contains(leaked), leaked + " in " + combined);
            }
        }
    }

    /** The text on an item is written once, so it must not say things that stop being true while the item lies in a chest. */
    @Test
    void theTextDoesNotAge() {
        for (long seed = 70; seed < 80; seed++) {
            Artifact artifact = seeded(seed, EquipmentArchetype.DIAMOND_AXE);
            artifact.setSeedBrutalityAffinity(0.3D);
            List<String> fresh = loreEngine.buildLoreLines(artifact, new ArtifactReputation());
            artifact.setPersistenceOriginTimestamp(System.currentTimeMillis() - 9L * 24L * 60L * 60L * 1000L);
            artifact.setIdentityBirthTimestamp(artifact.getPersistenceOriginTimestamp());
            assertEquals(fresh, loreEngine.buildLoreLines(artifact, new ArtifactReputation()));
        }
    }

    @Test
    void recordedUseIsToldHonestly() {
        Artifact boots = seeded(409L, EquipmentArchetype.DIAMOND_BOOTS);
        boots.setLastUtilityHistory(new UtilityHistoryRollup(0.64D, 0.39D, 0.58D, 0.12D, 0.52D, 8L, Map.of(
                "GLIDE_VECTOR@ON_JUMP", signal("GLIDE_VECTOR@ON_JUMP", 0.52D, 0.31D, 4L, 2L),
                "DASH_BURST@ON_SPRINT", signal("DASH_BURST@ON_SPRINT", 0.49D, 0.28D, 4L, 2L))).encode());
        assertEquals("It has learned where its effort lands.", generator.loreFragment(boots, null));
    }

    private Artifact seeded(long seed, EquipmentArchetype archetype) {
        Artifact artifact = new Artifact(UUID.randomUUID(), archetype);
        artifact.setArtifactSeed(seed);
        artifact.setSeedPrecisionAffinity(0.72D);
        artifact.setSeedSurvivalAffinity(archetype.hasRole(obtuseloot.artifacts.EquipmentRole.DEFENSIVE_ARMOR) ? 0.92D : 0.34D);
        artifact.setSeedMobilityAffinity(archetype.hasRole(obtuseloot.artifacts.EquipmentRole.MOBILITY) ? 0.87D : 0.28D);
        artifact.setSeedBrutalityAffinity(archetype.hasRole(obtuseloot.artifacts.EquipmentRole.WEAPON) ? 0.81D : 0.22D);
        artifact.setSeedChaosAffinity(0.31D);
        artifact.setSeedConsistencyAffinity(0.63D);
        artifact.setNaming(ArtifactNameResolver.initialize(artifact));
        return artifact;
    }

    private static MechanicUtilitySignal signal(String key, double validatedUtility, double utilityDensity, long attempts, long meaningful) {
        return new MechanicUtilitySignal(key, validatedUtility, utilityDensity, 0.5D, 0.08D, 0.04D, 0.02D, attempts, meaningful, 0.45D);
    }

    /** Seen on a real server: a converged diamond axe called itself a "Netherite Sword" and its story broke off mid-sentence. */
    @Test
    void awakenedAndConvergedItemsNeverClaimToBeAnotherItemOrShowRecords() {
        var awakening = new obtuseloot.awakening.AwakeningEngine();
        var convergence = new obtuseloot.convergence.ConvergenceEngine();
        int converged = 0;
        for (var archetype : obtuseloot.artifacts.EquipmentArchetype.values()) {
            for (String path : java.util.List.of("ravager", "deadeye", "vanguard", "strider")) {
                Artifact item = new Artifact(UUID.randomUUID(), archetype);
                item.setArtifactStorageKey(obtuseloot.artifacts.ArtifactStorageKeys.create());
                new obtuseloot.artifacts.ArtifactSeedFactory().applySeedProfile(item, 7L * archetype.ordinal() + path.hashCode());
                item.setLatentLineage("lineage-" + UUID.randomUUID());
                item.setArchetypePath(path);
                var reputation = item.getItemReputation();
                reputation.setBrutality(40); reputation.setPrecision(30); reputation.setMobility(30); reputation.setKills(30); reputation.setBossKills(2);
                for (int i = 0; i < 6; i++) {
                    item.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.MULTIKILL_CHAIN);
                    item.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.PRECISION_STREAK);
                }
                var awakened = awakening.forceAwakening(null, item, reputation);
                if (awakened == null) continue;
                assertReadable(awakened.replacement(), archetype);
                var turned = convergence.evaluateSimulation(awakened.replacement(), reputation);
                if (turned == null) continue;
                assertReadable(turned.replacement(), archetype);
                converged++;
            }
        }
        assertTrue(converged >= 20, "Only " + converged + " items converged");
    }

    private void assertReadable(Artifact item, obtuseloot.artifacts.EquipmentArchetype archetype) {
        List<String> lines = new LoreEngine().buildLoreLines(item, item.getItemReputation());
        String story = lines.getLast().replaceAll("§.", "");
        assertTrue(story.matches("([A-Z][^.]+\\.)( [A-Z][^.]+\\.)?"), "Not one or two whole sentences: " + story);
        assertTrue(story.length() <= 130, "Too long for an item: " + story);
        String text = String.join("\n", lines).replaceAll("§.", "").toLowerCase(java.util.Locale.ROOT);
        for (var other : obtuseloot.artifacts.EquipmentArchetype.values()) {
            String name = other.id().replace('_', ' ');
            if (other != archetype && (name.contains(" ") || name.equals("elytra") || name.equals("trident"))) {
                assertFalse(text.contains(name), archetype + " claims to be " + name + ": " + text);
            }
        }
        assertFalse(text.matches("(?s).*\\b(?=[0-9a-f]*[0-9])[0-9a-f]{4,}\\b.*"), "Shows part of an id: " + text);
        assertFalse(java.util.Arrays.stream(text.split("[\\n.,—]")).anyMatch(part -> part.matches(".*\\b(\\w{5,}) (\\w+ )?\\1\\b.*")), "Repeats itself: " + text);
        assertFalse(text.contains("variant") || text.contains("mem ") || text.contains("null") || text.contains("-harrow"), "Shows a record: " + text);
    }
}
