package obtuseloot.events;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityDispatchResult;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.effects.WitnessImprintEffect;
import obtuseloot.obtuseengine.ArtifactProcessor;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class NonCombatAbilityListener implements Listener {
    private static final long STRUCTURE_THROTTLE_MS = 3500L;

    private final Map<UUID, Long> lastStructureSense = new ConcurrentHashMap<>();
    private record WorldChunk(UUID world, int x, int z) { }
    private final Map<UUID, WorldChunk> lastChunkKey = new ConcurrentHashMap<>();
    private final Map<UUID, WorldChunk> lastPresenceChunk = new ConcurrentHashMap<>();

    private final TriggerWorkCoalescer coalescer;
    private final StructureSenseService structureSenseService;

    private static final EnumSet<Material> CROPS = EnumSet.of(Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.NETHER_WART);

    public NonCombatAbilityListener() {
        this.coalescer = new TriggerWorkCoalescer(ObtuseLoot.get());
        this.structureSenseService = new StructureSenseService(new ChunkSenseCacheCodec(ObtuseLoot.get()));
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onMove(PlayerMoveEvent event) {
        if (!crossesChunk(event.getFrom(), event.getTo())) return;
        Player player = event.getPlayer();
        var chunkKey = new WorldChunk(event.getTo().getWorld().getUID(), event.getTo().getBlockX() >> 4, event.getTo().getBlockZ() >> 4);
        enterChunk(player, event.getTo());
        if (!chunkKey.equals(lastChunkKey.get(player.getUniqueId()))
                && allowProbe(player, AbilityTrigger.ON_WORLD_SCAN, AbilitySource.MOVE_WORLD_SCAN.id(), 0.8D, false)) {
            lastChunkKey.put(player.getUniqueId(), chunkKey);
            scheduleChunkAwareSense(player, event.getTo().getChunk(), true, event);
        }
    }

    static boolean crossesChunk(Location from, Location to) {
        return from != null && to != null && from.getWorld() != null && to.getWorld() != null
                && from.getWorld().getUID().equals(to.getWorld().getUID())
                && (from.getBlockX() >> 4 != to.getBlockX() >> 4 || from.getBlockZ() >> 4 != to.getBlockZ() >> 4)
                && to.getWorld().isChunkLoaded(to.getBlockX() >> 4, to.getBlockZ() >> 4);
    }

    private void scheduleChunkAwareSense(Player player, Chunk chunk, boolean coalesced, PlayerMoveEvent event) {
        var service = ObtuseLoot.get().getEquipmentAbilities();
        var token = service.capture(player, obtuseloot.abilities.AbilityInput.event());
        var capturedChunk = new WorldChunk(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
        String workKey = "sense:" + player.getUniqueId() + ":" + capturedChunk;
        coalescer.coalesce(workKey, 4L, () -> {
            if (!player.isOnline() || event.isCancelled() || !player.getWorld().getUID().equals(chunk.getWorld().getUID())) {
                lastChunkKey.remove(player.getUniqueId(), capturedChunk);
                return;
            }
            service.dispatch(
                    player, token,
                    AbilityTrigger.ON_WORLD_SCAN,
                    1.0D,
                    AbilitySource.CHUNK_WORLD_SCAN.id(),
                    AbilityRuntimeContext.chunkAware(AbilitySource.CHUNK_WORLD_SCAN, chunk.getChunkKey(), coalesced, chunk.getWorld().getName(), chunk.getWorld().getEnvironment().name()), event
            );
            if (!ObtuseLoot.get().getItemAbilityManager().registry().hasLiveEffect(AbilityTrigger.ON_STRUCTURE_SENSE)) return;
            long now = System.currentTimeMillis();
            if (now - lastStructureSense.getOrDefault(player.getUniqueId(), 0L) >= STRUCTURE_THROTTLE_MS
                    && allowProbe(player, AbilityTrigger.ON_STRUCTURE_SENSE, AbilitySource.STRUCTURE_SENSE.id(), 1.2D, false)
                    && structureSenseService.shouldTriggerStructureSense(chunk, now)) {
                lastStructureSense.put(player.getUniqueId(), now);
                service.dispatch(
                        player, token,
                        AbilityTrigger.ON_STRUCTURE_SENSE,
                        1.0D,
                        AbilitySource.STRUCTURE_SENSE.id(),
                        AbilityRuntimeContext.chunkAware(AbilitySource.STRUCTURE_SENSE, chunk.getChunkKey(), coalesced, chunk.getWorld().getName(), chunk.getWorld().getEnvironment().name()), event
                );
            }
        });
    }

    /** A teleport has its own handler list, so it never reaches {@link #onMove}. */
    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        lastChunkKey.remove(event.getPlayer().getUniqueId()); // walking back into the chunk they left is travel again
        enterChunk(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) { enterChunk(event.getPlayer(), event.getPlayer().getLocation()); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRespawn(PlayerRespawnEvent event) {
        lastPresenceChunk.remove(event.getPlayer().getUniqueId());
        enterChunk(event.getPlayer(), event.getRespawnLocation());
    }

    private void enterChunk(Player player, Location to) {
        if (to == null || to.getWorld() == null) return;
        var chunk = chunkOf(to);
        if (!chunk.equals(lastPresenceChunk.put(player.getUniqueId(), chunk))) schedulePresence(player, chunk);
    }

    /**
     * Social presence (owner, 2026-12-21): players who come to share a chunk "see" each other. The arriving player
     * and each player already there get one ON_PLAYER_WITNESS dispatch; the ability itself reports who is present.
     * Position is re-read when the deferred work runs, so a cancelled or continued move is never reported.
     */
    private void schedulePresence(Player mover, WorldChunk chunk) {
        coalescer.coalesce("presence:" + mover.getUniqueId() + ":" + chunk, 4L, () -> {
            if (!mover.isOnline() || !chunk.equals(chunkOf(mover.getLocation()))) {
                lastPresenceChunk.remove(mover.getUniqueId(), chunk);
                return;
            }
            var present = WitnessImprintEffect.playersInSameChunk(mover);
            if (present.size() < 2) return;
            for (Player witness : present) dispatchPresence(witness, present.size() - 1);
        });
    }

    private void dispatchPresence(Player witness, int others) {
        if (!allowProbe(witness, AbilityTrigger.ON_PLAYER_WITNESS, AbilitySource.PLAYER_PRESENCE.id(), 1.0D, false)) return;
        var service = ObtuseLoot.get().getEquipmentAbilities();
        // No live event: the movement belongs to one player, while everyone present is a witness.
        service.dispatch(witness, service.capture(witness, obtuseloot.abilities.AbilityInput.event()),
                AbilityTrigger.ON_PLAYER_WITNESS, others, AbilitySource.PLAYER_PRESENCE.id(),
                AbilityRuntimeContext.passive(AbilitySource.PLAYER_PRESENCE, witness.getWorld().getName(),
                        witness.getWorld().getEnvironment().name()), null);
    }

    private static WorldChunk chunkOf(Location at) {
        return new WorldChunk(at.getWorld().getUID(), at.getBlockX() >> 4, at.getBlockZ() >> 4);
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        // A click at the air never gets here: it starts out with its block use denied, which counts as cancelled.
        // Nor does a question of ours, which is nobody's click.
        if (obtuseloot.protection.Questions.asked(event) || event.getHand() == null || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        var plugin = ObtuseLoot.get();
        var service = plugin.getEquipmentAbilities();
        Player player = event.getPlayer();
        var token = service.capture(player, obtuseloot.abilities.AbilityInput.secondary(event.getHand(), event.getAction()));
        // Vanilla applies the click (lever toggle, repeater delay) after this event; dispatch runs a tick later.
        Block block = event.getClickedBlock();
        var clickedState = block.getBlockData().clone();
        Block beside = block.getRelative(event.getBlockFace());
        var besideState = beside.getBlockData().clone();
        var hands = Hands.of(player);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY
                    || event.useItemInHand() == org.bukkit.event.Event.Result.DENY) return;
            // Whether the game had a use of its own for the click: the block is one that answers a click (a door, a
            // sign, a bell), it or the one before its clicked face is no longer what it was (tilled, stripped, something
            // placed), or a hand used what it held.
            boolean taken = clickedState.getMaterial().isInteractable() || !block.getBlockData().equals(clickedState)
                    || !beside.getBlockData().equals(besideState) || hands.used(player);
            var runtime = AbilityRuntimeContext.intentional(AbilitySource.BLOCK_INSPECT, player.getWorld().getName(),
                    player.getWorld().getEnvironment().name(), clickedState).taken(taken);
            boolean socialBlock = Tag.DOORS.isTagged(block.getType()) || Tag.TRAPDOORS.isTagged(block.getType()) || Tag.FENCE_GATES.isTagged(block.getType());
            var click = new ArrayList<AbilityDispatchResult>();
            if (socialBlock) {
                click.add(service.dispatch(player, token, AbilityTrigger.ON_SOCIAL_INTERACT, 1, AbilitySource.SOCIAL_INTERACT.id(), runtime, event));
            }
            boolean existingRitual = socialBlock || block.getType() == Material.CAMPFIRE || block.getType() == Material.SOUL_CAMPFIRE;
            click.add(service.dispatch(player, token, AbilityTrigger.ON_RITUAL_INTERACT, 1,
                    existingRitual ? AbilitySource.SOCIAL_INTERACT.id() : AbilitySource.RITUAL_GESTURE.id(), runtime, event));
            click.add(service.dispatch(player, token, AbilityTrigger.ON_BLOCK_INSPECT, 1, AbilitySource.BLOCK_INSPECT.id(), runtime, event));
            // One line at most: that it was not allowed says more than that something else is still recovering.
            if (!service.explainRefusal(player, click)) service.explainRecovery(player, click);
        });
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEntityInspect(PlayerInteractEntityEvent event) {
        if (obtuseloot.protection.Questions.asked(event)) return;
        obtuseloot.abilities.effects.Gestures.clicked(event.getRightClicked());
        var plugin = ObtuseLoot.get(); var service = plugin.getEquipmentAbilities(); var player = event.getPlayer();
        var token = service.capture(player, obtuseloot.abilities.AbilityInput.secondary(event.getHand(), null));
        var hands = Hands.of(player);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            // A hand that fed, sheared, leashed or named the creature used the click for that.
            var runtime = AbilityRuntimeContext.intentional(AbilitySource.ENTITY_INSPECT, player.getWorld().getName(), player.getWorld().getEnvironment().name())
                    .taken(hands.used(player));
            if (!taken(player, event.getRightClicked())) {
                var click = List.of(service.dispatch(player, token, AbilityTrigger.ON_ENTITY_INSPECT, 1, AbilitySource.ENTITY_INSPECT.id(), runtime, event));
                if (!service.explainRefusal(player, click)) service.explainRecovery(player, click);
            }
            if (!(event.getRightClicked() instanceof Player))
                service.dispatch(player, token, AbilityTrigger.ON_WITNESS_EVENT, 1, AbilitySource.WITNESS_EVENT.id(), runtime, event);
        });
    }

    /**
     * Whether the game itself took the click on a creature: it opened a window (a trade, a mount's packs, a chest in a
     * boat) or put the player on the creature's back. Such a click was meant for that and asks nothing of the item in
     * hand: without this, a trade with a villager also tied the villager to a holder of a line, or lifted it.
     * Looked at a tick after the click, when the game has done what it does.
     */
    static boolean taken(Player player, Entity clicked) {
        if (clicked.equals(player.getVehicle())) return true;
        // With no window open, what a player has "open" is their own pockets, and those are theirs.
        return !player.equals(player.getOpenInventory().getTopInventory().getHolder(false));
    }

    /**
     * What a player held in both hands at a click, to see a tick later whether the game used either: a stack that is
     * less, more worn or something else was used, and so was an item now held up (a shield raised, food being eaten,
     * a bow drawn). What a click throws or casts in creative mode, where nothing is used up, is not seen this way.
     */
    record Hands(Held main, Held off) {
        /** What of a stack the game changes by using it. Its name and text are not looked at: those the plugin itself rewrites. */
        record Held(Material type, int amount, int wear) {
            static Held of(org.bukkit.inventory.ItemStack stack) {
                return new Held(stack.getType(), stack.getAmount(), stack.getItemMeta() instanceof org.bukkit.inventory.meta.Damageable worn && worn.hasDamage() ? worn.getDamage() : 0);
            }
        }
        static Hands of(Player player) {
            var held = player.getInventory();
            return new Hands(Held.of(held.getItemInMainHand()), Held.of(held.getItemInOffHand()));
        }
        boolean used(Player player) { return player.hasActiveItem() || !equals(of(player)); }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onHarvest(BlockDropItemEvent event) {
        if (!CROPS.contains(event.getBlockState().getType())) return;
        var plugin = ObtuseLoot.get(); var service = plugin.getEquipmentAbilities(); var player = event.getPlayer();
        var token = service.capture(player, obtuseloot.abilities.AbilityInput.event());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (event.isCancelled() || !player.isOnline()) return;
            service.dispatch(player, token, AbilityTrigger.ON_BLOCK_HARVEST, 1, AbilitySource.CROP_HARVEST.id(),
                    AbilityRuntimeContext.intentional(AbilitySource.CROP_HARVEST, player.getWorld().getName(), player.getWorld().getEnvironment().name()), event);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID playerId = event.getPlayer().getUniqueId();
        lastChunkKey.remove(playerId);
        lastPresenceChunk.remove(playerId);
        lastStructureSense.remove(playerId);
        coalescer.cancelByPrefix("sense:" + playerId + ":");
        coalescer.cancelByPrefix("presence:" + playerId + ":");
    }

    private boolean allowProbe(Player player, AbilityTrigger trigger, String source, double cost, boolean intentional) {
        var plugin = ObtuseLoot.get();
        if (plugin == null || plugin.getItemAbilityManager() == null) return true;
        plugin.getEquipmentAbilities().reconcile(player);
        if (plugin.getEquipmentAbilities().equipped(player.getUniqueId()).isEmpty()) return false;
        return plugin.getItemAbilityManager().triggerBudgetManager()
                .allowProbe(player.getUniqueId(), "equipment:" + player.getUniqueId(), trigger, source, cost, intentional);
    }
}
