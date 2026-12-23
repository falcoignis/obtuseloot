package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.PassiveAbilityEffect;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.config.RuntimeSettings;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;

/** Adds to one of the player's attributes while the item is worn or held. Like walking speed, it never touches the base value or what others added. */
public final class AttributeBonus implements PassiveAbilityEffect {
    private final DeedServer server;
    private final String attribute, key;
    private final double amount;

    /** {@code key} names the setting that replaces {@code amount}; {@code attribute} is the game's own name, such as {@code step_height}. */
    public AttributeBonus(DeedServer server, String key, String attribute, double amount) {
        this.server = java.util.Objects.requireNonNull(server); this.key = key; this.attribute = attribute; this.amount = amount;
    }

    /** The game's name for what this adds to. */
    public String attribute() { return attribute; }
    private String prefix() { return "passive_" + attribute + "/"; }

    @Override public Contribution contribution(Player player, Artifact artifact, AbilityDefinition definition) {
        double bonus = RuntimeSettings.get().utilityOutput(key, amount);
        if (!(bonus > 0) || !player.isOnline() || player.isDead() || player.getGameMode() != GameMode.SURVIVAL && player.getGameMode() != GameMode.ADVENTURE) return null;
        var instance = server.attribute(player, attribute);
        if (instance == null) return null;
        var modifierKey = new NamespacedKey("obtuseloot", prefix() + ArtifactStorageKeys.itemId(artifact.getArtifactStorageKey()));
        var modifier = new AttributeModifier(modifierKey, bonus, AttributeModifier.Operation.ADD_NUMBER);
        return new Contribution("attribute-" + attribute, bonus, artifact.getArtifactSeed() + ":" + bonus, () -> {
            instance.removeModifier(modifierKey); // ours, left behind by a server that stopped without warning
            instance.addTransientModifier(modifier);
            return () -> instance.removeModifier(modifierKey);
        });
    }
    @Override public void cleanupPlayer(Player player) {
        var instance = server.attribute(player, attribute);
        if (instance == null) return;
        for (var modifier : java.util.List.copyOf(instance.getModifiers())) {
            var found = modifier.getKey();
            if (found.getNamespace().equals("obtuseloot") && found.getKey().startsWith(prefix())) instance.removeModifier(modifier);
        }
    }
}
