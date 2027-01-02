package obtuseloot.obtuseengine;

import obtuseloot.ObtuseLoot;
import obtuseloot.combat.CombatCore;
import obtuseloot.events.EventCore;
import obtuseloot.events.PlayerJoinLoadListener;
import obtuseloot.events.PlayerStateCleanupListener;
import obtuseloot.events.ReputationFeedListener;
import obtuseloot.events.NonCombatAbilityListener;
import obtuseloot.events.LootInsertionListener;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public class ObtuseEngine {

    private final Plugin plugin;

    public ObtuseEngine(Plugin plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        Bukkit.getPluginManager().registerEvents(new ReputationFeedListener(), plugin);
        // Listeners of one priority are called in this order: see EquipmentAbilityListener.Deaths.
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.EquipmentAbilityListener.Deaths(), plugin);
        Bukkit.getPluginManager().registerEvents(new CombatCore(), plugin);
        Bukkit.getPluginManager().registerEvents(new EventCore(), plugin);
        Bukkit.getPluginManager().registerEvents(new PlayerJoinLoadListener(), plugin);
        Bukkit.getPluginManager().registerEvents(new PlayerStateCleanupListener(), plugin);
        Bukkit.getPluginManager().registerEvents(
                new obtuseloot.events.StoragePacingListener(ObtuseLoot.get().getPlayerStateStore(), plugin.getLogger()), plugin);
        Bukkit.getPluginManager().registerEvents(new NonCombatAbilityListener(), plugin);
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.ReactionAbilityListener(), plugin);
        obtuseloot.abilities.verbs.Stage.start(plugin).onHighest(obtuseloot.events.ReactionAbilityListener::highest);
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.FollowThroughListener(), plugin);
        // How occasions go for holders, so that an ability nobody asked for can earn its place by the difference it makes.
        var fortunes = new obtuseloot.events.FortuneListener();
        Bukkit.getPluginManager().registerEvents(fortunes, plugin);
        if (plugin instanceof ObtuseLoot main && main.getLocalEcosystem() != null) {
            main.getLocalEcosystem().standings(fortunes::standing);
            main.getLocalEcosystem().elsewhere(fortunes::elsewhere);
            main.getLocalEcosystem().passOneIn(plugin.getConfig().getInt("ecology.unasked-pass-one-in", 10));
        }
        Bukkit.getPluginManager().registerEvents(new LootInsertionListener(), plugin);
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.EquipmentAbilityListener(), plugin);
        var main = ObtuseLoot.get();
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.CraftingRepairListener(main.getArtifactItemStorage()::isArtifactItem), plugin);
        Bukkit.getPluginManager().registerEvents(new obtuseloot.events.AirJumpListener(main.getAirJumps(),
                task -> main.getServer().getScheduler().runTask(main, task)), plugin);
        // A join whose storage load failed skipped subscription wiring; finish it once a retried load succeeds.
        java.util.function.Consumer<java.util.UUID> resumeLoad = playerId -> {
            org.bukkit.entity.Player player = Bukkit.getPlayer(playerId);
            if (player != null) {
                PlayerJoinLoadListener.completeLoad(player);
            }
        };
        ObtuseLoot.get().getArtifactManager().setRecoveryListener(resumeLoad);
        ObtuseLoot.get().getReputationManager().setRecoveryListener(resumeLoad);
        plugin.getLogger().info("ObtuseEngine online.");
    }

    public void shutdown() {
        Bukkit.getScheduler().cancelTasks(plugin);
    }
}
