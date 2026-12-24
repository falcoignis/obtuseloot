package obtuseloot.integrations;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.context.ContextCalculator;
import net.luckperms.api.context.ContextConsumer;
import net.luckperms.api.context.ContextManager;
import net.luckperms.api.context.ContextSet;
import net.luckperms.api.context.ImmutableContextSet;
import obtuseloot.equipment.EquipmentViews;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.function.Function;

/**
 * Only touched with LuckPerms enabled. Offers what a player has on as contexts a server may grant permissions by;
 * nothing is granted here. LuckPerms may ask off the server thread, so this reads the published snapshot.
 */
final class LuckPermsContexts implements ContextCalculator<Player> {
    private final EquipmentViews views;
    LuckPermsContexts(EquipmentViews views) { this.views = views; }

    /** Returns what takes the calculator out again. */
    static Runnable register(EquipmentViews views) {
        return register(LuckPermsProvider.get().getContextManager(), views, Bukkit::getPlayer);
    }
    static Runnable register(ContextManager manager, EquipmentViews views, Function<UUID, Player> players) {
        var calculator = new LuckPermsContexts(views);
        manager.registerCalculator(calculator);
        views.onContextsChange(id -> {
            try {
                var player = players.apply(id);
                if (player != null) manager.signalContextUpdate(player);
            } catch (RuntimeException | LinkageError exception) {
                Bukkit.getLogger().log(java.util.logging.Level.WARNING, "Could not signal a LuckPerms context update", exception);
            }
        });
        return () -> {
            views.onContextsChange(null);
            manager.unregisterCalculator(calculator);
        };
    }

    @Override public void calculate(Player target, ContextConsumer consumer) {
        views.contexts(target.getUniqueId()).forEach(consumer::accept);
    }
    @Override public ContextSet estimatePotentialContexts() {
        var builder = ImmutableContextSet.builder();
        for (String key : views.contexts(null).keySet()) builder.add(key, "true").add(key, "false");
        return builder.build();
    }
}
