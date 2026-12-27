package obtuseloot.equipment;

import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.*;
import obtuseloot.artifacts.*;
import obtuseloot.ecology.WorldPosition;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.EquipmentSlot;
import java.util.*;
import java.util.logging.Level;

/** Server-thread equipment reconciliation, dispatch and passive leases share the same catalog. */
public final class EquipmentAbilityService {
    public record Token(UUID player, Map<EquipmentSlot, EquippedArtifact> bindings, AbilityInput input, UUID world, long tick) { }
    private final ArtifactManager artifacts;
    private final ItemAbilityManager abilities;
    private final obtuseloot.reputation.ReputationManager reputations;
    private final obtuseloot.combat.CombatContextManager combat;
    private final obtuseloot.evolution.ArtifactUsageTracker usage;
    private final java.util.function.Function<org.bukkit.inventory.ItemStack, String> keyReader;
    private final java.util.function.Consumer<Artifact> flush;
    private final java.util.function.BiConsumer<UUID, Artifact> refreshText;
    private final java.util.logging.Logger logger;
    private final java.util.function.Supplier<Collection<? extends Player>> online;
    private final EquipmentBindings bindings = new EquipmentBindings();
    private final DormantCopyReports dormantCopies = new DormantCopyReports();
    private final EquipmentViews views = new EquipmentViews();
    private final PassiveEffectController passives;
    private record ActionKey(UUID player, long tick, AbilityTrigger trigger, String target) { }
    private final Map<ActionKey, Set<String>> secondaryActions = new HashMap<>();
    private record Carried(UUID player, EquippedArtifact binding) { }
    private final List<Carried> justEquipped = new ArrayList<>();
    private long ticks;
    /** The clock that item recovery is counted on; -1 while there is none. */
    private java.util.function.LongSupplier gameClock = () -> -1;
    void gameClock(java.util.function.LongSupplier clock) { gameClock = clock; }
    private final Set<UUID> initialized = new HashSet<>();
    private final Set<UUID> suspended = new HashSet<>();
    /** Players whose carried items are still being read ahead; see {@link #holdArrival}. */
    private final Map<UUID, Object> arriving = new HashMap<>();
    /**
     * Until {@link #endArrival} the player's equipment is not looked at, so that no item is read from storage on the
     * server thread while the store's loader thread is reading it anyway. Returns what ends this hold and no later one.
     */
    public Object holdArrival(UUID player) {
        Object hold = new Object();
        arriving.put(player, hold);
        return hold;
    }
    /** True when this hold was still in place. */
    public boolean endArrival(UUID player, Object hold) { return arriving.remove(player, hold); }
    public EquipmentAbilityService(ObtuseLoot plugin) {
        this(plugin.getArtifactManager(), plugin.getItemAbilityManager(), plugin.getReputationManager(),
                plugin.getCombatContextManager(), plugin.getArtifactUsageTracker(), plugin.getArtifactItemStorage()::readStorageKey,
                plugin.getEngineScheduler()::flushEvolution, plugin.getArtifactItemStorage()::refreshCarried,
                plugin.getLogger(), () -> plugin.getServer().getOnlinePlayers());
        gameClock(() -> plugin.getLocalEcosystem() == null ? -1 : plugin.getLocalEcosystem().pool().gameTick());
    }
    public EquipmentAbilityService(ArtifactManager artifacts, ItemAbilityManager abilities,
            obtuseloot.reputation.ReputationManager reputations, obtuseloot.combat.CombatContextManager combat,
            obtuseloot.evolution.ArtifactUsageTracker usage,
            java.util.function.Function<org.bukkit.inventory.ItemStack, String> keyReader,
            java.util.function.Consumer<Artifact> flush, java.util.function.BiConsumer<UUID, Artifact> refreshText,
            java.util.logging.Logger logger,
            java.util.function.Supplier<Collection<? extends Player>> online) {
        this.artifacts = artifacts; this.abilities = abilities; this.reputations = reputations;
        this.combat = combat; this.usage = usage; this.keyReader = keyReader; this.flush = flush;
        this.refreshText = refreshText;
        this.logger = logger; this.online = online;
        passives = new PassiveEffectController(e -> logger.log(Level.SEVERE, "Passive lifecycle failed; retaining ownership for retry", e));
    }
    public void tick() {
        ++ticks;
        secondaryActions.keySet().removeIf(key -> key.tick < ticks - 2);
        refreshEquippedText();
        if (ticks % 5 == 0) for (Player player : online.get()) {
            try { reconcile(player); }
            catch (RuntimeException exception) { logger.log(Level.SEVERE, "Equipment reconciliation failed for " + player.getUniqueId(), exception); }
        }
    }
    /**
     * An item can evolve while it is put away, so its text is checked once it is equipped again. That replaces the
     * stack in its slot and is therefore left to the tick; equipping is often noticed inside a click or an attack.
     */
    private void refreshEquippedText() {
        var checks = List.copyOf(justEquipped);
        justEquipped.clear();
        for (var carried : checks) {
            if (equipped(carried.player).values().stream().noneMatch(carried.binding::sameIdentity)) continue;
            try { refreshText.accept(carried.player, carried.binding.artifact()); }
            catch (RuntimeException exception) { logger.log(Level.WARNING, "Could not refresh carried artifact lore", exception); }
        }
    }
    public EquipmentViews views() { return views; }
    public Map<EquipmentSlot, EquippedArtifact> equipped(UUID player) { return bindings.get(player); }
    public Artifact mainHand(Player player) {
        reconcile(player);
        var binding = equipped(player.getUniqueId()).get(EquipmentSlot.HAND);
        return binding == null ? null : binding.artifact();
    }
    public static boolean permitted(Player player, AbilityRegistration registration) {
        return player.hasPermission("obtuseloot.abilities") && player.hasPermission(registration.permission());
    }
    public void reconcile(Player player) {
        UUID id = player.getUniqueId();
        if (!player.isOnline() || suspended.contains(id)) { release(id); return; }
        if (arriving.containsKey(id)) return;
        if (initialized.add(id)) for (var registration : abilities.registry().registrations())
            if (registration.passiveEffect() != null) registration.passiveEffect().cleanupPlayer(player);
        var manager = artifacts;
        var previous = equipped(id);
        var candidates = new EnumMap<EquipmentSlot, Artifact>(EquipmentSlot.class);
        // Every hit reconciles more than once, so each slot is read a single time.
        var worn = new EnumMap<EquipmentSlot, String>(EquipmentSlot.class);
        for (var slot : EquipmentBindings.SLOTS) {
            String key = keyReader.apply(player.getInventory().getItem(slot));
            if (ArtifactStorageKeys.isItem(key)) worn.put(slot, key);
        }
        manager.pinEquipment(id, new HashSet<>(worn.values()));
        for (var entry : worn.entrySet()) {
            var slot = entry.getKey();
            String itemKey = entry.getValue();
            try {
                Artifact artifact = artifacts.resolveByStorageKey(itemKey);
                if (artifact != null) candidates.put(slot, artifact);
            } catch (obtuseloot.persistence.PlayerStateLoadException unavailable) {
                // The shared load guard reports the failure and applies retry backoff.
            } catch (RuntimeException exception) {
                logger.log(Level.SEVERE, "Refusing equipped artifact in " + slot + " for " + id, exception);
            }
        }
        var current = bindings.reconcile(id, candidates);
        for (var old : previous.values()) {
            if (current.values().stream().anyMatch(old::sameIdentity)) continue;
            flush.accept(old.artifact());
            abilities.clearSubscriptions(id, old.key());
            if (old.artifact().isReplaced()) continue; // awakened or converged: still the same item, not put away
            usage.trackUnequipped(old.artifact());
            try { manager.saveItem(old.artifact()); }
            catch (RuntimeException exception) { logger.log(Level.SEVERE, "Unequipped artifact save failed; retaining dirty profile", exception); }
        }
        manager.pinEquipment(id, current.values().stream().map(EquippedArtifact::key).collect(java.util.stream.Collectors.toSet()));
        for (var binding : current.values()) {
            manager.attachEquippedItem(id, binding.artifact());
            if (previous.values().stream().noneMatch(binding::sameIdentity)) {
                usage.trackEquipped(binding.artifact());
                justEquipped.add(new Carried(id, binding));
            }
        }
        bindMainHand(player, current.get(EquipmentSlot.HAND));
        var requests = new ArrayList<PassiveEffectController.Request>();
        var names = new EnumMap<EquipmentSlot, List<String>>(EquipmentSlot.class);
        var status = new EnumMap<EquipmentSlot, EquipmentViews.Status>(EquipmentSlot.class);
        long now = gameClock.getAsLong();
        for (var slot : EquipmentBindings.SLOTS) {
            var binding = current.get(slot);
            if (binding == null) continue;
            var display = new ArrayList<String>();
            var charges = new ArrayList<String>();
            var held = definitions(id, binding.artifact());
            // An item changes what it can do as it evolves, and what it no longer has needs no charges. Nothing is asked of an item that holds none.
            binding.artifact().keepAbilityCharges(ability -> held.stream().anyMatch(definition -> definition.id().equals(ability)));
            for (var definition : held) {
                var registration = abilities.registry().registrationById(definition.id());
                if (registration == null || !registration.supports(definition)
                        || !registration.activationFor(definition).slots().contains(slot) || !permitted(player, registration)) continue;
                display.add(definition.name());
                if (registration.liveEffect() != null) try {
                    String own = registration.liveEffect().heldCharges(definition, binding.artifact(), player);
                    if (own != null) charges.add(own);
                } catch (RuntimeException exception) { logger.log(Level.SEVERE, "Could not read the charges of " + definition.id(), exception); }
                if (registration.passiveEffect() == null || player.isDead()) continue;
                try {
                    for (var contribution : registration.passiveEffect().contributions(player, binding.artifact(), definition))
                        requests.add(new PassiveEffectController.Request(binding.key(), definition.id(), contribution));
                } catch (RuntimeException exception) { logger.log(Level.SEVERE, "Passive evaluation failed for " + definition.id(), exception); }
            }
            names.put(slot, List.copyOf(display));
            long recovery = now < 0 ? 0 : Math.max(0, binding.artifact().abilitiesReadyAt() - now);
            status.put(slot, new EquipmentViews.Status(recovery, List.copyOf(charges)));
        }
        passives.reconcile(id, requests);
        views.publish(id, current, names, passives.activeAbilities(id), status);
        candidates.forEach((slot, artifact) -> {
            if (!current.containsKey(slot) && artifact.getArtifactSeed() != 0) reportDormantCopy(player, slot, artifact);
        });
    }
    /** Tells the holder their copy is dormant and logs who has both copies; nothing is altered or removed. */
    private void reportDormantCopy(Player player, EquipmentSlot slot, Artifact artifact) {
        String key = artifact.getArtifactStorageKey();
        UUID claimant = bindings.claimant(key);
        boolean ownCopy = player.getUniqueId().equals(claimant);
        Player active = ownCopy ? player : online.get().stream().filter(p -> p.getUniqueId().equals(claimant)).findFirst().orElse(null);
        // A handed-over item keeps its old claim for a few ticks; two copies exist only if the claimant still has one on.
        if (active == null || !ownCopy && EquipmentBindings.SLOTS.stream()
                .noneMatch(worn -> key.equals(keyReader.apply(active.getInventory().getItem(worn))))) return;
        if (!dormantCopies.observe(player.getUniqueId(), key, ticks)) return;
        player.sendMessage(dormantMessage(ArtifactPresentation.name(artifact)));
        logger.warning("Duplicated artifact '" + artifact.getDisplayName() + "' (" + key + "): "
                + (ownCopy ? player.getName() + " has two copies equipped" : active.getName() + " is using one copy and "
                + player.getName() + " has another equipped") + "; the copy in " + player.getName() + "'s " + slot + " slot is dormant.");
    }
    public static String dormantMessage(String name) {
        return name + "§r§7 is dormant: another copy of the same artifact is already in use. It works again once that copy is put away.";
    }
    /** True when the main-hand item is a copy whose identity is active on another player or in another slot. */
    public boolean holdsDormantCopy(Player player) {
        reconcile(player);
        String key = keyReader.apply(player.getInventory().getItem(EquipmentSlot.HAND));
        return ArtifactStorageKeys.isItem(key) && !equipped(player.getUniqueId()).containsKey(EquipmentSlot.HAND)
                && bindings.claimant(key) != null;
    }
    private List<AbilityDefinition> definitions(UUID player, Artifact artifact) {
        return abilities.equippedDefinitions(player, artifact);
    }
    private void bindMainHand(Player player, EquippedArtifact binding) {
        UUID id = player.getUniqueId(); var manager = artifacts;
        Artifact current = manager.getLoadedArtifacts().get(id);
        Artifact next = binding == null ? null : binding.artifact();
        if (current == next && (next == null || reputations.getLoadedReputations().get(id) == next.getItemReputation())) return;
        if (current != null) { flush.accept(current); manager.unload(id); }
        reputations.unbindItem(id);
        combat.remove(id);
        if (next != null) { manager.activateItem(id, next); reputations.bindItem(id, next); }
    }
    /** Whether anything the player has on answers this input, as of the last look at their equipment. Cheap enough for every hit. */
    public boolean listens(Player player, AbilityTrigger trigger) {
        var worn = equipped(player.getUniqueId());
        if (worn == null || worn.isEmpty() || !abilities.registry().hasLiveEffect(trigger)) return false;
        for (var binding : worn.values())
            for (var definition : definitions(player.getUniqueId(), binding.artifact())) if (definition.trigger() == trigger || watches(definition, trigger)) return true;
        return false;
    }
    /**
     * The item a shot is made of, if its shooter had it on when it was loosed: a thrown trident. It has left the hand
     * by the time it reaches its highest point, lands or strikes, and it is still the thing that does so, so it
     * answers from where it flies. Null for an arrow, whose bow stays behind.
     */
    public EquippedArtifact flown(Token loosed, org.bukkit.entity.Entity shot) {
        if (loosed == null || !(shot instanceof org.bukkit.entity.AbstractArrow thrown)) return null;
        String key = keyReader.apply(thrown.getItemStack());
        if (!ArtifactStorageKeys.isItem(key)) return null;
        for (var binding : loosed.bindings().values()) if (key.equals(binding.key())) return binding;
        return null;
    }
    /** Whether the item a shot is made of answers this input. */
    public boolean listens(EquippedArtifact flown, UUID player, AbilityTrigger trigger) {
        if (flown == null || !abilities.registry().hasLiveEffect(trigger)) return false;
        for (var definition : definitions(player, flown.artifact())) if (definition.trigger() == trigger || watches(definition, trigger)) return true;
        return false;
    }
    /** An ability may care about an occasion it does not answer: a charge that returns when its holder slays something, for one. */
    private boolean watches(AbilityDefinition definition, AbilityTrigger trigger) {
        var registration = abilities.registry().registrationById(definition.id());
        return registration != null && registration.liveEffect() != null && registration.liveEffect().watches(definition, trigger);
    }
    public Token capture(Player player, AbilityInput input) {
        reconcile(player);
        return new Token(player.getUniqueId(), equipped(player.getUniqueId()), input, player.getWorld().getUID(), ticks);
    }
    public AbilityDispatchResult dispatch(Player player, Token token, AbilityTrigger trigger, double value,
                                          String source, AbilityRuntimeContext runtime, Event event) {
        return dispatch(player, token, trigger, value, source, runtime, event, null);
    }
    /**
     * {@code amending} picks the abilities for one of the two moments of an event that can still be refused: true for
     * those that {@linkplain obtuseloot.abilities.LiveAbilityEffect#amends change the event}, while it can be changed;
     * false for all others, once it is settled. Null is every ability at once, for an event nobody can refuse any more.
     */
    public AbilityDispatchResult dispatch(Player player, Token token, AbilityTrigger trigger, double value,
                                          String source, AbilityRuntimeContext runtime, Event event, Boolean amending) {
        return dispatch(player, token, trigger, value, source, runtime, event, amending, null);
    }
    /** {@code flown}: the item the event's shot is made of (see {@link #flown}); it answers though it is in no hand. */
    public AbilityDispatchResult dispatch(Player player, Token token, AbilityTrigger trigger, double value,
                                          String source, AbilityRuntimeContext runtime, Event event, Boolean amending, EquippedArtifact flown) {
        if (event instanceof org.bukkit.event.Cancellable cancellable && cancellable.isCancelled()) return empty();
        if (event instanceof org.bukkit.event.player.PlayerInteractEvent interaction
                && (interaction.useInteractedBlock() == Event.Result.DENY || interaction.useItemInHand() == Event.Result.DENY)) return empty();
        if (!player.isOnline() || player.isDead() || !player.getUniqueId().equals(token.player) || !player.getWorld().getUID().equals(token.world)) return empty();
        reconcile(player);
        Set<String> handled = token.input.kind() == AbilityInput.Kind.SECONDARY_CLICK
                ? secondaryActions.computeIfAbsent(new ActionKey(token.player, token.tick, trigger, target(event, token)), ignored -> new HashSet<>())
                : Set.of();
        var results = new ArrayList<AbilityExecutionResult>();
        var claimedAbilities = new HashSet<String>();
        AbilityEventContext first = null;
        for (var slot : EquipmentBindings.SLOTS) {
            var held = equipped(token.player).get(slot);
            boolean away = flown != null && flown == token.bindings.get(slot) && (held == null || !held.sameIdentity(flown));
            var binding = away ? flown : held;
            if (binding == null || !binding.sameIdentity(token.bindings.get(slot))) continue;
            var allowed = new HashSet<String>();
            for (var definition : definitions(token.player, binding.artifact())) {
                // What an ability only watches, it is told once, when the event is settled.
                if (!Boolean.TRUE.equals(amending) && watches(definition, trigger)) {
                    var registration = abilities.registry().registrationById(definition.id());
                    if (registration.supports(definition) && registration.activationFor(definition).slots().contains(slot) && permitted(player, registration)) {
                        var watching = new AbilityEventContext(trigger, binding.artifact(), binding.artifact().getItemReputation(), value, source, runtime, event, true);
                        try { registration.liveEffect().watched(definition, watching, player); artifacts.markDirty(binding.artifact()); }
                        catch (RuntimeException exception) { logger.log(Level.SEVERE, "Could not tell " + definition.id() + " of " + trigger, exception); }
                    }
                }
            }
            for (var definition : definitions(token.player, binding.artifact())) {
                var registration = abilities.registry().registrationById(definition.id());
                if (definition.trigger() != trigger || registration == null || registration.liveEffect() == null
                        || !registration.supports(definition) || !registration.activationFor(definition).accepts(slot, token.input)
                        || !permitted(player, registration)) continue;
                if (amending != null && registration.liveEffect().amends() != amending) continue;
                if (!handled.contains(definition.id()) && !claimedAbilities.contains(definition.id())) allowed.add(definition.id());
            }
            if (allowed.isEmpty()) continue;
            var artifact = binding.artifact();
            var context = new AbilityEventContext(trigger, artifact, artifact.getItemReputation(), value, source, runtime, event, true)
                    .withActivation(new AbilityActivation(slot, token.input, allowed));
            if (context.position() == null) context = context.withPosition(WorldPosition.from(player.getLocation()));
            if (first == null) first = context;
            usage.trackUse(artifact);
            var dispatched = abilities.resolveDispatch(context);
            results.addAll(dispatched.executions());
            // Refused here, for example while this item recovers, it is still free for the next item that has it.
            for (var result : dispatched.executions()) if (result.status() != AbilityExecutionStatus.SUPPRESSED) claimedAbilities.add(result.abilityId());
            if (token.input.kind() == AbilityInput.Kind.SECONDARY_CLICK) for (var result : dispatched.executions()) {
                if (result.status() == AbilityExecutionStatus.SUCCESS || result.status() == AbilityExecutionStatus.NO_OP) handled.add(result.abilityId());
            }
            artifacts.markDirty(artifact);
            // It is in no hand: what was looked up for it is let go again, as when it was put away.
            if (away) abilities.clearSubscriptions(token.player, binding.key());
        }
        return new AbilityDispatchResult(first, List.copyOf(results));
    }
    /** Tells the player how long to wait when their click did nothing but meet an item that is still recovering. */
    public void explainRecovery(Player player, List<AbilityDispatchResult> click) {
        var results = click.stream().flatMap(part -> part.executions().stream()).toList();
        if (results.stream().anyMatch(result -> result.status() != AbilityExecutionStatus.SUPPRESSED)) return;
        for (var part : click) for (var result : part.executions()) {
            if (!"ability-recovering".equals(result.suppressionReason())) continue;
            var item = part.context().artifact();
            obtuseloot.integrations.StateLine.send(player, recoveringMessage(ArtifactPresentation.name(item),
                    item.abilitiesReadyAt() - part.context().gameTick()));
            return;
        }
    }
    /**
     * Tells the player that whoever guards the thing they clicked did not let their item act, when the click did
     * nothing else. A refusal costs nothing, so without a word the item would seem to have done nothing for no reason.
     * Returns whether it told them.
     */
    public boolean explainRefusal(Player player, List<AbilityDispatchResult> click) {
        var results = click.stream().flatMap(part -> part.executions().stream()).toList();
        if (results.stream().anyMatch(result -> result.status() == AbilityExecutionStatus.SUCCESS)) return false;
        for (var part : click) for (var result : part.executions()) {
            if (!obtuseloot.protection.Ask.REASON.equals(result.suppressionReason())) continue;
            obtuseloot.integrations.StateLine.send(player, refusedMessage(ArtifactPresentation.name(part.context().artifact())));
            return true;
        }
        return false;
    }
    static String refusedMessage(String name) { return name + "§r§7 may not do that here"; }
    static String recoveringMessage(String name, long ticks) {
        return name + "§r§7 is ready again in " + Math.max(1L, Math.ceilDiv(ticks, 20L)) + " s";
    }
    public boolean isCurrentActivation(Player player, Token token, AbilityDefinition definition, AbilityEventContext context) {
        if (!player.isOnline() || player.isDead() || context.activation() == null
                || !player.getUniqueId().equals(token.player()) || !player.getWorld().getUID().equals(token.world())) return false;
        reconcile(player);
        var binding = equipped(token.player()).get(context.activation().slot());
        var registration = abilities.registry().registrationById(definition.id());
        return binding != null && binding.artifact() == context.artifact() && binding.sameIdentity(token.bindings().get(binding.slot()))
                && registration != null && registration.supports(definition) && permitted(player, registration)
                && context.activation().allows(registration, definition) && definitions(token.player(), binding.artifact()).contains(definition);
    }
    private String target(Event event, Token token) {
        if (event instanceof org.bukkit.event.player.PlayerInteractEntityEvent interaction)
            return "entity:" + interaction.getRightClicked().getUniqueId();
        if (event instanceof org.bukkit.event.player.PlayerInteractEvent interaction && interaction.getClickedBlock() != null) {
            var block = interaction.getClickedBlock();
            return "block:" + token.world + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":" + token.input.action();
        }
        var position = WorldPosition.fromEvent(event);
        return token.world + ":" + token.input.action() + ":" + (position == null ? "input" : position.x() + ":" + position.z());
    }
    private static AbilityDispatchResult empty() { return new AbilityDispatchResult(null, List.of()); }
    public void suspend(Player player) { suspended.add(player.getUniqueId()); release(player.getUniqueId()); }
    public void resume(Player player) { suspended.remove(player.getUniqueId()); reconcile(player); }
    public void release(UUID player) {
        for (var binding : equipped(player).values()) {
            flush.accept(binding.artifact());
            // The item may have awakened since the last check; then its new identity is the one put away.
            Artifact item = binding.artifact().isReplaced() ? artifacts.resolveByStorageKey(binding.key()) : binding.artifact();
            try { artifacts.saveItem(item); }
            catch (RuntimeException exception) { logger.log(Level.SEVERE, "Equipment release save failed; retaining dirty profile", exception); }
            usage.trackUnequipped(item);
        }
        bindings.clear(player); passives.clear(player); views.remove(player);
        secondaryActions.keySet().removeIf(key -> key.player.equals(player));
        artifacts.pinEquipment(player, Set.of());
        abilities.clearSubscriptions(player);
    }
    public void forget(Player player) {
        release(player.getUniqueId()); suspended.remove(player.getUniqueId()); initialized.remove(player.getUniqueId());
        arriving.remove(player.getUniqueId());
        for (var registration : abilities.registry().registrations())
            if (registration.liveEffect() != null) registration.liveEffect().forget(player.getUniqueId());
    }
    public void shutdown() {
        for (Player player : online.get()) forget(player);
        passives.clearAll(); views.clear();
    }
}
