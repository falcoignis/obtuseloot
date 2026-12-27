package obtuseloot.abilities;

import obtuseloot.ObtuseLoot;
import obtuseloot.artifacts.Artifact;
import obtuseloot.evolution.MechanicNicheTag;
import obtuseloot.evolution.NicheVariantProfile;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.stream.Collectors;

public final class AbilityDiversityIndex {
    private static final int RECENT_SIGNATURE_LIMIT = 256;
    private static final AbilityDiversityIndex INSTANCE = new AbilityDiversityIndex();
    private final Deque<AbilitySignature> recent = new ConcurrentLinkedDeque<>();

    public static AbilityDiversityIndex instance() {
        return INSTANCE;
    }

    public List<AbilitySignature> activePool(long excludeSeed) {
        List<AbilitySignature> out = new ArrayList<>();
        ObtuseLoot plugin = ObtuseLoot.get();
        if (plugin != null && plugin.getArtifactManager() != null) {
            for (Artifact artifact : plugin.getArtifactManager().getLoadedArtifacts().values()) {
                if (artifact == null || artifact.getArtifactSeed() == excludeSeed) {
                    continue;
                }
                out.addAll(fromArtifact(artifact));
            }
        }
        for (AbilitySignature signature : recent) {
            if (signature.artifactSeed() != excludeSeed) {
                out.add(signature);
            }
        }
        return out;
    }

    public void record(long artifactSeed,
                       String lineageId,
                       MechanicNicheTag niche,
                       NicheVariantProfile variant,
                       Collection<AbilityTemplate> templates) {
        if (templates == null) {
            return;
        }
        for (AbilityTemplate template : templates) {
            push(fromTemplate(artifactSeed, lineageId, niche, variant, template));
        }
    }

    public void recordDefinitions(long artifactSeed,
                                  String lineageId,
                                  MechanicNicheTag niche,
                                  NicheVariantProfile variant,
                                  Collection<AbilityDefinition> definitions) {
        if (definitions == null) {
            return;
        }
        for (AbilityDefinition definition : definitions) {
            push(fromDefinition(artifactSeed, lineageId, niche, variant, definition));
        }
    }

    public AbilitySignature motifAnchor(List<AbilitySignature> activePool,
                                        MechanicNicheTag niche,
                                        String lineageId,
                                        NicheVariantProfile variant) {
        return activePool.stream()
                .filter(sig -> niche == null || sig.niche() == niche)
                .filter(sig -> lineageId == null || lineageId.equals(sig.lineageId()))
                .filter(sig -> variant == null || Objects.equals(sig.variantAlpha(), variant.isAlphaVariant()))
                .max(Comparator.comparingDouble(AbilitySignature::cohesionScore))
                .orElse(activePool.stream()
                        .filter(sig -> niche == null || sig.niche() == niche)
                        .max(Comparator.comparingDouble(AbilitySignature::cohesionScore))
                        .orElse(null));
    }

    private void push(AbilitySignature signature) {
        recent.addLast(signature);
        while (recent.size() > RECENT_SIGNATURE_LIMIT) {
            recent.pollFirst();
        }
    }

    private List<AbilitySignature> fromArtifact(Artifact artifact) {
        List<AbilitySignature> out = new ArrayList<>();
        List<String> triggers = csv(artifact.getLastTriggerProfile());
        List<String> mechanics = csv(artifact.getLastMechanicProfile());
        List<String> branches = csvish(artifact.getLastAbilityBranchPath());
        int count = Math.max(branches.size(), Math.max(triggers.size(), mechanics.size()));
        for (int i = 0; i < count; i++) {
            String branch = i < branches.size() ? branches.get(i) : "artifact.unknown";
            String id = branch.contains("->") ? branch.substring(0, branch.indexOf("->")) : branch;
            AbilityTrigger trigger = parseTrigger(i < triggers.size() ? triggers.get(i) : "ON_WORLD_SCAN");
            AbilityMechanic mechanic = parseMechanic(i < mechanics.size() ? mechanics.get(i) : "PULSE");
            Set<String> effectTokens = tokenSet(id + " " + branch);
            int[] tokenIds = ids(effectTokens);
            out.add(new AbilitySignature(artifact.getArtifactSeed(), artifact.getLatentLineage(), null, null,
                    categoryForId(id), familyForId(id), trigger, mechanic, effectTokens, effectTokens, new double[6], id, tokenIds, tokenIds));
        }
        return out;
    }

    public AbilitySignature fromTemplate(long artifactSeed, String lineageId, MechanicNicheTag niche, NicheVariantProfile variant, AbilityTemplate template) {
        Parts parts = PARTS.computeIfAbsent(template, AbilityDiversityIndex::parts);
        return new AbilitySignature(artifactSeed, lineageId, niche, variant == null ? null : variant.isAlphaVariant(),
                template.category(), template.family(), template.trigger(), template.mechanic(),
                parts.effectTokens(), parts.mechanicSignature(), parts.statVector(), template.id(), parts.effectIds(), parts.mechanicIds());
    }

    /**
     * What a template brings to every signature made from it. Choosing one item's abilities makes a signature of
     * every template that fits and compares each with every signature in the pool, tens of thousands of comparisons
     * for one item on the server's main thread; building the words of a template again each time, and comparing them
     * as sets of strings, was most of that. The parts are kept for as long as the template is, shared and never
     * changed, and the comparison counts the same shared words from the numbers.
     */
    private record Parts(Set<String> effectTokens, Set<String> mechanicSignature, double[] statVector, int[] effectIds, int[] mechanicIds) {
    }

    private static final Map<AbilityTemplate, Parts> PARTS = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private static Parts parts(AbilityTemplate template) {
        Set<String> effects = java.util.Collections.unmodifiableSet(tokenSet(template.effectPattern() + " " + String.join(" ", template.metadata().utilityDomains())));
        Set<String> mechanics = java.util.Collections.unmodifiableSet(mechanicSet(template));
        return new Parts(effects, mechanics, statVector(template.metadata()), ids(effects), ids(mechanics));
    }

    /**
     * One signature for each kind in the pool, in the order they first come. Two are of one kind when nothing a
     * comparison reads differs between them: the same family, category, trigger, mechanic and niche, and the very
     * same words and values (signatures made from one template share them). A pool holds the abilities of many
     * items, mostly the same few templates over and over, and comparing a candidate with each kind once finds the
     * same greatest likeness as comparing it with all of them.
     */
    static List<AbilitySignature> kinds(List<AbilitySignature> pool) {
        Map<Kind, AbilitySignature> kinds = new java.util.LinkedHashMap<>(pool.size() * 2);
        for (AbilitySignature signature : pool) {
            kinds.putIfAbsent(new Kind(signature), signature);
        }
        return new ArrayList<>(kinds.values());
    }

    private static final class Kind {
        private final AbilitySignature of;

        Kind(AbilitySignature of) {
            this.of = of;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Kind kind && of.family() == kind.of.family() && of.category() == kind.of.category()
                    && of.trigger() == kind.of.trigger() && of.mechanic() == kind.of.mechanic() && of.niche() == kind.of.niche()
                    && of.effectTokens() == kind.of.effectTokens() && of.mechanicSignature() == kind.of.mechanicSignature()
                    && of.statVector() == kind.of.statVector() && of.effectIds() == kind.of.effectIds() && of.mechanicIds() == kind.of.mechanicIds();
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(of.effectTokens()) * 31 + (of.niche() == null ? 0 : of.niche().ordinal() + 1);
        }
    }

    /** No more different words than this are numbered; a signature with a word beyond them is compared as sets. */
    private static final int NUMBERED_WORDS = 16_384;
    private static final Map<String, Integer> WORD_IDS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicInteger NEXT_WORD = new java.util.concurrent.atomic.AtomicInteger();

    /** Each different word as its own number, in rising order; null when a word could not be numbered. */
    static int[] ids(Set<String> words) {
        int[] out = new int[words.size()];
        int i = 0;
        for (String word : words) {
            Integer id = WORD_IDS.get(word);
            if (id == null) {
                if (WORD_IDS.size() >= NUMBERED_WORDS) {
                    return null;
                }
                id = WORD_IDS.computeIfAbsent(word, first -> NEXT_WORD.getAndIncrement());
            }
            out[i++] = id;
        }
        java.util.Arrays.sort(out);
        return out;
    }

    public AbilitySignature fromDefinition(long artifactSeed, String lineageId, MechanicNicheTag niche, NicheVariantProfile variant, AbilityDefinition definition) {
        Set<String> effects = tokenSet(definition.effectPattern());
        Set<String> mechanics = new LinkedHashSet<>(definition.metadata() == null ? Set.of() : definition.metadata().affinities());
        return new AbilitySignature(artifactSeed, lineageId, niche, variant == null ? null : variant.isAlphaVariant(),
                categoryForId(definition.id()), definition.family(), definition.trigger(), definition.mechanic(),
                effects, mechanics,
                definition.metadata() == null ? new double[6] : statVector(definition.metadata()), definition.id(), ids(effects), ids(mechanics));
    }

    private static Set<String> mechanicSet(AbilityTemplate template) {
        Set<String> out = new LinkedHashSet<>();
        out.add(template.mechanic().name().toLowerCase(Locale.ROOT));
        out.addAll(template.metadata().affinities());
        out.addAll(template.metadata().triggerClasses());
        return out;
    }

    public static double similarity(AbilitySignature a, AbilitySignature b) {
        double family = a.family() == b.family() ? 1.0D : 0.0D;
        double category = a.category() == b.category() ? 1.0D : 0.0D;
        double trigger = a.trigger() == b.trigger() ? 1.0D : 0.0D;
        double mechanic = a.mechanic() == b.mechanic() ? 1.0D : 0.0D;
        double effects = jaccard(a.effectTokens(), a.effectIds(), b.effectTokens(), b.effectIds());
        double signature = jaccard(a.mechanicSignature(), a.mechanicIds(), b.mechanicSignature(), b.mechanicIds());
        double stats = 1.0D - normalizedDistance(a.statVector(), b.statVector());
        return (category * 0.08D)
                + (family * 0.05D)
                + (trigger * 0.09D)
                + (mechanic * 0.11D)
                + (effects * 0.20D)
                + (signature * 0.16D)
                + (stats * 0.13D);
    }

    private static double normalizedDistance(double[] a, double[] b) {
        double sum = 0.0D;
        int n = Math.max(a.length, b.length);
        for (int i = 0; i < n; i++) {
            double av = i < a.length ? a[i] : 0.0D;
            double bv = i < b.length ? b[i] : 0.0D;
            sum += Math.abs(av - bv);
        }
        return Math.max(0.0D, Math.min(1.0D, sum / Math.max(1.0D, n)));
    }

    /** The same count of shared words as {@link #jaccard(Set, Set)}, from the words' numbers where both have them. */
    static double jaccard(Set<String> a, int[] aIds, Set<String> b, int[] bIds) {
        if (aIds == null || bIds == null) {
            return jaccard(a, b);
        }
        if (aIds.length == 0 && bIds.length == 0) {
            return 1.0D;
        }
        int shared = 0;
        for (int i = 0, j = 0; i < aIds.length && j < bIds.length; ) {
            if (aIds[i] == bIds[j]) {
                shared++;
                i++;
                j++;
            } else if (aIds[i] < bIds[j]) {
                i++;
            } else {
                j++;
            }
        }
        return shared / (double) (aIds.length + bIds.length - shared);
    }

    static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty()) {
            return 1.0D;
        }
        int shared = 0;
        for (String token : a) {
            if (b.contains(token)) {
                shared++;
            }
        }
        return shared / (double) (a.size() + b.size() - shared);
    }

    private static double[] statVector(AbilityMetadata metadata) {
        return new double[]{metadata.discoveryValue(), metadata.explorationValue(), metadata.informationValue(), metadata.ritualValue(), metadata.socialValue(), metadata.worldUtilityValue()};
    }

    private static Set<String> tokenSet(String input) {
        return java.util.Arrays.stream((input == null ? "" : input).toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static List<String> csv(String input) {
        if (input == null || input.isBlank()) return List.of();
        return java.util.Arrays.stream(input.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
    }

    private static List<String> csvish(String input) {
        if (input == null || input.isBlank()) return List.of();
        String cleaned = input.replace("[", "").replace("]", "");
        return csv(cleaned);
    }

    private static AbilityFamily familyForId(String id) {
        String prefix = id.contains(".") ? id.substring(0, id.indexOf('.')) : id;
        return switch (prefix) {
            case "precision" -> AbilityFamily.PRECISION;
            case "brutality" -> AbilityFamily.BRUTALITY;
            case "survival", "gathering" -> AbilityFamily.SURVIVAL;
            case "mobility", "exploration" -> AbilityFamily.MOBILITY;
            case "chaos", "ritual", "environment" -> AbilityFamily.CHAOS;
            case "consistency", "social" -> AbilityFamily.CONSISTENCY;
            default -> AbilityFamily.CONSISTENCY;
        };
    }

    private static AbilityCategory categoryForId(String id) {
        String prefix = id.contains(".") ? id.substring(0, id.indexOf('.')) : id;
        return switch (prefix) {
            case "precision", "sensing" -> AbilityCategory.SENSING_INFORMATION;
            case "mobility", "exploration" -> AbilityCategory.TRAVERSAL_MOBILITY;
            case "survival", "environment" -> AbilityCategory.SURVIVAL_ADAPTATION;
            case "tactical" -> AbilityCategory.COMBAT_TACTICAL_CONTROL;
            case "warding", "consistency" -> AbilityCategory.DEFENSE_WARDING;
            case "gathering", "logistics" -> AbilityCategory.RESOURCE_FARMING_LOGISTICS;
            case "engineering" -> AbilityCategory.CRAFTING_ENGINEERING_AUTOMATION;
            case "social", "support" -> AbilityCategory.SOCIAL_SUPPORT_COORDINATION;
            case "ritual", "chaos", "evolution" -> AbilityCategory.RITUAL_STRANGE_UTILITY;
            case "stealth" -> AbilityCategory.STEALTH_TRICKERY_DISRUPTION;
            default -> AbilityCategory.SENSING_INFORMATION;
        };
    }

    private static AbilityTrigger parseTrigger(String input) { try { return AbilityTrigger.valueOf(input); } catch (Exception ex) { return AbilityTrigger.ON_WORLD_SCAN; } }
    private static AbilityMechanic parseMechanic(String input) { try { return AbilityMechanic.valueOf(input); } catch (Exception ex) { return AbilityMechanic.PULSE; } }

    public record AbilitySignature(long artifactSeed, String lineageId, MechanicNicheTag niche, Boolean variantAlpha,
                                   AbilityCategory category,
                                   AbilityFamily family, AbilityTrigger trigger, AbilityMechanic mechanic,
                                   Set<String> effectTokens, Set<String> mechanicSignature, double[] statVector, String sourceId,
                                   int[] effectIds, int[] mechanicIds) {
        public double cohesionScore() {
            return (mechanicSignature.size() * 0.08D) + effectTokens.size() * 0.04D + (family == AbilityFamily.CHAOS ? 0.05D : 0.0D)
                    + (category == AbilityCategory.RITUAL_STRANGE_UTILITY || category == AbilityCategory.STEALTH_TRICKERY_DISRUPTION ? 0.03D : 0.0D);
        }
    }
}
