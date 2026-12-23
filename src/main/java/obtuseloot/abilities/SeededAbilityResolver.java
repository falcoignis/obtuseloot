package obtuseloot.abilities;

import obtuseloot.ObtuseLoot;

import obtuseloot.abilities.mutation.AbilityMutationEngine;
import obtuseloot.abilities.mutation.AbilityMutationResult;
import obtuseloot.abilities.tree.AbilityBranchResolver;
import obtuseloot.abilities.tree.AbilityEvolutionTree;
import obtuseloot.artifacts.Artifact;
import obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine;
import obtuseloot.lineage.ArtifactLineage;
import obtuseloot.lineage.LineageInfluenceResolver;
import obtuseloot.lineage.LineageRegistry;
import obtuseloot.memory.ArtifactMemoryEngine;
import obtuseloot.memory.ArtifactMemoryProfile;
import obtuseloot.reputation.ArtifactReputation;
import obtuseloot.evolution.ExperienceEvolutionEngine;
import obtuseloot.evolution.UtilityHistoryRollup;
import obtuseloot.evolution.NicheVariantProfile;
import obtuseloot.evolution.ArtifactNicheProfile;
import obtuseloot.evolution.EcosystemRoleClassifier;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class SeededAbilityResolver implements AbilityResolver {
    private final ProceduralAbilityGenerator generator;
    private final AbilityRegistry registry;
    private final AbilityInheritance inheritance;
    private final AbilityMutationEngine mutationEngine = new AbilityMutationEngine();
    private final AbilityBranchResolver branchResolver = new AbilityBranchResolver();
    private final ArtifactMemoryEngine memoryEngine;
    private final LineageRegistry lineageRegistry;
    private final LineageInfluenceResolver lineageResolver;
    private final EcosystemRoleClassifier roleClassifier = new EcosystemRoleClassifier();

    public SeededAbilityResolver(AbilityRegistry registry,
                                 ArtifactMemoryEngine memoryEngine,
                                 ArtifactEcosystemSelfBalancingEngine ecosystemEngine,
                                 LineageRegistry lineageRegistry,
                                 LineageInfluenceResolver lineageResolver,
                                 ExperienceEvolutionEngine experienceEvolutionEngine) {
        this.registry = registry;
        this.inheritance = new AbilityInheritance(registry);
        this.generator = new ProceduralAbilityGenerator(registry, ecosystemEngine, lineageRegistry, lineageResolver, experienceEvolutionEngine);
        this.memoryEngine = memoryEngine;
        this.lineageRegistry = lineageRegistry;
        this.lineageResolver = lineageResolver;
    }

    /**
     * The item's abilities. A founder chooses them once; a descendant is born with them. After that they are only read,
     * so equipping, inspecting or restarting changes neither the item nor its lineage.
     */
    @Override
    public AbilityProfile resolve(Artifact artifact, ArtifactReputation reputation) {
        if (artifact.getAbilities() != null) {
            AbilityProfile stored = artifact.getAbilities().restore(registry);
            if (!stored.abilities().isEmpty()) {
                if (artifact.getLastMechanicProfile().isBlank()) record(artifact, stored.abilities()); // born with them
                return stored;
            }
        }
        AbilityProfile chosen = choose(artifact);
        artifact.setAbilities(chosen.abilities().isEmpty() ? null : StoredAbilities.of(chosen));
        return chosen;
    }

    private AbilityProfile choose(Artifact artifact) {
        ArtifactMemoryProfile memoryProfile = memoryEngine.profile(artifact);
        int stage = ArtifactEvolutionStage.resolveStage(artifact);
        AbilityProfile generated = generator.generate(artifact, stage, memoryProfile);
        List<AbilityDefinition> enhanced = new ArrayList<>();
        List<String> branchPath = new ArrayList<>();
        for (AbilityDefinition d : generated.abilities()) {
            AbilityEvolutionTree tree = branchResolver.resolveTree(d.id(), artifact, memoryProfile, stage, artifact.getArchetypePath());
            String branch = tree.selectedBranch();
            branchPath.add(d.id() + "->" + branch);
            enhanced.add(new AbilityDefinition(d.id(), d.name(), d.family(), d.trigger(), d.mechanic(),
                    d.effectPattern(), d.evolutionVariant(), d.driftVariant(), d.awakeningVariant(), d.convergenceVariant(), d.memoryVariant(), d.supportModifiers(), d.effects(), d.metadata(),
                    d.stage1(), d.stage2() + " [branch=" + branch + "]", d.stage3(), d.stage4(), d.stage5()));
        }
        NicheVariantProfile variantProfile = ObtuseLoot.get() == null ? null : ObtuseLoot.get().getArtifactUsageTracker().nichePopulationTracker().variantFor(artifact.getArtifactSeed());
        AbilityMutationResult mutationResult = mutationEngine.mutate(artifact, enhanced, memoryProfile, artifact.getTotalDrifts() > 0, UtilityHistoryRollup.parse(artifact.getLastUtilityHistory()), lineageRegistry.assignLineage(artifact), variantProfile);
        var originals = enhanced.stream().collect(Collectors.toMap(AbilityDefinition::id, definition -> definition));
        List<String> unsupportedVariants = new ArrayList<>();
        var random = new java.util.Random(artifact.getArtifactSeed());
        List<AbilityDefinition> executableAbilities = mutationResult.abilities().stream().map(variant -> {
            AbilityDefinition supported = registry.executableVariant(variant, originals.get(variant.id()));
            if (supported != variant) unsupportedVariants.add(variant.id());
            return inheritance.begin(supported, artifact, random);
        }).toList();
        boolean mutated = !mutationResult.mutations().isEmpty();
        ArtifactLineage lineage = record(artifact, executableAbilities);

        artifact.setLastAbilityBranchPath(branchPath.toString());
        artifact.setLastMutationHistory(mutationResult.mutations() + (unsupportedVariants.isEmpty() ? ""
                : " | unimplemented variants retained base effect: " + unsupportedVariants));
        artifact.setLastMemoryInfluence("pressure=" + memoryProfile.pressure() + ", chaos=" + memoryProfile.chaosWeight() + ", discipline=" + memoryProfile.disciplineWeight()
                + ", aggression=" + memoryProfile.aggressionWeight() + ", survival=" + memoryProfile.survivalWeight() + ", mobility=" + memoryProfile.mobilityWeight()
                + ", boss=" + memoryProfile.bossWeight() + ", trauma=" + memoryProfile.traumaWeight() + ", activeMutation=" + mutated
                + ", lineageTraits=" + lineageResolver.traitSnapshot(lineage)
                + ", templates=" + generated.abilities().stream().map(AbilityDefinition::id).toList());
        return new AbilityProfile(generated.profileId() + (mutated ? "-mutated" : ""), executableAbilities);
    }

    /** Tells the lineage and the diversity index what this item can do, once in its life. */
    private ArtifactLineage record(Artifact artifact, List<AbilityDefinition> abilities) {
        ArtifactLineage lineage = lineageRegistry.assignLineage(artifact);
        var niche = roleClassifier.classify(UtilityHistoryRollup.parse(artifact.getLastUtilityHistory()).signalByMechanicTrigger());
        NicheVariantProfile variant = ObtuseLoot.get() == null ? null : ObtuseLoot.get().getArtifactUsageTracker().nichePopulationTracker().variantFor(artifact.getArtifactSeed());
        AbilityDiversityIndex.instance().recordDefinitions(artifact.getArtifactSeed(), lineage == null ? null : lineage.lineageId(), niche.dominantNiche(), variant, abilities);
        artifact.setLastTriggerProfile(abilities.stream().map(a -> a.trigger().name()).collect(Collectors.joining(",")));
        artifact.setLastMechanicProfile(abilities.stream().map(a -> a.mechanic().name()).collect(Collectors.joining(",")));
        lineageRegistry.evaluateSpeciation(artifact);
        return lineage;
    }

    public TraitProjectionStats traitProjectionStats() {
        return generator.traitProjectionStats();
    }
}
