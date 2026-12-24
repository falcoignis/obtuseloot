package obtuseloot.abilities;

import java.util.Objects;

/** Owns metadata and its optional implementation without putting handler identity into template hashes. */
public record AbilityRegistration(AbilityTemplate template, LiveAbilityEffect liveEffect,
                                  AbilityActivationPolicy activation, PassiveAbilityEffect passiveEffect,
                                  AbilityPerformanceModel performanceModel, String playerHint) {
    public AbilityRegistration {
        Objects.requireNonNull(template);
        Objects.requireNonNull(activation);
        Objects.requireNonNull(performanceModel);
    }

    public AbilityRegistration(AbilityTemplate template, LiveAbilityEffect liveEffect,
                               AbilityActivationPolicy activation, PassiveAbilityEffect passiveEffect) {
        this(template, liveEffect, activation, passiveEffect, AbilityPerformanceModel.FIXED, null);
    }

    public AbilityRegistration(AbilityTemplate template, LiveAbilityEffect liveEffect) {
        this(template, liveEffect, AbilityActivationPolicy.defaults(template.trigger()), null);
    }

    public AbilityRegistration withLiveEffect(LiveAbilityEffect effect) {
        return new AbilityRegistration(template, Objects.requireNonNull(effect), activation, null, performanceModel, playerHint);
    }

    public AbilityRegistration withPassiveEffect(java.util.Set<org.bukkit.inventory.EquipmentSlot> slots, PassiveAbilityEffect effect) {
        return new AbilityRegistration(template, null,
                new AbilityActivationPolicy(AbilityActivationPolicy.Mode.PASSIVE, slots), Objects.requireNonNull(effect), performanceModel, playerHint);
    }
    public AbilityRegistration withPerformanceModel(AbilityPerformanceModel model) {
        return new AbilityRegistration(template, liveEffect, activation, passiveEffect, model, playerHint);
    }
    /**
     * What the item tells its holder about using this ability. The template's own effect pattern is an input to
     * diversity scoring, so rewording it for players would change which abilities artifacts get.
     */
    public AbilityRegistration withPlayerHint(String hint) {
        return new AbilityRegistration(template, liveEffect, activation, passiveEffect, performanceModel, Objects.requireNonNull(hint));
    }
    public boolean implemented() { return liveEffect != null || passiveEffect != null; }
    public String permission() { return "obtuseloot.ability." + template.id(); }

    public boolean supports(AbilityDefinition definition) {
        return implemented() && template.id().equals(definition.catalogId())
                && answers(definition.trigger()) && template.mechanic() == definition.mechanic()
                && template.family() == definition.family();
    }
    public boolean answers(AbilityTrigger trigger) {
        return template.trigger() == trigger || liveEffect != null && liveEffect.otherTriggers().contains(trigger);
    }
    /** Where and how this ability acts; one that answers another trigger follows that trigger's rules. */
    public AbilityActivationPolicy activationFor(AbilityDefinition definition) {
        if (definition.sense() != null) return AbilityActivationPolicy.evolved(definition.trigger());
        return template.trigger() == definition.trigger() ? activation : AbilityActivationPolicy.defaults(definition.trigger());
    }
}
