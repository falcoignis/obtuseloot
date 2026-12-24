package obtuseloot.integrations;

import org.bukkit.entity.Player;

/**
 * The line above the hotbar, for changes of state. Another plugin may own it, as AuraSkills does with health and mana;
 * then the text is shown through that plugin so that the two do not fight over the line. No optional API is named here.
 */
public final class StateLine {
    /** The plugin that owns the line. False when it could not show the text. */
    interface Owner { boolean show(Player player, String legacyText); }
    private static volatile Owner owner;
    private StateLine() { }
    static void owner(Owner value) { owner = value; }

    @SuppressWarnings("deprecation")
    public static void send(Player player, String legacyText) {
        var current = owner;
        if (current != null) {
            try { if (current.show(player, legacyText)) return; }
            catch (RuntimeException | LinkageError unavailable) { /* the plain line still works */ }
        }
        player.sendActionBar(legacyText);
    }
}
