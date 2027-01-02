package obtuseloot.servertest;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.*;
import obtuseloot.abilities.genome.*;
import obtuseloot.artifacts.*;
import obtuseloot.ecology.WorldPosition;
import obtuseloot.evolution.MechanicUtilitySignal;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Chest;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDispenseLootEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.LootGenerateEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.loot.LootTables;
import org.bukkit.permissions.PermissionAttachment;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import java.nio.file.*;
import java.util.*;
import java.util.logging.*;
import java.util.stream.Collectors;

/** Synthetic gear, terrain and OP grants for an empty disposable server. Never deploy this probe. */
public final class ReleaseProbe extends JavaPlugin implements Listener {
    private static final List<String> OPTIONAL = List.of("ViaVersion", "ViaBackwards", "LuckPerms", "PlaceholderAPI", "AuraSkills");
    private static final List<EquipmentArchetype> HELD = List.of(EquipmentArchetype.DIAMOND_AXE, EquipmentArchetype.DIAMOND_SWORD,
            EquipmentArchetype.IRON_AXE, EquipmentArchetype.IRON_SWORD, EquipmentArchetype.NETHERITE_AXE, EquipmentArchetype.NETHERITE_SWORD);
    private static final List<EquipmentArchetype> BOOTS = List.of(EquipmentArchetype.DIAMOND_BOOTS, EquipmentArchetype.IRON_BOOTS,
            EquipmentArchetype.NETHERITE_BOOTS);
    private final Map<String, Artifact> items = new LinkedHashMap<>();
    private final Map<String, Object> notes = new LinkedHashMap<>();
    private final List<Map<String, Object>> loot = new ArrayList<>(), dispensed = new ArrayList<>(), warnings = new ArrayList<>();
    private final Map<UUID, PermissionAttachment> permissions = new HashMap<>();
    private Path root; private String last = "", role = "start"; private long seed = -51000; private boolean record;

    private ObtuseLoot core() { return ObtuseLoot.get(); }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
    private void write(String name, Object value) throws Exception {
        var file = root.resolve(name + ".tmp");
        Files.writeString(file, new GsonBuilder().serializeNulls().setPrettyPrinting().create().toJson(value));
        Files.move(file, root.resolve(name), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
    private boolean marker(String name) { return Files.exists(root.resolve(name)); }

    @Override public void onEnable() {
        root = getDataFolder().toPath(); getServer().getPluginManager().registerEvents(this, this);
        core().getLogger().addHandler(new Handler() {
            @Override public void publish(LogRecord entry) {
                if (entry.getLevel().intValue() < Level.WARNING.intValue()) return;
                var row = new LinkedHashMap<String, Object>(); row.put("role", role); row.put("level", entry.getLevel().getName());
                row.put("text", String.valueOf(entry.getMessage())); row.put("thrown", String.valueOf(entry.getThrown()));
                synchronized (warnings) { warnings.add(row); }
            }
            @Override public void flush() { }
            @Override public void close() { }
        });
        getServer().getScheduler().runTaskLater(this, () -> {
            try {
                Files.createDirectories(root); require(Bukkit.getMinecraftVersion().equals("26.2"), "Wrong target");
                // Added 2026-12-30: nobody comes by of their own accord. In one whole run a wandering trader and its llamas walked onto the lane and were heard by the sculk of round 17, whose checks are of who is heard.
                // Nor does the weather turn, which it did ten minutes after the last check that set it: a stroke of lightning lights fires and rain puts them out.
                for (var world : Bukkit.getWorlds()) for (var rule : List.of(GameRules.SPAWN_WANDERING_TRADERS, GameRules.SPAWN_PATROLS, GameRules.SPAWN_PHANTOMS, GameRules.ADVANCE_WEATHER)) world.setGameRule(rule, false);
                if (marker("storage-seed")) { optionalAbsent(); seedStorage(); record = true; getServer().shutdown(); }
                else if (marker("storage-check")) {
                    optionalAbsent(); compare("storage-restart.json"); getServer().shutdown();
                } else if (marker("play-check")) compare("play-restart.json");
            } catch (Throwable failure) { fail(failure); }
        }, 1);
        getServer().getScheduler().runTaskTimer(this, this::control, 1, 1);
        getServer().getScheduler().runTaskLater(this, () -> fail(new AssertionError("Probe deadline")), Integer.getInteger("probe.deadlineTicks", 9000));
    }
    /** Runs before the core is disabled, so this is the state the core is about to save. */
    @Override public void onDisable() {
        try { if (record) write("expected.json", state()); synchronized (warnings) { write("warnings.json", warnings); } }
        catch (Throwable failure) { fail(failure); }
    }
    private void optionalAbsent() {
        for (String name : OPTIONAL) require(!Bukkit.getPluginManager().isPluginEnabled(name), "Unexpected optional plugin " + name);
    }

    // ---- everything that must survive a restart ----
    private Map<String, Object> state() throws Exception {
        var rows = new TreeMap<String, Object>();
        for (var entry : items.entrySet()) rows.put(entry.getKey(), describe(current(entry.getValue())));
        var pool = new org.bukkit.configuration.file.YamlConfiguration(); pool.loadFromString(core().getLocalEcosystem().pool().encode());
        var parents = pool.getConfigurationSection("parents");
        var lineages = new TreeMap<String, Object>();
        // Lineages are read from storage when one of their items first needs them.
        for (var item : items.values()) { var lineage = core().getLineageRegistry().assignLineage(current(item)); lineages.put(lineage.lineageId(), encoded(lineage)); }
        var species = core().getLineageRegistry().speciesSnapshot();
        var result = new LinkedHashMap<String, Object>(); result.put("items", rows);
        result.put("evidence", parents == null ? "" : new TreeMap<>(parents.getValues(true)).entrySet().stream()
                .filter(e -> !(e.getValue() instanceof org.bukkit.configuration.ConfigurationSection)).map(Object::toString).collect(Collectors.joining("\n")));
        result.put("niches", core().getArtifactUsageTracker().nichePopulationTracker().encodeState());
        result.put("lineages", lineages.toString()); result.put("lineageCount", lineages.size()); // The root species of a lineage nobody uses is forgotten on purpose and returns with its item, so compare splits here and each item's own species below.
        var splits = species.speciesById().values().stream().filter(s -> !s.parentSpeciesId().equals("none")).toList(); result.put("species", splits.stream().map(s -> s.speciesId()).sorted().toList().toString());
        result.put("speciesRoots", splits.stream().map(s -> s.originLineageId() + "=" + species.lineageRoots().get(s.originLineageId())).sorted().distinct().toList().toString());
        result.put("dynamicNiches", new TreeSet<>(core().getArtifactUsageTracker().nichePopulationTracker().bifurcationRegistry().dynamicNiches()).toString());
        return result;
    }
    /** The exact record the core stores for a lineage; the encoder is package-private. */
    private String encoded(obtuseloot.lineage.ArtifactLineage lineage) throws Exception {
        var encoder = lineage.getClass().getDeclaredMethod("encode"); encoder.setAccessible(true); return (String) encoder.invoke(lineage);
    }
    /** An awakening or convergence replaces the object behind an item, so look it up again. */
    private Artifact current(Artifact item) { return core().getArtifactManager().resolveByStorageKey(item.getArtifactStorageKey()); }
    private Map<String, Object> describe(Artifact item) {
        var row = new LinkedHashMap<String, Object>(); row.put("key", item.getArtifactStorageKey()); row.put("seed", item.getArtifactSeed());
        row.put("awakening", item.getAwakeningPath()); row.put("convergence", item.getConvergencePath()); row.put("revision", item.getGenomeRevision()); row.put("genes", new TreeMap<>(item.getGenome().traits()).toString());
        row.put("kills", item.getItemReputation().getKills() + "/" + item.getItemReputation().getBossKills()); row.put("memories", item.getMemory().snapshot().toString());
        row.put("name", item.getDisplayName()); row.put("lineage", item.getLatentLineage()); row.put("species", item.getSpeciesId()); row.put("holder", String.valueOf(item.getOwnerId()));
        row.put("parent", item.getParentStorageKey()); row.put("readyAt", item.abilitiesReadyAt());
        var charges = new TreeMap<String, String>(); item.abilityChargesSnapshot().forEach((id, charge) -> charges.put(id, charge.encode())); row.put("charges", charges);
        row.put("programs", core().getItemAbilityManager().profileFor(item, item.getItemReputation()).abilities().stream().map(a -> a.sense() == null ? a.id() : a.sense().encode()).toList());
        row.put("abilities", core().getItemAbilityManager().profileFor(item, item.getItemReputation()).abilities().stream()
                .map(a -> a.id() + "@" + a.trigger()).toList().toString());
        return row;
    }
    private void compare(String output) throws Exception {
        JsonObject expected = JsonParser.parseString(Files.readString(root.resolve("expected.json"))).getAsJsonObject();
        for (var entry : expected.getAsJsonObject("items").entrySet()) {
            var item = core().getArtifactManager().resolveByStorageKey(entry.getValue().getAsJsonObject().get("key").getAsString());
            require(item != null, "Lost item " + entry.getKey()); items.put(entry.getKey(), item);
        }
        var gson = new GsonBuilder().serializeNulls().create(); JsonObject actual = gson.toJsonTree(state()).getAsJsonObject();
        var differences = new ArrayList<String>();
        for (var entry : expected.entrySet()) {
            if (entry.getKey().equals("items")) for (var item : entry.getValue().getAsJsonObject().entrySet())
                for (var field : item.getValue().getAsJsonObject().entrySet()) {
                    var now = actual.getAsJsonObject("items").getAsJsonObject(item.getKey()).get(field.getKey());
                    if (!field.getValue().equals(now)) differences.add(item.getKey() + "." + field.getKey() + ": " + field.getValue() + " -> " + now);
                }
            else if (!entry.getValue().equals(actual.get(entry.getKey())))
                differences.add(entry.getKey() + ": " + entry.getValue() + " -> " + actual.get(entry.getKey()));
        }
        write(output, Map.of("passed", differences.isEmpty(), "differences", differences, "items", items.size(),
                "dynamicNiches", actual.get("dynamicNiches").getAsString(), "evidenceLines", actual.get("evidence").getAsString().lines().count(),
                "lineages", actual.get("lineageCount").getAsInt(), "species", actual.get("species").getAsString().split(",").length));
        require(differences.isEmpty(), "Changed on restart: " + differences.stream().map(d -> d.length() > 400 ? d.substring(0, 400) : d).toList());
    }
    private void seedStorage() {
        var world = Bukkit.getWorlds().getFirst(); var origin = WorldPosition.from(new Location(world, .5, 64, .5));
        var registry = core().getItemAbilityManager().registry(); long tick = core().getLocalEcosystem().pool().gameTick();
        var holder = UUID.fromString("00000000-0000-4000-8000-000000000001"); int measured = 0;
        for (int i = 0; i < 40; i++) {
            var item = core().getLocalEcosystem().createEquipment(holder, HELD.get(i % HELD.size()), origin); items.put("item-" + i, item);
            for (var definition : core().getItemAbilityManager().profileFor(item, item.getItemReputation()).abilities()) {
                var registration = registry.registrationById(definition.id());
                if (registration == null || registration.liveEffect() == null) continue;
                var context = new AbilityEventContext(definition.trigger(), item, item.getItemReputation(), 1, "release-probe",
                        AbilityRuntimeContext.intentional(AbilitySource.OTHER), null, true, origin);
                var result = AbilityExecutionResult.observed(definition, context, AbilityOutcomeType.INFORMATION, 2, null, "probe")
                        .withObservationKey("probe:" + i).withPerformance(new AbilityPerformanceMeasurement(2, 40));
                var observation = new AbilityOutcomeObservation(context, result, definition, 1);
                require(observation.liveMeasured(), "Fixture outcome is not measured"); core().getLocalEcosystem().pool().record(observation, obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks()); // as when the holder has gone on to deal with it
                item.setAbilityReadyAt(definition.id(), tick + 100_000 + i); measured++;
            }
            core().getArtifactManager().saveItem(item); core().getLineageRegistry().evaluateSpeciation(item);
        }
        require(measured > 0, "No measured fixture"); notes.put("measured", measured);
        require(!core().getLocalEcosystem().pool().inUse(origin, 20, 24_000, any -> true).isEmpty(), "No use is on record"); // added 2026-12-31
        var niches = core().getArtifactUsageTracker().nichePopulationTracker(); var a = items.get("item-0"); var b = items.get("item-1");
        for (int i = 1; i <= 40 && niches.bifurcationRegistry().dynamicNicheCount() == 0; i++) {
            niches.recordTelemetry(a.getArtifactSeed(), a.getLatentLineage(), signals(4.0 * i, i, 10.0 * i));
            niches.recordTelemetry(b.getArtifactSeed(), b.getLatentLineage(), signals(i, 4.0 * i, 10.0 * i));
            niches.evaluateBifurcations(1_000_000L + i * 600_000L);
        }
        require(niches.bifurcationRegistry().dynamicNicheCount() > 0, "Fixture grew no niche");
    }
    private static Map<String, MechanicUtilitySignal> signals(double route, double frontier, double budget) {
        String first = "NAVIGATION_ANCHOR@ON_WORLD_SCAN", second = "TRAIL_SENSE@ON_WORLD_SCAN";
        return Map.of(first, new MechanicUtilitySignal(first, route, 1, 1, 0, 0, 0, (long) budget, 1, budget),
                second, new MechanicUtilitySignal(second, frontier, 1, 1, 0, 0, 0, (long) budget, 1, budget));
    }

    // ---- observation of native generation ----
    /** The enchantment lines of a tooltip as the game words them, for the pictures of what a player sees. */
    private static List<String> enchantLines(ItemStack item) {
        var lines = new ArrayList<String>();
        if (item != null) item.getEnchantments().forEach((enchantment, level) -> lines.add(words(enchantment.getKey().getKey())
                + (enchantment.getMaxLevel() == 1 ? "" : " " + List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X").get(Math.clamp(level, 1, 10) - 1))));
        return lines;
    }
    /**
     * The lines the game itself adds under the lore of a tool, weapon or piece of armour ("When in Main Hand: ..."), from
     * the material's own modifiers. A tooltip is that much taller than the plugin's lines alone.
     */
    private static List<String> attributeLines(ItemStack item) {
        var lines = new ArrayList<String>();
        if (item == null || item.getType().isAir()) return lines;
        var heads = new LinkedHashMap<EquipmentSlot, String>(); heads.put(EquipmentSlot.HAND, "When in Main Hand:"); heads.put(EquipmentSlot.OFF_HAND, "When in Off Hand:");
        heads.put(EquipmentSlot.HEAD, "When on Head:"); heads.put(EquipmentSlot.CHEST, "When on Body:"); heads.put(EquipmentSlot.LEGS, "When on Legs:"); heads.put(EquipmentSlot.FEET, "When on Feet:");
        var number = new java.text.DecimalFormat("#.##", java.text.DecimalFormatSymbols.getInstance(Locale.ROOT));
        for (var head : heads.entrySet()) {
            var modifiers = item.getType().getDefaultAttributeModifiers(head.getKey());
            if (modifiers.isEmpty()) continue;
            lines.add(""); lines.add("\u00a77" + head.getValue());
            modifiers.forEach((attribute, modifier) -> {
                String name = words(attribute.getKey().getKey()), id = modifier.getKey().getKey(); double amount = modifier.getAmount();
                // The two a weapon always has are shown with the player's own share added, in dark green, as the game does.
                if (id.equals("base_attack_damage")) lines.add("\u00a72 " + number.format(amount + 1) + " " + name);
                else if (id.equals("base_attack_speed")) lines.add("\u00a72 " + number.format(amount + 4) + " " + name);
                else if (modifier.getOperation() == org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER)
                    lines.add((amount < 0 ? "\u00a7c" : "\u00a79+") + number.format(name.equals("Knockback Resistance") ? amount * 10 : amount) + " " + name);
                else lines.add((amount < 0 ? "\u00a7c" : "\u00a79+") + number.format(amount * 100) + "% " + name);
            });
        }
        return lines;
    }
    private static String words(String key) {
        var out = new StringBuilder();
        for (String word : key.split("_")) out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return out.toString();
    }
    private String enchants(ItemStack item) { return item == null ? "" : new TreeMap<>(item.getEnchantments().entrySet().stream()
            .collect(Collectors.toMap(e -> e.getKey().getKey().getKey(), Map.Entry::getValue))).toString(); }
    // Added 2026-12-28 after the review of round 17: whom this probe, standing in for another plugin, lets open no screen; and how many of
    // the game's tellings of what happened (to anything that listens, other plugins included) were called off by anybody since the last case.
    private final Set<UUID> refused = new HashSet<>();
    // Added 2026-12-28 after the third review of round 17: whose crouch this probe calls off, as a plugin that holds players in a lobby does.
    private final Set<UUID> upright = new HashSet<>();
    @EventHandler(priority = EventPriority.HIGHEST) public void upright(org.bukkit.event.player.PlayerToggleSneakEvent event) { if (event.isSneaking() && upright.contains(event.getPlayer().getUniqueId())) event.setCancelled(true); }
    private int silenced;
    @EventHandler(priority = EventPriority.HIGHEST) public void refuse(org.bukkit.event.inventory.InventoryOpenEvent event) { if (refused.contains(event.getPlayer().getUniqueId())) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void told(org.bukkit.event.world.GenericGameEvent event) { if (event.isCancelled()) silenced++; }
    // What something that is no block of sculk (a warden, an allay) was offered to hear since the last case, and whether anybody called it off.
    private final List<String> offered = new ArrayList<>();
    @EventHandler(priority = EventPriority.MONITOR) public void offered(org.bukkit.event.block.BlockReceiveGameEvent event) {
        if (event.getBlock().getType().name().contains("SCULK") || offered.size() >= 40) return;
        var at = event.getBlock(); var poses = new ArrayList<String>();
        for (var mob : mobs.values()) if (mob instanceof Warden warden) poses.add(warden.getPose().name() + " ticks=" + warden.getTicksLived());
        offered.add(event.getEvent().getKey().getKey() + (event.getEntity() == null ? "" : " by " + event.getEntity().getName()) + " at " + at.getX() + "," + at.getY() + "," + at.getZ() + " " + poses + (event.isCancelled() ? " called off" : ""));
    }
    @EventHandler(priority = EventPriority.LOWEST) public void lootBefore(LootGenerateEvent event) {
        for (var item : event.getLoot()) { var row = new LinkedHashMap<String, Object>(); row.put("type", item.getType().name());
            row.put("amount", item.getAmount()); row.put("before", enchants(item)); loot.add(row); }
    }
    @EventHandler(priority = EventPriority.MONITOR) public void lootAfter(LootGenerateEvent event) {
        int from = loot.size() - event.getLoot().size(), i = 0;
        for (var item : event.getLoot()) { var row = loot.get(from + i++); row.put("after", enchants(item)); track("loot-" + (from + i), row, item);
            row.put("equipment", EquipmentArchetype.isEquipment(item.getType().name().toLowerCase(Locale.ROOT))); }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void dispenseBefore(BlockDispenseLootEvent event) {
        for (var item : event.getDispensedLoot()) { var row = new LinkedHashMap<String, Object>(); row.put("block", event.getBlock().getType().name());
            row.put("type", item.getType().name()); row.put("amount", item.getAmount()); row.put("before", enchants(item)); dispensed.add(row); }
    }
    @EventHandler(priority = EventPriority.MONITOR) public void dispenseAfter(BlockDispenseLootEvent event) {
        int from = dispensed.size() - event.getDispensedLoot().size(), i = 0;
        for (var item : event.getDispensedLoot()) { var row = dispensed.get(from + i++); row.put("after", enchants(item)); track("dispensed-" + (from + i), row, item);
            row.put("sameItem", item.getType().name().equals(row.get("type")) && row.get("amount").equals(item.getAmount())); row.put("player", event.getPlayer() == null ? null : event.getPlayer().getUniqueId().toString());
            row.put("equipment", EquipmentArchetype.isEquipment(item.getType().name().toLowerCase(Locale.ROOT))); }
    }
    private Map<String, Object> shown(String place, ItemStack item) { // what a player would see on it
        var row = new LinkedHashMap<String, Object>(); var meta = item.getItemMeta(); row.put("place", place); row.put("type", item.getType().name()); row.put("amount", item.getAmount());
        row.put("key", core().getArtifactItemStorage().readStorageKey(item)); row.put("enchants", enchants(item)); row.put("name", meta.hasDisplayName() ? meta.getDisplayName() : null); row.put("lore", meta.getLore()); return row;
    }
    private void track(String name, Map<String, Object> row, ItemStack item) {
        String key = core().getArtifactItemStorage().readStorageKey(item); row.put("key", key);
        if (key == null) return; row.put("item", name); items.put(name, core().getArtifactManager().resolveByStorageKey(key));
    }
    @EventHandler(priority = EventPriority.MONITOR) public void enchanted(EnchantItemEvent event) {
        notes.put("enchantAdded", event.getEnchantsToAdd().entrySet().stream().map(e -> e.getKey().getKey().getKey() + "=" + e.getValue()).sorted().toList());
    }

    // ---- requests from the client ----
    private List<? extends LivingEntity> monster = List.of();
    private void platform(World world, int fromX, int toX) {
        for (int x = fromX; x <= toX; x++) for (int z = -3; z <= 3; z++) {
            world.getBlockAt(x, 63, z).setType(Material.STONE);
            for (int y = 64; y <= 70; y++) world.getBlockAt(x, y, z).setType(Material.AIR);
        }
    }
    private void control() {
        try {
            sample(); var file = root.resolve("request.properties"); if (!Files.exists(file)) return;
            var request = new Properties(); try (var input = Files.newInputStream(file)) { request.load(input); }
            String id = request.getProperty("id"); if (id == null || id.equals(last)) return; last = id;
            var player = Bukkit.getPlayerExact(request.getProperty("player", "OLAlpha"));
            act(request.getProperty("action"), player, request); snapshot(id);
        } catch (Throwable failure) { fail(failure); }
    }
    /** N7-6: what the shot is when the plugin's own listener hears of it (it listens at the same priority), and a tick later. */
    @EventHandler(priority = EventPriority.MONITOR) public void onLoosed(org.bukkit.event.entity.EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;
        var shot = event.getProjectile(); var row = new LinkedHashMap<String, Object>(); row.put("type", shot.getType().name()); row.put("valid", shot.isValid()); row.put("inWorld", shot.isInWorld());
        row.put("cancelled", event.isCancelled()); row.put("listens", core().getEquipmentAbilities().listens(shooter, AbilityTrigger.ON_SHOOT)); notes.put("loosed", row);
        Bukkit.getScheduler().runTask(this, () -> row.put("validNextTick", shot.isValid()));
    }
    /** N7-9: each time a player walks into another chunk, which is when the plugin looks the world over. */
    @EventHandler(priority = EventPriority.MONITOR) public void onCrossed(org.bukkit.event.player.PlayerMoveEvent event) {
        var from = event.getFrom(); var to = event.getTo();
        if (from.getBlockX() >> 4 == to.getBlockX() >> 4 && from.getBlockZ() >> 4 == to.getBlockZ() >> 4) return;
        var row = new LinkedHashMap<String, Object>(); row.put("player", event.getPlayer().getName()); row.put("from", from.getX()); row.put("to", to.getX()); row.put("cancelled", event.isCancelled());
        row.put("listens", core().getEquipmentAbilities().listens(event.getPlayer(), AbilityTrigger.ON_WORLD_SCAN)); row.put("tick", Bukkit.getCurrentTick()); notes.put("crossed:" + event.getPlayer().getName(), row);
    }
    /** What each creature the kit made turned to and why, as the game first asked and as it was settled. */
    private final List<Map<String, Object>> turns = new ArrayList<>();
    private void turned(org.bukkit.event.entity.EntityTargetEvent event, String when) {
        for (var named : mobs.entrySet()) if (named.getValue().equals(event.getEntity())) { var row = new LinkedHashMap<String, Object>();
            row.put("mob", named.getKey()); row.put("when", when); row.put("tick", Bukkit.getCurrentTick()); row.put("reason", event.getReason().name());
            row.put("to", event.getTarget() == null ? null : event.getTarget().getType().name()); row.put("cancelled", event.isCancelled()); turns.add(row); }
    }
    @EventHandler(priority = EventPriority.LOWEST) public void turnAsked(org.bukkit.event.entity.EntityTargetEvent event) { turned(event, "asked"); }
    @EventHandler(priority = EventPriority.MONITOR) public void turnSettled(org.bukkit.event.entity.EntityTargetEvent event) { turned(event, "settled"); }
    @EventHandler(priority = EventPriority.LOWEST) public void onLanded(org.bukkit.event.entity.ProjectileHitEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player shooter)) return;
        var at = event.getEntity().getLocation(); var row = new LinkedHashMap<String, Object>(); row.put("block", event.getHitBlock() != null); row.put("hit", event.getHitEntity() == null ? null : event.getHitEntity().getType().name()); row.put("x", at.getX()); row.put("y", at.getY());
        row.put("listens", core().getEquipmentAbilities().listens(shooter, AbilityTrigger.ON_PROJECTILE_LAND)); row.put("fits", !shooter.collidesAt(at)); row.put("cancelled", event.isCancelled()); notes.put("landed", row);
    }
    /**
     * Every firework that comes into the world (2026-12-27, changed the same day before the third run of R13, when the
     * plugin's burst stopped taking place on the server): where, what stars it has by the game's names for shape and
     * dye, how it was made to be seen and heard, for how many ticks it was there, and whether the server burst it.
     */
    private final List<Map<String, Object>> bursts = new ArrayList<>();
    private final Map<java.util.UUID, Map<String, Object>> rockets = new HashMap<>();
    @EventHandler(priority = EventPriority.MONITOR) public void onRocket(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Firework rocket)) return;
        var at = rocket.getLocation(); var row = new LinkedHashMap<String, Object>(); row.put("x", at.getX()); row.put("y", at.getY()); row.put("z", at.getZ());
        java.util.function.Function<List<org.bukkit.Color>, String> dyes = colors -> colors.stream().map(c -> { var dye = org.bukkit.DyeColor.getByFireworkColor(c); return dye == null ? String.format("%06x", c.asRGB()) : dye.name(); }).collect(java.util.stream.Collectors.joining(","));
        row.put("stars", rocket.getFireworkMeta().getEffects().stream().map(e -> e.getType().name() + ":" + dyes.apply(e.getColors()) + ":" + dyes.apply(e.getFadeColors()) + ":"
                + (e.hasTrail() && e.hasFlicker() ? "trail+twinkle" : e.hasTrail() ? "trail" : e.hasFlicker() ? "twinkle" : "plain")).toList());
        row.put("silent", rocket.isSilent()); row.put("shownToAll", rocket.isVisibleByDefault()); row.put("born", Bukkit.getCurrentTick()); row.put("lived", null); row.put("exploded", false);
        rockets.put(rocket.getUniqueId(), row); bursts.add(row); notes.put("bursts", new ArrayList<>(bursts));
    }
    @EventHandler(priority = EventPriority.MONITOR) public void onRocketGone(com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent event) {
        var row = rockets.remove(event.getEntity().getUniqueId()); if (row != null) row.put("lived", Bukkit.getCurrentTick() - (Integer) row.get("born"));
    }
    @EventHandler(priority = EventPriority.MONITOR) public void onBurst(org.bukkit.event.entity.FireworkExplodeEvent event) {
        var row = rockets.get(event.getEntity().getUniqueId()); if (row != null) row.put("exploded", true);
    }
    private EquipmentSlot slot(Properties request) { return EquipmentSlot.valueOf(request.getProperty("slot", "HAND")); }
    private void put(Player player, EquipmentSlot slot, ItemStack stack) {
        player.getInventory().setItem(slot, stack); core().getEquipmentAbilities().reconcile(player);
    }
    private ItemStack stack(Artifact item) {
        var stack = new ItemStack(Material.valueOf(item.getItemCategory().toUpperCase(Locale.ROOT)));
        core().getArtifactItemStorage().stampIdentity(stack, item); return stack;
    }
    private void act(String action, Player player, Properties request) throws Exception {
        var world = Bukkit.getWorlds().getFirst();
        switch (action) {
            case "case" -> { // clean slate: both players empty-handed in chunk 0, survival, visible, not OP
                role = request.getProperty("role"); world.setGameRule(GameRules.RANDOM_TICK_SPEED, 0); world.setTime(6000); refused.clear(); upright.clear(); silenced = 0; offered.clear();
                undyed = unwetted = false; elsewhere.clear(); earlier.clear(); respawns.clear(); dyed.clear(); wetted = 0; // round 19
                unrung = unseated = false; rung.clear(); mounts.clear(); // round 20
                unkept = false; aged.clear(); // round 21
                unloved = unsettled = unplaced = false; untouched.clear(); blows = 0; boarded.clear(); launched.clear(); loved.clear(); bred.clear(); toggled.clear(); // round 23
                births.clear(); // round 24
                platform(world, -6, 40); world.getEntitiesByClasses(Item.class, Cow.class).forEach(Entity::remove);
                mobs.values().forEach(Entity::remove); mobs.clear(); world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, true); world.setDifficulty(Difficulty.PEACEFUL);
                for (var online : List.copyOf(Bukkit.getOnlinePlayers())) {
                    if (!online.isDead()) { online.setHealth(20); online.setFoodLevel(20); online.setFireTicks(0); }
                    online.closeInventory(); online.getInventory().clear(); online.setGameMode(GameMode.SURVIVAL); online.setOp(false);
                    online.getEnderChest().clear(); // round 21
                    online.getActivePotionEffects().forEach(e -> online.removePotionEffect(e.getType()));
                    for (var other : Bukkit.getOnlinePlayers()) online.showPlayer(this, other);
                    core().getEquipmentAbilities().reconcile(online);
                }
            }
            case "goto" -> player.teleport(new Location(world, Double.parseDouble(request.getProperty("x")), Double.parseDouble(request.getProperty("y", "64")), Double.parseDouble(request.getProperty("z", "0.5")),
                    Float.parseFloat(request.getProperty("yaw", "-90")), 0));
            case "fixture" -> put(player, slot(request), stack(fixture(player, request)));
            case "deed" -> put(player, slot(request), stack(deed(player, request)));
            case "stock" -> player.getInventory().setItem(slot(request), new ItemStack(Material.valueOf(request.getProperty("type")), Integer.parseInt(request.getProperty("amount", "1"))));
            case "state" -> { // what a scenario starts from; health no longer mends by itself, so that a blow can be read afterwards
                world.setGameRule(GameRules.NATURAL_HEALTH_REGENERATION, false);
                if (request.getProperty("health") != null) player.setHealth(Double.parseDouble(request.getProperty("health")));
                if (request.getProperty("food") != null) { player.setFoodLevel(Integer.parseInt(request.getProperty("food"))); player.setSaturation(0); }
                if (request.getProperty("air") != null) player.setRemainingAir(Integer.parseInt(request.getProperty("air")));
                if (request.getProperty("fire") != null) player.setFireTicks(Integer.parseInt(request.getProperty("fire")));
                if (request.getProperty("rest") != null) player.setStatistic(Statistic.TIME_SINCE_REST, Integer.parseInt(request.getProperty("rest"))); // phantoms come for those who have not slept
            }
            case "finds" -> { // the game's own look for the nearest player, raised and answered as the server does it
                var mob = mobs.get(request.getProperty("mob"));
                var event = new org.bukkit.event.entity.EntityTargetLivingEntityEvent(mob, player, org.bukkit.event.entity.EntityTargetEvent.TargetReason.CLOSEST_PLAYER);
                Bukkit.getPluginManager().callEvent(event);
                if (!event.isCancelled()) mob.setTarget((LivingEntity) event.getTarget());
            }
            case "hurt" -> { // through the server's own damage path, with the game's own kind of damage
                var kind = (org.bukkit.damage.DamageType) org.bukkit.damage.DamageType.class.getField(request.getProperty("type").toUpperCase(Locale.ROOT)).get(null);
                for (int i = 0; i < Integer.parseInt(request.getProperty("times", "1")); i++) { player.setNoDamageTicks(0);
                    player.damage(Double.parseDouble(request.getProperty("amount")), org.bukkit.damage.DamageSource.builder(kind).build()); }
            }
            case "mob" -> { // aware=false keeps its body in the world's physics and stops it deciding anything for itself
                var type = EntityType.valueOf(request.getProperty("type")); String name = request.getProperty("name", type.name());
                var at = new Location(world, Double.parseDouble(request.getProperty("x", "2.5")), Double.parseDouble(request.getProperty("y", "64")), Double.parseDouble(request.getProperty("z", "0.5")));
                if (Monster.class.isAssignableFrom(type.getEntityClass()) || type == EntityType.PHANTOM || request.getProperty("difficulty") != null) world.setDifficulty(Difficulty.EASY); // nothing is after a player in peaceful
                var mob = (Mob) world.spawnEntity(at, type); mob.setAware(Boolean.parseBoolean(request.getProperty("aware", "false")));
                // loose, added 2026-12-29 for round 21 after its review: every creature made here was pinned to the world, so no check could tell whether the plugin had pinned one.
                if (!Boolean.parseBoolean(request.getProperty("loose"))) mob.setRemoveWhenFarAway(false);
                if (mob instanceof org.bukkit.entity.Hoglin hoglin) hoglin.setImmuneToZombification(true);
                if (request.getProperty("health") != null) { mob.getAttribute(Attribute.MAX_HEALTH).setBaseValue(Double.parseDouble(request.getProperty("health"))); mob.setHealth(Double.parseDouble(request.getProperty("health"))); }
                if (Boolean.parseBoolean(request.getProperty("owned")) && mob instanceof Tameable pet) pet.setOwner(player);
                // Added 2026-12-29 for round 23: hurt (after it was tamed, for a wolf that is tamed is healed), and sitting where it was told to.
                if (request.getProperty("wounded") != null) mob.setHealth(mob.getHealth() - Double.parseDouble(request.getProperty("wounded")));
                if (Boolean.parseBoolean(request.getProperty("sits")) && mob instanceof Sittable pet) pet.setSitting(true);
                if (request.getProperty("scale") != null) mob.getAttribute(Attribute.SCALE).setBaseValue(Double.parseDouble(request.getProperty("scale"))); // added 2026-12-28, third review of round 17
                if (Boolean.parseBoolean(request.getProperty("led"))) mob.setLeashHolder(player); // added 2026-12-28, fourth review of round 17: on the player's lead
                if (Boolean.parseBoolean(request.getProperty("angry")) && mob instanceof Wolf wolf) wolf.setAngry(true);
                // Added 2026-12-28 for round 19: the colour of its wool or its collar, and a sheep that was shorn.
                if (request.getProperty("colour") != null) { var colour = DyeColor.valueOf(request.getProperty("colour"));
                    if (mob instanceof Sheep sheep) sheep.setColor(colour); else if (mob instanceof Wolf wolf) wolf.setCollarColor(colour); else if (mob instanceof Cat cat) cat.setCollarColor(colour); }
                if (Boolean.parseBoolean(request.getProperty("shorn")) && mob instanceof Sheep sheep) sheep.setSheared(true);
                // Added 2026-12-29 for round 21: a young one, and one that is kept young already.
                if (Boolean.parseBoolean(request.getProperty("baby")) && mob instanceof org.bukkit.entity.Ageable young) { young.setBaby(); if (Boolean.parseBoolean(request.getProperty("kept"))) young.setAgeLock(true); }
                if (Boolean.parseBoolean(request.getProperty("sits")) && mob instanceof Sittable sitter) sitter.setSitting(true); // added 2026-12-29 for round 23
                if (request.getProperty("target") != null) mob.setTarget(Bukkit.getPlayerExact(request.getProperty("target")));
                mobs.put(name, mob); notes.put("mob:" + name, mob.getEntityId());
            }
            case "look" -> { var block = world.getBlockAt(Integer.parseInt(request.getProperty("x")), Integer.parseInt(request.getProperty("y", "64")), Integer.parseInt(request.getProperty("z", "0")));
                notes.put("look", block.getBlockData().getAsString()); notes.put("cook", block.getState() instanceof org.bukkit.block.Furnace furnace ? (int) furnace.getCookTime() : -1); }
            case "furnace" -> { var block = world.getBlockAt(2, 64, 0); block.setType(Material.FURNACE); var furnace = (org.bukkit.block.Furnace) block.getState();
                furnace.getSnapshotInventory().setSmelting(new ItemStack(Material.RAW_IRON, 4)); furnace.getSnapshotInventory().setFuel(new ItemStack(Material.COAL, 4)); furnace.update(); }
            case "give" -> put(player, slot(request), stack(items.get(request.getProperty("item"))));
            case "clear" -> put(player, slot(request), null);
            case "load" -> { // the crossbow in that slot, charged with a rocket that flies the shortest time and bursts (one star)
                var held = player.getInventory().getItem(slot(request)); var rocket = new ItemStack(Material.FIREWORK_ROCKET);
                var fuse = (org.bukkit.inventory.meta.FireworkMeta) rocket.getItemMeta(); fuse.setPower(1); fuse.addEffect(FireworkEffect.builder().withColor(Color.RED).build()); rocket.setItemMeta(fuse);
                var bow = (org.bukkit.inventory.meta.CrossbowMeta) held.getItemMeta(); bow.addChargedProjectile(rocket); held.setItemMeta(bow);
                put(player, slot(request), held);
            }
            case "enchant" -> { // what an enchanting table or an anvil would put on the item in that slot
                var held = player.getInventory().getItem(slot(request));
                held.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.LOYALTY, Integer.parseInt(request.getProperty("level", "3")));
                put(player, slot(request), held);
            }
            case "chest" -> {
                var block = world.getBlockAt(2, 64, 0); block.setType(Material.AIR); block.setType(Material.CHEST); var chest = (Chest) block.getState();
                chest.setLootTable(LootTables.END_CITY_TREASURE.getLootTable()); chest.setSeed(Long.parseLong(request.getProperty("seed"))); chest.update(true, false);
            }
            case "vault" -> { // a fresh vault each time, because a vault rewards a player once
                boolean ominous = Boolean.parseBoolean(request.getProperty("ominous")); var block = world.getBlockAt(2, 64, 0); block.setType(Material.AIR);
                block.setBlockData(Bukkit.createBlockData("minecraft:vault[facing=west,ominous=" + ominous + "]")); var key = new ItemStack(ominous ? Material.OMINOUS_TRIAL_KEY : Material.TRIAL_KEY);
                if (ominous) { var vault = (org.bukkit.block.Vault) block.getState(); vault.setLootTable(LootTables.TRIAL_CHAMBERS_REWARD_OMINOUS.getLootTable()); vault.setKeyItem(key); vault.update(true, false); }
                player.getInventory().setItemInMainHand(key);
            }
            case "spawner" -> { // one zombie, then a reward; the vanilla reward holds no equipment, so this one uses a table that does
                world.setDifficulty(Difficulty.EASY); world.getBlockAt(2, 64, 0).setType(Material.AIR);
                require(Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "setblock 2 64 0 minecraft:trial_spawner{required_player_range:14,target_cooldown_length:400,normal_config:{spawn_range:2,total_mobs:1.0f,"
                        + "simultaneous_mobs:1.0f,total_mobs_added_per_player:0.0f,simultaneous_mobs_added_per_player:0.0f,ticks_between_spawn:20,spawn_potentials:[{data:{entity:{id:\"minecraft:zombie\"}},weight:1}],"
                        + "loot_tables_to_eject:[{data:\"minecraft:chests/end_city_treasure\",weight:1}]}}"), "No trial spawner");
            }
            case "spawner-kill" -> world.getEntitiesByClass(Zombie.class).forEach(z -> z.setHealth(0));
            case "monster" -> { // came with a helmet, and picks up the boots and the new helmet beside it; the allay was given an axe
                world.setDifficulty(Difficulty.EASY); world.getEntitiesByClass(Item.class).forEach(Entity::remove); var at = new Location(world, 4.5, 64, .5);
                var zombie = world.spawn(at, Zombie.class, z -> { z.setAdult(); z.setAI(false); z.getEquipment().clear(); z.getEquipment().setHelmet(new ItemStack(Material.IRON_HELMET)); z.getEquipment().setHelmetDropChance(1); z.setCanPickupItems(true); z.setShouldBurnInDay(false); }); // 2026-12-30: at noon the sun may wear its helmet first, and it then puts on the new one
                for (var found : List.of(Material.IRON_BOOTS, Material.IRON_HELMET)) world.dropItem(at, new ItemStack(found)).setPickupDelay(0);
                var allay = world.spawn(new Location(world, 5.5, 64, 2.5), Allay.class, a -> { a.setAI(false); a.getEquipment().setItemInMainHand(new ItemStack(Material.GOLDEN_AXE)); a.getEquipment().setItemInMainHandDropChance(0); }); monster = List.of(zombie, allay);
            }
            case "monster-gear" -> notes.put("monster", java.util.stream.Stream.concat(Arrays.stream(monster.getFirst().getEquipment().getArmorContents()), java.util.stream.Stream.of(monster.getFirst().getEquipment().getItemInMainHand())).filter(i -> i != null && !i.isEmpty()).map(i -> i.getType().name()).toList());
            case "monster-kill" -> { notes.put("killer", player.getUniqueId().toString()); monster.forEach(m -> m.damage(1000, player)); }
            case "monster-drops" -> { var rows = new ArrayList<Map<String, Object>>();
                for (var drop : world.getEntitiesByClass(Item.class)) rows.add(shown("ground", drop.getItemStack()));
                for (var item : player.getInventory().getContents()) if (item != null) { var row = shown(player.getName(), item); track("monster-" + rows.size(), row, item); rows.add(row); } notes.put("monsterDrops", rows); }
            case "animal" -> { // beside the player, so that a protocol client can right-click it
                var cow = world.spawn(new Location(world, 2.5, 64, .5), Cow.class, c -> { c.setAI(false); c.setAge(Integer.parseInt(request.getProperty("age", "0"))); }); notes.put("animal", cow.getEntityId());
            }
            case "weather" -> { world.setStorm(Boolean.parseBoolean(request.getProperty("rain"))); world.setThundering(false); world.setClearWeatherDuration(0); world.setWeatherDuration(12000); world.setThunderDuration(24000); }
            case "at" -> world.getBlockAt(Integer.parseInt(request.getProperty("x")), Integer.parseInt(request.getProperty("y", "64")), Integer.parseInt(request.getProperty("z")))
                    .setBlockData(Bukkit.createBlockData(request.getProperty("data")), false);
            case "sense" -> put(player, slot(request), stack(sensing(player, request.getProperty("item", role), slot(request), request.getProperty("type"), request.getProperty("program").split(";"))));
            case "time" -> world.setTime(Long.parseLong(request.getProperty("at")));
            // Added 2026-12-28 after the review of round 17. "refuse": another plugin that lets that player open no screen, as one
            // that tags fighters does. "drop": the player lets something fall, as by their own key. "offhand": something in the other hand.
            case "upright" -> { if (Boolean.parseBoolean(request.getProperty("on", "true"))) upright.add(player.getUniqueId()); else upright.remove(player.getUniqueId()); }
            case "refuse" -> { if (Boolean.parseBoolean(request.getProperty("on", "true"))) refused.add(player.getUniqueId()); else refused.remove(player.getUniqueId()); }
            case "drop" -> player.dropItem(new ItemStack(Material.valueOf(request.getProperty("type")), Integer.parseInt(request.getProperty("amount", "1"))));
            case "offhand" -> player.getInventory().setItemInOffHand(new ItemStack(Material.valueOf(request.getProperty("type")), Integer.parseInt(request.getProperty("amount", "1"))));
            case "grid" -> { // added 2026-12-28 for round 17: something is laid on the bench that is open before the player, as their own hand would lay it
                require(player.getOpenInventory().getType() != org.bukkit.event.inventory.InventoryType.CRAFTING, "No bench is open");
                player.getOpenInventory().getTopInventory().setItem(1, new ItemStack(Material.valueOf(request.getProperty("type")), Integer.parseInt(request.getProperty("amount", "1")))); }
            case "parents" -> notes.put("parents", core().getLocalEcosystem().pool().candidates(obtuseloot.ecology.WorldPosition.from(player.getLocation()), 20, 24_000).stream().map(p -> p.storageKey()).toList());
            case "in-use" -> { // added 2026-12-31: whose abilities may come up in an item born where this player stands, by item
                var used = new TreeMap<String, List<String>>(); core().getLocalEcosystem().pool().inUse(obtuseloot.ecology.WorldPosition.from(player.getLocation()), 20, 24_000, any -> true)
                        .forEach((item, by) -> used.put(item.storageKey(), by.stream().sorted().toList()));
                notes.put("inUse", used);
            }
            case "chances" -> { // who may be the parent of an item this player finds here, and with what chance
                var settings = obtuseloot.config.RuntimeSettings.get(); var chances = new TreeMap<String, Double>();
                for (var candidate : core().getLocalEcosystem().pool().candidates(obtuseloot.ecology.WorldPosition.from(player.getLocation()), player.getUniqueId(),
                        settings.inheritanceRadiusChunks(), settings.inheritanceOutcomeWindowTicks())) chances.merge(candidate.storageKey(), candidate.fitness(), Double::sum);
                notes.put("chances", chances);
            }
            case "offspring" -> { // found beside the player, as the plugin makes any found item
                var born = new ArrayList<Map<String, Object>>();
                for (int i = 0; i < 20; i++) born.add(describe(core().getLocalEcosystem().createEquipment(player.getUniqueId(), EquipmentArchetype.fromId(request.getProperty("type", "iron_pickaxe")), obtuseloot.ecology.WorldPosition.from(player.getLocation()))));
                notes.put("offspring", born);
            }
            case "crossings" -> crossings(player);
            case "scans" -> scans(player, request.getProperty("label"), Integer.parseInt(request.getProperty("readings")), Integer.parseInt(request.getProperty("range", "10")));
            case "peaceful" -> world.setDifficulty(Difficulty.PEACEFUL);
            case "hold" -> { // moves a carried item into the hand
                var inventory = player.getInventory(); int at = -1; for (int i = 0; i < 36; i++) if (inventory.getItem(i) != null && request.getProperty("key").equals(core().getArtifactItemStorage().readStorageKey(inventory.getItem(i)))) at = i;
                require(at >= 0, "Not carried: " + request.getProperty("key")); var moved = inventory.getItem(at); inventory.setItem(at, null); put(player, EquipmentSlot.HAND, moved);
            }
            case "table" -> { world.getBlockAt(2, 64, 0).setType(Material.ENCHANTING_TABLE); player.setLevel(30); }
            case "table-fill" -> {
                require(player.getOpenInventory().getTopInventory() instanceof EnchantingInventory, "Enchanting table is not open");
                var table = (EnchantingInventory) player.getOpenInventory().getTopInventory();
                table.setSecondary(new ItemStack(Material.LAPIS_LAZULI, 3)); table.setItem(new ItemStack(Material.DIAMOND_SWORD));
            }
            case "table-read" -> { var table = (EnchantingInventory) player.getOpenInventory().getTopInventory();
                var row = new LinkedHashMap<String, Object>(); row.put("after", enchants(table.getItem())); track("enchanted", row, table.getItem()); notes.put("enchanted", row); }
            case "rename" -> { // an anvil name plus a line another plugin added
                var held = player.getInventory().getItemInMainHand(); var meta = held.getItemMeta(); meta.setDisplayName(request.getProperty("name"));
                var lore = new ArrayList<>(meta.getLore()); lore.add("§aKept by another plugin"); meta.setLore(lore); held.setItemMeta(meta); player.getInventory().setItemInMainHand(held);
                var artifact = core().getEquipmentAbilities().mainHand(player); core().getArtifactItemStorage().refreshCarried(player.getUniqueId(), artifact);
            }
            case "wear" -> { // damage and enchant the held item, then remember what must not change
                var held = player.getInventory().getItemInMainHand(); var meta = held.getItemMeta(); ((Damageable) meta).setDamage(37);
                meta.addEnchant(org.bukkit.enchantments.Enchantment.UNBREAKING, 2, false); held.setItemMeta(meta); player.getInventory().setItemInMainHand(held);
            }
            case "history" -> { // writes the combat past that awakening and convergence require: shows the transition, not that play leads to it
                var artifact = core().getEquipmentAbilities().mainHand(player); var rep = artifact.getItemReputation(); artifact.setArchetypePath("ravager");
                rep.setBrutality(40); rep.setPrecision(30); rep.setConsistency(30); rep.setKills(30); rep.setBossKills(2);
                for (int i = 0; i < 6; i++) { artifact.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.MULTIKILL_CHAIN);
                    artifact.getMemory().record(obtuseloot.memory.ArtifactMemoryEvent.PRECISION_STREAK); artifact.addNotableEvent("probe-event-" + i); }
                core().getArtifactManager().saveItem(artifact);
            }
            case "arena" -> { // a walled lane at night, an ordinary weapon and OP for /ol convert
                role = "fights"; double x = Double.parseDouble(request.getProperty("x")); int at = (int) Math.floor(x); boolean armored = Boolean.parseBoolean(request.getProperty("armor"));
                for (var rule : List.of(GameRules.KEEP_INVENTORY, GameRules.IMMEDIATE_RESPAWN)) world.setGameRule(rule, true);
                for (var rule : List.of(GameRules.SPAWN_MOBS, GameRules.ADVANCE_TIME, GameRules.ADVANCE_WEATHER, GameRules.MOB_GRIEFING)) world.setGameRule(rule, false);
                world.setGameRule(GameRules.RESPAWN_RADIUS, 0); world.setTime(18000); world.setDifficulty(Difficulty.NORMAL); platform(world, at - 13, at + 13);
                for (int dx = -13; dx <= 13; dx++) for (int z = -4; z <= 4; z++) for (int y = 64; y <= 66; y++) if (Math.abs(dx) == 13 || Math.abs(z) == 4) world.getBlockAt(at + dx, y, z).setType(Material.STONE);
                var home = new Location(world, x, 64, .5, -90, 0); player.getInventory().clear(); player.setGameMode(GameMode.SURVIVAL); player.setRespawnLocation(home, true); player.teleport(home);
                if (armored) player.getInventory().setArmorContents(new ItemStack[]{new ItemStack(Material.IRON_BOOTS), new ItemStack(Material.IRON_LEGGINGS), new ItemStack(Material.IRON_CHESTPLATE), new ItemStack(Material.IRON_HELMET)});
                put(player, EquipmentSlot.HAND, new ItemStack(Material.valueOf(request.getProperty("weapon")))); player.setOp(true);
            }
            case "own" -> { player.setOp(false); items.put("fighter:" + player.getName(), core().getArtifactManager().resolveByStorageKey(core().getArtifactItemStorage().readStorageKey(player.getInventory().getItemInMainHand()))); }
            case "wave" -> { // rest, then enemies on both sides, or a boss
                world.getNearbyEntities(player.getLocation(), 30, 20, 30, e -> e instanceof Monster || e instanceof Item || e instanceof AbstractArrow).forEach(Entity::remove);
                player.setHealth(player.getAttribute(Attribute.MAX_HEALTH).getValue()); player.setFoodLevel(20); player.setSaturation(5);
                var held = player.getInventory().getItemInMainHand(); if (held.getType() == Material.BOW) player.getInventory().setItem(9, new ItemStack(Material.ARROW, 64));
                var meta = held.getItemMeta(); ((Damageable) meta).setDamage(0); held.setItemMeta(meta); player.getInventory().setItemInMainHand(held);
                double near = Double.parseDouble(request.getProperty("near", "4")); var ids = new ArrayList<Integer>(); String boss = request.getProperty("boss");
                if (boss != null) { var mob = (LivingEntity) world.spawnEntity(new Location(world, player.getLocation().getX() + 2, 64, .5, 90, 0), EntityType.valueOf(boss)); mob.setAI(false); mob.setHealth(30); ids.add(mob.getEntityId()); }
                else for (int i = 0; i < Integer.parseInt(request.getProperty("count")); i++) {
                    double side = near > 5 || i % 2 == 0 ? 1 : -1, x = Math.max(player.getRespawnLocation().getX() - 12, Math.min(player.getRespawnLocation().getX() + 12, player.getLocation().getX() + side * (near + i * .7)));
                    ids.add(world.spawn(new Location(world, x, 64, .5), Zombie.class, z -> { z.setAdult(); z.setShouldBurnInDay(false); z.setCanPickupItems(false); z.getEquipment().clear(); z.setTarget(player); }).getEntityId());
                }
                notes.put("wave:" + player.getName(), ids);
            }
            case "kill" -> { // an ordinary melee kill, credited to the player by the server
                var victim = world.spawn(player.getLocation().add(0, 0, 1.5), org.bukkit.entity.Cow.class, cow -> { cow.setAI(false); cow.setHealth(1); });
                player.attack(victim);
            }
            case "block" -> world.getBlockAt(2, Integer.parseInt(request.getProperty("y", "64")), 0).setBlockData(Bukkit.createBlockData(request.getProperty("data")), false);
            case "op" -> player.setOp(true);
            case "has" -> notes.put("has", player.hasPermission(request.getProperty("permission")));
            case "mode" -> player.setGameMode(GameMode.valueOf(request.getProperty("mode")));
            case "invisible" -> player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 2000, 0, false, false));
            case "hide" -> player.hidePlayer(this, Bukkit.getPlayerExact(request.getProperty("other")));
            case "visible" -> player.removePotionEffect(PotionEffectType.INVISIBILITY); // undoes "invisible" before the two thousand ticks are over
            case "stand" -> { var stand = world.spawn(new Location(world, Double.parseDouble(request.getProperty("x", "2.5")), 64, Double.parseDouble(request.getProperty("z", "0.5"))),
                    org.bukkit.entity.ArmorStand.class); stands.put(request.getProperty("name", "stand"), stand); // an armour stand on the lane: something that is not alive and that a blast of the game's breaks
                // Added 2026-12-29 for round 23: one that bows its head, has arms, or is somebody's machinery.
                if (request.getProperty("bows") != null) stand.setHeadPose(new org.bukkit.util.EulerAngle(Math.toRadians(Double.parseDouble(request.getProperty("bows"))), 0, 0));
                if (Boolean.parseBoolean(request.getProperty("arms"))) stand.setArms(true); if (Boolean.parseBoolean(request.getProperty("marker"))) stand.setMarker(true);
                if (Boolean.parseBoolean(request.getProperty("unseen"))) stand.setVisible(false); if (Boolean.parseBoolean(request.getProperty("unhurt"))) stand.setInvulnerable(true); }
            // Added 2026-12-29 for round 23. The stands made here are taken away; one is arranged anew, as somebody else's plugin would, or is given something to hold, as a hand would.
            // A pool in the lane, five blocks deep, its water's edge level with the floor, with a floor and walls of its own (there is air under the lane); or all of it put back.
            case "pool" -> { boolean fill = !Boolean.parseBoolean(request.getProperty("gone")); int from = Integer.parseInt(request.getProperty("from")), to = Integer.parseInt(request.getProperty("to"));
                for (int x = from - 1; x <= to + 1; x++) for (int z = -4; z <= 4; z++) for (int y = 58; y <= 63; y++) { boolean lane = y == 63 && Math.abs(z) < 4, water = y > 58 && Math.abs(z) < 4 && x >= from && x <= to;
                    world.getBlockAt(x, y, z).setType(fill ? water ? Material.WATER : Material.STONE : lane ? Material.STONE : Material.AIR, false); } }
            // The way to another world, lying in the pool: whatever touches it goes there at once.
            case "gate" -> world.getBlockAt(Integer.parseInt(request.getProperty("x")), 63, 0).setType(Boolean.parseBoolean(request.getProperty("gone")) ? Material.WATER : Material.END_PORTAL, false);
            // A boat with the plugin's mark on it that the plugin did not just make, as a portal leaves one behind.
            // Round 24, added 2026-12-30 before its first run: a lit block of TNT that goes off at once, or a blast that no creature and no thing makes, as a bed's in the Nether is. What stood around it is noted first, and "heal" sets it back.
            case "blast" -> { var at = new Location(world, Double.parseDouble(request.getProperty("x")), Double.parseDouble(request.getProperty("y", "64")), Double.parseDouble(request.getProperty("z", "0.5")));
                for (int x = -8; x <= 8; x++) for (int y = -8; y <= 8; y++) for (int z = -8; z <= 8; z++) { var block = at.getBlock().getRelative(x, y, z); scars.putIfAbsent(block.getLocation(), block.getBlockData()); }
                if (Boolean.parseBoolean(request.getProperty("tnt"))) world.spawn(at, org.bukkit.entity.TNTPrimed.class, tnt -> tnt.setFuseTicks(1)); else world.createExplosion(at, 3, false, true); }
            case "plain" -> { for (int x = -17; x <= 17; x++) for (int z = -17; z <= 17; z++) if (x < -6 || Math.abs(z) > 3) world.getBlockAt(x, 63, z).setType(Boolean.parseBoolean(request.getProperty("gone")) ? Material.AIR : Material.GRASS_BLOCK); } // grass about the lane, as high as it
            case "heal" -> { scars.forEach((where, was) -> where.getBlock().setBlockData(was, false)); scars.clear(); }
            case "unstray" -> Bukkit.getWorlds().forEach(every -> every.getEntitiesByClass(org.bukkit.entity.Boat.class).forEach(Entity::remove));
            case "stray" -> world.spawn(new Location(world, Double.parseDouble(request.getProperty("x")), 64, .5), org.bukkit.entity.boat.OakBoat.class, boat -> { if (Boolean.parseBoolean(request.getProperty("marked")))
                boat.getPersistentDataContainer().set(new org.bukkit.NamespacedKey("obtuseloot", "skiff"), org.bukkit.persistence.PersistentDataType.BYTE, (byte) 1); });
            // 2026-12-30: looked for in the world. One made in an earlier scenario is another object once its chunk was unloaded and loaded again, and the first whole run left such a one in the lane.
            case "unstand" -> { world.getEntitiesByClass(ArmorStand.class).stream().filter(stand -> !stand.getPersistentDataContainer().has(new NamespacedKey("obtuseloot", "dot"))).forEach(Entity::remove); stands.clear(); }
            case "arrange" -> { var stand = stands.get(request.getProperty("name"));
                if (request.getProperty("bows") != null) stand.setHeadPose(new org.bukkit.util.EulerAngle(Math.toRadians(Double.parseDouble(request.getProperty("bows"))), 0, 0));
                if (request.getProperty("holds") != null) stand.getEquipment().setItemInMainHand(new ItemStack(Material.valueOf(request.getProperty("holds")))); }
            // Added 2026-12-29 for round 23. Another plugin that lets no animal be put in the mood, or no pet sit or get up.
            case "hung" -> { player.getPersistentDataContainer().set(new org.bukkit.NamespacedKey("obtuseloot", "hover"), org.bukkit.persistence.PersistentDataType.STRING, "false;false;0.1"); // as Stage.hover writes it
                player.setAllowFlight(true); player.setFlying(true); player.setFlySpeed(0); }
            case "unplaced" -> unplaced = Boolean.parseBoolean(request.getProperty("value"));
            case "minds" -> mobs.get(request.getProperty("name")).setAware(Boolean.parseBoolean(request.getProperty("value"))); // whether it decides for itself from now on
            case "unloved" -> unloved = Boolean.parseBoolean(request.getProperty("value"));
            // Added 2026-12-29 for round 23: a plugin that guards one creature or stand, and listens only for a hand at a spot on it.
            case "untouched" -> { var guarded = request.getProperty("mob") != null ? mobs.get(request.getProperty("mob")).getUniqueId() : stands.get(request.getProperty("stand")).getUniqueId();
                if (Boolean.parseBoolean(request.getProperty("value"))) untouched.add(guarded); else untouched.remove(guarded); }
            case "unsettled" -> unsettled = Boolean.parseBoolean(request.getProperty("value"));
            case "console" -> notes.put("console", Bukkit.dispatchCommand(Bukkit.getConsoleSender(), request.getProperty("command")));
            case "wanderer" -> { // an animal that always wants to be somewhere else, as one that has just begun to stroll does
                var mob = mobs.get(request.getProperty("name")); var to = new Location(world, Double.parseDouble(request.getProperty("x")), 64, Double.parseDouble(request.getProperty("z", "0.5")));
                var key = com.destroystokyo.paper.entity.ai.GoalKey.of(Mob.class, new NamespacedKey(this, "wanderer"));
                Bukkit.getMobGoals().addGoal(mob, 5, new com.destroystokyo.paper.entity.ai.Goal<Mob>() {
                    @Override public boolean shouldActivate() { return true; }
                    @Override public boolean shouldStayActive() { return mob.getPathfinder().hasPath(); }
                    @Override public void start() { mob.getPathfinder().moveTo(to, 1.0); }
                    @Override public com.destroystokyo.paper.entity.ai.GoalKey<Mob> getKey() { return key; }
                    @Override public EnumSet<com.destroystokyo.paper.entity.ai.GoalType> getTypes() { return EnumSet.of(com.destroystokyo.paper.entity.ai.GoalType.MOVE); }
                });
            }
            case "permit" -> { var attachment = permissions.get(player.getUniqueId());
                if (attachment == null || attachment.getPermissible() != player) permissions.put(player.getUniqueId(), attachment = player.addAttachment(this));
                attachment.setPermission(request.getProperty("node") != null ? request.getProperty("node") : "obtuseloot.ability." + request.getProperty("ability"), Boolean.parseBoolean(request.getProperty("value"))); }
            case "hits" -> hits(player, request.getProperty("label"));
            case "switches" -> switches(player);
            case "saves" -> saves(request.getProperty("label"));
            case "watch" -> { // from here on: who was asked what, what a watching plugin saw, and what the server announced to the players
                watching = true; seen.clear(); settled.clear(); moves.clear(); questions.clear(); lastFlight.clear(); lastScale.clear();
                notes.put("watch", seen); notes.put("watchTotals", totals); notes.put("settled", settled); notes.put("moves", moves);
            }
            case "guards" -> notes.put("guards", guards());
            case "veto" -> { if (Boolean.parseBoolean(request.getProperty("value"))) vetoed.add(player.getName()); else vetoed.remove(player.getName()); }
            // R13-22 (2026-12-27): falls do not hurt this player, as where a guard makes landings harmless
            // Added 2026-12-27 for R13-33: slow falling as a potion gives it (not ambient, with its particles), for that many ticks.
            case "slowfall" -> player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, Integer.parseInt(request.getProperty("ticks")), 0, false, true, true));
            // Added 2026-12-27 for R13-34: as a plugin that takes the rise out of every speed this player is sent, without refusing it.
            case "flat" -> { if (Boolean.parseBoolean(request.getProperty("value"))) flattened.add(player.getName()); else flattened.remove(player.getName()); }
            // Added 2026-12-27 for R13-43: the server's own push by another thing, 0.2 upward, once a tick for some ticks, as a perched dragon's wing gives whoever is near. Nobody tells the pushed player's game.
            case "wing" -> wing(player, mobs.get(request.getProperty("by")), Integer.parseInt(request.getProperty("ticks", "6")));
            // Added 2026-12-28 for round 19. Another plugin that lets nothing be dyed, or no farmland get wet; one that has its own place for whoever dies; a bed of the player's own.
            case "undyed" -> undyed = Boolean.parseBoolean(request.getProperty("value"));
            case "unwetted" -> unwetted = Boolean.parseBoolean(request.getProperty("value"));
            case "elsewhere" -> { var places = Boolean.parseBoolean(request.getProperty("early")) ? earlier : elsewhere; // early: said at the ordinary priority, before most plugins are heard (added after a review)
                if (request.getProperty("x") == null) places.remove(player.getName()); else places.put(player.getName(), new Location(world, Double.parseDouble(request.getProperty("x")), 64, .5, -90, 0)); }
            // Added 2026-12-28 after a review of round 19: a plugin that does the respawning itself for whoever dies, a tick after the death, as one that skips the death screen does.
            case "respawns" -> { if (Boolean.parseBoolean(request.getProperty("value"))) respawns.add(player.getName()); else respawns.remove(player.getName()); }
            case "bed" -> player.setRespawnLocation(request.getProperty("x") == null ? null : new Location(world, Double.parseDouble(request.getProperty("x")), 64, .5), true);
            // Added 2026-12-29 for round 20. Another plugin that lets no bell be rung, or nobody be seated on a display; and how long the player has gone without sleep.
            case "unrung" -> unrung = Boolean.parseBoolean(request.getProperty("value"));
            case "unseated" -> unseated = Boolean.parseBoolean(request.getProperty("value"));
            // Added 2026-12-29 for round 21. Another plugin that lets no creature be kept young or let grow.
            case "unkept" -> unkept = Boolean.parseBoolean(request.getProperty("value"));
            case "age" -> ((org.bukkit.entity.Ageable) mobs.get(request.getProperty("name"))).setAge(Integer.parseInt(request.getProperty("ticks"))); // below nought: so many ticks from grown
            case "awake" -> player.setStatistic(org.bukkit.Statistic.TIME_SINCE_REST, Integer.parseInt(request.getProperty("ticks")));
            case "revived" -> { if (Boolean.parseBoolean(request.getProperty("value"))) revived.add(player.getName()); else revived.remove(player.getName()); } // the four below added 2027-01-02 for round 30
            case "unsent" -> { if (Boolean.parseBoolean(request.getProperty("value"))) unsent.add(player.getName()); else unsent.remove(player.getName()); }
            case "effect" -> player.addPotionEffect(new PotionEffect(java.util.Objects.requireNonNull(org.bukkit.Registry.EFFECT.get(NamespacedKey.minecraft(request.getProperty("type")))), 100, 0));
            case "restart-only" -> restartOnly(request.getProperty("one-in"), Integer.parseInt(request.getProperty("reloads")));
            case "undying" -> { if (Boolean.parseBoolean(request.getProperty("value"))) undying.add(player.getName()); else undying.remove(player.getName()); } // added 2026-12-27 for round 14
            case "mount" -> mobs.get(request.getProperty("name")).addPassenger(player); // added 2026-12-27 for round 14: the player rides that creature
            case "border" -> { // added 2026-12-27 for round 14: a border of some other plugin's, shown to this player alone, or taken away again
                if (Boolean.parseBoolean(request.getProperty("value"))) { var theirs = Bukkit.createWorldBorder(); theirs.setCenter(player.getLocation()); theirs.setSize(2000); theirs.setWarningDistance(7);
                    foreign.put(player.getUniqueId(), theirs); player.setWorldBorder(theirs); }
                else { foreign.remove(player.getUniqueId()); player.setWorldBorder(null); }
            }
            // Added 2026-12-28 for round 16: whether the world shows a locator bar; a creature set somewhere else; a wall across the lane, three high and three wide.
            case "bar" -> world.setGameRule(GameRules.LOCATOR_BAR, Boolean.parseBoolean(request.getProperty("value")));
            case "shift" -> { var to = new Location(world, Double.parseDouble(request.getProperty("x")), Double.parseDouble(request.getProperty("y", "64")), Double.parseDouble(request.getProperty("z", "0.5")));
                // Added 2026-12-30: the calves born in a check, which no request ever named.
                if (request.getProperty("name").equals("calves")) world.getEntitiesByClass(Cow.class).stream().filter(cow -> !cow.isAdult()).forEach(cow -> { cow.setAware(false); cow.teleport(to); });
                else mobs.get(request.getProperty("name")).teleport(to); }
            case "wall" -> { var data = Bukkit.createBlockData(request.getProperty("data"));
                for (int x = Integer.parseInt(request.getProperty("from")); x <= Integer.parseInt(request.getProperty("to")); x++) for (int y = 64; y <= 66; y++) for (int z = -1; z <= 1; z++) world.getBlockAt(x, y, z).setBlockData(data, false); }
            case "nofall" -> { if (Boolean.parseBoolean(request.getProperty("value"))) unhurtByFalls.add(player.getName()); else unhurtByFalls.remove(player.getName()); }
            case "trial" -> { core().getLocalEcosystem().passOneIn(Integer.parseInt(request.getProperty("one-in"))); notes.put("trial", core().getLocalEcosystem().passOneIn()); }
            case "watched" -> { // added 2026-12-31: how many of this player's occasions the plugin is still watching, read from its own list
                var ecosystem = core().getLocalEcosystem(); var of = ecosystem.getClass().getDeclaredMethod("fortunes"); of.setAccessible(true); var fortunes = of.invoke(ecosystem);
                var open = fortunes.getClass().getDeclaredField("open"); open.setAccessible(true); var mine = (Collection<?>) ((Map<?, ?>) open.get(fortunes)).get(player.getUniqueId()); notes.put("watched", mine == null ? 0 : mine.size());
                // From what health the first of them counts what is lost.
                if (mine != null && !mine.isEmpty()) { var first = mine.iterator().next(); var before = first.getClass().getDeclaredField("before"); before.setAccessible(true); var stood = before.get(first); var health = stood.getClass().getMethod("health"); health.setAccessible(true);
                    notes.put("stood", health.invoke(stood)); } }
            case "claim" -> notes.put("claim", claim(world, request));
            case "gp" -> { // one of GriefPrevention's own settings, as its config.yml would set it
                var gp = Bukkit.getPluginManager().getPlugin("GriefPrevention"); var field = gp.getClass().getField(request.getProperty("field")); boolean was = field.getBoolean(gp);
                field.setBoolean(gp, Boolean.parseBoolean(request.getProperty("value"))); notes.put("gp:" + request.getProperty("field"), List.of(was, field.getBoolean(gp)));
            }
            case "gpmode" -> { // added 2026-12-28 for G13: GriefPrevention's rule for who builds where in this world, as Claims.Mode in its config.yml would set it
                var gp = Bukkit.getPluginManager().getPlugin("GriefPrevention");
                @SuppressWarnings("unchecked") var modes = (java.util.Map<World, Object>) gp.getClass().getField("config_claims_worldModes").get(gp); Object was = modes.get(world);
                for (Object mode : Class.forName("me.ryanhamshire.GriefPrevention.ClaimsMode", true, gp.getClass().getClassLoader()).getEnumConstants()) if (mode.toString().equals(request.getProperty("value"))) modes.put(world, mode);
                notes.put("gpmode", List.of(String.valueOf(was), String.valueOf(modes.get(world))));
            }
            case "protection" -> protection(request);
            // Added 2026-12-26 for the checks of round 7's new abilities (N7-1 to N7-12).
            case "read" -> notes.put("read", world.getBlockAt(Integer.parseInt(request.getProperty("x")), Integer.parseInt(request.getProperty("y", "64")), Integer.parseInt(request.getProperty("z", "0"))).getBlockData().getAsString());
            case "arrow" -> { // a full-speed arrow of that creature's, along the lane toward lower x, as a skeleton at that distance would send it
                var from = new Location(world, Double.parseDouble(request.getProperty("x")), Double.parseDouble(request.getProperty("y", "65.3")), Double.parseDouble(request.getProperty("z", "0.5")));
                var arrow = world.spawnArrow(from, new org.bukkit.util.Vector(-1, 0.02, 0), 1.6f, 0f); arrow.setShooter(mobs.get(request.getProperty("by"))); arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
                notes.put("arrow", arrow.getEntityId());
            }
            case "soil" -> { // N7-9: what the server's own "dirt" tag holds, and whether the block at a place is in it
                var block = world.getBlockAt(Integer.parseInt(request.getProperty("x")), Integer.parseInt(request.getProperty("y", "63")), Integer.parseInt(request.getProperty("z", "0")));
                var row = new LinkedHashMap<String, Object>(); row.put("block", block.getType().name()); row.put("tagged", org.bukkit.Tag.DIRT.isTagged(block.getType()));
                row.put("tag", org.bukkit.Tag.DIRT.getValues().stream().map(Enum::name).sorted().toList()); row.put("bonds", obtuseloot.abilities.verbs.Bonds.live() != null); notes.put("soil", row);
            }
            case "scan" -> { // N7-9: the plugin's own look over the world, once, where the player stands; what each ability made of it
                var chunk = player.getLocation().getChunk(); var service = core().getEquipmentAbilities(); var token = service.capture(player, AbilityInput.event());
                var runtime = AbilityRuntimeContext.chunkAware(AbilitySource.CHUNK_WORLD_SCAN, chunk.getChunkKey(), true, chunk.getWorld().getName(), chunk.getWorld().getEnvironment().name());
                var result = service.dispatch(player, token, AbilityTrigger.ON_WORLD_SCAN, 1.0D, AbilitySource.CHUNK_WORLD_SCAN.id(), runtime, new org.bukkit.event.player.PlayerMoveEvent(player, player.getLocation(), player.getLocation()));
                var statuses = new TreeMap<String, Integer>();
                for (var execution : result.executions()) statuses.merge(execution.status().name() + (execution.suppressionReason() == null ? "" : ":" + execution.suppressionReason()), 1, Integer::sum);
                notes.put("scan", statuses);
            }
            case "strike" -> mobs.get(request.getProperty("by")).attack(player); // the creature's own blow, by the game's rules
            case "loose" -> { // something lying about that nobody picks up
                var item = world.dropItem(new Location(world, Double.parseDouble(request.getProperty("x")), 64.1, Double.parseDouble(request.getProperty("z", "0.5"))), new ItemStack(Material.valueOf(request.getProperty("type", "DIAMOND"))));
                item.setVelocity(new org.bukkit.util.Vector(0, 0, 0)); item.setPickupDelay(32767); notes.put("loose", item.getEntityId());
            }
            case "snapshot" -> { }
            case "finish" -> { record = true; getServer().shutdown(); }
            default -> throw new AssertionError("Unknown request " + action);
        }
    }
    private Artifact fixture(Player player, Properties request) {
        // Extra abilities are fine unless they fire during the scenario: every ability of an item shares one recovery.
        var abilities = Set.of(request.getProperty("abilities").split(",")); var interfering = new HashSet<>(Set.of("engineering.redstone_sympathy",
                "survival.weather_omen", "social.witness_imprint", "precision.material_insight", "mobility.fleetfoot")); interfering.removeAll(abilities); String gene = request.getProperty("trait");
        var registry = core().getItemAbilityManager().registry(); int tries = 0;
        // Grants from here outrank LuckPerms, so with it installed the ordinary defaults and its own entries decide.
        if (!getServer().getPluginManager().isPluginEnabled("LuckPerms")) {
            var attachment = permissions.get(player.getUniqueId());
            if (attachment == null || attachment.getPermissible() != player) permissions.put(player.getUniqueId(), attachment = player.addAttachment(this));
            for (var id : abilities) attachment.setPermission("obtuseloot.ability." + id, true);
        }
        for (var archetype : request.getProperty("slot", "HAND").equals("FEET") ? BOOTS : HELD) for (int i = 0; i < 1500; i++) {
            tries++; var item = new Artifact(player.getUniqueId(), archetype); item.setArtifactStorageKey(ArtifactStorageKeys.create());
            new ArtifactSeedFactory().applySeedProfile(item, seed--); item.setLatentLineage("lineage-" + ArtifactStorageKeys.itemId(item.getArtifactStorageKey()));
            var traits = new EnumMap<>(item.getGenome().traits());
            if (gene != null) traits.put(GenomeTrait.valueOf(gene), Double.parseDouble(request.getProperty("gene", "0")));
            item.setGenome(new ArtifactGenome(item.getArtifactSeed(), traits)); core().getArtifactManager().registerItem(item);
            var live = core().getItemAbilityManager().equippedDefinitions(player.getUniqueId(), item).stream()
                    .filter(d -> registry.registrationById(d.id()) != null && (registry.registrationById(d.id()).liveEffect() != null || d.id().equals("mobility.fleetfoot")))
                    .map(AbilityDefinition::id).collect(Collectors.toSet());
            if (!live.containsAll(abilities) || !Collections.disjoint(live, interfering)) continue;
            item.setNaming(obtuseloot.names.ArtifactNameResolver.initialize(item));
            items.put(request.getProperty("item", role), item); notes.put("fixture:" + request.getProperty("item", role), archetype.id() + " after " + tries); return item;
        }
        throw new AssertionError("No fixture with " + abilities + " after " + tries);
    }
    /** An item with exactly these abilities and middling genes, so that each does what the catalog says by default. */
    private Artifact deed(Player player, Properties request) throws Exception {
        var item = new Artifact(player.getUniqueId(), EquipmentArchetype.fromId(request.getProperty("type", "iron_pickaxe")));
        item.setArtifactStorageKey(ArtifactStorageKeys.create()); new ArtifactSeedFactory().applySeedProfile(item, seed--);
        item.setLatentLineage("lineage-" + ArtifactStorageKeys.itemId(item.getArtifactStorageKey()));
        var traits = new EnumMap<GenomeTrait, Double>(GenomeTrait.class); for (var trait : GenomeTrait.values()) traits.put(trait, .5);
        item.setGenome(new ArtifactGenome(item.getArtifactSeed(), traits));
        var entry = StoredAbilities.class.getDeclaredMethod("entry", AbilityTemplate.class); entry.setAccessible(true);
        var entries = new ArrayList<StoredAbilities.Entry>(); var catalog = core().getItemAbilityManager().registry();
        for (var id : request.getProperty("abilities").split(",")) entries.add((StoredAbilities.Entry) entry.invoke(null, Objects.requireNonNull(catalog.templateById(id), id)));
        item.setAbilities(new StoredAbilities("probe", entries)); item.setNaming(obtuseloot.names.ArtifactNameResolver.initialize(item));
        core().getArtifactManager().registerItem(item); items.put(request.getProperty("item", role), item); return item;
    }
    private final Map<String, Mob> mobs = new LinkedHashMap<>();
    private final Map<Location, org.bukkit.block.data.BlockData> scars = new LinkedHashMap<>(); // round 24
    private final List<List<Object>> births = new ArrayList<>(); // round 24: what display came into the world, and how tall it was then
    @EventHandler public void born(com.destroystokyo.paper.event.entity.EntityAddToWorldEvent event) { if (event.getEntity() instanceof org.bukkit.entity.Display shown) births.add(List.of(shown.getType().name(), shown.getTransformation().getScale().y())); }
    /** The border this probe gave a player, standing in for some other plugin's. */
    private final Map<java.util.UUID, org.bukkit.WorldBorder> foreign = new java.util.HashMap<>();
    private final Map<String, org.bukkit.entity.ArmorStand> stands = new LinkedHashMap<>();
    private static final List<String> READ = List.of("step_height", "water_movement_efficiency", "block_interaction_range", "sneaking_speed", "oxygen_bonus",
            "submerged_mining_speed", "movement_efficiency", "gravity", "friction_modifier", "fall_damage_multiplier", // the last three added 2026-12-27 for round 14
            "camera_distance"); // added 2026-12-28 for round 18
    private Artifact sensing(Player player, String name, EquipmentSlot slot, String type, String... programs) throws Exception {
        var item = new Artifact(player.getUniqueId(), type != null ? EquipmentArchetype.fromId(type) : slot == EquipmentSlot.HAND ? EquipmentArchetype.IRON_PICKAXE : EquipmentArchetype.fromId(GEAR.get(slot).getKey().getKey()));
        item.setArtifactStorageKey(ArtifactStorageKeys.create()); new ArtifactSeedFactory().applySeedProfile(item, seed--);
        item.setLatentLineage("lineage-" + ArtifactStorageKeys.itemId(item.getArtifactStorageKey()));
        var entry = StoredAbilities.class.getDeclaredMethod("entry", AbilityTemplate.class, obtuseloot.abilities.sense.Sense.class); entry.setAccessible(true);
        var entries = new ArrayList<StoredAbilities.Entry>(); var catalog = core().getItemAbilityManager().registry();
        for (var program : programs) entries.add((StoredAbilities.Entry) entry.invoke(null, catalog.templateById("perception.sense"), obtuseloot.abilities.sense.Sense.parse(program)));
        item.setAbilities(new StoredAbilities("probe", entries)); item.setNaming(obtuseloot.names.ArtifactNameResolver.initialize(item));
        core().getArtifactManager().registerItem(item); items.put(name, item); return item;
    }
    private static final Map<EquipmentSlot, Material> GEAR = Map.of(EquipmentSlot.OFF_HAND, Material.SHIELD, EquipmentSlot.HEAD, Material.IRON_HELMET,
            EquipmentSlot.CHEST, Material.IRON_CHESTPLATE, EquipmentSlot.LEGS, Material.IRON_LEGGINGS, EquipmentSlot.FEET, Material.IRON_BOOTS, EquipmentSlot.HAND, Material.IRON_PICKAXE);
    // The move event of a crossing. It only books the search for four ticks later (see scans), so this is the cost of noticing a crossing.
    private void crossings(Player player) throws Exception {
        for (var slot : GEAR.keySet()) put(player, slot, stack(sensing(player, "crossing-" + slot, slot, null, "on_world_scan tell holder/near:diamond_ore[]:10.where",
                "on_world_scan tell holder/near:deepslate[axis=x]:10.where", "on_world_scan tell holder/near:deepslate[axis=z]:10.where")));
        for (int x = 5; x <= 26; x++) for (int z = -10; z <= 10; z++) for (int y = 54; y <= 62; y++) player.getWorld().getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData("minecraft:deepslate[axis=y]"), false);
        var nanos = new ArrayList<Long>(); var task = new org.bukkit.scheduler.BukkitTask[1]; var here = new Location(player.getWorld(), 15.5, 64, .5); var there = new Location(player.getWorld(), 16.5, 64, .5);
        task[0] = getServer().getScheduler().runTaskTimer(this, () -> {
            boolean out = nanos.size() % 2 == 0; long start = System.nanoTime();
            getServer().getPluginManager().callEvent(new org.bukkit.event.player.PlayerMoveEvent(player, out ? here : there, out ? there : here)); nanos.add(System.nanoTime() - start);
            if (nanos.size() == 140) { task[0].cancel(); notes.put("crossings", spread(nanos.subList(40, 140))); }
        }, 20, 1);
    }
    /**
     * What a crossing costs when its senses run. The move event above only books the search for four ticks later, so it
     * times no search; this times the call the booked task makes. Every item has one sense of its own with that many
     * readings: an item that has spoken rests as a whole, so one sense an item is the most a crossing can run, and a
     * sense two items share is answered once. The ground under the stone the player stands on is full of deepslate. The
     * first two readings ask for a state it does not have, so each of its blocks is read again; the next two ask for
     * the deepslate itself, which is all around and none of it in sight, so each gives up after its rays; the others
     * look for kinds that are not there. Nothing is found, so no item rests and every reading goes through its whole range. The plugin's own budget lets a holder's
     * items answer a scan three times in 1.2 seconds, so the calls are 1.5 seconds apart and each is a worst crossing;
     * "searched" is how many senses a call let run on average.
     */
    private static final List<String> ABSENT = List.of("diamond_ore", "emerald_ore", "gold_ore", "iron_ore", "coal_ore", "copper_ore", "redstone_ore", "lapis_ore",
            "ancient_debris", "obsidian", "amethyst_block", "sponge", "bookshelf", "pumpkin", "melon", "hay_block", "clay", "blue_ice", "cactus", "bamboo", "beacon", "spawner",
            "tnt", "cobweb", "slime_block", "honey_block", "sea_lantern", "prismarine", "purpur_block", "end_stone");
    private static final List<String> GROUND = List.of("deepslate[axis=x]", "deepslate[axis=z]", "deepslate[]", "deepslate[axis=y]");
    private void scans(Player player, String label, int readings, int range) throws Exception {
        var worn = new ArrayList<Artifact>();
        for (var slot : GEAR.keySet()) {
            var tell = new ArrayList<String>();
            for (int reading = 0; reading < readings; reading++)
                tell.add("holder/near:" + (reading < GROUND.size() ? GROUND.get(reading) : ABSENT.get((worn.size() * 7 + reading) % ABSENT.size()) + "[]") + ":" + range + ".where");
            var item = sensing(player, "scan-" + label + "-" + slot, slot, null, "on_world_scan tell " + String.join(" + ", tell));
            put(player, slot, stack(item)); worn.add(item);
        }
        for (int x = 5; x <= 26; x++) for (int z = -10; z <= 10; z++) for (int y = 54; y <= 62; y++) player.getWorld().getBlockAt(x, y, z).setBlockData(Bukkit.createBlockData("minecraft:deepslate[axis=y]"), false);
        var nanos = new ArrayList<Long>(); var statuses = new TreeMap<String, Integer>(); var task = new org.bukkit.scheduler.BukkitTask[1];
        var here = new Location(player.getWorld(), 15.5, 64, .5); var there = new Location(player.getWorld(), 16.5, 64, .5); var service = core().getEquipmentAbilities();
        task[0] = getServer().getScheduler().runTaskTimer(this, () -> {
            var chunk = player.getLocation().getChunk(); var token = service.capture(player, AbilityInput.event());
            var runtime = AbilityRuntimeContext.chunkAware(AbilitySource.CHUNK_WORLD_SCAN, chunk.getChunkKey(), true, chunk.getWorld().getName(), chunk.getWorld().getEnvironment().name());
            long start = System.nanoTime();
            var result = service.dispatch(player, token, AbilityTrigger.ON_WORLD_SCAN, 1.0D, AbilitySource.CHUNK_WORLD_SCAN.id(), runtime, new org.bukkit.event.player.PlayerMoveEvent(player, here, there));
            nanos.add(System.nanoTime() - start);
            if (nanos.size() > 4) for (var execution : result.executions()) statuses.merge(execution.status().name() + (execution.suppressionReason() == null ? "" : ":" + execution.suppressionReason()), 1, Integer::sum);
            if (nanos.size() == 24) { task[0].cancel(); var note = new TreeMap<String, Object>(spread(nanos.subList(4, 24)));
                note.put("readingsEach", readings); note.put("range", range); note.put("statuses", statuses);
                note.put("searched", statuses.entrySet().stream().filter(entry -> !entry.getKey().startsWith("SUPPRESSED")).mapToInt(Map.Entry::getValue).sum() / 20.0); notes.put("scans:" + label, note); }
        }, 20, 30);
    }
    // One melee hit per tick for seven seconds; only the attack call is timed.
    private void hits(Player player, String label) {
        var target = player.getWorld().spawn(player.getLocation().add(2, 0, 0), Cow.class, cow -> { cow.setAI(false); cow.setSilent(true);
            cow.getAttribute(Attribute.MAX_HEALTH).setBaseValue(1024); cow.setHealth(1024); cow.getAttribute(Attribute.KNOCKBACK_RESISTANCE).setBaseValue(1); });
        var nanos = new ArrayList<Long>(); var task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = getServer().getScheduler().runTaskTimer(this, () -> {
            target.setNoDamageTicks(0); target.setHealth(1024); long start = System.nanoTime(); player.attack(target); nanos.add(System.nanoTime() - start);
            if (nanos.size() == 140) { task[0].cancel(); target.remove(); notes.put("hits:" + label, spread(nanos.subList(40, 140))); }
        }, 1, 1);
    }
    private void switches(Player player) {
        var nanos = new ArrayList<Long>(); var task = new org.bukkit.scheduler.BukkitTask[1]; var holder = player.getInventory();
        holder.setItem(0, stack(items.get("cost"))); holder.setItem(1, stack(items.get("cost-b")));
        task[0] = getServer().getScheduler().runTaskTimer(this, () -> {
            holder.setHeldItemSlot(nanos.size() % 2); long start = System.nanoTime(); core().getEquipmentAbilities().reconcile(player); nanos.add(System.nanoTime() - start);
            if (nanos.size() == 140) { task[0].cancel(); holder.setHeldItemSlot(0); notes.put("switches", spread(nanos.subList(40, 140))); }
        }, 1, 1);
    }
    /**
     * How long one periodic save holds the server: the four calls of {@code EngineScheduler.startAutosaveTask}, in its
     * order, timed here on the main thread as the plugin runs them.
     */
    private void saves(String label) {
        long start = System.nanoTime(); core().getArtifactManager().saveAll();
        long items = System.nanoTime(); core().getReputationManager().saveAll();
        long reputations = System.nanoTime(); core().getLocalEcosystem().save();
        long ecology = System.nanoTime(); core().saveEvolutionState();
        long end = System.nanoTime();
        var took = new java.util.LinkedHashMap<String, Object>();
        took.put("totalMillis", (end - start) / 1e6); took.put("itemsMillis", (items - start) / 1e6);
        took.put("reputationsMillis", (reputations - items) / 1e6); took.put("ecologyMillis", (ecology - reputations) / 1e6);
        took.put("evolutionMillis", (end - ecology) / 1e6); took.put("mainThread", getServer().isPrimaryThread());
        took.put("holders", core().getArtifactManager().getLoadedArtifacts().size()); took.put("itemProfiles", core().getArtifactManager().cachedItemProfiles());
        notes.put("saves:" + label, took);
    }
    private Map<String, Object> spread(List<Long> nanos) {
        var sorted = nanos.stream().sorted().toList(); int n = sorted.size();
        return Map.of("samples", n, "medianMicros", sorted.get(n / 2) / 1000.0, "p95Micros", sorted.get((int) (n * .95)) / 1000.0, "maxMicros", sorted.getLast() / 1000.0);
    }

    // ---- guards and announced movement: README G1 to G6 and P1 to P8 ----
    private boolean watching;
    private final Map<String, Map<String, Integer>> seen = new TreeMap<>(), totals = new TreeMap<>();
    private final List<Map<String, Object>> settled = new ArrayList<>(), moves = new ArrayList<>();
    private final Set<Event> questions = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Map<UUID, String> lastFlight = new HashMap<>(); private final Map<UUID, Double> lastScale = new HashMap<>();
    private void tally(Player by, String what) {
        if (watching) for (var into : List.of(seen, totals)) into.computeIfAbsent(by.getName(), name -> new TreeMap<>()).merge(what, 1, Integer::sum);
    }
    /** A plugin that guards something in its own way: it answers the gate's own event with no for the players named. */
    private final Set<String> unhurtByFalls = new HashSet<>();
    private final Set<String> flattened = new HashSet<>();
    @EventHandler public void flatten(org.bukkit.event.player.PlayerVelocityEvent event) {
        if (flattened.contains(event.getPlayer().getName())) event.setVelocity(event.getVelocity().setY(0));
    }
    /** Another plugin that refuses a fall, late, as guards do. */
    @EventHandler(priority = EventPriority.HIGH) public void fallRefused(org.bukkit.event.entity.EntityDamageEvent event) {
        if (event.getCause() == org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player fell && unhurtByFalls.contains(fell.getName())) event.setCancelled(true);
    }
    /** Added 2026-12-27 for round 14: whose death this plugin calls off, as an arena plugin does, leaving them alive with ten health. */
    private final Set<String> undying = new HashSet<>();
    @EventHandler(priority = org.bukkit.event.EventPriority.HIGH) public void calledOff(org.bukkit.event.entity.PlayerDeathEvent event) {
        if (undying.contains(event.getEntity().getName())) { event.setCancelled(true); event.setReviveHealth(10); }
    }
    /** Added 2027-01-02 for round 30: the same as late as a plugin can and may, and whose teleports another plugin refuses, as a region guard does. */
    private final Set<String> revived = new HashSet<>(), unsent = new HashSet<>();
    @EventHandler(priority = EventPriority.HIGHEST) public void calledOffLate(org.bukkit.event.entity.PlayerDeathEvent event) {
        if (revived.contains(event.getEntity().getName())) { event.setCancelled(true); event.setReviveHealth(10); }
    }
    @EventHandler(priority = EventPriority.HIGHEST) public void kept(org.bukkit.event.player.PlayerTeleportEvent event) { if (unsent.contains(event.getPlayer().getName())) event.setCancelled(true); }
    /** Writes that setting, which only a restart applies, and reloads so many times: what each reload says needs a restart. The file is put back. */
    private void restartOnly(String oneIn, int reloads) throws Exception {
        var file = core().getDataFolder().toPath().resolve("config.yml"); String text = Files.readString(file), next = text.replaceFirst("(?m)^  unasked-pass-one-in: \\S+$", "  unasked-pass-one-in: " + oneIn);
        require(!next.equals(text), "No such setting, or it has that value"); var said = new ArrayList<List<String>>();
        try { Files.writeString(file, next); for (int i = 0; i < reloads; i++) said.add(core().reloadRuntime().restartRequired()); }
        finally { Files.writeString(file, text); said.add(core().reloadRuntime().restartRequired()); }
        notes.put("restartOnly", said);
    }
    /** Added 2026-12-28 for round 19: what another plugin would not have dyed or wetted, where it has the dead wake, and what was dyed and wetted in the end. */
    private boolean undyed, unwetted; private int wetted; private final List<String> dyed = new ArrayList<>(); private final Map<String, Location> elsewhere = new HashMap<>();
    @EventHandler(priority = EventPriority.HIGH) public void dyeRefused(io.papermc.paper.event.entity.EntityDyeEvent event) { if (undyed) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void dyeSeen(io.papermc.paper.event.entity.EntityDyeEvent event) {
        dyed.add((event.isCancelled() ? "refused:" : "") + event.getEntity().getType().name() + ":" + event.getColor() + ":" + (event.getPlayer() == null ? null : event.getPlayer().getName()) + ":" + event.getClass().getSimpleName()); }
    @EventHandler(priority = EventPriority.HIGH) public void wetRefused(org.bukkit.event.block.MoistureChangeEvent event) { if (unwetted) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void wetSeen(org.bukkit.event.block.MoistureChangeEvent event) { wetted++; }
    /** Added 2026-12-29 for round 20: bells another plugin would not have rung, a seat it would not have taken, and what was rung and mounted in the end. */
    private boolean unrung, unseated; private final List<String> rung = new ArrayList<>(), mounts = new ArrayList<>();
    @EventHandler(priority = EventPriority.HIGH) public void ringRefused(org.bukkit.event.block.BellRingEvent event) { if (unrung) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void ringSeen(org.bukkit.event.block.BellRingEvent event) {
        rung.add((event.isCancelled() ? "refused:" : "") + event.getBlock().getX() + ":" + (event.getEntity() == null ? null : event.getEntity().getName())); }
    @EventHandler(priority = EventPriority.HIGH) public void seatRefused(org.bukkit.event.entity.EntityMountEvent event) { if (unseated && (event.getMount() instanceof org.bukkit.entity.Display || event.getMount() instanceof org.bukkit.entity.Boat)) event.setCancelled(true); } // boats added 2026-12-29 for round 23
    @EventHandler(priority = EventPriority.MONITOR) public void seatSeen(org.bukkit.event.entity.EntityMountEvent event) {
        if (event.getMount() instanceof org.bukkit.entity.Display) mounts.add((event.isCancelled() ? "refused:" : "") + event.getEntity().getName());
        if (event.getMount() instanceof org.bukkit.entity.Boat boat) boarded.add((event.isCancelled() ? "refused:" : "") + boat.getType().name() + ":" + event.getEntity().getName()); }
    // Round 23: who got into which boat, and which boats were announced as set down, by whom; and a plugin that lets none be set down.
    private boolean unplaced; private final List<String> boarded = new ArrayList<>(), launched = new ArrayList<>();
    @EventHandler(priority = EventPriority.HIGH) public void placeRefused(org.bukkit.event.entity.EntityPlaceEvent event) { if (unplaced) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void placeSeen(org.bukkit.event.entity.EntityPlaceEvent event) {
        launched.add((event.isCancelled() ? "refused:" : "") + event.getEntity().getType().name() + ":" + (event.getPlayer() == null ? null : event.getPlayer().getName()) + ":" + event.getBlock().getType().name()); }
    // Round 21: what the game announces when its golden dandelion is used, and a plugin that will not have it.
    private boolean unkept; private final List<String> aged = new ArrayList<>();
    @EventHandler(priority = EventPriority.HIGH) public void keepRefused(io.papermc.paper.event.player.PlayerToggleEntityAgeLockEvent event) { if (unkept) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void keepSeen(io.papermc.paper.event.player.PlayerToggleEntityAgeLockEvent event) {
        aged.add((event.isCancelled() ? "refused:" : "") + event.getEntity().getType().name() + ":" + (event.isAgeLocked() ? "young" : "grows") + ":" + event.getPlayer().getName()); }
    // Round 23: what the game announces when an animal was fed and when a pet sits or gets up, plugins that will not have it, and the young that came of it.
    private final Set<java.util.UUID> untouched = new HashSet<>();
    @EventHandler(priority = EventPriority.HIGH) public void spotRefused(org.bukkit.event.player.PlayerInteractAtEntityEvent event) { if (untouched.contains(event.getRightClicked().getUniqueId())) event.setCancelled(true); }
    private boolean unloved, unsettled; private int blows; // blows: how often a player struck at a boat, whatever came of it
    @EventHandler(priority = EventPriority.MONITOR) public void boatStruck(io.papermc.paper.event.player.PrePlayerAttackEntityEvent event) { if (event.getAttacked() instanceof org.bukkit.entity.Boat) blows++; }
    private final List<String> loved = new ArrayList<>(), bred = new ArrayList<>(), toggled = new ArrayList<>();
    @EventHandler(priority = EventPriority.HIGH) public void loveRefused(org.bukkit.event.entity.EntityEnterLoveModeEvent event) { if (unloved) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void loveSeen(org.bukkit.event.entity.EntityEnterLoveModeEvent event) {
        loved.add((event.isCancelled() ? "refused:" : "") + event.getEntity().getType().name() + ":" + (event.getHumanEntity() == null ? null : event.getHumanEntity().getName()) + ":" + event.getTicksInLove()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void bredSeen(org.bukkit.event.entity.EntityBreedEvent event) { bred.add(event.getEntity().getType().name() + ":" + (event.getBreeder() == null ? null : event.getBreeder().getName())); }
    @EventHandler(priority = EventPriority.HIGH) public void sitRefused(io.papermc.paper.event.entity.EntityToggleSitEvent event) { if (unsettled) event.setCancelled(true); }
    @EventHandler(priority = EventPriority.MONITOR) public void sitSeen(io.papermc.paper.event.entity.EntityToggleSitEvent event) { toggled.add((event.isCancelled() ? "refused:" : "") + event.getEntityType().name() + ":" + (event.getSittingState() ? "sits" : "stands")); }
    @EventHandler(priority = EventPriority.HIGHEST) public void wakesElsewhere(org.bukkit.event.player.PlayerRespawnEvent event) {
        var place = elsewhere.get(event.getPlayer().getName()); if (place != null) event.setRespawnLocation(place); }
    private final Map<String, Location> earlier = new HashMap<>(); private final Set<String> respawns = new HashSet<>();
    @EventHandler public void wakesElsewhereEarly(org.bukkit.event.player.PlayerRespawnEvent event) {
        var place = earlier.get(event.getPlayer().getName()); if (place != null) event.setRespawnLocation(place); }
    @EventHandler(priority = EventPriority.MONITOR) public void respawnSeen(org.bukkit.event.player.PlayerRespawnEvent event) { notes.put("respawned", event.getRespawnReason().name()); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void respawnsThem(org.bukkit.event.entity.PlayerDeathEvent event) {
        var dead = event.getEntity(); if (respawns.contains(dead.getName())) Bukkit.getScheduler().runTask(this, () -> { if (dead.isOnline() && dead.isDead()) dead.spigot().respawn(); }); }
    private final Set<String> vetoed = new HashSet<>();
    @EventHandler public void gateVetoed(obtuseloot.protection.ArtifactActEvent event) { if (vetoed.contains(event.getActor().getName())) event.setCancelled(true); }
    /** The gate's own event: one for each question that got past the plain rules of the game, for a player without the bypass. */
    @EventHandler(priority = EventPriority.MONITOR) public void gateAsked(obtuseloot.protection.ArtifactActEvent event) {
        tally(event.getActor(), "gate:" + event.getKind().name().toLowerCase(Locale.ROOT) + (event.isCancelled() ? ":cancelled" : ""));
    }
    // First of all listeners: is this a question of the gate, or something that happened?
    private void heard(Event event, Player by, String kind) {
        if (obtuseloot.protection.Questions.asked(event)) { if (watching) questions.add(event); tally(by, "asked:" + kind); } else tally(by, "real:" + kind);
    }
    @EventHandler(priority = EventPriority.LOWEST) public void heardPlace(BlockPlaceEvent event) { heard(event, event.getPlayer(), "place"); }
    // Added 2026-12-28 for round 18, after a review: a block taken away is asked about as a block broken.
    @EventHandler(priority = EventPriority.LOWEST) public void heardBreak(org.bukkit.event.block.BlockBreakEvent event) { heard(event, event.getPlayer(), "break"); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void watchedBreak(org.bukkit.event.block.BlockBreakEvent event) { watched(event, event.getPlayer(), "break"); }
    @EventHandler(priority = EventPriority.LOWEST) public void heardUse(PlayerInteractEvent event) { if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) heard(event, event.getPlayer(), "use"); }
    @EventHandler(priority = EventPriority.LOWEST) public void heardTend(PlayerInteractEntityEvent event) { heard(event, event.getPlayer(), "tend"); }
    @EventHandler(priority = EventPriority.LOWEST) public void heardHarm(EntityDamageByEntityEvent event) { if (event.getDamager() instanceof Player by) heard(event, by, "harm"); }
    // A watcher as a plugin that logs or rewards is one: last of all, not for cancelled events, registered after ObtuseLoot
    // (this probe depends on it). It must never be handed a question.
    private void watched(Event event, Player by, String kind) {
        tally(by, "watcher:" + kind);
        if (questions.contains(event) || obtuseloot.protection.Questions.asked(event)) tally(by, "watcher-saw-question:" + kind);
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void watchedPlace(BlockPlaceEvent event) { watched(event, event.getPlayer(), "place"); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void watchedUse(PlayerInteractEvent event) { if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) watched(event, event.getPlayer(), "use"); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void watchedTend(PlayerInteractEntityEvent event) { watched(event, event.getPlayer(), "tend"); }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void watchedHarm(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player by)) return;
        watched(event, by, "harm"); if (event.getDamage() == 0) tally(by, "watcher-saw-blow-of-nothing");
    }
    // What whoever guards the ground made of a player's own click, and of the real event an ability calls after its question.
    private void settle(String what, Player by, String on, int x, boolean passed) {
        if (!watching || settled.size() >= 200) return;
        var row = new LinkedHashMap<String, Object>(); row.put("what", what); row.put("by", by.getName()); row.put("on", on); row.put("x", x); row.put("passed", passed); settled.add(row);
    }
    @EventHandler(priority = EventPriority.MONITOR) public void clickSettled(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null || questions.contains(event) || obtuseloot.protection.Questions.asked(event)) return;
        settle("click", event.getPlayer(), event.getClickedBlock().getType().name(), event.getClickedBlock().getX(), event.useInteractedBlock() != Event.Result.DENY);
    }
    @EventHandler(priority = EventPriority.MONITOR) public void touchSettled(PlayerInteractEntityEvent event) {
        if (questions.contains(event) || obtuseloot.protection.Questions.asked(event)) return;
        settle("touch", event.getPlayer(), event.getRightClicked().getType().name(), event.getRightClicked().getLocation().getBlockX(), !event.isCancelled());
    }
    @EventHandler(priority = EventPriority.MONITOR) public void fertilizeSettled(org.bukkit.event.block.BlockFertilizeEvent event) {
        if (event.getPlayer() != null) settle("BlockFertilizeEvent", event.getPlayer(), event.getBlock().getType().name(), event.getBlock().getX(), !event.isCancelled());
    }
    @EventHandler(priority = EventPriority.MONITOR) public void igniteSettled(org.bukkit.event.block.BlockIgniteEvent event) {
        if (event.getPlayer() != null) settle("BlockIgniteEvent", event.getPlayer(), event.getBlock().getType().name(), event.getBlock().getX(), !event.isCancelled());
    }
    // What the server announces to a player's game: PlayerVelocityEvent is called as the speed is sent, PlayerTeleportEvent as
    // the place is. How a player flies and how big they are is read once a tick.
    private void moved(Player player, String kind, Map<String, Object> more) {
        if (!watching || moves.size() >= 600) return;
        var row = new LinkedHashMap<String, Object>(); row.put("tick", Bukkit.getCurrentTick()); row.put("ms", System.currentTimeMillis()); row.put("player", player.getName()); row.put("kind", kind);
        row.putAll(more); moves.add(row);
    }
    @EventHandler(priority = EventPriority.MONITOR) public void velocityAnnounced(org.bukkit.event.player.PlayerVelocityEvent event) {
        var speed = event.getVelocity(); moved(event.getPlayer(), "velocity", Map.of("x", speed.getX(), "y", speed.getY(), "z", speed.getZ(), "length", speed.length(), "cancelled", event.isCancelled()));
    }
    @EventHandler(priority = EventPriority.MONITOR) public void teleportAnnounced(org.bukkit.event.player.PlayerTeleportEvent event) {
        var to = event.getTo(); moved(event.getPlayer(), "teleport", Map.of("cause", event.getCause().name(), "x", to.getX(), "y", to.getY(), "z", to.getZ(), "cancelled", event.isCancelled()));
    }
    private void sample() {
        if (!watching) return;
        for (var player : Bukkit.getOnlinePlayers()) {
            String flight = player.getAllowFlight() + ";" + player.isFlying() + ";" + player.getFlySpeed();
            if (!flight.equals(lastFlight.put(player.getUniqueId(), flight))) moved(player, "flight", Map.of("allowed", player.getAllowFlight(), "flying", player.isFlying(), "speed", player.getFlySpeed()));
            double scale = player.getAttribute(Attribute.SCALE).getValue(); Double before = lastScale.put(player.getUniqueId(), scale);
            if (before == null || before != scale) moved(player, "scale", Map.of("value", scale));
        }
    }
    /** Which guards run here, whether ObtuseLoot asks them directly, and the settings of both that the checks turn on. */
    private Map<String, Object> guards() throws Exception {
        var row = new LinkedHashMap<String, Object>(); var manager = Bukkit.getPluginManager();
        for (String name : List.of("WorldGuard", "WorldEdit", "GriefPrevention")) { var plugin = manager.getPlugin(name); row.put(name, plugin == null ? null : plugin.isEnabled() ? plugin.getPluginMeta().getVersion() : "disabled"); }
        var settings = obtuseloot.config.RuntimeSettings.get(); row.put("askedDirectly", core().getWardens().hooks());
        row.put("hooks", settings.protectionHooks()); row.put("askByEvents", settings.protectionAskByEvents()); row.put("maxSpeed", settings.motionMaxSpeed());
        var gp = manager.getPlugin("GriefPrevention");
        if (gp != null && gp.isEnabled()) for (String field : List.of("config_claims_lockWoodenDoors", "config_claims_preventTheft", "config_claims_protectCreatures")) row.put(field, gp.getClass().getField(field).getBoolean(gp));
        return row;
    }
    /** The server's push of one thing by another is no part of the API, so by reflection. What speed the server then has for the player is written down. */
    private void wing(Player player, Entity by, int ticks) throws Exception {
        Object pushed = player.getClass().getMethod("getHandle").invoke(player), pusher = by.getClass().getMethod("getHandle").invoke(by);
        Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
        var push = entity.getMethod("push", double.class, double.class, double.class, entity);
        push.invoke(pushed, 0.0, 0.2, 0.0, pusher); notes.put("wing", player.getVelocity().getY());
        int[] left = {ticks - 1}; var task = new org.bukkit.scheduler.BukkitTask[1];
        task[0] = getServer().getScheduler().runTaskTimer(this, () -> {
            try { if (left[0]-- <= 0 || !player.isOnline()) task[0].cancel(); else push.invoke(pushed, 0.0, 0.2, 0.0, pusher); } catch (Exception failure) { task[0].cancel(); fail(failure); }
        }, 1, 1);
    }
    /** A claim of that player's over the given ground, made by GriefPrevention's own code. The probe is built without GriefPrevention, so by reflection. */
    private Map<String, Object> claim(World world, Properties request) throws Exception {
        var gp = Bukkit.getPluginManager().getPlugin("GriefPrevention"); var loader = gp.getClass().getClassLoader(); var store = gp.getClass().getField("dataStore").get(gp);
        var owner = Bukkit.getPlayerExact(request.getProperty("owner"));
        var create = Class.forName("me.ryanhamshire.GriefPrevention.DataStore", false, loader).getMethod("createClaim", World.class, int.class, int.class, int.class, int.class, int.class, int.class,
                UUID.class, Class.forName("me.ryanhamshire.GriefPrevention.Claim", false, loader), Long.class, Player.class);
        var result = create.invoke(store, world, Integer.parseInt(request.getProperty("x1")), Integer.parseInt(request.getProperty("x2")), world.getMinHeight(), world.getMaxHeight() - 1,
                Integer.parseInt(request.getProperty("z1")), Integer.parseInt(request.getProperty("z2")), owner.getUniqueId(), null, null, null);
        var made = result.getClass().getField("claim").get(result); var row = new LinkedHashMap<String, Object>();
        row.put("succeeded", result.getClass().getField("succeeded").getBoolean(result)); row.put("id", made == null ? null : String.valueOf(made.getClass().getMethod("getID").invoke(made)));
        row.put("owner", owner.getName()); row.put("ownerId", made == null ? null : String.valueOf(made.getClass().getMethod("getOwnerID").invoke(made))); return row;
    }
    /** Writes the settings into ObtuseLoot's config.yml as whoever runs the server would, and has the plugin read it again. */
    private void protection(Properties request) throws Exception {
        var file = core().getDataFolder().toPath().resolve("config.yml"); String text = Files.readString(file);
        for (String key : List.of("hooks", "ask-by-events", "max-speed")) {
            if (request.getProperty(key) == null) continue;
            String line = "  " + key + ": " + request.getProperty(key), next = text.replaceFirst("(?m)^  " + key + ": \\S+$", line);
            require(next.contains("\n" + line + "\n"), "No " + key + " in config.yml"); text = next;
        }
        Files.writeString(file, text); boolean reloaded = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "ol reload"); var settings = obtuseloot.config.RuntimeSettings.get();
        notes.put("protection", Map.of("reloaded", reloaded, "hooks", settings.protectionHooks(), "askByEvents", settings.protectionAskByEvents(), "maxSpeed", settings.motionMaxSpeed()));
    }

    private void snapshot(String id) throws Exception {
        var world = Bukkit.getWorlds().getFirst(); var players = new LinkedHashMap<String, Object>();
        for (var player : Bukkit.getOnlinePlayers()) {
            var row = new LinkedHashMap<String, Object>(); var held = player.getInventory().getItemInMainHand(); var storage = core().getArtifactItemStorage();
            row.put("x", player.getLocation().getX()); row.put("chunk", player.getLocation().getBlockX() >> 4); row.put("op", player.isOp()); row.put("yaw", player.getLocation().getYaw());
            row.put("held", held.getType().name()); row.put("key", storage.readStorageKey(held)); row.put("enchants", enchants(held));
            row.put("damage", held.getItemMeta() instanceof Damageable meta ? meta.getDamage() : 0);
            var artifact = storage.readStorageKey(held) == null ? null : core().getArtifactManager().resolveByStorageKey(storage.readStorageKey(held));
            row.put("awakening", artifact == null ? null : artifact.getAwakeningPath()); row.put("convergence", artifact == null ? null : artifact.getConvergencePath());
            row.put("name", held.hasItemMeta() && held.getItemMeta().hasDisplayName() ? held.getItemMeta().getDisplayName() : null);
            row.put("lore", held.hasItemMeta() ? held.getItemMeta().getLore() : null);
            row.put("enchantLines", enchantLines(held)); row.put("attributeLines", attributeLines(held));
            row.put("rarity", held.hasData(io.papermc.paper.datacomponent.DataComponentTypes.RARITY) ? held.getData(io.papermc.paper.datacomponent.DataComponentTypes.RARITY).name() : null);
            if (artifact != null) { var rep = artifact.getItemReputation(); row.put("progress", Map.of("kills", rep.getKills(), "bossKills", rep.getBossKills(), "brutality", rep.getBrutality(), "precision", rep.getPrecision(),
                    "survival", rep.getSurvival(), "mobility", rep.getMobility(), "chaos", rep.getChaos(), "consistency", rep.getConsistency(), "memories", artifact.getMemory().snapshot().toString(), "archetype", artifact.getArchetypePath())); }
            row.put("equipped", core().getEquipmentAbilities().equipped(player.getUniqueId()).keySet().toString());
            row.put("fleetfootAllowed", player.hasPermission("obtuseloot.ability.mobility.fleetfoot")); row.put("speed", player.getAttribute(Attribute.MOVEMENT_SPEED).getValue()); row.put("chunkPlayers",
                    obtuseloot.abilities.effects.WitnessImprintEffect.playersInSameChunk(player).size());
            var bed = player.getRespawnLocation(); row.put("bed", bed == null ? null : List.of(bed.getBlockX(), bed.getBlockY(), bed.getBlockZ())); // round 19: the player's own place to wake, which a camp leaves alone
            row.put("health", player.getHealth()); row.put("food", player.getFoodLevel()); row.put("air", player.getRemainingAir()); row.put("fire", player.getFireTicks());
            row.put("y", player.getLocation().getY()); row.put("z", player.getLocation().getZ()); row.put("mode", player.getGameMode().name()); row.put("scale", player.getAttribute(Attribute.SCALE).getValue());
            row.put("velocity", List.of(player.getVelocity().getX(), player.getVelocity().getY(), player.getVelocity().getZ())); row.put("fall", player.getFallDistance());
            row.put("vehicle", player.getVehicle() == null ? null : player.getVehicle().getType().name()); row.put("passengers", player.getPassengers().stream().map(e -> e.getType().name()).toList());
            row.put("awake", player.getStatistic(org.bukkit.Statistic.TIME_SINCE_REST)); row.put("seatY", player.getVehicle() == null ? null : player.getVehicle().getLocation().getY()); // round 20
            row.put("sneaking", player.isSneaking()); row.put("blocking", player.isBlocking()); row.put("gliding", player.isGliding());
            row.put("flying", player.isFlying()); row.put("allowFlight", player.getAllowFlight()); row.put("flySpeed", player.getFlySpeed()); row.put("hungNote", player.getPersistentDataContainer().has(new org.bukkit.NamespacedKey("obtuseloot", "hover")));
            row.put("through", player.getGameMode() == GameMode.SPECTATOR && player.getSpectatorTarget() != null ? player.getSpectatorTarget().getType().name() : null);
            var eyes = player.getGameMode() == GameMode.SPECTATOR ? player.getSpectatorTarget() : null; // where the player looks from, and the sky they alone are shown
            row.put("eyes", eyes == null ? null : List.of(eyes.getLocation().getX(), eyes.getLocation().getY(), eyes.getLocation().getZ()));
            row.put("sky", player.isPlayerTimeRelative() && player.getPlayerTimeOffset() == 0 ? null : Math.floorMod(player.getPlayerTime(), 24000L)); // the hour of the day: the server counts the days along
            row.put("effects", player.getActivePotionEffects().stream().map(e -> e.getType().getKey().getKey()).sorted().toList());
            // Added 2026-12-27 for R13-31 and R13-33: whether the server has the player in water, and what slow fall is on them (how long, and whether made as a potion's is).
            row.put("wet", player.isInWater()); row.put("world", player.getWorld().getEnvironment().name());
            var slow = player.getPotionEffect(PotionEffectType.SLOW_FALLING);
            row.put("slow", slow == null ? null : Map.of("ticks", slow.getDuration(), "ambient", slow.isAmbient(), "particles", slow.hasParticles()));
            row.put("pearls", java.util.Arrays.stream(player.getInventory().getContents()).filter(i -> i != null && i.getType() == Material.ENDER_PEARL).mapToInt(ItemStack::getAmount).sum()); // ender pearls they carry
            var hurt = player.getLastDamageCause(); // what last hurt them, and by what kind of thing, if by a thing
            row.put("hurtBy", hurt == null ? null : hurt.getCause().name() + (hurt instanceof org.bukkit.event.entity.EntityDamageByEntityEvent by ? ":" + by.getDamager().getType().name() : "") + ":" + hurt.getFinalDamage());
            var read = new TreeMap<String, Double>(); for (var name : READ) read.put(name, player.getAttribute(Registry.ATTRIBUTE.get(NamespacedKey.minecraft(name))).getValue()); row.put("attributes", read);
            row.put("hook", player.getFishHook() != null); // added 2026-12-28 after the second review of round 17: whether a rod of theirs is cast
            { var ender = new ArrayList<String>(); for (var stack : player.getEnderChest().getContents()) if (stack != null && !stack.isEmpty()) ender.add(stack.getType().name() + ":" + stack.getAmount());
              row.put("ender", ender); } // added 2026-12-29 for round 21: what lies in their own ender chest
            row.put("open", player.getOpenInventory().getType().name()); // added 2026-12-28 for round 17: the screen the server has open before the player; CRAFTING is their own pockets, which is none
            // Added 2026-12-27 for round 14: for how many ticks more the plugin has the player marked as moved by it, and the border they alone are shown, if any.
            var marked = obtuseloot.movement.Moved.marked(player); row.put("markedFor", marked == null ? 0 : Math.max(0, marked - obtuseloot.movement.Moved.now()));
            var shown = player.getWorldBorder();
            row.put("border", shown == null ? null : Map.of("warning", shown.getWarningDistance(), "size", shown.getSize(), "x", shown.getCenter().getX(), "z", shown.getCenter().getZ(), "foreign", shown == foreign.get(player.getUniqueId())));
            players.put(player.getName(), row);
        }
        var result = new LinkedHashMap<String, Object>(); result.put("id", id); result.put("role", role); result.put("tick", core().getLocalEcosystem().pool().gameTick());
        var visible = new ArrayList<Map<String, Object>>(); for (var item : world.getEntitiesByClass(Item.class)) visible.add(shown("ground", item.getItemStack()));
        for (var player : Bukkit.getOnlinePlayers()) for (var item : player.getInventory().getContents()) if (item != null) visible.add(shown(player.getName(), item)); result.put("visible", visible); result.put("dispensed", dispensed);
        result.put("players", players); result.put("loot", loot); result.put("notes", notes);
        // Added 2026-12-28 for round 16: the things the plugin stands in the world for a locator bar, and who is told of them; and what really stands in the lane where a wall is built.
        var dots = new ArrayList<Map<String, Object>>();
        for (var stand : world.getEntitiesByClass(ArmorStand.class)) {
            String owner = stand.getPersistentDataContainer().get(new NamespacedKey("obtuseloot", "dot"), org.bukkit.persistence.PersistentDataType.STRING);
            if (owner == null) continue;
            var row = new LinkedHashMap<String, Object>(); row.put("uuid", stand.getUniqueId().toString()); row.put("x", stand.getLocation().getX()); row.put("y", stand.getLocation().getY()); row.put("z", stand.getLocation().getZ());
            var whose = Bukkit.getPlayer(UUID.fromString(owner)); row.put("for", whose == null ? null : whose.getName());
            row.put("seenBy", Bukkit.getOnlinePlayers().stream().filter(online -> online.canSee(stand)).map(Player::getName).sorted().toList());
            row.put("far", stand.getAttribute(Attribute.WAYPOINT_TRANSMIT_RANGE).getValue()); row.put("persistent", stand.isPersistent()); row.put("marker", stand.isMarker()); row.put("invisible", stand.isInvisible());
            row.put("ticks", stand.canTick()); row.put("lived", stand.getTicksLived()); row.put("small", stand.isSmall()); row.put("scale", stand.getAttribute(Attribute.SCALE).getValue()); row.put("closed", stand.getDisabledSlots().size()); row.put("slots", org.bukkit.inventory.EquipmentSlot.values().length); row.put("color", stand.getWaypointColor() == null ? null : stand.getWaypointColor().asRGB()); row.put("style", String.valueOf(stand.getWaypointStyle()));
            dots.add(row);
        }
        result.put("dots", dots);
        var lane = new TreeMap<String, Integer>(); for (int x = 1; x <= 8; x++) for (int y = 64; y <= 66; y++) for (int z = -1; z <= 1; z++) lane.merge(world.getBlockAt(x, y, z).getType().name(), 1, Integer::sum); result.put("lane", lane);
        var edge = world.getWorldBorder(); // added 2026-12-27 for round 14: the world's own border
        result.put("worldBorder", Map.of("warning", edge.getWarningDistance(), "size", edge.getSize(), "x", edge.getCenter().getX(), "z", edge.getCenter().getZ()));
        var standing = new LinkedHashMap<String, Object>(); for (var entry : stands.entrySet()) standing.put(entry.getKey(), entry.getValue().isValid()); result.put("stands", standing);
        var seen = new LinkedHashMap<String, Object>();
        for (var entry : mobs.entrySet()) { var mob = entry.getValue(); var row = new LinkedHashMap<String, Object>(); row.put("valid", mob.isValid()); row.put("x", mob.getLocation().getX()); row.put("z", mob.getLocation().getZ());
            row.put("y", mob.getLocation().getY()); row.put("scale", mob.getAttribute(Attribute.SCALE).getValue()); row.put("ai", mob.hasAI()); row.put("health", mob.getHealth()); row.put("gravity", mob.hasGravity()); row.put("rising", mob.getVelocity().getY());
            row.put("glowing", mob.isGlowing()); row.put("effects", mob.getActivePotionEffects().stream().map(e -> e.getType().getKey().getKey()).sorted().toList());
            row.put("leash", mob.isLeashed() ? mob.getLeashHolder().getType().name() : null); // added 2026-12-28, fourth review of round 17: what holds its lead
            row.put("target", mob.getTarget() == null ? null : mob.getTarget().getName()); row.put("sitting", mob instanceof Sittable sits && sits.isSitting());
            row.put("angry", mob instanceof Wolf wolf && wolf.isAngry());
            // Added 2026-12-29 for round 21: whether it is young, whether it is kept so, and whether the world may let go of it.
            row.put("young", mob instanceof org.bukkit.entity.Tadpole || mob instanceof org.bukkit.entity.Ageable aging && !aging.isAdult());
            row.put("kept", mob instanceof org.bukkit.entity.Tadpole tadpole ? tadpole.getAgeLock() : mob instanceof org.bukkit.entity.Ageable aging && aging.getAgeLock());
            row.put("age", mob instanceof org.bukkit.entity.Tadpole tadpole ? tadpole.getAge() : mob instanceof org.bukkit.entity.Ageable aging ? aging.getAge() : 0);
            row.put("stays", !mob.getRemoveWhenFarAway());
            row.put("love", mob instanceof Animals animal ? animal.getLoveModeTicks() : 0); // round 23
            row.put("colour", mob instanceof Sheep sheep ? String.valueOf(sheep.getColor()) : mob instanceof Wolf wolf ? String.valueOf(wolf.getCollarColor()) : mob instanceof Cat cat ? String.valueOf(cat.getCollarColor()) : null); // round 19
            // Added 2026-12-27 for round 14: the game's own measures of the creature, and how far it has fallen so far.
            row.put("weight", mob.getAttribute(Attribute.GRAVITY).getValue()); row.put("grip", mob.getAttribute(Attribute.FRICTION_MODIFIER).getValue());
            row.put("step", mob.getAttribute(Attribute.STEP_HEIGHT).getValue()); // added 2026-12-28 for round 17
            if (mob instanceof Warden warden && Bukkit.getPlayerExact("OLAlpha") != null) { var alpha = Bukkit.getPlayerExact("OLAlpha"); // added 2026-12-28 after the review of round 17
                row.put("anger", warden.getAnger(alpha)); row.put("pose", warden.getPose().name());
                row.put("hearer", Map.of("invulnerable", alpha.isInvulnerable(), "mode", alpha.getGameMode().name(), "inBorder", world.getWorldBorder().isInside(alpha.getLocation()), "wardenInBorder", world.getWorldBorder().isInside(mob.getLocation()),
                        "borderSize", world.getWorldBorder().getSize(), "difficulty", world.getDifficulty().name(), "aware", mob.isAware())); }
            row.put("fallHarm", mob.getAttribute(Attribute.FALL_DAMAGE_MULTIPLIER).getValue()); row.put("fall", mob.getFallDistance());
            row.put("vehicle", mob.getVehicle() == null ? null : mob.getVehicle().getType().name()); row.put("passengers", mob.getPassengers().stream().map(e -> e.getType().name()).toList());
            row.put("targetType", mob.getTarget() == null ? null : mob.getTarget().getType().name());
            var path = mob.getPathfinder().getCurrentPath(); var to = path == null ? null : path.getFinalPoint();
            row.put("goals", Bukkit.getMobGoals().getRunningGoals(mob).stream().map(goal -> goal.getKey().getNamespacedKey().getKey()).sorted().toList());
            row.put("z", mob.getLocation().getZ()); row.put("to", to == null ? null : List.of(to.getBlockX(), to.getBlockZ())); seen.put(entry.getKey(), row); }
        result.put("dyed", List.copyOf(dyed)); result.put("wetted", wetted); // round 19
        result.put("rung", List.copyOf(rung)); result.put("mounts", List.copyOf(mounts)); result.put("seats", world.getEntitiesByClass(org.bukkit.entity.BlockDisplay.class).size()); // round 20
        result.put("aged", List.copyOf(aged)); // round 21
        // Round 23: what was announced, the young that came of it, and how each stand made here stands: head, body, left arm, right arm, left leg, right leg.
        result.put("loved", List.copyOf(loved)); result.put("bred", List.copyOf(bred)); result.put("toggled", List.copyOf(toggled)); result.put("blows", blows);
        result.put("boarded", List.copyOf(boarded)); result.put("launched", List.copyOf(launched));
        result.put("boats", Bukkit.getWorlds().stream().flatMap(every -> every.getEntitiesByClass(org.bukkit.entity.Boat.class).stream()).map(boat -> { var row = new LinkedHashMap<String, Object>(); row.put("type", boat.getType().name()); row.put("world", boat.getWorld().getEnvironment().name()); row.put("id", boat.getEntityId()); row.put("x", boat.getLocation().getX());
            row.put("y", boat.getLocation().getY()); row.put("kept", boat.isPersistent()); row.put("riders", boat.getPassengers().stream().map(Entity::getName).toList()); return row; }).toList());
        var poses = new LinkedHashMap<String, Object>(); for (var entry : stands.entrySet()) if (entry.getValue().isValid()) { var stand = entry.getValue(); var row = new LinkedHashMap<String, Object>();
            row.put("angles", java.util.stream.Stream.of(stand.getHeadPose(), stand.getBodyPose(), stand.getLeftArmPose(), stand.getRightArmPose(), stand.getLeftLegPose(), stand.getRightLegPose())
                    .flatMap(limb -> java.util.stream.Stream.of(limb.getX(), limb.getY(), limb.getZ())).map(angle -> Math.round(Math.toDegrees(angle) * 100) / 100.0 + 0.0).toList());
            row.put("arms", stand.hasArms()); row.put("holds", stand.getEquipment().getItemInMainHand().getType().name()); row.put("marked", stand.getPersistentDataContainer().getKeys().stream().map(NamespacedKey::toString).sorted().toList()); poses.put(entry.getKey(), row); }
        result.put("poses", poses);
        // Round 24: everything that is shown and is no thing of the world's: what, where, how it is shaped, whether the world would keep it, and which players may see it.
        result.put("births", List.copyOf(births));
        result.put("images", world.getEntitiesByClass(org.bukkit.entity.Display.class).stream().map(shown -> { var row = new LinkedHashMap<String, Object>(); var at = shown.getLocation(); var form = shown.getTransformation();
            row.put("id", shown.getEntityId()); row.put("kind", shown.getType().name());
            row.put("look", shown instanceof org.bukkit.entity.BlockDisplay block ? block.getBlock().getAsString() : shown instanceof org.bukkit.entity.ItemDisplay item ? item.getItemStack().getType().name() : "");
            row.put("of", shown instanceof org.bukkit.entity.ItemDisplay item && item.getItemStack().getItemMeta() instanceof org.bukkit.inventory.meta.SkullMeta skull && skull.getPlayerProfile() != null ? skull.getPlayerProfile().getName() : null);
            row.put("at", List.of(at.getX(), at.getY(), at.getZ())); row.put("yaw", at.getYaw()); row.put("beside", List.of(form.getTranslation().x(), form.getTranslation().y(), form.getTranslation().z())); row.put("big", List.of(form.getScale().x(), form.getScale().y(), form.getScale().z()));
            row.put("kept", shown.isPersistent()); row.put("seen", Bukkit.getOnlinePlayers().stream().filter(viewer -> viewer.canSee(shown)).map(Player::getName).sorted().toList()); return row; }).toList());
        result.put("mobs", seen); result.put("young", world.getEntitiesByClass(Cow.class).stream().filter(a -> !a.isAdult() && Math.abs(a.getLocation().getX()) < 45 && Math.abs(a.getLocation().getZ()) < 8).map(Animals::getAge).toList());
        var rows = new LinkedHashMap<String, Object>(); for (var entry : items.entrySet()) rows.put(entry.getKey(), describe(current(entry.getValue()))); result.put("items", rows);
        result.put("block", world.getBlockAt(2, 64, 0).getBlockData().getAsString()); result.put("crop", world.getBlockAt(2, 65, 0).getBlockData().getAsString());
        result.put("drops", world.getEntitiesByClass(Item.class).stream().map(i -> List.of(i.getItemStack().getType().name(), i.getItemStack().getAmount(), i.getLocation().getX())).toList());
        result.put("shots", world.getEntitiesByClass(AbstractArrow.class).stream().map(shot -> { var row = new LinkedHashMap<String, Object>(); row.put("x", shot.getLocation().getX()); row.put("y", shot.getLocation().getY());
            row.put("gravity", shot.hasGravity()); row.put("speed", shot.getVelocity().length()); row.put("z", shot.getLocation().getZ()); row.put("vx", shot.getVelocity().getX()); row.put("stuck", shot.isInBlock());
            row.put("type", shot.getType().name()); row.put("loyalty", shot instanceof Trident trident ? trident.getLoyaltyLevel() : 0); return row; }).toList());
        result.put("worldTime", world.getTime());
        result.put("likeness", world.getEntitiesByClass(Mannequin.class).stream().map(Entity::getEntityId).toList());
        result.put("turns", turns.size() > 60 ? new ArrayList<>(turns.subList(turns.size() - 60, turns.size())) : new ArrayList<>(turns));
        // A dropped item is listed with what it is (since 2026-12-28): C3:entities failed once on an item nobody could name afterwards, with four wild chickens in the world.
        result.put("entities", world.getEntities().stream().filter(e -> !(e instanceof Player)).map(e -> e instanceof Item item ? "ITEM:" + item.getItemStack().getType().name() : e.getType().name()).sorted().toList());
        result.put("silenced", silenced); result.put("offered", List.copyOf(offered));
        synchronized (warnings) { result.put("warnings", List.copyOf(warnings)); }
        write("snapshot.json", result);
    }
    private void fail(Throwable failure) {
        getLogger().severe(failure.toString()); failure.printStackTrace();
        try { Files.createDirectories(root); if (!marker("failure.txt")) Files.writeString(root.resolve("failure.txt"), failure.toString()); } catch (Exception ignored) { }
        getServer().shutdown();
    }
}
