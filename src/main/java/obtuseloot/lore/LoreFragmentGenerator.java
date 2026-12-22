package obtuseloot.lore;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactArchetypeValidator;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.artifacts.EquipmentRole;
import obtuseloot.evolution.UtilityHistoryRollup;
import obtuseloot.memory.ArtifactMemoryEvent;
import obtuseloot.names.ArtifactNaming;
import obtuseloot.reputation.ArtifactReputation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Writes the short story text on an item. It uses only things a player can recognize and never quotes the engine's
 * records. Nothing in it depends on the date, because the text stays on an item that lies in a chest.
 */
public class LoreFragmentGenerator {

    /** One sentence on the artifact's character. */
    public String epithetFragment(Artifact artifact, ArtifactReputation reputation) {
        ArtifactDisposition disposition = ArtifactDisposition.resolve(artifact, reputation);
        ArtifactNaming naming = Objects.requireNonNull(artifact.getNaming(), "artifact naming");
        List<String> options = characterOptions(artifact, disposition);
        return options.get(Math.floorMod(naming.getEpithetSeed(), options.size()));
    }

    /** One sentence on what the artifact has been through, or an empty text while there is nothing to tell. */
    public String loreFragment(Artifact artifact, ArtifactReputation reputation) {
        ArtifactDisposition disposition = ArtifactDisposition.resolve(artifact, reputation);
        List<String> events = rememberedEvents(artifact);
        if (!events.isEmpty()) {
            return memoryOpening(disposition) + String.join(" and ", events) + ".";
        }
        boolean awakened = awakened(artifact), converged = converged(artifact);
        if (converged) {
            return disposition.direction() == ArtifactDisposition.Direction.SPLITTING
                    ? "Two inheritances pull beneath the polish." : "Two inheritances settle beneath the polish.";
        }
        if (awakened) {
            return disposition.direction() == ArtifactDisposition.Direction.ASCENDING
                    ? "It remembers the moment it turned upward." : "It remembers the moment it answered back.";
        }
        return practice(artifact, disposition);
    }

    static boolean awakened(Artifact artifact) {
        return present(artifact.getAwakeningPath()) && !"dormant".equalsIgnoreCase(artifact.getAwakeningPath());
    }

    static boolean converged(Artifact artifact) {
        return present(artifact.getConvergencePath()) && !"none".equalsIgnoreCase(artifact.getConvergencePath());
    }

    private List<String> characterOptions(Artifact artifact, ArtifactDisposition disposition) {
        List<String> options = new ArrayList<>();
        String work = work(artifact);
        boolean ascending = disposition.direction() == ArtifactDisposition.Direction.ASCENDING;
        boolean splitting = disposition.direction() == ArtifactDisposition.Direction.SPLITTING;
        if (converged(artifact)) {
            options.add(splitting ? "Twin-made, still pulling against itself." : "Twin-made, never wholly tame.");
            options.add(disposition.temperament() == ArtifactDisposition.Temperament.RESTRAINED
                    ? "It keeps two inheritances under measured lock." : "It courts two hungers without apology.");
            options.add(splitting ? "Its " + manner(work) + " keeps arguing with itself." : "Its " + manner(work) + " carries two claims at once.");
        }
        if (awakened(artifact)) {
            options.add(ascending ? "Awake enough to lean into its next shape." : "Awake enough to choose its witness.");
            options.add(disposition.drive().equals("precision")
                    ? "It learned to seek a sharper line." : "It learned to want a sharper fate.");
            options.add(ascending ? "Its " + manner(work) + " rises with new intent." : "Its " + manner(work) + " answers with a newer edge.");
        }
        if (artifact.hasInstability()) {
            options.add(disposition.pressure() > 0.75D ? "Unsteady, still pressing forward." : "Unsteady, but never shy.");
            options.add(disposition.survivalInstinct() > disposition.aggression()
                    ? "It trembles like something refusing to yield." : "It trembles like a promise kept too long.");
        }
        if (artifact.getSeedMobilityAffinity() >= 0.75D) {
            options.add(disposition.temperament() == ArtifactDisposition.Temperament.RESTLESS
                    ? "Quick hands keep reaching for it." : "Quick hands lose sleep over it.");
        }
        if (artifact.getSeedBrutalityAffinity() >= 0.75D) {
            options.add(disposition.temperament() == ArtifactDisposition.Temperament.FORCEFUL
                    ? "It presses for obedience at close range." : "It prefers obedience delivered at close range.");
        }
        if (options.isEmpty()) {
            String strength = strength(artifact, disposition);
            options.add("It trusts " + work + " above all else.");
            options.add(capitalize(work) + " is where it settles.");
            options.add("It favors " + strength + ".");
            options.add(disposition.direction() == ArtifactDisposition.Direction.BRACING
                    ? "It braces for " + strength + "." : "It leans toward " + strength + ".");
        }
        return options;
    }

    /** What the item's own use so far shows; an item without recorded use says nothing about it. */
    private String practice(Artifact artifact, ArtifactDisposition disposition) {
        UtilityHistoryRollup utility = UtilityHistoryRollup.parse(artifact.getLastUtilityHistory());
        if (!utility.hasUtilityHistory()) {
            return "";
        }
        if (utility.noOpRate() >= 0.5D) {
            return disposition.temperament() == ArtifactDisposition.Temperament.RESTLESS
                    ? "It tests several approaches before one holds." : "It works by trial more than certainty.";
        }
        if (utility.signalByMechanicTrigger().size() >= 3 && utility.meaningfulRate() >= 0.35D) {
            return "It has learned more than one kind of work.";
        }
        return utility.meaningfulRate() >= 0.45D
                ? "It has learned where its effort lands." : "It shows its worth a little at a time.";
    }

    private static String memoryOpening(ArtifactDisposition disposition) {
        return switch (disposition.temperament()) {
            case FORCEFUL -> "It keeps coming back to ";
            case WATCHFUL -> "It has not forgotten ";
            case RESTLESS -> "It is still restless from ";
            case FRACTURED -> "It never quite settled after ";
            case RESTRAINED -> "It quietly carries ";
        };
    }

    /** The last two different things that happened to the item. */
    private static List<String> rememberedEvents(Artifact artifact) {
        List<String> events = new ArrayList<>();
        List<String> source = artifact.getNotableEvents();
        for (int i = source.size() - 1; i >= 0 && events.size() < 2; i--) {
            String event = readableEvent(source.get(i));
            if (event != null && !events.contains(event)) {
                events.add(event);
            }
        }
        return events;
    }

    /**
     * Words for the events a player lived through. Everything else in the list is a record kept for analysis, and
     * awakening and convergence have a line of their own on the item.
     */
    private static String readableEvent(String raw) {
        String event = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (event.startsWith("memory.")) {
            for (ArtifactMemoryEvent known : ArtifactMemoryEvent.values()) {
                if (event.equals("memory." + known.name().toLowerCase(Locale.ROOT))) {
                    return switch (known) {
                        case FIRST_KILL -> "its first kill";
                        case FIRST_BOSS_KILL -> "the first boss it felled";
                        case MULTIKILL_CHAIN -> "a run of quick kills";
                        case LOW_HEALTH_SURVIVAL -> "a narrow escape";
                        case CHAOS_RAMPAGE -> "a wild rampage";
                        case PRECISION_STREAK -> "a streak of clean hits";
                        case LONG_BATTLE -> "a long battle";
                        case PLAYER_DEATH_WHILE_BOUND -> "the death of its holder";
                        case AWAKENING, CONVERGENCE -> null;
                    };
                }
            }
            return null;
        }
        return switch (event) {
            case "drift.volatile" -> "a volatile turn";
            case "drift.predatory" -> "a predatory turn";
            case "drift.ascetic" -> "an ascetic turn";
            case "drift.hollow" -> "a hollow turn";
            case "drift.tempest" -> "a stormy turn";
            case "drift.paradox" -> "a paradoxical turn";
            default -> null;
        };
    }

    /** What this kind of equipment is for. */
    private static String work(Artifact artifact) {
        EquipmentArchetype archetype = ArtifactArchetypeValidator.requireValid(artifact, "item story");
        if (archetype.hasRole(EquipmentRole.TRAVERSAL) || archetype.hasRole(EquipmentRole.MOBILITY)) return "movement";
        if (archetype.hasRole(EquipmentRole.SPEAR)) return "reach";
        if (archetype.hasRole(EquipmentRole.RANGED_WEAPON)) return "distance";
        if (archetype.hasRole(EquipmentRole.TOOL_WEAPON_HYBRID)) return "heavy work";
        if (archetype.hasRole(EquipmentRole.MELEE_WEAPON)) return "close pressure";
        if (archetype.hasRole(EquipmentRole.HELMET)) return "watchfulness";
        if (archetype.hasRole(EquipmentRole.CHESTPLATE) || archetype.hasRole(EquipmentRole.SHIELD)) return "holding ground";
        if (archetype.hasRole(EquipmentRole.LEGGINGS)) return "pace";
        if (archetype.hasRole(EquipmentRole.BOOTS)) return "footing";
        return "patient work";
    }

    /** The same thing as something the item has: "Its bite answers with a newer edge." */
    private static String manner(String work) {
        return switch (work) {
            case "movement" -> "flight";
            case "distance" -> "aim";
            case "heavy work" -> "swing";
            case "close pressure" -> "bite";
            case "watchfulness" -> "watch";
            case "holding ground" -> "stance";
            case "patient work" -> "patience";
            default -> work;
        };
    }

    private static String strength(Artifact artifact, ArtifactDisposition disposition) {
        return switch (disposition.drive()) {
            case "precision" -> "clean timing";
            case "brutality" -> "direct force";
            case "survival" -> "staying power";
            case "mobility" -> "quick repositioning";
            case "chaos" -> "uneven openings";
            default -> switch (work(artifact)) {
                case "footing" -> "reliable footing";
                case "watchfulness" -> "a measured watch";
                case "holding ground" -> "a settled guard";
                case "pace" -> "an even pace";
                case "movement" -> "held momentum";
                case "distance" -> "measured distance";
                case "reach" -> "a set reach";
                case "close pressure" -> "measured pressure";
                case "heavy work" -> "steady, heavy work";
                default -> "steady use";
            };
        };
    }

    private static boolean present(String value) {
        return value != null && !value.isBlank();
    }

    private static String capitalize(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
