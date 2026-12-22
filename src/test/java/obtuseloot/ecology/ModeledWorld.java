package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityExecutionResult;
import obtuseloot.abilities.AbilityOutcomeObservation;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.AbilityPerformanceMeasurement;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.SeededAbilityResolver;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Surroundings;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactManager;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.persistence.PlayerStateStore;
import obtuseloot.reputation.ArtifactReputation;

import java.util.*;

/**
 * A closed loop for {@link OpenEndedEvolutionTest}. Senses, their mutation, inheritance, follow-through and the parent
 * choice are the plugin's own; the terrain, the players and the loss of items are modeled here.
 *
 * <p>Players want things, walk about, notice some on their own and go to others when their item names one and says where
 * it is. What they take is gone for a while, for everybody. Items are lost at random, never because of a score, and the
 * player then finds a new one, so the number of items stays the same.
 *
 * <p>One world at a time: founders depend on state that the whole process shares. The same terms replay the same history.
 */
final class ModeledWorld implements AutoCloseable {
    /**
     * SELECTION is the plugin. UNAIDED is the same, but founders draw evenly instead of through the generator and its
     * diversity aids. NEUTRAL draws parents evenly. REDRAWN chooses abilities anew at every birth, as before 2026-12-22.
     */
    enum Heredity { SELECTION, UNAIDED, NEUTRAL, REDRAWN }
    /** Every assumption about the world, in one place. A turn is two seconds. */
    record Terms(int sites, int players, int kindsPerSite, int size, double noticing, int regrowth, double loss, int needChangeTurns, long seed) {
        static Terms steady(long seed) { return new Terms(4, 12, 16, 48, 0.05, 60, 1 / 300.0, 0, seed); }
        static Terms changing(long seed) { return new Terms(4, 12, 16, 48, 0.05, 60, 1 / 300.0, 150, seed); }
        /** Items are lost after some three uses, so there is little to select on. */
        static Terms sparse(long seed) { return new Terms(4, 12, 16, 48, 0.10, 150, 1 / 120.0, 60, seed); }
    }
    record Birth(int item, int parent, int turn, List<String> abilities) { }
    record Credit(int turn, int item, String ability, String kind) { }

    static final int TICKS = 40;
    private static final List<String> STATES = List.of("age:0:3:7", "powered:false:true", "lit:false:true", "open:false:true", "level:0:1:3", "", "", "");

    /** One sort of thing. Players want it in the last of its states, and it falls back to the first when used. */
    private record Sort(String name, boolean creature, boolean crop, String property, List<String> values) {
        boolean wanted(String value) { return property.isEmpty() || values.getLast().equals(value); }
    }
    private static final class Spot {
        final int id; final Sort sort; final int x, z; int since = -1_000_000;
        Spot(int id, Sort sort, int x, int z) { this.id = id; this.sort = sort; this.x = x; this.z = z; }
    }
    private final class Site {
        final int index; final List<Sort> sorts = new ArrayList<>(); final List<Spot> spots = new ArrayList<>();
        Site(int index) { this.index = index; }
        WorldPosition position(double x, double z) { return new WorldPosition(WORLD, index * 10_000 + x, z); }
    }
    private record Told(String text, int turn) { }
    /** What a player has in one slot; {@code told} is what each of its senses said last, so it does not repeat itself. */
    private record Worn(Artifact item, int number, List<AbilityDefinition> abilities, Map<String, Told> told) { }
    /** The six slots the plugin reads: main hand, off hand and armor. */
    private static final List<EquipmentArchetype> SLOTS = List.of(EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.SHIELD,
            EquipmentArchetype.IRON_HELMET, EquipmentArchetype.IRON_CHESTPLATE, EquipmentArchetype.IRON_LEGGINGS, EquipmentArchetype.IRON_BOOTS);
    private final class Player {
        final UUID id; final Site site; double x, z; Sort need; Spot goal; int patience;
        final Worn[] worn = new Worn[SLOTS.size()];
        Player(UUID id, Site site) { this.id = id; this.site = site; }
    }
    private static final UUID WORLD = new UUID(0, 77);

    private final Runnable restoreFounders = obtuseloot.abilities.AbilityChoiceFixture.forgetEarlierFounders();
    private final Terms terms;
    private final Heredity heredity;
    private final Random random, terrain;
    private final AbilityRegistry catalog = new AbilityRegistry().implementedOnly();
    private final SeededAbilityResolver resolver = new SeededAbilityResolver(catalog, new obtuseloot.memory.ArtifactMemoryEngine(),
            new obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine(), new obtuseloot.lineage.LineageRegistry(),
            new obtuseloot.lineage.LineageInfluenceResolver(), null);
    private final Store store = new Store();
    private final ArtifactManager artifacts = new ArtifactManager(store);
    private final LocalEcosystem ecosystem;
    private final List<Site> sites = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final List<String> names;
    private final Map<String, Integer> numbers = new HashMap<>();
    /** Neutral parents: every item that was in use at a site within the evidence window. */
    private final Map<Integer, List<int[]>> used = new HashMap<>();
    private final List<Artifact> everyone = new ArrayList<>();
    final List<Birth> births = new ArrayList<>();
    final Map<Integer, Integer> deaths = new HashMap<>();
    final List<Credit> credits = new ArrayList<>();
    /** The programs of the senses that existed, by ability id, and how many parts each has. */
    final Map<String, String> programs = new HashMap<>();
    final Map<String, Integer> sizes = new HashMap<>();
    int turn, nextName, nextSpot;
    int population() { return players.size() * SLOTS.size(); }

    ModeledWorld(Terms terms, Heredity heredity) {
        this.terms = terms; this.heredity = heredity;
        random = new Random(terms.seed); terrain = new Random(terms.seed ^ 0x5445525241494EL);
        var identities = new Random(terms.seed ^ 0x4944454E54495459L);
        ecosystem = new LocalEcosystem(store, artifacts, new LocalInheritancePool(), catalog,
                () -> "artifact:" + new UUID(identities.nextLong(), identities.nextLong()));
        names = new ArrayList<>(Arrays.stream(org.bukkit.Material.values()).map(Enum::name).filter(name -> !name.startsWith("LEGACY_"))
                .map(name -> name.toLowerCase(Locale.ROOT)).toList());
        Collections.shuffle(names, terrain);
        for (int s = 0; s < terms.sites; s++) {
            var site = new Site(s);
            sites.add(site);
            for (int k = 0; k < terms.kindsPerSite; k++) settle(site, k);
            for (int p = 0; p < terms.players; p++) {
                var player = new Player(new UUID(1, players.size()), site);
                player.x = random.nextInt(terms.size); player.z = random.nextInt(terms.size);
                players.add(player);
                for (int slot = 0; slot < SLOTS.size(); slot++) equip(player, slot);
            }
        }
    }

    /** A new sort of thing takes that place in what the site's players want, most wanted first. */
    private void settle(Site site, int place) {
        String[] state = STATES.get(terrain.nextInt(STATES.size())).split(":");
        boolean creature = terrain.nextInt(4) == 0;
        var values = List.of(state).subList(Math.min(1, state.length - 1), state.length);
        var sort = new Sort(names.get(nextName++ % names.size()), creature, !creature && state[0].equals("age"), state[0], state[0].isEmpty() ? List.of() : values);
        if (place < site.sorts.size()) {
            var gone = site.sorts.set(place, sort);
            site.spots.removeIf(spot -> spot.sort == gone);
            for (var player : players) if (player.site == site) { if (player.need == gone) player.need = null; if (player.goal != null && player.goal.sort == gone) player.goal = null; }
        } else site.sorts.add(sort);
        for (int i = 0; i < 8; i++) {
            var spot = new Spot(nextSpot++, sort, terrain.nextInt(terms.size), terrain.nextInt(terms.size));
            spot.since = turn - terrain.nextInt(terms.regrowth * 2);
            site.spots.add(spot);
        }
    }

    @Override public void close() { restoreFounders.run(); }

    void run(int turns) {
        for (int end = turn + turns; turn < end; turn++) {
            for (int t = 0; t < TICKS; t++) ecosystem.advanceTick();
            if (terms.needChangeTurns > 0 && turn > 0 && turn % terms.needChangeTurns == 0)
                settle(sites.get(terrain.nextInt(terms.sites)), terrain.nextInt(terms.kindsPerSite));
            for (var player : players) {
                for (int slot = 0; slot < SLOTS.size(); slot++)
                    if (random.nextDouble() < terms.loss) { deaths.put(player.worn[slot].number, turn); equip(player, slot); }
                act(player);
            }
        }
    }

    // ------------------------------------------------------------------ items

    private void equip(Player player, int slot) {
        var here = player.site.position(player.x, player.z);
        var from = heredity == Heredity.NEUTRAL ? evenly(player) : ecosystem;
        var item = from.createEquipment(player.id, SLOTS.get(slot), here, random);
        int parent = item.getParentStorageKey() == null ? -1 : numbers.get(item.getParentStorageKey());
        if (heredity == Heredity.REDRAWN) item.setAbilities(null);
        if (heredity == Heredity.UNAIDED && parent < 0) item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.evenly(catalog, item, random));
        var abilities = resolver.resolve(item, item.getItemReputation()).abilities();
        int number = everyone.size();
        player.worn[slot] = new Worn(item, number, abilities, new HashMap<>());
        everyone.add(item);
        numbers.put(item.getArtifactStorageKey(), number);
        used.computeIfAbsent(player.site.index, ignored -> new ArrayList<>()).add(new int[]{number});
        for (var ability : abilities) if (ability.sense() != null) { programs.put(ability.id(), ability.effectPattern()); sizes.put(ability.id(), ability.sense().size()); }
        births.add(new Birth(number, parent, turn, abilities.stream().map(AbilityDefinition::id).toList()));
    }

    /** The same birth code, but every item in use here within the evidence window is equally likely to be the parent. */
    private LocalEcosystem evenly(Player player) {
        var pool = new LocalInheritancePool();
        var candidates = used.computeIfAbsent(player.site.index, ignored -> new ArrayList<>());
        int window = (int) (obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks() / TICKS);
        candidates.removeIf(entry -> deaths.getOrDefault(entry[0], turn) < turn - window);
        for (var entry : candidates) {
            var item = everyone.get(entry[0]);
            var any = resolver.resolve(item, item.getItemReputation()).abilities().getFirst();
            pool.record(observation(item, any, player.site.position(player.x, player.z), AbilityOutcomeType.CROP_REPLANT, 1, List.of(), 0, false), 1);
        }
        return new LocalEcosystem(store, artifacts, pool, catalog, () -> "artifact:" + UUID.nameUUIDFromBytes(("neutral" + everyone.size()).getBytes()));
    }
    private AbilityOutcomeObservation observation(Artifact item, AbilityDefinition ability, WorldPosition where, AbilityOutcomeType type,
                                                  double benefit, List<String> subjects, long recovery, boolean deliberate) {
        var runtime = deliberate ? AbilityRuntimeContext.intentional(AbilitySource.OTHER) : AbilityRuntimeContext.passive(AbilitySource.OTHER);
        var context = new AbilityEventContext(ability.trigger(), item, item.getItemReputation(), 1, "modeled", runtime, null, true, where)
                .withGameTick(ecosystem.pool().gameTick());
        var result = AbilityExecutionResult.observed(ability, context, type, benefit, null, "").withObservationKey(type + ":" + turn)
                .withPerformance(new AbilityPerformanceMeasurement(benefit, recovery)).withSubjects(subjects);
        return new AbilityOutcomeObservation(context, result, ability, 0);
    }

    // ------------------------------------------------------------------ players

    private void act(Player player) {
        if (player.need == null || --player.patience <= 0) {
            // The first sort is wanted most, the next half as often, then a third as often, and so on.
            double total = 0;
            for (int k = 1; k <= player.site.sorts.size(); k++) total += 1.0 / k;
            double roll = random.nextDouble() * total;
            int place = 0;
            while (place < player.site.sorts.size() - 1 && (roll -= 1.0 / (place + 1)) > 0) place++;
            player.need = player.site.sorts.get(place); player.goal = null; player.patience = 30;
        }
        int chunkX = (int) player.x >> 4, chunkZ = (int) player.z >> 4;
        if (player.goal == null && random.nextDouble() < terms.noticing) player.goal = player.site.spots.stream()
                .filter(spot -> spot.sort == player.need && ripe(spot) && distance(player, spot) <= 12)
                .min(Comparator.comparingDouble(spot -> distance(player, spot))).orElse(null);
        if (player.goal != null) {
            double distance = distance(player, player.goal), step = Math.min(8, distance);
            if (distance > 0) { player.x += (player.goal.x - player.x) / distance * step; player.z += (player.goal.z - player.z) / distance * step; }
            if (distance <= 8) {
                var goal = player.goal;
                player.goal = null;
                if (goal.sort == player.need && ripe(goal)) { use(player, goal); player.need = null; }
            }
        } else {
            player.x = Math.clamp(player.x + random.nextInt(-8, 9), 0, terms.size - 1);
            player.z = Math.clamp(player.z + random.nextInt(-8, 9), 0, terms.size - 1);
        }
        if ((int) player.x >> 4 != chunkX || (int) player.z >> 4 != chunkZ) {
            input(player, AbilityTrigger.ON_WORLD_SCAN, null);
            for (var other : players) if (other != player && other.site == player.site && (int) other.x >> 4 == (int) player.x >> 4 && (int) other.z >> 4 == (int) player.z >> 4) {
                input(player, AbilityTrigger.ON_PLAYER_WITNESS, new Thing(other.id.toString(), "player", new TreeMap<>(), other.x, 64, other.z));
                break;
            }
        }
    }

    private void use(Player player, Spot spot) {
        var before = thing(spot);
        String circumstances = holder(player).words(), words = new Thing("", before.kind(), own(spot), 0, 0, 0).words();
        for (var worn : player.worn) { worn.item.addExperience(circumstances); worn.item.addExperience(words); }
        for (var outcome : ecosystem.acted(player.id, new Thing(before.id(), before.kind(), own(spot), 0, 0, 0), true, player.site.position(player.x, player.z)))
            credits.add(new Credit(turn, numbers.get(outcome.context().artifact().getArtifactStorageKey()), outcome.definition().id(), before.kind()));
        spot.since = turn;
        input(player, spot.sort.creature ? AbilityTrigger.ON_ENTITY_INSPECT : AbilityTrigger.ON_BLOCK_INSPECT, before);
        if (spot.sort.crop) input(player, AbilityTrigger.ON_BLOCK_HARVEST, before);
    }

    /** Each worn item hears it, if its slot can: only what is in hand hears a click. */
    private void input(Player player, AbilityTrigger trigger, Thing target) {
        boolean click = trigger == AbilityTrigger.ON_BLOCK_INSPECT || trigger == AbilityTrigger.ON_ENTITY_INSPECT;
        for (int slot = 0; slot < SLOTS.size(); slot++) if (!click || slot == 0) input(player, player.worn[slot], trigger, target);
    }

    /** As the plugin's dispatcher does: the ability used longest ago goes first, and any use makes the whole item recover. */
    private void input(Player player, Worn worn, AbilityTrigger trigger, Thing target) {
        long tick = ecosystem.pool().gameTick();
        var item = worn.item;
        for (var ability : worn.abilities.stream().filter(ability -> ability.trigger() == trigger)
                .sorted(Comparator.comparingLong(ability -> item.abilityReadyAt(ability.id()))).toList()) {
            boolean harvest = ability.id().equals("survival.gentle_harvest");
            if (!harvest && tick < item.abilitiesReadyAt()) return;
            var here = player.site.position(player.x, player.z);
            boolean deliberate = trigger != AbilityTrigger.ON_WORLD_SCAN && trigger != AbilityTrigger.ON_PLAYER_WITNESS;
            if (harvest) { ecosystem.observe(observation(item, ability, here, AbilityOutcomeType.CROP_REPLANT, 1, List.of(), 0, deliberate)); continue; }
            var sense = ability.sense();
            long recovery;
            List<String> subjects;
            if (sense == null) {
                recovery = switch (ability.id()) { case "survival.weather_omen" -> 200; case "social.witness_imprint" -> 100; case "precision.material_insight" -> 60; default -> 80; };
                if (ability.id().equals("engineering.redstone_sympathy") && !Set.of("powered", "lit").stream().anyMatch(target.state()::containsKey)) continue;
                subjects = target == null ? List.of() : List.of(target.id());
            } else {
                var report = sense.sense(new Around(player, item, target));
                if (report == null) continue;
                recovery = (long) sense.size() * Sense.TICKS_PER_PART;
                if (report.remember() != null) item.setAbilityWaypoint("perception.sense", new obtuseloot.artifacts.ArtifactWaypoint(WORLD, report.remember().x(), 64, report.remember().z()));
                var last = worn.told.put(ability.id(), new Told(report.text(), turn));
                boolean quiet = trigger != AbilityTrigger.ON_BLOCK_INSPECT && trigger != AbilityTrigger.ON_ENTITY_INSPECT
                        && last != null && last.text().equals(report.text()) && turn - last.turn() <= 15;
                subjects = quiet ? List.of() : report.about().stream().map(Thing::id).toList();
                if (!quiet) for (var thing : report.about()) if (player.need != null && player.goal == null && thing.kind().equals(player.need.name())) {
                    String way = Thing.way(thing.x() - player.x, 0, thing.z() - player.z);
                    if (way.isEmpty() || report.text().contains(way)) player.goal = player.site.spots.stream().filter(spot -> id(spot).equals(thing.id())).findFirst().orElse(null);
                }
            }
            item.setAbilityReadyAt(ability.id(), tick + recovery);
            ecosystem.observe(observation(item, ability, here, AbilityOutcomeType.INFORMATION, 1, subjects, recovery, deliberate), target == null ? null : target.id());
            if (recovery > 0) return;
        }
    }

    // ------------------------------------------------------------------ terrain

    private static double distance(Player player, Spot spot) { return Math.hypot(player.x - spot.x, player.z - spot.z); }
    private boolean there(Spot spot) { return !spot.sort.property.isEmpty() || turn - spot.since >= terms.regrowth; }
    private String value(Spot spot) {
        int last = spot.sort.values.size() - 1;
        return spot.sort.values.get(Math.min(last, (turn - spot.since) * last / terms.regrowth));
    }
    private boolean ripe(Spot spot) { return there(spot) && (spot.sort.property.isEmpty() || spot.sort.wanted(value(spot))); }
    private static String id(Spot spot) { return "block:" + spot.id; }
    private SortedMap<String, String> own(Spot spot) {
        var state = new TreeMap<String, String>();
        if (!spot.sort.property.isEmpty()) state.put(spot.sort.property, value(spot));
        return state;
    }
    private Thing thing(Spot spot) {
        var state = own(spot);
        if (!spot.sort.creature) { state.put("light", "15"); state.put("biome", "plains"); state.put("height", "64"); }
        return new Thing(id(spot), spot.sort.name, state, spot.x, 64, spot.z);
    }
    private Thing holder(Player player) {
        var state = new TreeMap<String, String>();
        state.put("health", "20"); state.put("food", Integer.toString(10 + turn / 7 % 10)); state.put("light", "15"); state.put("height", "64");
        state.put("biome", "biome_" + player.site.index); state.put("weather", turn / 300 % 4 == 0 ? "rain" : "clear"); state.put("time", turn / 300 % 2 == 0 ? "day" : "night");
        return new Thing(Thing.HOLDER, Thing.HOLDER, state, player.x, 64, player.z);
    }
    private final class Around implements Surroundings {
        final Player player; final Artifact item; final Thing target, holder;
        Around(Player player, Artifact item, Thing target) { this.player = player; this.item = item; this.target = target; holder = ModeledWorld.this.holder(player); }
        @Override public Thing holder() { return holder; }
        @Override public Thing target() { return target; }
        @Override public Thing mark() {
            var mark = item.abilityWaypoint("perception.sense");
            return mark == null ? null : new Thing("place:" + mark.x() + ":" + mark.z(), "remembered place", new TreeMap<>(), mark.x(), 64, mark.z());
        }
        @Override public Thing at(double x, double y, double z) {
            for (var spot : player.site.spots) if (spot.x == Math.floor(x) && spot.z == Math.floor(z) && y == 64 && there(spot)) return ModeledWorld.this.thing(spot);
            if (y < 63) return null; // the ground hides it
            return new Thing("ground:" + x + ":" + y + ":" + z, y < 64 ? "grass_block" : "air", new TreeMap<>(Map.of("light", "15", "biome", "plains", "height", Long.toString((long) y))), x, y, z);
        }
        @Override public Thing nearest(Thing from, Sense.Kind wanted, int range) {
            Thing best = null;
            double closest = Double.MAX_VALUE;
            for (var spot : player.site.spots) {
                double dx = Math.abs(spot.x - from.x()), dz = Math.abs(spot.z - from.z()), far = dx * dx + dz * dz;
                if (dx > range || dz > range || far >= closest || !spot.sort.name.equals(wanted.name()) || !there(spot) || id(spot).equals(from.id())) continue;
                var thing = ModeledWorld.this.thing(spot);
                if (wanted.fits(thing)) { best = thing; closest = far; }
            }
            return best;
        }
    }

    /** Items and nothing else; births happen in memory. */
    private static final class Store implements PlayerStateStore {
        final Map<String, Artifact> items = new HashMap<>();
        @Override public void saveArtifact(UUID id, Artifact artifact) { throw new UnsupportedOperationException(); }
        @Override public Artifact loadArtifact(UUID id) { return null; }
        @Override public void saveArtifactProfile(Artifact artifact) { items.put(artifact.getArtifactStorageKey(), artifact); }
        @Override public Artifact loadArtifactProfile(String key) { return items.get(key); }
        @Override public void saveReputation(UUID id, ArtifactReputation reputation) { }
        @Override public ArtifactReputation loadReputation(UUID id) { return null; }
        @Override public void saveEcologyState(String state) { }
        @Override public String loadEcologyState() { return null; }
    }
}
