package obtuseloot.text;

import obtuseloot.artifacts.Artifact;

/** The chat message for a lasting change: which item changed, what it became, and one line of story. */
public final class TransitionMessage {
    private TransitionMessage() {
    }

    /** Names the kind of equipment, not the artifact, because the change also gives the artifact a new name. */
    public static String of(String color, Artifact artifact, String change, String result, String story) {
        return color + "Your " + ReadableNames.kind(artifact.getItemCategory()) + " " + change + ": " + Look.VALUE
                + ReadableNames.title(result) + "\n" + Look.STORY + story;
    }

    /**
     * Says it, and marks the moment where the player stands for them and whoever is near: a chime and a short rise of
     * sparks. A change that lasts is seen to happen, like everything else an item does.
     */
    public static void mark(org.bukkit.entity.Player player, String message) {
        player.sendMessage(message);
        try {
            var at = player.getLocation().add(0, 1, 0);
            player.getWorld().playSound(at, org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1F, 1.2F);
            player.getWorld().spawnParticle(org.bukkit.Particle.END_ROD, at, 24, .4, .6, .4, .02);
        } catch (RuntimeException | LinkageError unavailable) {
            // The words were said.
        }
    }
}
