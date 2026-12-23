package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;
import obtuseloot.memory.ArtifactMemoryProfile;
import obtuseloot.reputation.ArtifactReputation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AbilityCatalogTest {
    /** Owner, 2026-12-23: "at least 50 possible base abilities", and combat abilities "not just bonus armor or damage etc". */
    @Test
    void atLeastFiftyAbilitiesWorkAndNoneOnlyAddsToAFightingNumber() {
        var working = new AbilityRegistry().implementedOnly().registrations();
        assertTrue(working.size() >= 50, working.size() + " abilities work");
        var fighting = java.util.Set.of("armor", "armor_toughness", "attack_damage", "attack_speed", "attack_knockback", "knockback_resistance",
                "max_health", "max_absorption", "sweeping_damage_ratio", "entity_interaction_range", "explosion_knockback_resistance");
        for (var entry : working) if (entry.passiveEffect() instanceof obtuseloot.abilities.effects.AttributeBonus bonus)
            assertFalse(fighting.contains(bonus.attribute()), entry.template().id() + " only adds to " + bonus.attribute());
    }

    @Test
    void livePoolContainsOnlyImplementedEntriesAndRejectsUnsupportedMutations() {
        var catalog = new AbilityRegistry().implementedOnly();
        assertFalse(catalog.templates().isEmpty());
        assertTrue(catalog.registrations().stream().allMatch(AbilityRegistration::implemented));
        var t = catalog.templates().getFirst();
        var original = definition(t);
        var variant = new AbilityDefinition(original.id(), original.name(), original.family(), AbilityTrigger.ON_MEMORY_EVENT,
                AbilityMechanic.PULSE, "", "", "", "", "", "", List.of(), List.of(), original.metadata(), "1", "2", "3", "4", "5");
        assertSame(original, catalog.executableVariant(variant, original));
        assertSame(original, catalog.executableVariant(original, original));
        assertTrue(new AbilityRegistry().templates().size() > catalog.templates().size(), "Offline descriptions remain available");
    }

    @Test
    void realLiveResolverAlwaysBuildsExecutableProfiles() {
        var registry = new AbilityRegistry().implementedOnly();
        var lineage = new obtuseloot.lineage.LineageRegistry();
        var resolver = new SeededAbilityResolver(registry, new obtuseloot.memory.ArtifactMemoryEngine(),
                new obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine(), lineage,
                new obtuseloot.lineage.LineageInfluenceResolver(), null);
        var artifact = artifact();
        artifact.setTotalDrifts(3);
        var profile = resolver.resolve(artifact, new ArtifactReputation());
        assertFalse(profile.abilities().isEmpty());
        for (var definition : profile.abilities()) {
            assertTrue(registry.registrationById(definition.id()).supports(definition), definition.id());
        }
    }

    /** Right-clicking puts armor and elytra on, so "hold it and right-click" can never work there. */
    @Test
    void armorAndElytraOnlyGetAbilitiesThatWorkWhileWorn() {
        var catalog = new AbilityRegistry().implementedOnly();
        var needClick = catalog.registrations().stream()
                .filter(entry -> entry.activation().mode() == AbilityActivationPolicy.Mode.ACTION).map(entry -> entry.template().id()).toList();
        assertEquals(java.util.Set.of("precision.material_insight", "mobility.footprint_memory", "survival.herd_instinct",
                "engineering.redstone_sympathy", "social.shepherds_call", "social.soothing_hand", "support.menders_touch", "social.open_hand", "social.pack_order",
                "survival.kindle", "survival.nurture", "engineering.twin_doors", "social.town_crier", "engineering.stoke"), java.util.Set.copyOf(needClick));
        var generator = new ProceduralAbilityGenerator(catalog);
        for (String type : List.of("diamond_chestplate", "leather_boots", "turtle_helmet", "netherite_leggings", "elytra")) {
            assertEquals(catalog.templates().stream().filter(t -> !needClick.contains(t.id())).toList(), catalog.templatesFor(item(type, 1)), type);
            for (long seed = 1; seed <= 60; seed++) {
                var chosen = generator.generate(item(type, seed), 3, new ArtifactMemoryProfile(0, 0, 0, 0, 0, 0, 0, 0)).abilities();
                assertFalse(chosen.isEmpty(), type);
                assertTrue(chosen.stream().noneMatch(ability -> needClick.contains(ability.id())), type + " " + seed);
            }
        }
        for (String type : List.of("shield", "bow", "diamond_sword", "iron_pickaxe", "trident", "diamond_hoe")) {
            assertEquals(catalog.templates(), catalog.templatesFor(item(type, 1)), type);
        }
        assertEquals(catalog.templates(), catalog.templatesFor(null), "an unknown kind of item keeps all of them");
    }

    @Test
    void onlyTriggersOfWorkingAbilitiesAreWorthLookingFor() {
        var catalog = new AbilityRegistry().implementedOnly();
        assertFalse(catalog.hasLiveEffect(AbilityTrigger.ON_STRUCTURE_SENSE), "no working ability answers a nearby structure");
        assertFalse(new AbilityRegistry().hasLiveEffect(AbilityTrigger.ON_STRUCTURE_SENSE), "a description alone does nothing");
        assertTrue(catalog.hasLiveEffect(AbilityTrigger.ON_WORLD_SCAN));
        assertTrue(catalog.hasLiveEffect(AbilityTrigger.ON_PLAYER_WITNESS));
    }

    @Test
    void handlersDoNotChangeTemplateEqualityOrHashesAcrossCatalogs() {
        var first = new AbilityRegistry();
        var second = new AbilityRegistry();
        assertEquals(first.templates(), second.templates());
        assertEquals(first.templates().hashCode(), second.templates().hashCode());
        assertThrows(UnsupportedOperationException.class, () -> first.registrations().clear());
    }

    @Test
    void oneRegistrationAddsSelectionMetadataAndLiveExecution() {
        var template = template();
        var catalog = new AbilityRegistry(List.of(new AbilityRegistration(template,
                (definition, context, stage) -> AbilityExecutionResult.observed(definition, context,
                        AbilityOutcomeType.INFORMATION, 1, null, "custom report"))));
        var result = new AbilityExecutor(catalog).execute(definition(template), context(template), 1);
        assertEquals(List.of(template), catalog.templates());
        assertEquals(AbilityExecutionStatus.SUCCESS, result.status());
        assertEquals("custom report", result.outputText());
    }

    @Test
    void removingRegistrationRemovesMetadataAndPreventsStaleDefinitionExecution() {
        var removed = new AbilityRegistry(List.of());
        var template = template();
        assertTrue(removed.templates().isEmpty());
        assertNull(removed.registrationById(template.id()));
        var result = new AbilityExecutor(removed).execute(definition(template), context(template), 1);
        assertEquals(AbilityExecutionStatus.NO_OP, result.status());
        assertNull(result.observedAmount());
        var profile = new ProceduralAbilityGenerator(removed).generate(artifact(), 1,
                new ArtifactMemoryProfile(0, 0, 0, 0, 0, 0, 0, 0));
        assertTrue(profile.abilities().isEmpty());
    }

    @Test
    void duplicateIdsFailAtCatalogConstruction() {
        var registration = new AbilityRegistration(template(), null);
        assertThrows(IllegalArgumentException.class, () -> new AbilityRegistry(List.of(registration, registration)));
    }

    private AbilityTemplate template() {
        var t = new AbilityRegistry().templateById("precision.material_insight");
        return new AbilityTemplate("test.custom_ability", t.name(), t.category(), t.family(), t.trigger(), t.mechanic(),
                t.effectPattern(), t.evolutionVariant(), t.driftVariant(), t.awakeningVariant(), t.convergenceVariant(),
                t.memoryVariant(), t.supportModifiers(), t.metadata());
    }

    private AbilityDefinition definition(AbilityTemplate t) {
        return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern(),
                t.evolutionVariant(), t.driftVariant(), t.awakeningVariant(), t.convergenceVariant(), t.memoryVariant(),
                t.supportModifiers(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
    }

    private AbilityEventContext context(AbilityTemplate t) {
        return new AbilityEventContext(t.trigger(), artifact(), new ArtifactReputation(), 1, "test",
                AbilityRuntimeContext.intentional(AbilitySource.OTHER), null, true);
    }

    private Artifact artifact() { return item("wooden_sword", 1); }

    static Artifact item(String type, long seed) {
        var artifact = new Artifact(new UUID(0, 1), type);
        artifact.setArtifactSeed(seed);
        return artifact;
    }
}
