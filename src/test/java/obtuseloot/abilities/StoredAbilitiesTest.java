package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.evolution.GenomeEvolutionEngine;
import obtuseloot.lineage.LineageInfluenceResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.memory.ArtifactMemoryEngine;
import obtuseloot.persistence.ArtifactProfileCodec;
import obtuseloot.persistence.PlayerStateLoadException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** An item's abilities are chosen once for its genes and stay with it until the genes change. */
class StoredAbilitiesTest {
    private final AbilityRegistry catalog = new AbilityRegistry().implementedOnly();

    private static Artifact item(long seed) {
        var item = new Artifact(new UUID(5L, 6L), "diamond_sword");
        item.setArtifactSeed(seed);
        item.setArtifactStorageKey("artifact:" + new UUID(0x4000L, seed));
        item.setLatentLineage("line");
        return item;
    }

    private static SeededAbilityResolver resolver(AbilityRegistry catalog, LineageRegistry lineages) {
        return new SeededAbilityResolver(catalog, new ArtifactMemoryEngine(), null, lineages, new LineageInfluenceResolver(), null);
    }

    private static Artifact reloaded(Artifact item) {
        return ArtifactProfileCodec.decode(item.getArtifactStorageKey(), ArtifactProfileCodec.encode(item));
    }

    private AbilityRegistry without(String... ids) {
        return new AbilityRegistry(catalog.registrations().stream()
                .filter(entry -> !List.of(ids).contains(entry.template().id())).toList());
    }

    private static List<String> ids(AbilityProfile profile) {
        return profile.abilities().stream().map(AbilityDefinition::id).toList();
    }

    @Test
    void lookingAtAnItemNeitherChangesItNorTeachesItsLineage() {
        var lineages = new LineageRegistry();
        var resolver = resolver(catalog, lineages);
        var item = item(11L);
        var chosen = resolver.resolve(item, item.getItemReputation());
        int observed = lineages.lineageFor("line").descendantsObserved();
        assertEquals(1, observed);
        for (int other = 0; other < 40; other++) { // everything selection depends on moves on
            var neighbour = item(100L + other);
            resolver.resolve(neighbour, neighbour.getItemReputation());
        }
        item.setLastUtilityHistory("v1|vu=9.0|ud=0.9|mr=0.9|nr=0.0|be=0.9|at=50|signals="
                + "TRAIL_SENSE@ON_WORLD_SCAN,9.0,0.9,0.1,0.0,0.0,50,2.0,3,0.7");
        for (int look = 0; look < 20; look++) {
            assertEquals(chosen, resolver.resolve(item, item.getItemReputation()));
        }
        assertEquals(observed + 40, lineages.lineageFor("line").descendantsObserved());
    }

    @Test
    void theSameAbilitiesComeBackAfterARestart() {
        for (long seed = 1; seed <= 30; seed++) {
            var item = item(seed);
            item.setTotalDrifts((int) (seed % 3)); // drifted items carry mutated wording
            item.setDriftAlignment(seed % 2 == 0 ? "volatile" : "stable");
            item.restoreGenomeEvolution(0, item.evolutionStateKey());
            var chosen = resolver(catalog, new LineageRegistry()).resolve(item, item.getItemReputation());
            assertFalse(chosen.abilities().isEmpty());
            var loaded = reloaded(item);
            assertEquals(chosen, resolver(catalog, new LineageRegistry()).resolve(loaded, loaded.getItemReputation()));
            assertEquals(item.getAbilities(), loaded.getAbilities());
        }
        assertNull(reloaded(item(99L)).getAbilities(), "an item nobody looked at yet has chosen nothing");
    }

    @Test
    void newGenesChooseAgainAndThenKeepThatChoice() {
        var resolver = resolver(catalog, new LineageRegistry());
        var item = item(12L);
        resolver.resolve(item, item.getItemReputation());
        var genetics = new GenomeEvolutionEngine();
        assertFalse(genetics.advance(item));
        assertNotNull(item.getAbilities(), "nothing happened to the genes");

        item.setEvolutionPath("strider-hybrid");
        assertTrue(genetics.advance(item));
        assertNull(item.getAbilities());
        var chosen = resolver.resolve(item, item.getItemReputation());
        assertTrue(chosen.profileId().endsWith("-s3") || chosen.profileId().endsWith("-s3-mutated"), chosen.profileId());
        var loaded = reloaded(item);
        assertEquals(chosen, resolver.resolve(loaded, loaded.getItemReputation()));
        loaded.resetMutableState();
        assertNull(loaded.getAbilities());
    }

    @Test
    void aCatalogChangeOnlyAffectsItemsThatUseTheAbility() {
        var item = item(13L);
        var small = without("precision.material_insight");
        var chosen = resolver(small, new LineageRegistry()).resolve(item, item.getItemReputation());
        assertEquals(chosen, resolver(catalog, new LineageRegistry()).resolve(item, item.getItemReputation()),
                "a new ability in the catalog does not reshuffle existing items");

        assertTrue(chosen.abilities().size() > 1);
        String removed = ids(chosen).getFirst();
        var remaining = resolver(without(removed), new LineageRegistry()).resolve(item, item.getItemReputation());
        assertEquals(ids(chosen).stream().filter(id -> !id.equals(removed)).toList(), ids(remaining));
        assertEquals(chosen, resolver(catalog, new LineageRegistry()).resolve(item, item.getItemReputation()),
                "the item gets it back when the catalog does");

        var replaced = resolver(without(ids(chosen).toArray(String[]::new)), new LineageRegistry());
        var fresh = replaced.resolve(item, item.getItemReputation());
        assertFalse(fresh.abilities().isEmpty(), "an item whose abilities are all gone chooses new ones");
        assertTrue(ids(fresh).stream().noneMatch(ids(chosen)::contains));
    }

    @Test
    void everyCatalogEntryCanBeStoredAndDamagedSetsAreRefused() {
        var item = item(14L);
        for (var template : new AbilityRegistry().templates()) {
            var definition = new AbilityDefinition(template.id(), template.name(), template.family(), template.trigger(), template.mechanic(),
                    template.effectPattern(), template.evolutionVariant(), template.driftVariant(), template.awakeningVariant(),
                    template.convergenceVariant(), template.memoryVariant(), template.supportModifiers(),
                    List.of(new AbilityEffect(template.effectPattern(), AbilityEffectType.TRIGGERED_BEHAVIOR, 0.017D)),
                    template.metadata(), "1", "2", "3", "4", "5");
            var profile = new AbilityProfile("procedural", List.of(definition));
            item.setAbilities(StoredAbilities.of(profile));
            assertEquals(profile, reloaded(item).getAbilities().restore(new AbilityRegistry()));
        }
        String encoded = ArtifactProfileCodec.encode(item);
        assertTrue(ArtifactStorageKeys.isItem(item.getArtifactStorageKey()));
        for (String damaged : List.of(encoded.replace("chosen: true", "chosen: maybe"), encoded.replace("profile: procedural", "profile: ''"),
                encoded.replace("scale: 0.017", "scale: .nan"), encoded.replaceFirst("trigger: \\S+", "trigger: ON_NOTHING"),
                encoded.replace("    - '5'\n", ""), encoded.replaceFirst("(?m)^( +)(- )?id: [a-z]+\\.\\S+$", "$1$2id: ''"))) {
            assertNotEquals(encoded, damaged);
            assertThrows(PlayerStateLoadException.class, () -> ArtifactProfileCodec.decode(item.getArtifactStorageKey(), damaged));
        }
    }
}
