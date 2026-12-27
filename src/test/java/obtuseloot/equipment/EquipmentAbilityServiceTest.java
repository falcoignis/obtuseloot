package obtuseloot.equipment;

import obtuseloot.abilities.*;
import obtuseloot.artifacts.*;
import obtuseloot.combat.CombatContextManager;
import obtuseloot.evolution.*;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.*;
import org.junit.jupiter.api.*;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentAbilityServiceTest {
    private final UUID owner = UUID.randomUUID();
    private final Map<EquipmentSlot, ItemStack> inventory = new EnumMap<>(EquipmentSlot.class);
    private final Set<String> denied = new HashSet<>();
    private final Map<String, List<AbilityDefinition>> profiles = new HashMap<>();
    private final Set<String> applied = new HashSet<>();
    private final List<AbilityEventContext> executions = new ArrayList<>();
    private final AtomicInteger builds = new AtomicInteger();
    private final NonCombatEvolutionQueue queue = new NonCombatEvolutionQueue();
    private EquipmentAbilityService service;
    private final Store store = new Store();
    private ArtifactManager artifacts;
    private ItemAbilityManager abilities;
    private Player player;
    private World world;
    private AbilityTemplate inspect;
    private AbilityTemplate passive;
    private AbilityTemplate forecast;
    private boolean online = true;
    private boolean dead;
    private boolean grounded = true;
    private double altitude = 64;
    private org.bukkit.util.Vector velocity = new org.bukkit.util.Vector(.1, -.1, .2);
    private final Set<String> movementFlags = new HashSet<>();
    private obtuseloot.config.RuntimeSettings.Snapshot previousSettings;
    private final List<Runnable> movementTasks = new ArrayList<>();
    private final List<org.bukkit.event.Event> movementEvents = new ArrayList<>();
    private final List<AbilityOutcomeObservation> movementOutcomes = new ArrayList<>();
    private obtuseloot.movement.AirJumpService jumps;
    private java.util.function.Consumer<org.bukkit.event.Event> veto = e -> { };
    private final List<Player> onlinePlayers = new ArrayList<>();
    private final List<String> messages = new ArrayList<>(), warnings = new ArrayList<>(), actionBar = new ArrayList<>();
    private final List<Artifact> refreshed = new ArrayList<>();
    private final Set<Artifact> recovering = new HashSet<>(), guarded = new HashSet<>();
    /** Whether the stand-in ability changes the event that sets it off. */
    private boolean changesEvent;
    private final ArtifactUsageTracker usage = new ArtifactUsageTracker();


    @BeforeEach void setup() {
        previousSettings = obtuseloot.config.RuntimeSettings.get();
        var settings = new org.bukkit.configuration.file.YamlConfiguration(); settings.set("abilities.double-jump.enabled", true);
        obtuseloot.config.RuntimeSettings.load(settings);
        var catalog = new AbilityRegistry();
        inspect = catalog.templateById("precision.material_insight"); passive = catalog.templateById("mobility.fleetfoot");
        forecast = catalog.templateById("survival.weather_omen");
        LiveAbilityEffect report = new LiveAbilityEffect() {
          @Override public boolean amends() { return changesEvent; }
          @Override public AbilityExecutionResult execute(AbilityDefinition d, AbilityEventContext c, int stage) {
            if (recovering.contains(c.artifact())) return new AbilityExecutionResult(d.id(), d.mechanic(), c.trigger(),
                    c.artifact().getArtifactStorageKey(), c.artifact().getOwnerId(), AbilityExecutionStatus.SUPPRESSED,
                    AbilityOutcomeType.INFORMATION, false, "ability-recovering", null);
            if (guarded.contains(c.artifact())) return new AbilityExecutionResult(d.id(), d.mechanic(), c.trigger(),
                    c.artifact().getArtifactStorageKey(), c.artifact().getOwnerId(), AbilityExecutionStatus.SUPPRESSED,
                    AbilityOutcomeType.INFORMATION, false, obtuseloot.protection.Ask.REASON, null);
            executions.add(c);
            return AbilityExecutionResult.observed(d, c, AbilityOutcomeType.INFORMATION, 1, null, "observed")
                    .withObservationKey("action-" + executions.size());
          }
        };
        var registry = new AbilityRegistry(List.of(catalog.registrationById("mobility.double_jump"), new AbilityRegistration(inspect, report),
                new AbilityRegistration(forecast, report), new AbilityRegistration(passive, null).withPassiveEffect(AbilityActivationPolicy.EQUIPMENT, (p, a, d) ->
                new PassiveAbilityEffect.Contribution("test-speed-" + a.getArtifactStorageKey(), .05, "v1", () -> {
                    assertTrue(applied.add(a.getArtifactStorageKey())); return () -> applied.remove(a.getArtifactStorageKey());
                }))));
        artifacts = new ArtifactManager(store);
        abilities = new ItemAbilityManager((a, r) -> { builds.incrementAndGet(); return new AbilityProfile("test", profiles.getOrDefault(a.getArtifactStorageKey(), List.of())); }, registry, usage);
        abilities.setOutcomeObserver(o -> { movementOutcomes.add(o); queue.observe(o); });
        world = api(World.class, (name, args) -> switch (name) { case "isChunkLoaded" -> false;
            case "getUID" -> new UUID(0, 5); default -> unexpected(name); });
        PlayerInventory inv = api(PlayerInventory.class, (name, args) -> switch (name) { case "getItem" -> inventory.get(args[0]); case "getChestplate" -> inventory.get(EquipmentSlot.CHEST); default -> unexpected(name); });
        player = api(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> owner; case "getInventory" -> inv; case "getWorld" -> world;
            case "getLocation" -> new Location(world, 1, altitude, 1); case "isOnline" -> online; case "isDead" -> dead;
            case "isOnGround" -> grounded; case "getGameMode" -> org.bukkit.GameMode.SURVIVAL;
            case "getAllowFlight", "isFlying", "isGliding", "isInsideVehicle", "isSwimming", "isInWater", "isInLava", "isClimbing", "isRiptiding", "isSleeping" -> movementFlags.contains(name);
            case "getActivePotionEffects" -> List.of();
            case "hasGravity" -> !movementFlags.contains("noGravity");
            case "getVelocity" -> velocity.clone(); case "setVelocity" -> { velocity = ((org.bukkit.util.Vector) args[0]).clone(); yield null; }
            case "hasPermission" -> !denied.contains(args[0]); case "isOp" -> true;
            case "getName" -> "First"; case "sendMessage" -> { messages.add("First: " + args[0]); yield null; }
            case "sendActionBar" -> { actionBar.add((String) args[0]); yield null; }
            default -> unexpected(name);
        });
        onlinePlayers.add(player);
        var log = Logger.getAnonymousLogger(); log.setUseParentHandlers(false);
        log.addHandler(new java.util.logging.Handler() {
            @Override public void publish(java.util.logging.LogRecord entry) { warnings.add(entry.getLevel() + " " + entry.getMessage()); }
            @Override public void flush() { }
            @Override public void close() { }
        });
        service = new EquipmentAbilityService(artifacts, abilities, new ReputationManager(store), new CombatContextManager(),
                usage, item -> item == null ? null : ((Stack) item).key,
                a -> queue.flush(a, update -> { }, (id, e) -> fail(e)), (holder, item) -> refreshed.add(item), log, () -> onlinePlayers);
    }
    @AfterEach void close() throws Exception {
        service.shutdown();
        var field = obtuseloot.config.RuntimeSettings.class.getDeclaredField("current"); field.setAccessible(true); field.set(null, previousSettings);
    }
    private void movement() {
        jumps = new obtuseloot.movement.AirJumpService(service, abilities, movementTasks::add,
                e -> { movementEvents.add(e); veto.accept(e); }, () -> List.of(player));
        jumps.tick();
    }
    private void press() { jumps.input(player, false); jumps.input(player, true); }
    private void runMovementTasks() { var tasks = List.copyOf(movementTasks); movementTasks.clear(); tasks.forEach(Runnable::run); }
    @Test void doubleJumpMeasuresNativeMotionOnceAndDoesNotStackAcrossGear() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        var first = equip(EquipmentSlot.FEET, "diamond_boots", template);
        equip(EquipmentSlot.HEAD, "diamond_helmet", template); movement();
        jumps.input(player, true); runMovementTasks(); assertTrue(movementEvents.isEmpty(), "Ordinary ground jump stays vanilla");
        grounded = false; press(); runMovementTasks();
        assertEquals(1, movementEvents.size()); assertEquals(.42, velocity.getY(), 1e-9);
        assertEquals(.1, velocity.getX(), 1e-9); assertEquals(.2, velocity.getZ(), 1e-9);
        assertEquals(0, queue.pendingCount(), "An impulse write alone earns no outcome");
        assertTrue(movementOutcomes.isEmpty(), "Pending motion must not enter outcome history");
        jumps.velocity(player, velocity, false); altitude += .2;
        for (int i = 0; i < 6; i++) jumps.tick();
        assertEquals(1, queue.pendingCount());
        press(); runMovementTasks(); assertEquals(1, movementEvents.size());
        inventory.remove(EquipmentSlot.HEAD); inventory.remove(EquipmentSlot.FEET);
        equip(EquipmentSlot.LEGS, "diamond_leggings", template); press(); runMovementTasks();
        assertEquals(1, movementEvents.size(), "A new item cannot reset the player's charge");
    }
    @Test void doubleJumpSharesTheItemsRecoveryOnTheEcologyClock() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        var item = equip(EquipmentSlot.FEET, "diamond_boots", template); item.setAbilityReadyAt("precision.material_insight", 50);
        var clock = new java.util.concurrent.atomic.AtomicLong(49);
        jumps = new obtuseloot.movement.AirJumpService(service, abilities, movementTasks::add,
                e -> { movementEvents.add(e); veto.accept(e); }, () -> List.of(player), clock::get);
        jumps.tick(); grounded = false;
        press(); runMovementTasks(); assertTrue(movementEvents.isEmpty(), "Another ability's recovery blocks the jump");
        assertEquals(-.1, velocity.getY(), 1e-9); assertEquals(0, item.abilityReadyAt("mobility.double_jump"));
        clock.set(50); press(); runMovementTasks(); assertEquals(.42, velocity.getY(), 1e-9, "The unspent charge works once recovered");
        long recovery = ((obtuseloot.events.ArtifactAirJumpEvent) movementEvents.getFirst()).getRecoveryTicks();
        assertEquals(50 + recovery, item.abilityReadyAt("mobility.double_jump")); assertEquals(50 + recovery, item.abilitiesReadyAt());
    }
    @Test void doubleJumpHonorsVetoPermissionAndDeferredSwapWithoutSpendingACharge() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        equip(EquipmentSlot.FEET, "diamond_boots", template); movement(); grounded = false;
        press(); inventory.remove(EquipmentSlot.FEET); runMovementTasks(); assertTrue(movementEvents.isEmpty());
        equip(EquipmentSlot.FEET, "diamond_boots", template); denied.add("obtuseloot.ability.mobility.double_jump");
        press(); runMovementTasks(); assertTrue(movementEvents.isEmpty());
        denied.clear(); veto = e -> ((obtuseloot.events.ArtifactAirJumpEvent)e).setCancelled(true);
        press(); runMovementTasks(); assertEquals(-.1, velocity.getY(), 1e-9); assertEquals(0, queue.pendingCount());
        veto = e -> { }; press(); runMovementTasks(); assertEquals(.42, velocity.getY(), 1e-9);
    }
    @Test void doubleJumpRejectsForeignFlightAndVelocityCancellationEarnsNoSuccess() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        equip(EquipmentSlot.FEET, "diamond_boots", template); movement();
        movementFlags.add("getAllowFlight"); jumps.tick(); grounded = false; press(); runMovementTasks(); assertTrue(movementEvents.isEmpty());
        movementFlags.clear(); jumps.tick(); press(); runMovementTasks(); assertTrue(movementEvents.isEmpty(), "Losing flight midair needs a new landing");
        grounded = true; jumps.tick(); grounded = false; press(); runMovementTasks();
        jumps.velocity(player, velocity, true); altitude += .2; jumps.tick(); jumps.tick();
        assertEquals(1, queue.pendingCount(), "A measured failure may feed the existing outcome path");
        assertFalse(firstOutcomePositive());
    }
    private boolean firstOutcomePositive() { return movementOutcomes.stream().anyMatch(o -> o.liveMeasured() && o.result().observedAmount() > 0); }


    @Test void publishedRecoveryIsCountedOnTheClockItemsRecoverBy() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); item.setAbilityReadyAt(inspect.id(), 141);
        var clock = new java.util.concurrent.atomic.AtomicLong(100);
        service.gameClock(clock::get); service.reconcile(player);
        assertEquals("false", service.views().value(owner, "mainhand_ready"));
        assertEquals("3", service.views().value(owner, "mainhand_recovery"));
        clock.set(141); service.reconcile(player);
        assertEquals("true", service.views().value(owner, "mainhand_ready"));
        assertEquals("0", service.views().value(owner, "mainhand_recovery"));
    }

    @Test void allSlotsHaveIndependentPassivesAndIdleReconciliationDoesNotReroll() {
        for (var slot : EquipmentBindings.SLOTS) equip(slot, slot == EquipmentSlot.CHEST ? "elytra" : "diamond_sword", passive);
        service.reconcile(player);
        assertEquals(6, service.equipped(owner).size()); assertEquals(6, applied.size()); assertEquals(6, builds.get());
        for (int i = 0; i < 30; i++) service.reconcile(player);
        assertEquals(6, builds.get()); assertEquals(0, queue.pendingCount());
        assertEquals("6", service.views().value(owner, "equipped_count"));
        inventory.remove(EquipmentSlot.CHEST); service.reconcile(player);
        assertEquals(5, applied.size()); assertEquals("false", service.views().value(owner, "chest_present"));
    }
    @Test void offhandSecondaryClickUsesItsOwnProfileAndBothHandsDoNotDuplicateOneAbility() {
        var off = equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        var input = AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK);
        dispatch(service.capture(player, input));
        assertEquals(1, executions.size()); assertSame(off, executions.getFirst().artifact());
        assertEquals(EquipmentSlot.OFF_HAND, executions.getFirst().activation().slot());
        var main = equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        service.tick(); // a new physical action in the next game tick
        dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        dispatch(service.capture(player, input));
        assertEquals(2, executions.size()); assertSame(main, executions.getLast().artifact());
        assertEquals(2, queue.pendingCount(), "Same holder retains two distinct item windows");
    }
    @Test void puttingAnItemAwayEndsItsNicheOccupancyAndEquippingItAgainRestoresIt() {
        var niches = usage.nichePopulationTracker();
        java.util.function.IntSupplier members = () -> niches.rollups().values().stream()
                .mapToInt(obtuseloot.evolution.NicheUtilityRollup::activeArtifacts).max().orElse(0);
        equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        assertEquals(1, executions.size());
        niches.evaluateBifurcations(1);
        var stack = inventory.remove(EquipmentSlot.HAND); service.reconcile(player);
        inventory.put(EquipmentSlot.HAND, stack); service.reconcile(player);
        niches.evaluateBifurcations(2);
        assertEquals(1, members.getAsInt(), "An idle item stays while it is equipped, and a brief swap changes nothing");
        inventory.remove(EquipmentSlot.HAND); service.reconcile(player);
        niches.evaluateBifurcations(3);
        assertEquals(0, members.getAsInt());
        inventory.put(EquipmentSlot.HAND, stack); service.reconcile(player);
        assertEquals(1, members.getAsInt());
        online = false; service.forget(player);
        niches.evaluateBifurcations(4);
        assertEquals(0, members.getAsInt(), "Leaving the server also takes the item out of play");
    }
    @Test void cancelledMainHandDoesNotConsumeTheOffhandActionOrChangeTheOriginalEvent() {
        equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        var off = equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        class Denied extends org.bukkit.event.Event implements org.bukkit.event.Cancellable {
            boolean cancelled = true;
            public org.bukkit.event.HandlerList getHandlers() { return new org.bukkit.event.HandlerList(); }
            public boolean isCancelled() { return cancelled; }
            public void setCancelled(boolean value) { cancelled = value; }
        }
        var deniedEvent = new Denied();
        var mainToken = service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK));
        service.dispatch(player, mainToken, inspect.trigger(), 1, "test", AbilityRuntimeContext.intentional(AbilitySource.OTHER), deniedEvent);
        assertTrue(executions.isEmpty()); assertTrue(deniedEvent.isCancelled());
        dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK)));
        assertEquals(1, executions.size()); assertSame(off, executions.getFirst().artifact());
        assertTrue(deniedEvent.isCancelled(), "Never undo another plugin's protection/XP decision");
    }

    @Test void disablingDispatchIndexDoesNotReselectOrInvalidateAnEquippedAbility() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        abilities.setTriggerSubscriptionIndexingEnabled(false);
        var token = service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK));
        int initialBuilds = builds.get();
        profiles.put(item.getArtifactStorageKey(), List.of(definition(passive)));
        dispatch(token);
        assertEquals(1, executions.size(), "Unindexed dispatch must execute the selected equipped profile, not select a different one");
        assertEquals(initialBuilds, builds.get(), "Dispatch mode must not cause an extra selection roll");
    }

    @Test void deferredActionRejectsReplacementSwapAndReseeding() {
        var original = equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        var input = AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK);
        var token = service.capture(player, input);
        equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect); dispatch(token); assertTrue(executions.isEmpty());
        inventory.put(EquipmentSlot.OFF_HAND, new Stack(original.getArtifactStorageKey()));
        token = service.capture(player, input); original.setArtifactSeed(-17); dispatch(token); assertTrue(executions.isEmpty());
        token = service.capture(player, input);
        inventory.put(EquipmentSlot.HAND, inventory.remove(EquipmentSlot.OFF_HAND));
        dispatch(token); assertTrue(executions.isEmpty());
    }
    @Test void effectivePermissionDenialsReleasePassivesAndBlockActionsEvenForOp() {
        equip(EquipmentSlot.CHEST, "elytra", passive); equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        service.reconcile(player); assertEquals(1, applied.size());
        denied.add("obtuseloot.ability.mobility.fleetfoot"); service.reconcile(player); assertTrue(applied.isEmpty());
        denied.clear(); service.reconcile(player); assertEquals(1, applied.size());
        denied.add("obtuseloot.abilities");
        dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK)));
        assertTrue(applied.isEmpty()); assertTrue(executions.isEmpty()); assertEquals(0, queue.pendingCount());
    }
    @Test void duplicateIdentityIsOnlyOnePassiveAndDeathDisconnectReleaseAll() {
        var a = equip(EquipmentSlot.CHEST, "elytra", passive);
        inventory.put(EquipmentSlot.OFF_HAND, new Stack(a.getArtifactStorageKey())); service.reconcile(player);
        assertEquals(1, applied.size()); assertEquals(1, service.equipped(owner).size());
        dead = true; service.suspend(player); assertTrue(applied.isEmpty());
        service.reconcile(player); assertTrue(applied.isEmpty());
        dead = false; service.resume(player); assertEquals(1, applied.size());
        online = false; service.forget(player); assertTrue(applied.isEmpty());
        assertEquals("0", service.views().value(owner, "equipped_count"));
    }
    @Test void anUnreadableTrackedSlotNeverCreatesFallbackOrDisablesHealthyGear() {
        equip(EquipmentSlot.CHEST, "elytra", passive);
        inventory.put(EquipmentSlot.HAND, new Stack(ArtifactStorageKeys.create()));
        service.reconcile(player); assertEquals(1, applied.size()); assertEquals(1, service.equipped(owner).size());
        assertNull(artifacts.getLoadedArtifacts().get(owner));
    }
    @Test void doubleJumpRejectsSwimmingClimbingVehiclesAndOtherMovementOwners() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        equip(EquipmentSlot.FEET, "diamond_boots", template); movement();
        for (String flag : List.of("isFlying", "isGliding", "isInsideVehicle", "isSwimming", "isInWater", "isInLava", "isClimbing", "isRiptiding", "isSleeping", "noGravity")) {
            grounded = true; movementFlags.clear(); jumps.tick();
            movementFlags.add(flag); jumps.tick(); grounded = false; press(); runMovementTasks();
            assertTrue(movementEvents.isEmpty(), flag); assertEquals(-.1, velocity.getY(), 1e-9, flag);
        }
    }
    @Test void doubleJumpVetoCallbackCannotTransferCreditOrOverwriteForeignLaunch() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        var artifact = equip(EquipmentSlot.FEET, "diamond_boots", template); movement(); grounded = false;
        press(); artifact.setArtifactSeed(artifact.getArtifactSeed() - 1); runMovementTasks(); assertTrue(movementEvents.isEmpty());
        veto = e -> velocity = new org.bukkit.util.Vector(0, 1, 0);
        press(); runMovementTasks(); assertEquals(1, velocity.getY(), 1e-9); assertEquals(0, queue.pendingCount());
        jumps.invalidate(player); press(); runMovementTasks(); assertEquals(1, movementEvents.size());
    }
    @Test void inheritedPerformanceChangesTheImpulseAndSharedCooldownAndRecordsItsActualCost() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        var item = equip(EquipmentSlot.FEET, "diamond_boots", template); kinetic(item, 1);
        movement(); grounded = false; press(); runMovementTasks();
        assertEquals(.525, velocity.getY(), 1e-12);
        assertEquals(90, ((obtuseloot.events.ArtifactAirJumpEvent) movementEvents.getFirst()).getRecoveryTicks());
        jumps.velocity(player, velocity, false); altitude += .7;
        for (int i = 0; i < 6; i++) jumps.tick();
        assertEquals(1, movementOutcomes.size());
        var result = movementOutcomes.getFirst().result();
        assertEquals(.7, result.observedAmount(), 1e-10); assertEquals(90, result.performance().recoveryTicks());
        assertTrue(movementOutcomes.getFirst().utilityDelta() > 0);
        // Landing, switching to a cheaper genome/copy and changing config cannot erase an already spent cooldown.
        grounded = true; jumps.tick(); kinetic(item, 0);
        grounded = false; velocity.setY(-.1); press(); runMovementTasks(); assertEquals(1, movementEvents.size());
        for (int i = 0; i < 83; i++) jumps.tick(); // tick 91: original deadline, not the cheaper genome's deadline
        press(); runMovementTasks(); assertEquals(2, movementEvents.size()); assertEquals(.315, velocity.getY(), 1e-12);
    }
    @Test void genomeChangesInsideAProtectionCallbackOrBeforeReceiptCannotTransferCredit() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        var item = equip(EquipmentSlot.FEET, "diamond_boots", template);
        movement(); grounded = false;
        veto = e -> kinetic(item, 1); press(); runMovementTasks();
        assertEquals(-.1, velocity.getY(), 1e-12);
        assertTrue(movementOutcomes.stream().noneMatch(AbilityOutcomeObservation::liveMeasured));
        movementOutcomes.clear(); // A suppressed classification exists, but is not measured reproductive evidence.
        veto = e -> { }; press(); runMovementTasks(); assertEquals(.525, velocity.getY(), 1e-12);
        jumps.velocity(player, velocity, false); altitude += .7; kinetic(item, 0);
        for (int i = 0; i < 6; i++) jumps.tick();
        assertTrue(movementOutcomes.isEmpty(), "The old impulse is not evidence for a new genetic profile");
    }
    @Test void capturedConfigurationAndActualCostSurviveReloadDuringVetoCallback() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        equip(EquipmentSlot.FEET, "diamond_boots", template); movement(); grounded = false;
        veto = e -> {
            var config = new org.bukkit.configuration.file.YamlConfiguration(); config.set("abilities.double-jump.enabled", true);
            config.set("abilities.double-jump.cooldown-ticks", 1); obtuseloot.config.RuntimeSettings.load(config);
        };
        press(); runMovementTasks(); jumps.velocity(player, velocity, false); altitude += .4;
        for (int i = 0; i < 6; i++) jumps.tick();
        assertEquals(60, movementOutcomes.getFirst().result().performance().recoveryTicks());
    }
    private void kinetic(Artifact item, double value) {
        var traits = new EnumMap<>(item.getGenome().traits());
        traits.put(obtuseloot.abilities.genome.GenomeTrait.KINETIC_BIAS, value);
        item.setGenome(new obtuseloot.abilities.genome.ArtifactGenome(item.getArtifactSeed(), traits));
    }
    @Test void shortFirstTickRiseIsMeasuredEvenWhenACeilingStopsTheNextFrame() {
        var template = new AbilityRegistry().templateById("mobility.double_jump");
        equip(EquipmentSlot.FEET, "diamond_boots", template); movement(); grounded = false;
        press(); runMovementTasks(); jumps.velocity(player, velocity, false);
        altitude += .1; jumps.tick(); // Brief clearance before a ceiling/normal gravity removes it.
        altitude -= .1;
        for (int i = 0; i < 5; i++) jumps.tick();
        assertEquals(1, movementOutcomes.size());
        assertEquals(.1, movementOutcomes.getFirst().result().observedAmount(), 1e-10);
    }
    /** A shot whose pick-up is the given stack: an arrow's is an arrow, a thrown trident's is the trident. */
    private static org.bukkit.entity.Entity shotOf(ItemStack made) {
        return (org.bukkit.entity.Entity) Proxy.newProxyInstance(org.bukkit.entity.Trident.class.getClassLoader(), new Class<?>[]{org.bukkit.entity.Trident.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getItemStack" -> made;
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> null;
                });
    }
    @Test void aThrownItemAnswersForItsOwnFlightThoughItIsInNoHand() {
        var thrown = equip(EquipmentSlot.HAND, "trident", inspect);
        var loosed = service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)); // the input this fixture's ability takes
        var stack = inventory.remove(EquipmentSlot.HAND); // it flies
        var flown = service.flown(loosed, shotOf(stack));
        assertNotNull(flown, "the shot is made of an item its thrower had on");
        assertSame(thrown, flown.artifact());
        assertTrue(service.listens(flown, player.getUniqueId(), inspect.trigger()));
        dispatch(loosed);
        assertTrue(executions.isEmpty(), "an item that only left the hand answers nothing");
        service.dispatch(player, loosed, inspect.trigger(), 1, "test", AbilityRuntimeContext.intentional(AbilitySource.OTHER), null, null, flown);
        assertEquals(1, executions.size()); assertSame(thrown, executions.getFirst().artifact());
    }
    @Test void anArrowIsNotTheBowAndWhatTookTheThrownItemsPlaceDoesNotAnswerForIt() {
        var bow = equip(EquipmentSlot.HAND, "bow", inspect);
        var loosed = service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK));
        assertNull(service.flown(loosed, shotOf(new Stack(null))), "an arrow's pick-up is an arrow");
        assertNull(service.flown(loosed, shotOf(new Stack(ArtifactStorageKeys.create()))), "nor an item its shooter did not have on");
        assertNull(service.flown(null, shotOf(new Stack(bow.getArtifactStorageKey()))), "nor a shot nobody saw loosed");
        var stack = inventory.remove(EquipmentSlot.HAND);
        var flown = service.flown(loosed, shotOf(stack));
        var other = equip(EquipmentSlot.HAND, "trident", inspect);
        service.dispatch(player, loosed, inspect.trigger(), 1, "test", AbilityRuntimeContext.intentional(AbilitySource.OTHER), null, null, flown);
        assertEquals(1, executions.size(), "only the thrown one");
        assertSame(bow, executions.getFirst().artifact()); assertNotSame(other, executions.getFirst().artifact());
    }
    private AbilityDispatchResult dispatch(EquipmentAbilityService.Token token) {
        return service.dispatch(player, token, inspect.trigger(), 1, "test", AbilityRuntimeContext.intentional(AbilitySource.OTHER), null);
    }
    @Test void aSecondItemWithTheSameAbilityActsWhenTheFirstCannot() {
        var held = equip(EquipmentSlot.HAND, "diamond_hoe", forecast); var worn = equip(EquipmentSlot.FEET, "diamond_boots", forecast);
        Runnable scan = () -> service.dispatch(player, service.capture(player, AbilityInput.event()),
                forecast.trigger(), 1, "test", AbilityRuntimeContext.passive(AbilitySource.OTHER), null);
        recovering.add(held); scan.run();
        assertEquals(1, executions.size()); assertSame(worn, executions.getFirst().artifact());
        executions.clear();
        held = equip(EquipmentSlot.HAND, "diamond_hoe", forecast); equip(EquipmentSlot.FEET, "diamond_boots", forecast);
        scan.run();
        assertEquals(1, executions.size(), "One event, one report: the second item stays quiet once the first has acted");
        assertSame(held, executions.getFirst().artifact());
    }
    @Test void aClickOnARecoveringItemSaysHowLongItTakesUnlessSomethingElseAnswered() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        recovering.add(item); item.setAbilityReadyAt("survival.weather_omen", 141);
        var refused = dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        var answered = dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK)));
        assertEquals(1, executions.size());
        assertEquals(1, refused.executions().size());
        refused = new AbilityDispatchResult(refused.context().withGameTick(100), refused.executions());
        service.explainRecovery(player, List.of(refused, answered)); service.explainRecovery(player, List.of());
        service.explainRecovery(player, List.of(new AbilityDispatchResult(null, List.of())));
        assertTrue(actionBar.isEmpty());
        service.explainRecovery(player, List.of(new AbilityDispatchResult(null, List.of()), refused));
        assertEquals(1, actionBar.size());
        assertTrue(actionBar.getFirst().endsWith(item.getDisplayName() + "§r§7 is ready again in 3 s"), actionBar.getFirst());
        assertTrue(messages.isEmpty());
        assertEquals("x§r§7 is ready again in 1 s", EquipmentAbilityService.recoveringMessage("x", 1));
        assertEquals("x§r§7 is ready again in 1 s", EquipmentAbilityService.recoveringMessage("x", 20));
        assertEquals("x§r§7 is ready again in 2 s", EquipmentAbilityService.recoveringMessage("x", 21));
    }
    /**
     * An event that can still be refused is looked at twice: by the abilities that change it while it can be changed,
     * and by all others once it is settled that it happens. Each ability acts on one of the two looks, and on an event
     * that is looked at once every ability acts.
     */
    @Test void anAbilityActsOnTheLookAtAnEventThatIsItsOwn() {
        equip(EquipmentSlot.HAND, "diamond_hoe", forecast);
        java.util.function.Function<Boolean, Integer> look = amending -> {
            executions.clear(); inventory.clear(); equip(EquipmentSlot.HAND, "diamond_hoe", forecast);
            return service.dispatch(player, service.capture(player, AbilityInput.event()), forecast.trigger(), 1, "test",
                    AbilityRuntimeContext.passive(AbilitySource.OTHER), null, amending).executions().size();
        };
        assertEquals(0, look.apply(true), "what leaves the event as it is waits until it is settled");
        assertEquals(1, look.apply(false));
        assertEquals(1, look.apply(null));
        changesEvent = true;
        assertEquals(1, look.apply(true), "what changes the event does so while it can");
        assertEquals(0, look.apply(false), "and not a second time");
        assertEquals(1, look.apply(null));
    }
    /** A refusal costs nothing and teaches nothing, so the one thing it leaves is a word to the player who clicked. */
    @Test void aClickThatAGuardRefusedSaysSoOnceAndIsNoAttemptForTheItemToLearnFrom() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); var other = equip(EquipmentSlot.OFF_HAND, "diamond_sword", inspect);
        guarded.add(item);
        var refused = dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        assertTrue(executions.isEmpty());
        assertEquals(1, refused.executions().size());
        assertEquals(obtuseloot.protection.Ask.REASON, refused.executions().getFirst().suppressionReason());
        assertTrue(usage.profileFor(item).utilitySignalsByMechanic().isEmpty(), "what was refused was never tried");
        assertTrue(movementOutcomes.isEmpty());
        assertEquals(0, item.abilitiesReadyAt());
        var answered = dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_BLOCK)));
        assertFalse(usage.profileFor(other).utilitySignalsByMechanic().isEmpty(), "what was done is learned from as ever");
        assertFalse(service.explainRefusal(player, List.of()));
        assertFalse(service.explainRefusal(player, List.of(refused, answered)), "the click did something: nothing to explain");
        assertTrue(actionBar.isEmpty());
        assertTrue(service.explainRefusal(player, List.of(new AbilityDispatchResult(null, List.of()), refused)));
        assertEquals(1, actionBar.size());
        assertTrue(actionBar.getFirst().endsWith(item.getDisplayName() + "§r§7 may not do that here"), actionBar.getFirst());
        assertTrue(messages.isEmpty(), "above the hotbar, not in the chat");
        // A recovering item is a wait the player can sit out; a refusal is not, and it is the one that gets said.
        guarded.clear(); recovering.add(item);
        var waiting = dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        assertTrue(service.explainRefusal(player, List.of(waiting, refused)));
        assertFalse(service.explainRefusal(player, List.of(waiting)));
        assertEquals(2, actionBar.size());
    }
    /** An item can evolve while it is put away; the check must never replace the stack inside a click or an attack. */
    @Test void anItemsTextIsCheckedOnTheNextTickEachTimeItIsEquipped() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        dispatch(service.capture(player, AbilityInput.secondary(EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK)));
        assertTrue(refreshed.isEmpty(), "not inside the event that noticed the item");
        ticks(1); assertEquals(List.of(item), refreshed);
        ticks(40); assertEquals(1, refreshed.size(), "nothing to check while it stays equipped");
        inventory.put(EquipmentSlot.OFF_HAND, inventory.remove(EquipmentSlot.HAND)); ticks(10);
        assertEquals(1, refreshed.size(), "changing hands is not putting it on again");
        var stack = inventory.remove(EquipmentSlot.OFF_HAND); service.reconcile(player);
        inventory.put(EquipmentSlot.HAND, stack); service.reconcile(player);
        inventory.remove(EquipmentSlot.HAND); service.reconcile(player); ticks(1);
        assertEquals(1, refreshed.size(), "already put away again");
        inventory.put(EquipmentSlot.HAND, stack); ticks(6);
        assertEquals(List.of(item, item), refreshed);
    }
    private Player second(Map<EquipmentSlot, ItemStack> gear) {
        var id = UUID.randomUUID();
        PlayerInventory inv = api(PlayerInventory.class, (name, args) -> name.equals("getItem") ? gear.get(args[0]) : unexpected(name));
        Player other = api(Player.class, (name, args) -> switch (name) {
            case "getUniqueId" -> id; case "getName" -> "Second"; case "getInventory" -> inv; case "getWorld" -> world;
            case "isOnline" -> true; case "isDead" -> false; case "hasPermission" -> true;
            case "sendMessage" -> { messages.add("Second: " + args[0]); yield null; }
            default -> unexpected(name);
        });
        onlinePlayers.add(other);
        return other;
    }
    private void ticks(int count) { for (int i = 0; i < count; i++) service.tick(); }
    @Test void aSecondPlayersCopyIsDormantAndReportedWithBothNames() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); service.reconcile(player);
        var gear = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class);
        var other = second(gear); var copy = new Stack(item.getArtifactStorageKey()); gear.put(EquipmentSlot.HAND, copy);
        ticks(20); assertTrue(messages.isEmpty() && warnings.isEmpty(), "Not reported before it has lasted a second");
        ticks(10);
        assertEquals(1, messages.size()); assertTrue(messages.getFirst().startsWith("Second: ") && messages.getFirst().contains("dormant"));
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().startsWith("WARNING ") && warnings.getFirst().contains("First is using one copy and Second has another")
                && warnings.getFirst().contains(item.getArtifactStorageKey()), warnings.getFirst());
        assertNull(service.mainHand(other)); assertTrue(service.holdsDormantCopy(other)); assertFalse(service.holdsDormantCopy(player));
        assertSame(item, service.mainHand(player)); assertSame(copy, gear.get(EquipmentSlot.HAND), "The copy is left alone");
        gear.remove(EquipmentSlot.HAND); ticks(20); gear.put(EquipmentSlot.HAND, copy); ticks(100);
        assertEquals(1, warnings.size(), "Swapping the copy in and out cannot flood the log");
        ticks(6_000); assertEquals(2, warnings.size()); assertEquals(2, messages.size());
        inventory.remove(EquipmentSlot.HAND); ticks(5);
        assertSame(item, service.mainHand(other), "The copy wakes once the first one is put away"); assertFalse(service.holdsDormantCopy(other));
    }
    @Test void handingAnItemOverIsNeverReportedAsADuplicate() {
        equip(EquipmentSlot.HAND, "diamond_sword", inspect); service.reconcile(player);
        var gear = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class); var other = second(gear);
        for (int trade = 0; trade < 40; trade++) {
            var from = trade % 2 == 0 ? inventory : gear; var to = trade % 2 == 0 ? gear : inventory;
            to.put(EquipmentSlot.HAND, from.remove(EquipmentSlot.HAND));
            service.reconcile(trade % 2 == 0 ? other : player); // the receiver is checked before the giver lets go
            ticks(5);
        }
        assertTrue(messages.isEmpty() && warnings.isEmpty());
    }
    @Test void aPlayerWearingTwoCopiesIsReportedByName() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect);
        inventory.put(EquipmentSlot.OFF_HAND, new Stack(item.getArtifactStorageKey()));
        ticks(60);
        assertEquals(1, messages.size()); assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("First has two copies equipped") && warnings.getFirst().contains("OFF_HAND"), warnings.getFirst());
        assertSame(item, service.mainHand(player)); assertFalse(service.holdsDormantCopy(player));
    }
    /** What an awakening or convergence does: the same item gets a new identity while it is held. */
    private Artifact awaken(Artifact item) {
        var replacement = new Artifact(owner, item.getItemCategory());
        replacement.setArtifactStorageKey(item.getArtifactStorageKey()); replacement.setArtifactSeed(item.getArtifactSeed() - 1);
        replacement.setAwakeningPath("Executioner's Oath");
        artifacts.replaceIdentity(owner, new ArtifactIdentityTransition(item, replacement, "artifact-awakening:test"));
        return replacement;
    }
    /** Seen on a real server: the equipment check saved the replaced identity over the awakened one. */
    @Test void anAwakenedItemStaysAwakened() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); assertSame(item, service.mainHand(player));
        var awakened = awaken(item);
        for (int i = 0; i < 4; i++) { assertSame(awakened, service.mainHand(player)); ticks(5); }
        artifacts.markDirty(item); artifacts.saveAll(); // a late caller still holding the old identity
        assertSame(awakened, artifacts.resolveByStorageKey(item.getArtifactStorageKey()));
        assertSame(awakened, store.items.get(item.getArtifactStorageKey()));
        inventory.remove(EquipmentSlot.HAND); service.reconcile(player);
        assertSame(awakened, store.items.get(item.getArtifactStorageKey()));
    }
    @Test void leavingRightAfterAnAwakeningKeepsIt() {
        var item = equip(EquipmentSlot.HAND, "diamond_sword", inspect); service.mainHand(player);
        var awakened = awaken(item);
        online = false; service.forget(player); artifacts.unload(owner);
        assertSame(awakened, store.items.get(item.getArtifactStorageKey()));
    }
    private Artifact equip(EquipmentSlot slot, String type, AbilityTemplate template) {
        var a = EquipmentBindingsTest.artifact(owner, type); artifacts.registerItem(a);
        kinetic(a, .5); // Existing ownership tests exercise the configured baseline phenotype.
        profiles.put(a.getArtifactStorageKey(), List.of(definition(template)));
        inventory.put(slot, new Stack(a.getArtifactStorageKey())); return a;
    }
    private AbilityDefinition definition(AbilityTemplate t) {
        return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
    }
    private static final class Stack extends ItemStack { final String key; Stack(String key) { super(); this.key = key; } }
    private static final class Store implements PlayerStateStore {
        final Map<String, Artifact> items = new HashMap<>();
        public Artifact loadArtifact(UUID id) { throw new AssertionError("Player profile fallback"); }
        public void saveArtifact(UUID id, Artifact a) { throw new AssertionError("Player profile fallback"); }
        public ArtifactReputation loadReputation(UUID id) { throw new AssertionError("Player reputation fallback"); }
        public void saveReputation(UUID id, ArtifactReputation r) { throw new AssertionError("Player reputation fallback"); }
        public Artifact loadArtifactProfile(String key) { return items.get(key); }
        public void saveArtifactProfile(Artifact a) { items.put(a.getArtifactStorageKey(), a); }
    }
    @FunctionalInterface private interface Call { Object call(String name, Object[] args); }
    private static <T> T api(Class<T> type, Call call) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> switch (method.getName()) {
            case "toString" -> type.getSimpleName(); case "hashCode" -> System.identityHashCode(proxy); case "equals" -> proxy == args[0];
            default -> call.call(method.getName(), args);
        }));
    }
    private static Object unexpected(String name) { throw new AssertionError(name); }
}
