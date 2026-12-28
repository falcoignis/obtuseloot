package obtuseloot.abilities;

import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.eligibility.ArtifactEligibility;
import org.bukkit.inventory.EquipmentSlot;
import java.util.Set;

public record AbilityActivationPolicy(Mode mode, Set<EquipmentSlot> slots) {
    public enum Mode { ACTION, REACTION, PASSIVE }
    public AbilityActivationPolicy { slots = Set.copyOf(slots); }
    public static final Set<EquipmentSlot> EQUIPMENT = Set.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    public boolean accepts(EquipmentSlot slot, AbilityInput input) {
        if (!slots.contains(slot) || mode == Mode.PASSIVE) return false;
        return mode != Mode.ACTION || input.kind() == AbilityInput.Kind.SECONDARY_CLICK && input.hand() == slot;
    }
    /** Right-clicking puts armor and elytra on, so an ability that needs the click with the item in hand cannot act there. */
    public boolean usableOn(Artifact item) {
        return mode != Mode.ACTION || !ArtifactEligibility.isArmorEligible(item);
    }
    /**
     * Whether an evolved ability of this item can answer that occasion: it has to belong to what the item is and how it
     * is used. Only what shoots has shots, only what is struck with has blows, only a shield blocks, and only what is
     * worn on the body is worn all the time.
     */
    public static boolean fits(AbilityTrigger occasion, Artifact item) {
        if (!obtuseloot.artifacts.EquipmentArchetype.isEquipment(item.getItemCategory())) return evolved(occasion).usableOn(item);
        var kind = obtuseloot.artifacts.EquipmentArchetype.fromId(item.getItemCategory());
        boolean armor = kind.hasRole(obtuseloot.artifacts.EquipmentRole.ARMOR), shield = kind.hasRole(obtuseloot.artifacts.EquipmentRole.SHIELD),
                shoots = kind.hasRole(obtuseloot.artifacts.EquipmentRole.RANGED_WEAPON) || kind == obtuseloot.artifacts.EquipmentArchetype.TRIDENT;
        return switch (occasion) {
            case ON_SHOOT, ON_PROJECTILE_APEX, ON_PROJECTILE_LAND, ON_PROJECTILE_HIT -> shoots;
            case ON_STRIKE -> !armor && !shield && !kind.hasRole(obtuseloot.artifacts.EquipmentRole.RANGED_WEAPON);
            case ON_BLOCKED -> shield;
            case ON_WORN -> armor;
            case ON_HURT, ON_NOTICED -> armor || shield;
            default -> evolved(occasion).usableOn(item);
        };
    }
    /**
     * Whether a click with this item in hand can ask the item for anything the game has no use for. With a bow, a
     * crossbow, a trident, a spear or a shield it cannot: the game takes every such click to draw, load, aim or
     * raise it. An act that is done only when asked that way ({@code Sense.Reach.ASKED}) could never happen on one of
     * those, so it is not offered to them, as an occasion that cannot arise for an item is not.
     */
    public static boolean asks(Artifact item) {
        if (!obtuseloot.artifacts.EquipmentArchetype.isEquipment(item.getItemCategory())) return true;
        var kind = obtuseloot.artifacts.EquipmentArchetype.fromId(item.getItemCategory());
        return !kind.hasRole(obtuseloot.artifacts.EquipmentRole.RANGED_WEAPON) && !kind.hasRole(obtuseloot.artifacts.EquipmentRole.SPEAR)
                && !kind.hasRole(obtuseloot.artifacts.EquipmentRole.SHIELD);
    }
    /** Where an evolved ability has to be to answer: a blow belongs to the hand that struck, a shot or a block to either hand. */
    public static AbilityActivationPolicy evolved(AbilityTrigger trigger) {
        return switch (trigger) {
            case ON_STRIKE -> new AbilityActivationPolicy(Mode.REACTION, Set.of(EquipmentSlot.HAND));
            case ON_SHOOT, ON_PROJECTILE_APEX, ON_PROJECTILE_LAND, ON_PROJECTILE_HIT, ON_BLOCKED -> new AbilityActivationPolicy(Mode.REACTION, Set.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND));
            case ON_WORN -> new AbilityActivationPolicy(Mode.PASSIVE, Set.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET));
            default -> defaults(trigger);
        };
    }
    public static AbilityActivationPolicy defaults(AbilityTrigger trigger) {
        return switch (trigger) {
            case ON_BLOCK_INSPECT, ON_ENTITY_INSPECT, ON_RITUAL_INTERACT, ON_SOCIAL_INTERACT ->
                    new AbilityActivationPolicy(Mode.ACTION, Set.of(EquipmentSlot.HAND, EquipmentSlot.OFF_HAND));
            case ON_HIT, ON_KILL, ON_MULTI_KILL, ON_BOSS_KILL, ON_CHAIN_COMBAT ->
                    new AbilityActivationPolicy(Mode.REACTION, Set.of(EquipmentSlot.HAND));
            default -> new AbilityActivationPolicy(Mode.REACTION, EQUIPMENT);
        };
    }
}
