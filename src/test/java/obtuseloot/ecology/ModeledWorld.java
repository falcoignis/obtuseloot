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
import obtuseloot.abilities.genome.GenomeRevision;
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
 * player then finds a new one, so the number of items stays the same. Between such trips they break common blocks, as
 * miners do, whether or not an item names them.
 *
 * <p>One world at a time: founders depend on state that the whole process shares. The same terms replay the same history.
 */
final class ModeledWorld implements AutoCloseable {
    /**
     * SELECTION is the plugin. UNAIDED is the same, but founders draw evenly instead of through the generator and its
     * diversity aids. NEUTRAL draws parents evenly and gets as many founders as the selection it is compared with.
     * REDRAWN chooses abilities anew at every birth, as before 2026-12-22. TRACKER is selection on something that cannot
     * evolve: every item says where the nearest thing of one kind is, and only that kind ever changes. KIT has six good
     * ways to find things, up to four in one ability, and changes which and about what. SMALL is the plugin with a
     * {@link Ceiling}, and FROZEN is the plugin for a third of the run and then keeps the largest sizes that worked until
     * then as its ceiling.
     */
    enum Heredity { SELECTION, UNAIDED, NEUTRAL, REDRAWN, FROZEN, SMALL, TRACKER, KIT }
    /** The most readings and conditions in a sense, steps in one reading and abilities in an item. A birth is repeated until it fits. */
    record Ceiling(int tell, int when, int steps, int abilities) {
        static final Ceiling SMALL = new Ceiling(2, 1, 2, 3);
        boolean fits(Sense sense) { return sense == null || sense.tell().size() <= tell && sense.when().size() <= when && steps(sense) <= steps; }
        boolean fits(obtuseloot.abilities.StoredAbilities all) { return all.entries().size() <= abilities && all.entries().stream().allMatch(entry -> fits(entry.sense())); }
        static int steps(Sense sense) {
            return java.util.stream.Stream.concat(sense.tell().stream(), sense.when().stream().map(Sense.Condition::of)).mapToInt(reading -> reading.of().steps().size()).max().orElse(0);
        }
    }
    Ceiling ceiling;
    /** For looking only: without credit for the common things a holder uses in passing, which no server can tell apart. */
    private static final boolean ROUTINE_CREDIT = !Boolean.getBoolean("obtuseloot.noRoutineCredit");
    /** Exploration can let every item have a line of its own again, as before the line was shared. */
    private static final boolean SHARED = !Boolean.getBoolean("obtuseloot.ownLines");
    /** Exploration can take the marks away to see what they do. */
    private static final boolean MARKS = !Boolean.getBoolean("obtuseloot.withoutMarks");
    /**
     * For looking into why the kit leads as it does, with {@link ModeledWorldLook}; the experiment never sets these. The kit
     * with parents drawn evenly, with reaches drawn as the plugin drew them until 2026-12-24 (two to ten), and with more
     * ways than four.
     */
    private static final boolean KIT_EVENLY = Boolean.getBoolean("obtuseloot.kitEvenly"), KIT_RANGES = Boolean.getBoolean("obtuseloot.kitRanges");
    private static final int KIT_WAYS = Integer.getInteger("obtuseloot.kitWays", 4);
    /**
     * For looking into what players do with an ability that has to be asked (since 2026-12-24; the experiment never sets
     * it). Until then nobody in this world clicked to ask an item anything: a click came only with using a creature or a
     * switch, so whatever answers a click was set off by accident alone. With this, whoever wants something that the item
     * in their hand has a click sense for clicks the ground at their feet to ask it, this often a turn while they have
     * nowhere to go.
     */
    /** For finding out what a click's own credit does: without it, what is done on a click counts like anything else done. */
    private static final boolean CLICK_COUNTS = !Boolean.getBoolean("obtuseloot.clickDoesNotCount");
    /** For finding out what the older credit does beside the trials: with this, what is done unasked counts by trial alone. */
    private static final boolean BY_TRIAL_ONLY = Boolean.getBoolean("obtuseloot.byTrialOnly");
    private static final double ASKING = Double.parseDouble(System.getProperty("obtuseloot.asking", "0"));
    /** What is clicked to ask: any block. No sense has met it, so none knows it by name. */
    private static final String GROUND = "ground";
    /** How often a player asked the item in hand. */
    int asks;
    /** Every assumption about the world, in one place. A turn is two seconds. */
    record Terms(int sites, int players, int kindsPerSite, int size, double noticing, double routine, int regrowth, double loss, int needChangeTurns, boolean living, long seed, Doing doing) {
        Terms(int sites, int players, int kindsPerSite, int size, double noticing, double routine, int regrowth, double loss, int needChangeTurns, boolean living, long seed) {
            this(sites, players, kindsPerSite, size, noticing, routine, regrowth, loss, needChangeTurns, living, seed, null);
        }
        /** The same world with players who also jump, fight, shoot, eat and make things. */
        Terms withDeeds() { return new Terms(sites, players, kindsPerSite, size, noticing, routine, regrowth, loss, needChangeTurns, living, seed, Doing.ORDINARY); }
        static Terms steady(long seed) { return new Terms(4, 12, 16, 48, 0.05, 0.2, 60, 1 / 300.0, 0, false, seed); }
        static Terms changing(long seed) { return new Terms(4, 12, 16, 48, 0.05, 0.2, 60, 1 / 300.0, 150, false, seed); }
        /** A small server: five players in one place who put that many found items an hour to use, and a new need every hour. */
        static Terms village(long seed, int found) { return new Terms(1, 5, 16, 48, 0.05, 0.2, 60, found / 6.0 / 1800, 1800, false, seed); }
        /** Three times as wide with as many things in it, so what players want is far away. */
        static Terms wide(long seed, int needChange) { return new Terms(4, 12, 16, 144, 0.05, 0.2, 60, 1 / 300.0, needChange, false, seed); }
        /**
         * As wide, and what players want depends on the hour, the weather and their hunger, and on what they just did: beds at
         * night, food when hungry, a furnace after ore. In the other worlds every want comes out of nowhere.
         */
        static Terms living(long seed) { return new Terms(4, 12, 16, 144, 0.05, 0.2, 60, 1 / 300.0, 150, true, seed); }
        /** Items are lost after some three uses, so there is little to select on. */
        static Terms sparse(long seed) { return new Terms(4, 12, 16, 48, 0.10, 0.2, 150, 1 / 120.0, 60, false, seed); }
    }
    /**
     * What players do besides looking for things, and how often in a turn of two seconds. Every number is an assumption
     * about play, and none depends on an item: nobody here jumps more because an item answers a jump.
     *
     * <p>{@code fight}: a creature comes at the player who holds a tool; one who holds a weapon meets three times as many
     * (2026-12-25: until then everybody met as many, twice what a tool-holder meets now). A fight is one exchange a turn, a blow or a shot by whoever holds
     * a bow, until the creature has taken {@code exchanges} of them and falls. {@code hit}: the share of shots that strike
     * it; the others land in the ground. In each exchange the creature strikes back with chance {@code hurt}, and a third
     * of those blows the shield takes. {@code fall}: a hard landing. {@code breed}: the share of uses of an animal that
     * breed it. {@code played}: the share of the day a player is on the server, which is how fast the clock runs against
     * their play.
     *
     * <p>Since 2026-12-25 a fight can go otherwise, so that what an item does in it can make a difference. A player has
     * twenty points of health. {@code blow}: what a creature's blow takes when the shield does not take it. {@code landing}:
     * what a hard landing takes. {@code mend}: what comes back in a turn. Below half their health a player stops going
     * after things until they are back above fourteen, and one with none left is away for {@code away} turns and comes back
     * whole. A creature strikes only when it can reach the holder. It cannot for one exchange after the holder was thrown
     * up, back or over it, or taken elsewhere, or after it was thrown up or back itself (two exchanges if thrown four
     * blocks or more). It cannot while it is held where it is, while it floats, or while the holder hangs or floats in
     * the air. A holder in the air, or whose creature is out of reach, cannot strike it either, unless they hold a bow;
     * a creature that is held can be struck. Slow falling takes the harm out of a landing, as the soft landing does.
     * Nothing else an item does changes a fight here: not a change of size, not a view from elsewhere, not a glow.
     *
     * <p>Since 2026-12-28 three more acts take the harm out of a hard landing, each as the plugin has it. A glide
     * begins at a jump, or while the holder floats, and ends at the ground, so it spares the landing of the turn it
     * began in and no other; that a glider comes down unhurt is the game's own, as on wings. A body made lighter comes
     * down unhurt while that lasts and for the twelve ticks its weight takes to come back, or to get heavier. A spring throws its holder
     * back up by six tenths of the fall at each landing that hurts, and its last throw comes down unhurt too, so a
     * holder with a spring takes nothing from a hard landing. The game takes a fall's whole blocks over three, so a
     * landing that takes six points is one of nine blocks and spends two landings of a spring: the comedown from 5.4
     * blocks takes two points, and the one from 3.24 takes none.
     *
     * <p>Also from that day, a dot on the holder's own locator bar ({@code beacon}) shows them the way to the thing as
     * words would: where the thing is of the kind they want, they set out for it ({@link #shows}). A wall not seen
     * ({@code window}) changes nothing here: whether the holder happens to look that way is not something this world has.
     *
     * <p>From the same day a hard landing goes as on a server ({@link #falls}). A fall that something spares hurts
     * nobody, so no item is asked about it; one that a spring waits for is the spring's, and no ward is spent on it.
     * Any other is looked at twice: a ward is asked first, and if it takes the landing whole nothing else hears of it;
     * what an evolved ability does in answer comes after the hurt is settled, so it can spare a later landing and
     * never the one that set it off. Until then every hard landing was an occasion for every item at once, and slow
     * falling given in answer to one spared that one.
     */
    record Doing(double jump, double sneak, double fight, int exchanges, double hit, double hurt, double fall, double eat, double craft, double breed, double played,
                 double blow, double landing, double mend, int away) {
        static final Doing ORDINARY = new Doing(.15, .05, .01, 4, .6, .25, .004, .01, .01, .25, .25, 5, 6, .5, 30);
    }
    /** For looking at: how often, at a look every 300 turns, an ability counted for how occasions went, by what it does. */
    final SortedMap<String, Integer> countedWays = new TreeMap<>();
    /** Health lost and deaths, by turn: for telling whether what items do unasked spares their holders anything. */
    /** Looked at every 300 turns: the share of worn items with an ability that does, unasked, something shown to help just then. */
    record Carried(int turn, double share) { }
    final List<Carried> carried = new ArrayList<>();
    private double carriedNow() {
        var worth = new HashMap<String, Boolean>();
        int items = 0, carrying = 0;
        for (var player : players) for (var worn : player.worn) {
            items++;
            boolean any = false;
            for (var ability : worn.abilities) {
                String deed = ability.sense() == null ? ability.id() : ability.sense().deed(catalog.acts()::show);
                if (deed != null && worth.computeIfAbsent(deed, one -> ecosystem.worth(one) > 0)) { any = true; break; }
            }
            if (any) carrying++;
        }
        return items == 0 ? 0 : (double) carrying / items;
    }
    record Harm(int turn, double lost, boolean died) { }
    final List<Harm> harms = new ArrayList<>();
    record Birth(int item, int parent, int turn, List<String> abilities) { }
    /**
     * {@code form} is how this ability led the player there, or null when they went for another reason and the credit is
     * coincidence.
     */
    record Credit(int turn, int item, String ability, String kind, Form form) { boolean led() { return form != null; } }
    /** A want that was met, and whether an item led the player to it. */
    record Met(int turn, String kind, boolean led) { }
    /**
     * Something an evolved ability did to its holder or to the world, whether or not it counted for anything: on what
     * occasion, during what kind of doing, and what it was. {@code way} leaves out what the world supplies and what only
     * makes an act more or less: how far, how long.
     */
    record Done(int turn, int item, String ability, String kind, String way) { }

    static final int TICKS = 40;
    /** When something is wanted; otherwise it is wanted a tenth as often. */
    private static final List<String> CIRCUMSTANCES = List.of("time=day", "time=night", "weather=rain", "weather=clear", "food<15", "");
    private static final List<String> STATES = List.of("age:0:3:7", "powered:false:true", "lit:false:true", "open:false:true", "level:0:1:3", "", "", "");

    /** One sort of thing. Players want it in the last of its states, and it falls back to the first when used. */
    private record Sort(String name, boolean creature, boolean crop, String property, List<String> values, String when, int next) {
        boolean wanted(String value) { return property.isEmpty() || values.getLast().equals(value); }
    }
    private static final class Spot {
        final int id; final Sort sort; final int x, z; int since = -1_000_000; boolean common;
        Spot(int id, Sort sort, int x, int z) { this.id = id; this.sort = sort; this.x = x; this.z = z; }
    }
    private final class Site {
        final int index; final List<Sort> sorts = new ArrayList<>(); final List<Spot> spots = new ArrayList<>(), common = new ArrayList<>();
        final Map<String, List<Spot>> byName = new HashMap<>(); final Map<Integer, List<Spot>> byPlace = new HashMap<>();
        /** What comes at players here, what they eat and what they make, the first most often. */
        List<String> foes = List.of(), foods = List.of(), made = List.of();
        void add(Spot spot) {
            byName.computeIfAbsent(spot.sort.name, ignored -> new ArrayList<>()).add(spot);
            byPlace.computeIfAbsent(spot.x * 1000 + spot.z, ignored -> new ArrayList<>()).add(spot);
        }
        void remove(Sort sort) {
            spots.removeIf(spot -> spot.sort == sort); byName.remove(sort.name);
            byPlace.values().forEach(here -> here.removeIf(spot -> spot.sort == sort));
        }
        Site(int index) { this.index = index; }
        WorldPosition position(double x, double z) { return new WorldPosition(WORLD, index * 10_000 + x, z); }
    }
    private record Told(String text, int turn) { }
    /** What a player has in one slot; {@code told} is what each of its senses said last, so it does not repeat itself. */
    private record Worn(Artifact item, int number, List<AbilityDefinition> abilities, Map<String, Told> told) { }
    /** The six slots the plugin reads: main hand, off hand and armor. */
    private static final List<EquipmentArchetype> SLOTS = List.of(EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.SHIELD,
            EquipmentArchetype.IRON_HELMET, EquipmentArchetype.IRON_CHESTPLATE, EquipmentArchetype.IRON_LEGGINGS, EquipmentArchetype.IRON_BOOTS);
    /** In a world with deeds players hold different things: what a holder does depends on it, and so does what their items can answer. */
    private static final List<EquipmentArchetype> HANDS = List.of(EquipmentArchetype.IRON_PICKAXE, EquipmentArchetype.IRON_SWORD, EquipmentArchetype.BOW, EquipmentArchetype.IRON_SPEAR);
    private static final List<org.bukkit.inventory.EquipmentSlot> PLACES = List.of(org.bukkit.inventory.EquipmentSlot.HAND, org.bukkit.inventory.EquipmentSlot.OFF_HAND,
            org.bukkit.inventory.EquipmentSlot.HEAD, org.bukkit.inventory.EquipmentSlot.CHEST, org.bukkit.inventory.EquipmentSlot.LEGS, org.bukkit.inventory.EquipmentSlot.FEET);
    private final class Player {
        final UUID id; final Site site; final int number; double x, z; Sort need, last; Spot goal; String leader, marker; Form form, markForm; int patience;
        /** How many characters the worn items have put above the hotbar at this moment. */
        int line;
        final Worn[] worn = new Worn[SLOTS.size()];
        /** The creature they are fighting and how many blows it still takes. */
        Thing foe; int exchanges;
        /** Until which tick they hang in the air and look from somewhere else, and how long each effect on them lasts. */
        long heldUntil, viewUntil; final Map<String, Long> effects = new HashMap<>();
        /** Health, how many turns they are still away after losing all of it, and whether they are resting. */
        double health = 20; int away; boolean resting;
        /** Until which tick the creature they fight cannot reach them, and until which it is held where it is. */
        long safeUntil, foeHeldUntil;
        /** A glide begun at this turn's jump; a weight of the holder's own that is changed until then, and whether to less; a spring's landings left, and until when it waits. */
        boolean gliding; long weighedUntil, softUntil, springUntil, floatsFrom; int springs;
        /** What their locator bar shows, and until when. */
        String markedAt; long markedUntil;
        /** Until when the way they came is marked behind them. */
        long trailUntil;
        /** Whether something took the harm out of the landing at hand. */
        boolean landedSoftly;
        Player(UUID id, Site site, int number) { this.id = id; this.site = site; this.number = number; }
    }
    private EquipmentArchetype kind(Player player, int slot) { return slot == 0 && terms.doing != null ? HANDS.get(player.number % HANDS.size()) : SLOTS.get(slot); }
    private static final UUID WORLD = new UUID(0, 77);

    private final Runnable restoreFounders = obtuseloot.abilities.AbilityChoiceFixture.forgetEarlierFounders();
    private final Terms terms;
    private final Heredity heredity;
    private final Random random, terrain;
    private final AbilityRegistry catalog;
    private final SeededAbilityResolver resolver;
    /** Draws for which unasked answers are held back, apart from every other draw. */
    private final Random trials;
    /** Draws for what players do besides, so that a world without deeds replays as it always did. */
    private final Random chance;
    /** How often each occasion came about, and everything evolved abilities did. */
    final Map<AbilityTrigger, Integer> occasions = new EnumMap<>(AbilityTrigger.class);
    final List<Done> done = new ArrayList<>();
    /** The kind of doing the occasion at hand is filed under, and how many ticks into the turn it comes about. */
    private String filing; private int later;
    /** A hurt that is looked at twice, as on a server: true while what may change it is asked, false while the rest is, null otherwise. */
    private Boolean amending;
    /** For tests: the acts of the last {@link #landings} that found nothing to do. */
    final List<String> refused = new ArrayList<>();
    private int nextFoe;
    private final Store store = new Store();
    private final ArtifactManager artifacts = new ArtifactManager(store);
    private final LocalEcosystem ecosystem;
    /** Knows what players did and nothing about items, so whoever is born from it is a founder. */
    private final LocalEcosystem founding;
    private final List<Site> sites = new ArrayList<>();
    private final List<Player> players = new ArrayList<>();
    private final Map<UUID, Player> byId = new HashMap<>();
    private final List<String> names;
    private final Map<String, Integer> numbers = new HashMap<>();
    /** Neutral parents: every item that was in use at a site within the evidence window. */
    private final Map<Integer, List<int[]>> used = new HashMap<>();
    private final List<Artifact> everyone = new ArrayList<>();
    final List<Birth> births = new ArrayList<>();
    final Map<Integer, Integer> deaths = new HashMap<>();
    final List<Credit> credits = new ArrayList<>();
    final List<Met> met = new ArrayList<>();
    /** When each kind of thing that players can want came into the world. */
    final Map<String, Integer> arrivals = new HashMap<>();
    final List<Credit> replants = new ArrayList<>();
    /** What a base ability did when its holder used it on purpose, and what a sense did with a borrowed one. */
    final List<Credit> deeds = new ArrayList<>(), borrowed = new ArrayList<>();
    /** Per 500 turns, the share of births without a parent in the selection this neutral world is compared with. */
    private final double[] founders;
    /** The programs of the senses that existed, by ability id, and how many parts each has. */
    final Map<String, String> programs = new HashMap<>();
    final Map<String, Integer> sizes = new HashMap<>();
    int turn, nextName, nextSpot;
    /**
     * For looking into a run: what happened how often from turn {@code lookFrom} on. While it is never reached, as in the
     * experiment, nothing here is counted and nothing is drawn. Once it is, every worn sense is read once more to see what it would name, and reading
     * a sense that looks for marks clears marks whose block is gone, so such a run is not to the digit the experiment's.
     */
    final Map<String, Integer> look = new TreeMap<>();
    int lookFrom = Integer.MAX_VALUE;
    private int looking;
    private final Map<String, int[]> toldFrom = new HashMap<>();
    private void look(String what) { if (turn >= lookFrom) look.merge(what, 1, Integer::sum); }
    /** What players wear right now, in a line. */
    String wornNow() {
        int items = 0, abilities = 0, senses = 0, withSense = 0, withScan = 0, tells = 0, wheres = 0, whens = 0, kinds = 0;
        var inputs = new TreeMap<String, Integer>();
        for (var player : players) for (var worn : player.worn) {
            items++; abilities += worn.abilities.size();
            var own = worn.abilities.stream().filter(ability -> ability.sense() != null).toList();
            senses += own.size();
            if (!own.isEmpty()) withSense++;
            if (own.stream().anyMatch(ability -> ability.trigger() == AbilityTrigger.ON_WORLD_SCAN)) withScan++;
            var named = new HashSet<String>();
            for (var ability : own) {
                inputs.merge(ability.trigger().name(), 1, Integer::sum);
                tells += ability.sense().tell().size(); whens += ability.sense().when().size();
                for (var reading : ability.sense().tell()) {
                    if (reading.property().equals(Sense.WHERE) && !reading.of().steps().isEmpty()) wheres++;
                    for (var step : reading.of().steps()) if (step instanceof Sense.Nearest near) named.add(near.kind().name());
                }
            }
            kinds += named.size();
        }
        int readings = 0, ending = 0, ranges = 0, filtered = 0, marked = 0, fromTarget = 0, long_ = 0, wantedReadings = 0, wantedKinds = 0, topKinds = 0, wornItems = 0;
        for (var player : players) for (var worn : player.worn) {
            wornItems++;
            var wanted = new HashSet<String>();
            var here = player.site.sorts.stream().map(sort -> sort.name).toList();
            for (var ability : worn.abilities) if (ability.sense() != null) for (var reading : ability.sense().tell()) {
                readings++;
                if (reading.of().steps().isEmpty() || !(reading.of().steps().getLast() instanceof Sense.Nearest near)) continue;
                ending++; ranges += near.range();
                if (!near.kind().state().isEmpty()) filtered++;
                boolean mark = near.kind().name().startsWith(Thing.MARK_OF);
                if (mark) marked++;
                if (reading.of().origin() == Sense.Origin.TARGET) fromTarget++;
                if (reading.of().steps().size() > 1) long_++;
                String kind = mark ? near.kind().name().substring(Thing.MARK_OF.length()) : near.kind().name();
                if (here.contains(kind)) { wantedReadings++; wanted.add(kind); }
            }
            wantedKinds += wanted.size();
            topKinds += (int) wanted.stream().filter(kind -> here.indexOf(kind) < 4).count();
        }
        System.out.printf(Locale.ROOT, "readings of worn senses: %d, %.0f%% end at the nearest thing of a kind; of those the mean range is %.1f, %.0f%% ask for a state, %.0f%% look for marks, %.0f%% start from the other player, %.0f%% take more than one step, %.0f%% name something players here can want; an item names %.2f such kinds, %.2f of the four most wanted%n",
                readings, 100.0 * ending / Math.max(1, readings), ranges / (double) Math.max(1, ending), 100.0 * filtered / Math.max(1, ending), 100.0 * marked / Math.max(1, ending), 100.0 * fromTarget / Math.max(1, ending),
                100.0 * long_ / Math.max(1, ending), 100.0 * wantedReadings / Math.max(1, ending), wantedKinds / (double) wornItems, topKinds / (double) wornItems);
        var rates = players.stream().flatMap(player -> Arrays.stream(player.worn)).mapToDouble(worn -> obtuseloot.abilities.genome.GenomeMutationEngine.amplitude(worn.item.getGenome()) / obtuseloot.abilities.genome.GenomeMutationEngine.MEAN_AMPLITUDE).sorted().toArray();
        System.out.printf(Locale.ROOT, "how readily worn items change, as a multiple of the middle: lowest %.2f, quarter %.2f, median %.2f, three quarters %.2f, highest %.2f%n", rates[0], rates[rates.length / 4], rates[rates.length / 2], rates[rates.length * 3 / 4], rates[rates.length - 1]);
        return String.format(Locale.ROOT, "worn now: %.2f abilities an item, %.2f senses; %.0f%% of items have a sense, %.0f%% one that listens to travelling; a sense tells %.2f things, %.2f of them where something is, under %.2f conditions; an item names %.2f kinds; inputs %s",
                abilities / (double) items, senses / (double) items, 100.0 * withSense / items, 100.0 * withScan / items, tells / (double) Math.max(1, senses), wheres / (double) Math.max(1, senses), whens / (double) Math.max(1, senses), kinds / (double) items, inputs);
    }
    /** For looking at a world with deeds: what came about, what evolved abilities did with it, and what is worn at the end. */
    String doingNow(int turns) {
        var text = new StringBuilder("occasions " + occasions);
        var thirds = OpenEndedness.measure(this, turns).thirds();
        for (int third = 0; third < 3; third++) {
            var v = thirds.get(third);
            text.append(String.format(Locale.ROOT, "%n  third %d: %.1f ways of doing among 100 abilities that do something, %.1f such abilities for each player in 1,000 turns, %.2f new ways in 1,000 turns", third + 1, v.doing(), v.doers(), v.fresh()));
        }
        int from = turns - turns / 3;
        var late = done.stream().filter(use -> use.turn() >= from).toList();
        var ways = late.stream().collect(java.util.stream.Collectors.groupingBy(Done::way, java.util.stream.Collectors.counting())).entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(12).map(entry -> entry.getKey() + " " + Math.round(1000.0 * entry.getValue() / Math.max(1, late.size())) / 10.0 + "%").toList();
        text.append("\n  what was done most often in the last third: ").append(ways);
        var kinds = late.stream().collect(java.util.stream.Collectors.groupingBy(Done::kind, java.util.stream.Collectors.counting()));
        text.append("\n  filed under ").append(kinds.size()).append(" kinds of doing");
        // How much one item tells or does: each base ability is one thing, an evolved one as many as it has lines.
        var much = new TreeMap<Integer, Integer>();
        for (var player : players) for (var item : player.worn) much.merge(item.abilities.stream().mapToInt(ability -> ability.sense() == null ? 1 : ability.sense().tell().size()).sum(), 1, Integer::sum);
        text.append("\n  things one item tells or does, and how many items: ").append(much);
        int senses = 0, acting = 0, shared = 0, clock = 0, play = 0, deed = 0, worn = 0, shows = 0;
        var inputs = new TreeMap<String, Integer>();
        var verbs = new TreeMap<String, Integer>();
        double dials = 0; int dialed = 0;
        for (var player : players) for (var item : player.worn) for (var ability : item.abilities) {
            var sense = ability.sense();
            if (sense == null) continue;
            senses++;
            inputs.merge(sense.input().name().substring(3).toLowerCase(Locale.ROOT), 1, Integer::sum);
            boolean acts = false;
            for (var reading : sense.tell()) {
                var verb = reading.act() == null || catalog.verbs() == null ? null : catalog.verbs().get(reading.act());
                if (verb == null) continue;
                verbs.merge(verb.name(), 1, Integer::sum);
                if (verb.skill().show()) { shows++; continue; }
                acts = true;
                var settled = verb.skill().settled(reading.args());
                for (int at = 0; at < verb.skill().dials().size(); at++) {
                    var dial = verb.skill().dials().get(at);
                    if (!dial.words().isEmpty() || dial.most() == dial.least()) continue;
                    dials += (Integer.parseInt(settled.get(at)) - dial.least()) / (double) (dial.most() - dial.least()); dialed++;
                }
            }
            if (acts) acting++;
            if (sense.input() == Sense.WORN) worn++;
            else if (sense.pace().charges() == 0) shared++;
            else if (sense.pace().by() instanceof Sense.Wait wait) { if (wait.away()) clock++; else play++; }
            else deed++;
        }
        text.append(String.format(Locale.ROOT, "%n  worn at the end: %d evolved abilities on %d items, %d of them act; pace: %d shared, %d charges by the clock, %d by play, %d by a deed, %d kept while worn; number dials stand at %.0f%% of their span on average; verbs %s; occasions %s",
                senses, population(), acting, shared, clock, play, deed, worn, dialed == 0 ? 0 : 100 * dials / dialed, verbs, inputs));
        text.append(String.format(Locale.ROOT, "%n  base abilities answered what happened %d times; evolved ones did something %d times; trips led %d", deeds.size(), done.size(), credits.stream().filter(Credit::led).count()));
        for (int third = 0; third < 3; third++) text.append(String.format(Locale.ROOT, "%n  third %d: health lost %.1f and deaths %.3f for each player in 1,000 turns", third + 1, thirds.get(third).harm(), thirds.get(third).died()));
        var tried = ecosystem.tried();
        text.append(String.format(Locale.ROOT, "%n  at the end: %d deeds tried, %d of them (in some measure) with at least %d answered and as many passed, %d shown to help",
                tried.stream().map(Fortunes.Tried::deed).distinct().count(), tried.stream().filter(one -> one.answered() >= Fortunes.ENOUGH && one.passed() >= Fortunes.ENOUGH).map(Fortunes.Tried::deed).distinct().count(),
                Fortunes.ENOUGH, tried.stream().filter(one -> one.worth() > 0).map(Fortunes.Tried::deed).distinct().count()));
        for (var one : tried) if (one.worth() > 0)
            text.append(String.format(Locale.ROOT, "%n    %s, %s: %+.3f better, %d answered and %d passed, an answer worth %.3f", one.deed(), one.measure().name().toLowerCase(Locale.ROOT),
                    one.better(), one.answered(), one.passed(), one.worth()));
        // The same over the whole run, looked at every 300 turns: is it what can make a difference here?
        text.append("\n  shown to help during the run, and at how many looks: ").append(countedWays);
        return text.toString();
    }
    private boolean names(Worn worn, Sort need, AbilityTrigger input) {
        return worn.abilities.stream().anyMatch(ability -> ability.sense() != null && (input == null || ability.trigger() == input)
                && (ability.effectPattern().contains("near:" + need.name + "[") || ability.effectPattern().contains("near:" + Thing.MARK_OF + need.name + "[")));
    }
    int population() { return players.size() * SLOTS.size(); }
    int players() { return players.size(); }

    ModeledWorld(Terms terms, Heredity heredity) { this(terms, heredity, new double[0]); }
    ModeledWorld(Terms terms, Heredity heredity, double[] founders) {
        this.terms = terms; this.heredity = heredity; this.founders = founders;
        // A world without deeds brings about five occasions, and an ability that answered a blow or a shot would never be set
        // off there, so no item is born with one. A world with deeds brings about every occasion but being worn, as a server does.
        catalog = terms.doing != null ? new AbilityRegistry().implementedOnly() : new AbilityRegistry().withoutVerbs().implementedOnly().answering(List.of(AbilityTrigger.ON_WORLD_SCAN,
                AbilityTrigger.ON_PLAYER_WITNESS, AbilityTrigger.ON_BLOCK_HARVEST, AbilityTrigger.ON_BLOCK_INSPECT, AbilityTrigger.ON_ENTITY_INSPECT));
        resolver = new SeededAbilityResolver(catalog, new obtuseloot.memory.ArtifactMemoryEngine(), new obtuseloot.ecosystem.ArtifactEcosystemSelfBalancingEngine(),
                new obtuseloot.lineage.LineageRegistry(), new obtuseloot.lineage.LineageInfluenceResolver(), null);
        chance = new Random(terms.seed ^ 0x4445454453L);
        trials = new Random(terms.seed ^ 0x545249414CL);
        random = new Random(terms.seed); terrain = new Random(terms.seed ^ 0x5445525241494EL);
        var identities = new Random(terms.seed ^ 0x4944454E54495459L);
        ecosystem = new LocalEcosystem(store, artifacts, new LocalInheritancePool(), catalog,
                () -> "artifact:" + new UUID(identities.nextLong(), identities.nextLong()));
        // Only health is counted here: nothing an item does in this world changes food, experience or what is picked up.
        // For finding out what the starting abilities of round 7 cost: with this, a new ability is never drawn from them.
        if (Boolean.getBoolean("obtuseloot.withoutNamedStarters")) try {
            var starters = AbilityRegistry.class.getDeclaredField("starters");
            starters.setAccessible(true);
            starters.set(catalog, catalog.starters().stream().filter(starter -> starter.name() == null).toList());
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        // For the same: with this, the nine verbs of round 7 do not exist either.
        if (Boolean.getBoolean("obtuseloot.withoutNewVerbs")) try {
            var starters = AbilityRegistry.class.getDeclaredField("starters");
            starters.setAccessible(true);
            starters.set(catalog, catalog.starters().stream().filter(starter -> starter.name() == null).toList());
            var byName = obtuseloot.abilities.verbs.Verbs.class.getDeclaredField("byName");
            byName.setAccessible(true);
            ((Map<?, ?>) byName.get(catalog.verbs())).keySet().removeAll(Set.of("carry", "ride", "tether", "lure", "recall", "guide", "gather", "lantern", "strew"));
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
        // For finding out what the trials cost: with this, nothing done unasked is tried or selected for.
        if (Boolean.getBoolean("obtuseloot.withoutTrials")) ecosystem.passOneIn(0);
        if (terms.doing != null) ecosystem.standings(id -> { var player = byId.get(id); return player == null || player.away > 0 ? null : new Fortunes.Standing(player.health, 0, 0, 0); });
        founding = new LocalEcosystem(store, artifacts, new LocalInheritancePool(), catalog,
                () -> "artifact:" + UUID.nameUUIDFromBytes(("founder" + everyone.size()).getBytes()));
        names = new ArrayList<>(Arrays.stream(org.bukkit.Material.values()).map(Enum::name).filter(name -> !name.startsWith("LEGACY_"))
                .map(name -> name.toLowerCase(Locale.ROOT)).toList());
        Collections.shuffle(names, terrain);
        for (int s = 0; s < terms.sites; s++) {
            var site = new Site(s);
            sites.add(site);
            if (terms.doing != null) { site.foes = some(FOES, s, 4); site.foods = some(FOODS, s, 3); site.made = some(MADE, s, 5); }
            for (int k = 0; k < terms.kindsPerSite; k++) settle(site, k);
            for (int k = 0; k < 2; k++) {
                var sort = new Sort(names.get(nextName++), false, false, "", List.of(), "", -1);
                for (int i = 0; i < 100 * terms.size / 48 * terms.size / 48; i++) { var spot = new Spot(nextSpot++, sort, terrain.nextInt(terms.size), terrain.nextInt(terms.size)); spot.common = true; site.common.add(spot); site.add(spot); }
            }
            for (int p = 0; p < terms.players; p++) {
                var player = new Player(new UUID(1, players.size()), site, players.size());
                player.x = random.nextInt(terms.size); player.z = random.nextInt(terms.size);
                players.add(player); byId.put(player.id, player);
                for (int slot = 0; slot < SLOTS.size(); slot++) equip(player, slot);
            }
        }
    }

    /** A new sort of thing takes that place in what the site's players want, most wanted first. */
    private void settle(Site site, int place) {
        String[] state = STATES.get(terrain.nextInt(STATES.size())).split(":");
        boolean creature = terrain.nextInt(4) == 0;
        var values = List.of(state).subList(Math.min(1, state.length - 1), state.length);
        var sort = new Sort(names.get(nextName++ % names.size()), creature, !creature && state[0].equals("age"), state[0], state[0].isEmpty() ? List.of() : values,
                terms.living ? CIRCUMSTANCES.get(terrain.nextInt(CIRCUMSTANCES.size())) : "", terms.living ? terrain.nextInt(terms.kindsPerSite) : -1);
        arrivals.put(sort.name, turn);
        if (place < site.sorts.size()) {
            var gone = site.sorts.set(place, sort);
            site.remove(gone);
            for (var player : players) if (player.site == site) { if (player.need == gone) player.need = null; if (player.goal != null && player.goal.sort == gone) player.goal = null; }
        } else site.sorts.add(sort);
        for (int i = 0; i < 8; i++) {
            var spot = new Spot(nextSpot++, sort, terrain.nextInt(terms.size), terrain.nextInt(terms.size));
            spot.since = turn - terrain.nextInt(terms.regrowth * 2);
            site.spots.add(spot); site.add(spot);
        }
    }
    /** The share of births without a parent, per 500 turns. */
    double[] foundersByTime() {
        double[] all = new double[turn / 500 + 1], without = new double[all.length];
        for (var birth : births) if (birth.turn > 0) { all[birth.turn / 500]++; if (birth.parent < 0) without[birth.turn / 500]++; }
        for (int i = 0; i < all.length; i++) without[i] /= Math.max(1, all[i]);
        return without;
    }

    @Override public void close() { restoreFounders.run(); }

    void run(int turns) {
        if (heredity == Heredity.SMALL) ceiling = Ceiling.SMALL;
        for (int end = turn + turns, freeze = turn + turns / 3; turn < end; turn++) {
            if (heredity == Heredity.FROZEN && turn == freeze) ceiling = reached();
            for (int t = 0; t < TICKS; t++) ecosystem.advanceTick();
            if (terms.doing != null && turn % 300 == 299) {
                for (var one : ecosystem.tried())
                    if (one.worth() > 0) countedWays.merge(one.deed() + " (" + one.measure().name().toLowerCase(Locale.ROOT) + ")", 1, Integer::sum);
                carried.add(new Carried(turn, carriedNow()));
            }
            if (terms.needChangeTurns > 0 && turn > 0 && turn % terms.needChangeTurns == 0)
                settle(sites.get(terrain.nextInt(terms.sites)), terrain.nextInt(terms.kindsPerSite));
            for (var player : players) {
                for (int slot = 0; slot < SLOTS.size(); slot++)
                    if (random.nextDouble() < terms.loss) { deaths.put(player.worn[slot].number, turn); equip(player, slot); }
                if (player.away > 0) { player.away--; continue; }
                if (!player.resting) act(player);
                if (terms.doing != null) deeds(player);
            }
        }
    }

    // ------------------------------------------------------------------ items

    private void equip(Player player, int slot) {
        var here = player.site.position(player.x, player.z);
        var from = heredity == Heredity.KIT && KIT_EVENLY && everyone.size() >= population() ? evenly(player) : heredity != Heredity.NEUTRAL ? ecosystem
                : everyone.size() < population() || random.nextDouble() < founders[Math.min(founders.length - 1, turn / 500)] ? founding : evenly(player);
        var item = from.createEquipment(player.id, kind(player, slot), here, random);
        int parent = item.getParentStorageKey() == null ? -1 : numbers.get(item.getParentStorageKey());
        if (heredity == Heredity.REDRAWN) item.setAbilities(null);
        if (heredity == Heredity.UNAIDED && parent < 0) item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.evenly(catalog, item, random));
        if (heredity == Heredity.TRACKER) item.setAbilities(tracker(item, parent < 0 ? null : everyone.get(parent)));
        if (heredity == Heredity.KIT) item.setAbilities(kit(item, parent < 0 ? null : everyone.get(parent)));
        if (parent >= 0 && ceiling != null) {
            for (int again = 0; again < 100 && !ceiling.fits(item.getAbilities()); again++) item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.inherit(catalog, everyone.get(parent), item, random));
            if (!ceiling.fits(item.getAbilities())) { var limit = ceiling; item.setAbilities(obtuseloot.abilities.AbilityChoiceFixture.only(item.getAbilities(), entry -> limit.fits(entry.sense()))); }
        }
        var abilities = resolver.resolve(item, item.getItemReputation()).abilities();
        int number = everyone.size();
        player.worn[slot] = new Worn(item, number, abilities, new HashMap<>());
        everyone.add(item);
        numbers.put(item.getArtifactStorageKey(), number);
        used.computeIfAbsent(player.site.index, ignored -> new ArrayList<>()).add(new int[]{number});
        for (var ability : abilities) if (ability.sense() != null) { programs.put(ability.id(), ability.effectPattern()); sizes.put(ability.id(), ability.sense().size()); }
        births.add(new Birth(number, parent, turn, abilities.stream().map(AbilityDefinition::id).toList()));
    }

    /** Three births in five change what the item looks for, as often as an ability of the plugin changes. */
    private obtuseloot.abilities.StoredAbilities tracker(Artifact item, Artifact parent) {
        if (parent != null && random.nextDouble() < .4) return parent.getAbilities();
        var known = item.getExperience().stream().map(Thing::parse).map(Thing::kind).filter(kind -> !kind.equals(Thing.HOLDER)).toList();
        if (parent != null) known = parent.getExperience().stream().map(Thing::parse).map(Thing::kind).filter(kind -> !kind.equals(Thing.HOLDER)).toList();
        String kind = known.isEmpty() ? item.getArtifactSeed() % 2 == 0 ? "stone" : "dirt" : known.get(random.nextInt(known.size()));
        return obtuseloot.abilities.AbilityChoiceFixture.sense(catalog, Sense.parse("on_world_scan tell holder/near:" + kind + "[]:" + Sense.MAX_RANGE + ".where"));
    }

    /** The largest sizes among the abilities that led to something at least five times, and among the items that had them. */
    private Ceiling reached() {
        var often = new HashMap<String, Integer>();
        for (var credit : credits) if (credit.led()) often.merge(credit.ability(), 1, Integer::sum);
        often.values().removeIf(times -> times < OpenEndedness.WORKS);
        var senses = often.keySet().stream().map(programs::get).filter(Objects::nonNull).map(Sense::parse).toList();
        return new Ceiling(senses.stream().mapToInt(sense -> sense.tell().size()).max().orElse(1), senses.stream().mapToInt(sense -> sense.when().size()).max().orElse(0),
                senses.stream().mapToInt(Ceiling::steps).max().orElse(1), births.stream().filter(birth -> birth.abilities().stream().anyMatch(often::containsKey)).mapToInt(birth -> birth.abilities().size()).max().orElse(1));
    }
    private String known(Artifact from) {
        var known = from.getExperience().stream().map(Thing::parse).filter(thing -> !thing.kind().equals(Thing.HOLDER)).toList();
        return known.isEmpty() ? "dirt[]" : known.get(random.nextInt(known.size())).words();
    }
    private String way(Artifact from) {
        String words = known(from), kind = words.substring(0, words.indexOf('[')), other = known(from);
        other = other.substring(0, other.indexOf('['));
        String r = KIT_RANGES ? "" + random.nextInt(2, Sense.MAX_RANGE + 1) : "10", q = KIT_RANGES ? "" + random.nextInt(2, Sense.MAX_RANGE + 1) : "10";
        return "holder/near:" + switch (random.nextInt(6)) {
            case 0 -> kind + "[]:" + r + ".where";
            case 1 -> "mark_of_" + kind + "[]:" + r + ".where";
            case 2 -> words + ":" + r + ".where";
            case 3 -> kind + "[]:" + r + ".remember";
            case 4 -> kind + "[]:" + r + "/near:" + other + "[]:" + q + ".where";
            default -> "mark_of_" + kind + "[]:" + r + "/near:" + other + "[]:" + q + ".where";
        };
    }
    private obtuseloot.abilities.StoredAbilities kit(Artifact item, Artifact parent) {
        if (parent != null && random.nextDouble() < .4) return parent.getAbilities();
        var tell = parent == null ? new ArrayList<String>() : new ArrayList<>(List.of(parent.getAbilities().entries().getFirst().sense().encode().split(" tell ")[1].split(" \\+ ")));
        String fresh = way(parent == null ? item : parent);
        int at = tell.isEmpty() ? 0 : random.nextInt(tell.size());
        if (tell.isEmpty()) tell.add(fresh);
        else switch (random.nextInt(3)) {
            case 0 -> { if (tell.size() < KIT_WAYS && !tell.contains(fresh)) tell.add(fresh); }
            case 1 -> { if (tell.size() > 1) tell.remove(at); }
            default -> { if (!tell.contains(fresh)) tell.set(at, fresh); }
        }
        return obtuseloot.abilities.AbilityChoiceFixture.sense(catalog, Sense.parse("on_world_scan tell " + String.join(" + ", tell)));
    }

    /** The same birth code, but every item in use here within the evidence window is equally likely to be the parent. */
    private LocalEcosystem evenly(Player player) {
        var pool = new LocalInheritancePool();
        var candidates = used.computeIfAbsent(player.site.index, ignored -> new ArrayList<>());
        int window = (int) (obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks() / TICKS);
        candidates.removeIf(entry -> deaths.getOrDefault(entry[0], turn) < turn - window);
        if (!candidates.isEmpty()) {
            var item = everyone.get(candidates.get(random.nextInt(candidates.size()))[0]);
            var any = resolver.resolve(item, item.getItemReputation()).abilities().getFirst();
            pool.record(observation(item, any, player.site.position(player.x, player.z), AbilityOutcomeType.CROP_REPLANT, 1, List.of(), 0, false), 1);
        }
        return new LocalEcosystem(store, artifacts, pool, catalog, () -> "artifact:" + UUID.nameUUIDFromBytes(("neutral" + everyone.size()).getBytes()));
    }
    private AbilityOutcomeObservation observation(Artifact item, AbilityDefinition ability, WorldPosition where, AbilityOutcomeType type,
                                                  double benefit, List<String> subjects, long recovery, boolean deliberate) {
        return observation(item, ability, where, type, benefit, subjects, recovery, deliberate, type + ":" + turn);
    }
    private AbilityOutcomeObservation observation(Artifact item, AbilityDefinition ability, WorldPosition where, AbilityOutcomeType type,
                                                  double benefit, List<String> subjects, long recovery, boolean deliberate, String key) {
        var runtime = deliberate ? AbilityRuntimeContext.intentional(AbilitySource.OTHER) : AbilityRuntimeContext.passive(AbilitySource.OTHER);
        var context = new AbilityEventContext(ability.trigger(), item, item.getItemReputation(), 1, "modeled", runtime, null, true, where)
                .withGameTick(ecosystem.pool().gameTick());
        var result = AbilityExecutionResult.observed(ability, context, type, benefit, null, "").withObservationKey(key)
                .withPerformance(new AbilityPerformanceMeasurement(benefit, recovery)).withSubjects(subjects);
        return new AbilityOutcomeObservation(context, result, ability, 0);
    }

    // ------------------------------------------------------------------ players

    private void want(Player player) {
        // The first sort is wanted most, the next half as often, then a third as often, and so on.
        double[] wanted = new double[player.site.sorts.size()];
        double total = 0;
        for (int k = 0; k < wanted.length; k++) total += wanted[k] = (suits(player, player.site.sorts.get(k)) ? 1 : .1) / (k + 1);
        double roll = random.nextDouble() * total;
        int place = 0;
        while (place < wanted.length - 1 && (roll -= wanted[place]) > 0) place++;
        if (terms.living && player.last != null && random.nextBoolean()) place = player.last.next;
        player.last = null;
        player.need = player.site.sorts.get(place); player.goal = null; player.leader = null; player.form = null; player.patience = 30;
    }
    private void act(Player player) {
        if (player.need == null || --player.patience <= 0) want(player);
        int chunkX = (int) player.x >> 4, chunkZ = (int) player.z >> 4;
        if (player.goal == null && random.nextDouble() < terms.noticing) {
            player.goal = player.site.spots.stream().filter(spot -> spot.sort == player.need && ripe(spot) && distance(player, spot) <= 12)
                    .min(Comparator.comparingDouble(spot -> distance(player, spot))).orElse(null);
            // Whoever holds something that brings on what they want goes to one that is not ready yet and uses it there.
            if (player.goal == null) player.goal = player.site.spots.stream().filter(spot -> spot.sort == player.need && !ripe(spot) && distance(player, spot) <= 12 && tends(player, spot))
                    .min(Comparator.comparingDouble(spot -> distance(player, spot))).orElse(null);
        }
        if (ASKING > 0 && player.goal == null && player.need != null && names(player.worn[0], player.need, AbilityTrigger.ON_BLOCK_INSPECT) && random.nextDouble() < ASKING) {
            asks++;
            input(player, AbilityTrigger.ON_BLOCK_INSPECT, new Thing(GROUND + ":" + (int) player.x + "," + (int) player.z, GROUND, new TreeMap<>(), player.x, 64, player.z));
        }
        if (player.goal != null) {
            double distance = distance(player, player.goal), step = Math.min(8, distance);
            if (distance > 0) { player.x += (player.goal.x - player.x) / distance * step; player.z += (player.goal.z - player.z) / distance * step; }
            if (distance <= 8) {
                var goal = player.goal;
                player.goal = null;
                if (player.leader != null) look("arrived led: " + (goal.sort != player.need ? "no longer wanted" : ripe(goal) ? "ripe" : there(goal) ? "there, not ripe" : "gone"));
                if (goal.sort == player.need && !ripe(goal) && there(goal) && tends(player, goal)) input(player, AbilityTrigger.ON_BLOCK_INSPECT, thing(goal));
                if (goal.sort == player.need && ripe(goal)) { met.add(new Met(turn, goal.sort.name, player.leader != null)); player.last = goal.sort; use(player, goal); if (!terms.living) player.need = null; }
                if (player.goal == null) { player.leader = null; player.form = null; }
            }
        } else {
            player.x = Math.clamp(player.x + random.nextInt(-8, 9), 0, terms.size - 1);
            player.z = Math.clamp(player.z + random.nextInt(-8, 9), 0, terms.size - 1);
            if (random.nextDouble() < terms.routine) player.site.common.stream().filter(spot -> turn - spot.since >= 10 && distance(player, spot) <= 5)
                    .min(Comparator.comparingDouble(spot -> distance(player, spot))).ifPresent(spot -> use(player, spot));
        }
        if ((int) player.x >> 4 != chunkX || (int) player.z >> 4 != chunkZ) {
            input(player, AbilityTrigger.ON_WORLD_SCAN, null);
            for (var other : players) if (other != player && other.site == player.site && (int) other.x >> 4 == (int) player.x >> 4 && (int) other.z >> 4 == (int) player.z >> 4) {
                input(player, AbilityTrigger.ON_PLAYER_WITNESS, new Thing(other.id.toString(), "player", new TreeMap<>(), other.x, 64, other.z));
                break;
            }
        }
    }

    private boolean suits(Player player, Sort sort) {
        if (sort.when.isEmpty()) return true;
        var state = holder(player).state();
        return sort.when.equals("food<15") ? Integer.parseInt(state.get("food")) < 15 : sort.when.equals("time=" + state.get("time")) || sort.when.equals("weather=" + state.get("weather"));
    }
    private void use(Player player, Spot spot) {
        var before = thing(spot);
        String circumstances = holder(player).words(), words = new Thing("", before.kind(), own(spot), 0, 0, 0).words();
        for (var worn : player.worn) { worn.item.addExperience(circumstances); worn.item.addExperience(words); }
        // Animals and things with a switch are clicked; everything else is broken, and nobody clicks it first.
        boolean click = spot.sort.creature || !spot.sort.property.isEmpty() && !spot.sort.crop;
        var acted = new Thing(before.id(), before.kind(), own(spot), 0, 0, 0);
        if (ROUTINE_CREDIT || !spot.common) founding.acted(player.id, acted, click, player.site.position(player.x, player.z));
        if (ROUTINE_CREDIT || !spot.common) for (var outcome : ecosystem.acted(player.id, acted, click, player.site.position(player.x, player.z))) {
            int item = numbers.get(outcome.context().artifact().getArtifactStorageKey());
            boolean marked = outcome.result().observationKey().startsWith(Thing.MARKED);
            boolean led = marked ? player.leader != null && outcome.context().artifact().getArtifactStorageKey().equals(player.marker) : (item + outcome.definition().id()).equals(player.leader);
            credits.add(new Credit(turn, item, outcome.definition().id(), before.kind(), !led ? null : marked ? player.markForm : player.form));
            if (turn >= lookFrom) { var from = toldFrom.get(player.id + (marked ? Thing.MARKED : "") + before.id()); if (from != null) look("credit " + (led ? "led" : spot.common ? "in passing" : "other") + ": told " + Math.min(15, turn - from[0]) + " turns before; " + (from[1] <= 4 ? "within reach" : from[1] <= 10 ? "5 to 10 blocks away" : "farther") + " then"); }
            look(led ? "credit: led" + (marked ? " by a mark" : "") : "credit by coincidence: " + (marked ? "a mark on " : "") + (spot.common ? "a common block the holder uses in passing" : spot.sort == player.need ? "what the holder wanted and " + (player.leader != null ? "another item led them to" : "found without help") : "something else"));
        }
        spot.since = turn;
        // They know what comes next while they are still at it, so what an item says about the thing in hand can help.
        if (terms.living && spot.sort == player.need) want(player);
        if (click) input(player, spot.sort.creature ? AbilityTrigger.ON_ENTITY_INSPECT : AbilityTrigger.ON_BLOCK_INSPECT, before);
        if (spot.sort.crop) input(player, AbilityTrigger.ON_BLOCK_HARVEST, before);
        if (terms.doing == null) return;
        // What is broken drops something, and an animal that was fed may have young.
        if (!click) deed(player, AbilityTrigger.ON_BLOCK_BREAK, before, before.kind());
        if (spot.sort.creature && chance.nextDouble() < terms.doing.breed) deed(player, AbilityTrigger.ON_BREED, before, before.kind());
    }

    // ------------------------------------------------------------------ what players do besides

    private static final List<String> FOES = List.of("zombie", "skeleton", "spider", "creeper", "drowned", "slime", "witch", "enderman");
    private static final List<String> FOODS = List.of("bread", "cooked_beef", "apple", "baked_potato", "carrot", "cooked_cod");
    private static final List<String> MADE = List.of("torch", "stick", "oak_planks", "chest", "furnace", "ladder", "bucket", "iron_ingot", "bread", "arrow");
    /** Every place has some of them, and its neighbour partly others. */
    private static List<String> some(List<String> of, int site, int many) {
        var some = new ArrayList<String>(many);
        for (int k = 0; k < many; k++) some.add(of.get((site * 2 + k) % of.size()));
        return some;
    }
    /** The first most often, the next half as often, then a third as often, as with what players want. */
    private String pick(List<String> of) {
        double total = 0;
        for (int k = 0; k < of.size(); k++) total += 1.0 / (k + 1);
        double roll = chance.nextDouble() * total;
        int at = 0;
        while (at < of.size() - 1 && (roll -= 1.0 / (at + 1)) > 0) at++;
        return of.get(at);
    }
    /** What was made or eaten is known by what it is; it is nowhere, and nothing can be done to it. */
    private static Thing made(String kind) { return new Thing("made:" + kind, kind, new TreeMap<>(), 0, 0, 0); }
    private static boolean nowhere(Thing thing) { return thing.id().startsWith("made:"); }
    private static boolean shot(Thing thing) { return thing.id().startsWith("shot:"); }
    private static boolean foe(Thing thing) { return thing.id().startsWith("foe:"); }

    /** One turn of what a player does besides going after things. Nothing here asks what they have on. */
    private void deeds(Player player) {
        var doing = terms.doing;
        later = 0;
        player.health = Math.min(20, player.health + doing.mend);
        if (player.health < 10) player.resting = true; else if (player.health >= 14) player.resting = false;
        player.gliding = false;
        if (chance.nextDouble() < doing.jump) deed(player, AbilityTrigger.ON_JUMP, null, "jump");
        if (chance.nextDouble() < doing.sneak) deed(player, AbilityTrigger.ON_SNEAK, null, "sneak");
        if (chance.nextDouble() < doing.fall && falls(player, () -> deed(player, AbilityTrigger.ON_HURT, null, "fall"))) return;
        if (chance.nextDouble() < doing.eat) { String food = pick(player.site.foods); deed(player, AbilityTrigger.ON_EAT, made(food), food); }
        if (chance.nextDouble() < doing.craft) {
            String thing = pick(player.site.made);
            for (var worn : player.worn) worn.item.addExperience(thing + "[]");
            deed(player, AbilityTrigger.ON_CRAFT, made(thing), thing);
        }
        if (player.foe == null && chance.nextDouble() < doing.fight * (kind(player, 0) == EquipmentArchetype.IRON_PICKAXE ? 1 : 3)) {
            player.foe = new Thing("foe:" + nextFoe++, pick(player.site.foes), new TreeMap<>(Map.of("health", "20")), player.x + 2, 64, player.z);
            player.exchanges = doing.exchanges;
            deed(player, AbilityTrigger.ON_NOTICED, player.foe, player.foe.kind());
        }
        if (player.foe == null) return;
        // It stays at them while they go on with what they were doing.
        var foe = player.foe = new Thing(player.foe.id(), player.foe.kind(), player.foe.state(), player.x + 2, 64, player.z);
        boolean bow = kind(player, 0) == EquipmentArchetype.BOW;
        // Whoever is in the air, or whose creature is out of reach, cannot strike it; an arrow still can.
        if (!bow && (aloft(player) || now() <= player.safeUntil && now() > player.foeHeldUntil)) { later = 30; strikesBack(player, foe); later = 0; return; }
        if (bow) {
            // A shot is half a second in the air before it is highest and as long again before it comes down.
            String id = "shot:" + nextFoe++;
            deed(player, AbilityTrigger.ON_SHOOT, new Thing(id, "arrow", new TreeMap<>(), player.x, 65, player.z), ActionTarget.SHOT);
            later = 10;
            deed(player, AbilityTrigger.ON_PROJECTILE_APEX, new Thing(id, "arrow", new TreeMap<>(), player.x + 1, 66, player.z), ActionTarget.SHOT);
            later = 20;
            if (chance.nextDouble() < doing.hit) { dealtWith(player, foe); deed(player, AbilityTrigger.ON_PROJECTILE_HIT, foe, foe.kind()); player.exchanges--; }
            else deed(player, AbilityTrigger.ON_PROJECTILE_LAND, new Thing(id, "arrow", new TreeMap<>(), player.x + 4, 64, player.z), ActionTarget.SHOT);
        } else {
            dealtWith(player, foe);
            deed(player, AbilityTrigger.ON_STRIKE, foe, foe.kind());
            player.exchanges--;
        }
        later = 30;
        if (strikesBack(player, foe)) { later = 0; return; }
        if (player.exchanges <= 0) { deed(player, AbilityTrigger.ON_SLAY, foe, foe.kind()); player.foe = null; }
        later = 0;
    }
    private long now() { return ecosystem.pool().gameTick() + later; }
    /** What an ability does, without names and numbers: its occasion and its verbs. */
    private boolean aloft(Player player) { return now() <= player.heldUntil || now() <= player.effects.getOrDefault("levitation", 0L); }
    /** The creature's answer in an exchange, if it can reach the holder; true when that was the end of them. */
    private boolean strikesBack(Player player, Thing foe) {
        // Drawn whether or not it can reach, so that what items do changes the fight and not the dice.
        boolean strikes = chance.nextDouble() < terms.doing.hurt, shield = chance.nextInt(3) == 0;
        if (!strikes || aloft(player) || now() <= player.safeUntil || now() <= player.foeHeldUntil) return false;
        deed(player, shield ? AbilityTrigger.ON_BLOCKED : AbilityTrigger.ON_HURT, foe, foe.kind());
        return !shield && harm(player, terms.doing.blow);
    }
    /** Takes health; true when none is left, and then the player is away and whatever they were at is over. */
    private boolean harm(Player player, double amount) {
        player.health -= amount;
        boolean died = player.health <= 0;
        harms.add(new Harm(turn, amount, died));
        if (!died) return false;
        ecosystem.died(player.id);
        player.away = terms.doing.away; player.health = 20; player.resting = false; player.foe = null; player.need = null; player.goal = null;
        player.effects.clear(); player.heldUntil = player.viewUntil = player.safeUntil = player.foeHeldUntil = 0;
        player.gliding = false; player.weighedUntil = player.softUntil = player.springUntil = player.floatsFrom = 0; player.springs = 0;
        player.markedAt = null; player.trailUntil = 0;
        return true;
    }
    /**
     * A hard landing; true when it was the end of the player. In the order a server has it: a fall that a glide, slow
     * falling or a lighter body spares hurts nobody and is no occasion; one that a spring waits for is taken by the
     * spring before any ward is asked, and is no occasion either; any other is a hurt. {@code hurt} raises that
     * occasion ({@link #input(Player, AbilityTrigger, Thing)} looks at it twice): a ward answers it before it is settled
     * and may take the harm out, and then nothing else hears of it; whatever else answers comes after, too late for this
     * landing.
     */
    private boolean falls(Player player, Runnable hurt) {
        player.landedSoftly = false;
        if (player.gliding || now() <= player.effects.getOrDefault("slow_falling", 0L) || now() <= player.softUntil) return false;
        if (player.springs > 0 && now() <= player.springUntil) {
            player.springs -= springsFor(terms.doing.landing, player.springs);
            if (player.springs > 0) player.springUntil = Math.max(player.springUntil, now() + 200);
            return false;
        }
        hurt.run();
        return !player.landedSoftly && harm(player, terms.doing.landing);
    }
    /**
     * For tests of what the acts about falls do here. The first player, whole and with nothing in effect, goes through
     * {@code steps} in turn: {@code wait-40} lets that many ticks pass, {@code land} is a hard landing, and anything
     * else is an act done at that occasion, to themselves or, after {@code there:}, toward a place beside them. A landing
     * that is a hurt is an occasion for what they wear ({@link #wears}), and after that {@code answers} are done, as by an
     * item that answers a hurt once it is settled. Returns the health each landing took; {@link #refused} has the acts
     * that found nothing to do.
     */
    List<Double> landings(AbilityTrigger on, List<String> steps, List<String> answers) {
        var player = players.getFirst();
        player.health = 20; player.effects.clear(); player.landedSoftly = player.gliding = false;
        player.heldUntil = player.viewUntil = player.weighedUntil = player.softUntil = player.springUntil = player.floatsFrom = 0; player.springs = 0;
        later = 0; refused.clear();
        for (var worn : player.worn) for (String rested : List.copyOf(worn.item.abilityRecoverySnapshot().keySet())) worn.item.setAbilityReadyAt(rested, 0);
        var taken = new ArrayList<Double>();
        for (String step : steps) {
            if (step.startsWith("wait-")) { later += Integer.parseInt(step.substring(5)); player.gliding = false; continue; }
            if (!step.equals("land")) { does(player, on, step); continue; }
            double before = player.health;
            falls(player, () -> { deed(player, AbilityTrigger.ON_HURT, null, "fall"); if (!player.landedSoftly) answers.forEach(answer -> does(player, AbilityTrigger.ON_HURT, answer)); });
            taken.add(before - player.health);
            player.gliding = false; // the ground ends a glide, as the next turn does in a run
        }
        later = 0;
        return taken;
    }
    private void does(Player player, AbilityTrigger on, String step) {
        boolean there = step.startsWith("there:");
        var words = List.of((there ? step.substring(6) : step).split("-"));
        var around = new Around(player, null, null, false, on);
        var done = around.act(words.getFirst(), words.subList(1, words.size()), there ? around.at(player.x + 1, 65, player.z) : holder(player));
        if (done == null) refused.add(step); else done.commit().run();
    }
    /**
     * For tests: the first player stands four blocks from the nearest thing that is ripe, wants its kind, and holds an
     * item whose scan is that program, in which {@code KIND} stands for the kind. Returns whether one scan sets them on
     * their way.
     */
    boolean led(String program) {
        var player = players.getFirst();
        var spot = player.site.spots.stream().filter(this::ripe).min(Comparator.comparingDouble(each -> distance(player, each))).orElseThrow();
        player.x = spot.x >= 4 ? spot.x - 4 : spot.x + 4; player.z = spot.z;
        player.need = spot.sort; player.goal = null; player.leader = null; player.form = null; player.markedAt = null; later = 0;
        wears(0, program.replace("KIND", spot.sort.name));
        for (var worn : player.worn) for (String rested : List.copyOf(worn.item.abilityRecoverySnapshot().keySet())) worn.item.setAbilityReadyAt(rested, 0);
        input(player, AbilityTrigger.ON_WORLD_SCAN, null);
        boolean led = player.goal != null;
        player.goal = null; player.leader = null; player.form = null; player.need = null;
        return led;
    }
    /** For tests: for how long the first player's pickaxe rests after one click on a block with exactly this ability. */
    long restsAfterClick(String program) {
        var player = players.getFirst();
        wears(0, program);
        for (var worn : player.worn) for (String rested : List.copyOf(worn.item.abilityRecoverySnapshot().keySet())) worn.item.setAbilityReadyAt(rested, 0);
        later = 0;
        input(player, AbilityTrigger.ON_BLOCK_INSPECT, null);
        return Math.max(0, player.worn[0].item.abilitiesReadyAt() - ecosystem.pool().gameTick());
    }
    /**
     * For tests: what the first player wears in that slot has exactly this ability from now on, a base one by its id or
     * an evolved one by its program, and no occasion is let pass unanswered for a trial.
     */
    void wears(int slot, String ability) {
        var player = players.getFirst();
        var item = player.worn[slot].item;
        item.setAbilities(ability.contains(" ") ? obtuseloot.abilities.AbilityChoiceFixture.sense(catalog, Sense.parse(ability)) : obtuseloot.abilities.AbilityChoiceFixture.base(catalog, ability));
        player.worn[slot] = new Worn(item, player.worn[slot].number, resolver.resolve(item, item.getItemReputation()).abilities(), new HashMap<>());
        ecosystem.passOneIn(0);
    }
    /**
     * How many landings of a spring a hard landing spends, by the plugin's arithmetic ({@code Aloft.lands}) and the
     * game's: each landing that hurts spends one and throws the holder back up by six tenths of the fall, twelve blocks
     * at most, and a fall takes its whole blocks over three ({@code LivingEntity.calculateFallDamage} rounds down). The
     * last throw comes down unhurt, so what is spent is never more than what there is.
     */
    static int springsFor(double harm, int springs) {
        int spent = 0;
        for (double fell = harm + 3; spent < springs && Math.floor(fell + 1e-6 - 3) >= 1; fell = Math.min(12, fell * 0.6)) spent++;
        return spent;
    }
    /** A blow or a shot that strikes is a use of the creature, as the server has it: whatever told of it is thanked, and items come to know its kind. */
    private void dealtWith(Player player, Thing foe) {
        String circumstances = holder(player).words(), words = new Thing("", foe.kind(), new TreeMap<>(), 0, 0, 0).words();
        for (var worn : player.worn) { worn.item.addExperience(circumstances); worn.item.addExperience(words); }
        founding.acted(player.id, foe, false, player.site.position(player.x, player.z));
        ecosystem.acted(player.id, foe, false, player.site.position(player.x, player.z));
    }
    /** As the plugin has it: what a player does is what a new item of theirs is meant for, whether or not anything they hold answers it yet. */
    private void deed(Player player, AbilityTrigger trigger, Thing target, String kind) {
        occasions.merge(trigger, 1, Integer::sum);
        founding.did(player.id, kind);
        ecosystem.did(player.id, kind);
        filing = kind;
        input(player, trigger, target);
        filing = null;
    }
    /**
     * The base abilities that answer one of these occasions and find here what they need every time. The others need
     * something this world has not: water, fire, wings, bees, a tree, a second player in the fight. So they do nothing here.
     */
    private boolean reacts(String ability, Player player) {
        return switch (ability) {
            case "combat.marking_strike", "gathering.magnet_hands", "survival.nursery", "precision.arrow_recall" -> true;
            case "survival.feather_landing" -> "fall".equals(filing);
            case "sensing.night_eyes" -> "night".equals(holder(player).state().get("time"));
            // What a bow brings down lies where it fell, away from the archer.
            case "gathering.reapers_reach" -> kind(player, 0) == EquipmentArchetype.BOW;
            default -> false;
        };
    }
    /**
     * As the plugin has it, what an ability does counts at once only when its holder asked for it by a click. The other
     * rules are kept for looking into what they do, and the experiment never sets them: {@code every} counts each time
     * an ability answers what its holder does anyway, {@code once} counts that once for each kind of doing, and
     * {@code deeds} counts base abilities that way and evolved ones only when asked for.
     */
    private static final String COUNT = System.getProperty("obtuseloot.count", "asked");
    private static final boolean EVERY_TIME = COUNT.equals("every"), UNASKED = EVERY_TIME || COUNT.equals("once"), DEEDS = UNASKED || COUNT.equals("deeds");
    private String answer(AbilityDefinition ability, AbilityTrigger trigger) {
        return EVERY_TIME || click(trigger) ? AbilityOutcomeType.WORLD_INTERACTION + ":" + turn : ability.id();
    }
    /** Looking into what base abilities do to the result; the experiment never sets it. */
    private static final boolean BASE_REACTIONS = !Boolean.getBoolean("obtuseloot.withoutBaseReactions");
    private long clock(long tick) { return (long) (tick * 50 / terms.doing.played); }
    private long price(Sense sense) { return sense.pace().dearer(sense.price(catalog.acts()::ticks, catalog.acts()::show)); }
    /** A charge that returns by something the holder does: every item they have on watches for it. */
    private void watch(Player player, AbilityTrigger trigger, Thing target) {
        for (var worn : player.worn) for (var ability : worn.abilities) {
            var sense = ability.sense();
            if (sense == null || !(sense.pace().by() instanceof Sense.Deed deed) || deed.on() != trigger) continue;
            var before = worn.item.abilityCharge(ability.id());
            if (before.used() <= 0 || !Sense.holds(deed.when(), new Around(player, worn.item, target, false, trigger))) continue;
            worn.item.setAbilityCharge(ability.id(), before.paid(sense.pace(), catalog.acts().pays(deed.on()), price(sense)));
        }
    }
    /** Whether the slot can answer the occasion, as the plugin decides it. */
    private boolean hears(AbilityDefinition ability, AbilityTrigger trigger, int slot) {
        var policy = ability.sense() != null ? obtuseloot.abilities.AbilityActivationPolicy.evolved(trigger) : catalog.registrationById(ability.id()).activationFor(ability);
        return policy.slots().contains(PLACES.get(slot));
    }

    /**
     * What a verb does in this world, or null where the server would find nothing to do. Being thrown at a thing or taken
     * to it brings the holder there, and what is done to the holder lasts as long as it says. What it changes in a fight
     * is said at {@link Doing}.
     */
    private Sense.Act verb(Player player, obtuseloot.abilities.verbs.Verb verb, List<String> args, Sense.Reach reach, Thing at, AbilityTrigger on) {
        long tick = ecosystem.pool().gameTick() + later;
        boolean self = reach == Sense.Reach.HOLDER || reach == Sense.Reach.ASKED;
        double far = Math.hypot(at.x() - player.x, at.z() - player.z);
        var skill = verb.skill();
        Runnable commit = () -> { };
        // One exchange of a fight, in which the creature cannot reach the holder.
        Runnable safe = () -> player.safeUntil = Math.max(player.safeUntil, tick + TICKS);
        switch (verb.name()) {
            case "push" -> {
                String way = skill.value("way", args);
                Runnable move = !self && (way.equals("to") || way.equals("over")) ? () -> { player.x = Math.clamp(at.x(), 0, terms.size - 1); player.z = Math.clamp(at.z(), 0, terms.size - 1); } : () -> { };
                commit = way.equals("to") ? move : () -> { move.run(); safe.run(); };
            }
            case "toss" -> {
                String way = skill.value("way", args);
                long exchanges = skill.count("far", args) >= 4 ? 2 : 1;
                if (foe(at) && !way.equals("to")) commit = () -> player.safeUntil = Math.max(player.safeUntil, tick + exchanges * TICKS);
            }
            case "put" -> {
                if (far > skill.count("within", args) || far < 1) return null;
                commit = () -> { player.x = Math.clamp(at.x(), 0, terms.size - 1); player.z = Math.clamp(at.z(), 0, terms.size - 1); if (!foe(at)) safe.run(); };
            }
            // Round 7's verbs, by what they are physically: a holder taken back to where they were is out of reach for
            // one exchange, and a creature that goes for a likeness, is tied or is carried is kept busy as a held one
            // is. Riding, guiding a shot, drawing drops in, light and flowers have no value here.
            case "recall" -> commit = safe;
            case "lure" -> {
                long until = tick + skill.count("lasts", args) * 20L;
                commit = () -> player.foeHeldUntil = Math.max(player.foeHeldUntil, until);
            }
            case "tether", "carry" -> {
                long until = tick + skill.count("lasts", args) * 20L;
                if (!self && foe(at)) commit = () -> player.foeHeldUntil = Math.max(player.foeHeldUntil, until);
            }
            case "hold" -> {
                long until = tick + skill.count("lasts", args) * 20L;
                if (!self) { if (foe(at)) commit = () -> player.foeHeldUntil = Math.max(player.foeHeldUntil, until); break; }
                // Whoever glides by an item is not hung in the air out of that glide (2026-12-28, as the plugin refuses it).
                if (tick < player.heldUntil || player.gliding) return null;
                commit = () -> player.heldUntil = until;
            }
            case "view" -> {
                // Nor taken out of a glide to look from elsewhere. A spring's minute does not run while its holder does.
                if (tick < player.viewUntil || far > 96 || player.gliding) return null;
                // The eyes' way out and back is thirty ticks on top of what the view lasts, as on a server (2026-12-28).
                long until = tick + skill.count("lasts", args) * 20L + 30;
                commit = () -> { player.viewUntil = until; if (tick <= player.springUntil) player.springUntil += until - tick; };
            }
            case "give" -> {
                String what = skill.value("what", args);
                long until = tick + skill.count("lasts", args) * 20L;
                // A creature that floats is out of reach, and so is the holder from it.
                if (!self) { if (foe(at) && what.equals("levitation")) commit = () -> player.safeUntil = Math.max(player.safeUntil, until); break; }
                // As the game has it: an effect that would not last longer than the one already there is not given.
                if (player.effects.getOrDefault(what, 0L) >= until) return null;
                // Whoever is made to float stands on the ground for that tick still.
                commit = () -> { if (what.equals("levitation") && tick > player.effects.getOrDefault(what, 0L)) player.floatsFrom = tick; player.effects.put(what, until); };
            }
            // Three acts about falls (2026-12-28), each refused where the plugin refuses it. A glide begins at a jump
            // or in the air, and nobody here is in the air but one who floats, from the tick after they were made to;
            // whoever glides already has nothing to gain, and whoever hangs in the air or looks from elsewhere is not
            // theirs to move.
            case "soar" -> {
                boolean floats = tick > player.floatsFrom && tick <= player.effects.getOrDefault("levitation", 0L);
                if (on != AbilityTrigger.ON_JUMP && !floats || player.gliding || tick <= player.heldUntil || tick < player.viewUntil) return null;
                commit = () -> player.gliding = true;
            }
            // A spring waits a minute for a landing, not counting what its holder spends looking from elsewhere, and one
            // that is there and no emptier has nothing to gain.
            case "bounce" -> {
                int times = (int) skill.count("times", args);
                if (tick <= player.springUntil && player.springs >= times) return null;
                commit = () -> { player.springs = times; player.springUntil = tick + 1200 + Math.max(0, player.viewUntil - tick); };
            }
            // A weight that is changed is not changed again until it has run out. Lighter, the holder comes down unhurt
            // until the weight is back, twelve ticks after it ran out. Heavier, falls hurt again once the weight has got
            // there: twelve ticks on, if the holder was light still. On a creature it changes nothing that is counted here.
            case "weight" -> {
                if (!self) break;
                if (tick < player.weighedUntil) return null;
                long until = tick + skill.count("lasts", args) * 20L;
                boolean less = Set.of("quarter", "third", "half").contains(skill.value("as", args));
                commit = () -> { player.weighedUntil = until; player.softUntil = less ? until + 12 : tick <= player.softUntil ? tick + 12 : 0; };
            }
            // A dot on the holder's own locator bar (2026-12-28). What the bar shows already is not put on it again. That
            // the bar shows the way is counted where a report leads its holder ({@link #shows}).
            case "beacon" -> {
                if (at.id().equals(player.markedAt) && tick < player.markedUntil) return null;
                long until = tick + skill.count("lasts", args) * 20L;
                commit = () -> { player.markedAt = at.id(); player.markedUntil = until; };
            }
            // Nothing burns here, and the plugin does and spends nothing where no fire is in reach (2026-12-28, found by
            // a review before any registered run had this act).
            case "douse" -> { return null; }
            // Round 19 (2026-12-28). No field lies here to be watered and nothing here wears wool or a collar: neither is
            // done. A camp is made on a click and paid for, as a bench is opened (a review found it left undone here for
            // a reason that was not true: players of this world do click). Where the dead wake is not part of this world.
            case "soak", "dye" -> { return null; }
            // Only by somebody who stands on the ground, as the plugin has it (a second review): not held up, afloat or gliding.
            case "camp" -> { if (aloft(player) || player.gliding) return null; }
            // Round 20 (2026-12-29). No bell hangs here and nobody here goes without sleep: neither is done. A seat is
            // taken on a click by whoever stands on the ground, and paid for; sitting earns nothing here.
            case "peal", "rest" -> { return null; }
            case "perch" -> { if (aloft(player) || player.gliding) return null; }
            // Round 21 (2026-12-29). Nothing here is young, so nothing is kept young. The ender chest is opened on a
            // click and the way is marked, each paid for as a bench or a seat is; neither earns anything here.
            case "keep" -> { return null; }
            // A way that is marked is not marked again until it has run out, and a death ends it, as the plugin has it.
            case "trail" -> {
                if (tick < player.trailUntil) return null;
                long until = tick + skill.count("lasts", args) * 20L;
                commit = () -> player.trailUntil = until;
            }
            default -> { }
        }
        return new Sense.Act(verb.name() + ":" + verb.noun(args), at, "", verb.ticks(args), commit, false, skill.show());
    }
    /**
     * What an act of this world is one of, as the plugin answers it ({@code ServerSurroundings.single}). An act is
     * named here by its verb and what it makes ("bench:Field Loom"), so the verb is the part before the colon.
     */
    static String single(obtuseloot.abilities.verbs.Verbs verbs, String act) {
        int colon = act.indexOf(':');
        return colon < 0 ? null : obtuseloot.abilities.effects.ServerSurroundings.single(verbs, act.substring(0, colon));
    }
    /** Whom an act was done to, without names: the holder, what the occasion was about, or something found. */
    private static String where(Thing at) { return at.id().equals(Thing.HOLDER) ? "holder" : foe(at) || shot(at) ? "target" : "found"; }
    /** An act that brings the holder to the thing, so they need not be told the way. */
    private static boolean takes(Sense.Act act) { return Set.of("push:Lunge", "push:Vault", "put:Blink").contains(act.name()); }
    /** An act that shows the holder where the thing is, as plainly as words would: a dot on their locator bar. */
    private static boolean shows(Sense.Act act) { return act.name().startsWith("beacon:"); }

    /**
     * Each worn item hears it, if its slot can: only what is in hand hears a click. As on a server, an ability that several
     * worn items have acts once, and the trigger budget lets two items answer a chunk crossing, hands first.
     */
    private void input(Player player, AbilityTrigger trigger, Thing target) {
        boolean click = trigger == AbilityTrigger.ON_BLOCK_INSPECT || trigger == AbilityTrigger.ON_ENTITY_INSPECT;
        var claimed = new HashSet<String>();
        // A hard landing is looked at twice, as on a server (2026-12-28). What may take the harm out is asked first, and
        // if it takes the landing whole nothing else hears of it: no charge is paid back for it and no other item answers.
        amending = null;
        if (terms.doing != null && trigger == AbilityTrigger.ON_HURT && "fall".equals(filing)) {
            amending = true;
            for (int slot = 0; slot < SLOTS.size(); slot++) { looking = slot; input(player, player.worn[slot], slot, trigger, target, claimed); }
            amending = player.landedSoftly ? null : false;
            if (player.landedSoftly) return;
        }
        if (terms.doing != null) watch(player, trigger, target);
        // One moment, one line above the hotbar: what the worn items tell now shares it.
        player.line = 0;
        int answers = trigger == AbilityTrigger.ON_WORLD_SCAN ? 2 : Integer.MAX_VALUE;
        boolean wanting = trigger == AbilityTrigger.ON_WORLD_SCAN && player.need != null && player.goal == null && turn >= lookFrom;
        if (wanting) {
            look("scan while wanting");
            if (Arrays.stream(player.worn).anyMatch(worn -> names(worn, player.need, null))) look("scan while wanting: a worn sense names the want");
            if (Arrays.stream(player.worn).anyMatch(worn -> names(worn, player.need, AbilityTrigger.ON_WORLD_SCAN))) look("scan while wanting: a worn scan sense names the want");
            if (Arrays.stream(player.worn).limit(2).anyMatch(worn -> names(worn, player.need, AbilityTrigger.ON_WORLD_SCAN))) look("scan while wanting: a scan sense in hand names the want");
            // Could any worn sense point to the want right now, if it were asked and ready? And is the item ready?
            boolean could = false, couldReady = false, couldScan = false, couldScanReady = false;
            long now = ecosystem.pool().gameTick();
            for (var worn : player.worn) for (var ability : worn.abilities) if (ability.sense() != null && names(worn, player.need, null)) {
                var would = ability.sense().sense(new Around(player, worn.item, null, false));
                if (would == null || would.about().stream().noneMatch(thing -> thing.kind().equals(player.need.name()) || thing.kind().equals(Thing.MARK_OF + player.need.name()))) continue;
                boolean ready = now >= worn.item.abilitiesReadyAt(), scan = ability.trigger() == AbilityTrigger.ON_WORLD_SCAN;
                could = true; couldReady |= ready; couldScan |= scan; couldScanReady |= scan && ready;
            }
            if (could) look("scan while wanting: a worn sense would find the want now");
            if (couldReady) look("scan while wanting: a worn sense would find the want now, and its item is ready");
            if (couldScan) look("scan while wanting: a worn scan sense would find the want now");
            if (couldScanReady) look("scan while wanting: a worn scan sense would find the want now, and its item is ready");
            if (player.site.spots.stream().anyMatch(spot -> spot.sort == player.need && ripe(spot) && Math.abs(spot.x - player.x) <= 10 && Math.abs(spot.z - player.z) <= 10)) look("scan while wanting: a ripe one is within 10 blocks");
        }
        for (int slot = 0; slot < SLOTS.size() && answers > 0; slot++) { looking = slot; if ((!click || slot == 0) && input(player, player.worn[slot], slot, trigger, target, claimed)) { answers--; look("answered " + trigger + " slot " + slot); } }
        if (wanting && player.goal != null) look("scan while wanting: led");
        amending = null;
    }
    /** As the plugin has it ({@code LiveAbilityEffect.amends}): what may change a hurt before it is settled. Here those are the wards. */
    private boolean amends(AbilityDefinition ability) {
        var base = ability.sense() != null ? null : catalog.registrationById(ability.id());
        return base != null && base.liveEffect() != null && base.liveEffect().amends();
    }

    /** As the plugin's dispatcher does: the ability used longest ago goes first, and any use makes the whole item recover. */
    private boolean input(Player player, Worn worn, int slot, AbilityTrigger trigger, Thing target, Set<String> claimed) {
        boolean answered = false;
        long tick = ecosystem.pool().gameTick() + later;
        var item = worn.item;
        long window = obtuseloot.config.RuntimeSettings.get().inheritanceOutcomeWindowTicks();
        for (var ability : worn.abilities.stream().filter(ability -> ability.trigger() == trigger && !claimed.contains(ability.id()) && (amending == null || amends(ability) == amending))
                .sorted(Comparator.comparingLong(ability -> item.abilityReadyAt(ability.id()))).toList()) {
            boolean harvest = ability.id().equals("survival.gentle_harvest");
            if (terms.doing != null && !click(trigger) && !hears(ability, trigger, slot)) continue;
            // An ability with charges of its own pays with those, and one that is only for show has nothing to pay for.
            // The worlds without deeds keep the rules they were run with: every ability there waits for its item.
            var pace = terms.doing == null || ability.sense() == null ? Sense.Pace.SHARED : ability.sense().pace();
            boolean rests = terms.doing == null || pace.charges() == 0 && (ability.sense() == null || !ability.sense().tell().stream().allMatch(reading -> reading.act() != null && catalog.acts().show(reading)));
            if (rests && tick < item.abilitiesReadyAt()) { look("recovering " + trigger + " slot " + looking); if (terms.doing == null) return answered; continue; }
            obtuseloot.abilities.sense.Charge charge = null;
            if (pace.charges() > 0) {
                charge = item.abilityCharge(ability.id()).settled(pace, price(ability.sense()), clock(tick), tick, player.id);
                item.setAbilityCharge(ability.id(), charge);
                if (charge.left(pace) < 1) continue;
            }
            answered = true; claimed.add(ability.id());
            var here = player.site.position(player.x, player.z);
            boolean deliberate = trigger != AbilityTrigger.ON_WORLD_SCAN && trigger != AbilityTrigger.ON_PLAYER_WITNESS;
            if (harvest) {
                // A harvest is no click, so in a world that follows the plugin as it is now the replanting counts for nothing by itself.
                if (terms.doing == null || DEEDS) ecosystem.pool().record(observation(item, ability, here, AbilityOutcomeType.CROP_REPLANT, 1, List.of(), 0, deliberate), target.kind(), window);
                replants.add(new Credit(turn, worn.number, ability.id(), target.kind(), null));
                continue;
            }
            var sense = ability.sense();
            long recovery;
            boolean did = false;
            List<String> subjects;
            Thing remembered = null;
            List<Sense.Act> acted = List.of();
            var base = sense != null ? null : catalog.registrationById(ability.id());
            if (base != null && terms.doing != null && !click(trigger) && filing != null && base.liveEffect() instanceof obtuseloot.abilities.effects.Lendable reaction) {
                // One of the abilities that answer what happens to their holder. It rests as the plugin has it, and nobody asked for it.
                if (!BASE_REACTIONS || !reacts(ability.id(), player)) continue;
                // As in the plugin: now and then an occasion passes unanswered, and how the others go for the holder is what it may earn by.
                if (ecosystem.holdsBack(new Fortunes.Trial(item, GenomeRevision.capture(item), ability, trigger, player.id, here, ability.id()), filing, tick, trials)) continue;
                item.setAbilityReadyAt(ability.id(), tick + reaction.ticks());
                if (ability.id().equals("survival.feather_landing")) player.landedSoftly = true;
                if (DEEDS) ecosystem.pool().record(observation(item, ability, here, AbilityOutcomeType.WORLD_INTERACTION, 1, List.of(), reaction.ticks(), true, answer(ability, trigger)), filing, window);
                deeds.add(new Credit(turn, worn.number, ability.id(), filing, null));
                if (reaction.ticks() > 0) return true;
                continue;
            }
            if (base != null && base.liveEffect() instanceof obtuseloot.abilities.effects.Lendable) {
                // One of the abilities that act. Here it has something to do only where the world has what it acts on, and when clicked on that.
                var spot = target == null || !click(trigger) ? null : spot(player.site, target);
                var doing = spot == null ? null : act(lent(ability.id()), spot, target);
                if (doing == null) continue;
                doing.commit().run();
                item.setAbilityReadyAt(ability.id(), tick + doing.ticks());
                ecosystem.pool().record(observation(item, ability, here, AbilityOutcomeType.WORLD_INTERACTION, 1, List.of(), doing.ticks(), true), target.kind(), window);
                deeds.add(new Credit(turn, worn.number, ability.id(), target.kind(), null));
                return true;
            }
            if (sense == null) {
                recovery = switch (ability.id()) { case "survival.weather_omen" -> 200; case "social.witness_imprint" -> 100; case "precision.material_insight" -> 60; default -> 80; };
                if (ability.id().equals("engineering.redstone_sympathy") && !Set.of("powered", "lit").stream().anyMatch(target.state()::containsKey)) continue;
                subjects = target == null ? List.of() : List.of(target.id());
            } else {
                var around = new Around(player, item, target, Sense.click(trigger), trigger); var alone = around.alone();
                for (var condition : sense.when()) if (fails(sense, condition, alone)) doubted.computeIfAbsent(ability.id(), ignored -> new HashSet<>()).add(condition);
                var report = sense.sense(around);
                if (report == null) { look("silent " + trigger); continue; }
                // As in the plugin: what would be done unasked is now and then held back, and costs nothing then.
                if (terms.doing != null && filing != null && !click(trigger) && report.did() && !report.showOnly()
                        && ecosystem.holdsBack(new Fortunes.Trial(item, GenomeRevision.capture(item), ability, trigger, player.id, here, sense.deed(catalog.acts()::show)), filing, tick, trials)) continue;
                // What is only for show costs nothing, earns nothing and is not told.
                if (terms.doing != null && report.showOnly()) { report.acts().forEach(act -> act.commit().run()); continue; }
                recovery = (long) report.parts() * Sense.TICKS_PER_PART + report.extraTicks();
                remembered = report.remember();
                acted = report.acts();
                // As in the plugin: what was asked for by a click counts at once, anything else when the holder deals with what it concerned.
                did = terms.doing != null ? report.did() && (CLICK_COUNTS && Sense.click(trigger) || UNASKED && trigger != AbilityTrigger.ON_WORLD_SCAN && trigger != AbilityTrigger.ON_PLAYER_WITNESS)
                        : !report.acts().isEmpty() && Sense.click(trigger);
                var last = worn.told.put(ability.id(), new Told(report.text(), turn));
                // Whatever did something is said each time.
                boolean quiet = !(terms.doing != null && report.did()) && trigger != AbilityTrigger.ON_BLOCK_INSPECT && trigger != AbilityTrigger.ON_ENTITY_INSPECT
                        && last != null && last.text().equals(report.text()) && turn - last.turn() <= 15;
                subjects = quiet || BY_TRIAL_ONLY && terms.doing != null && report.did() && !report.showOnly() && !Sense.click(trigger) ? List.of() : report.about().stream().map(Thing::id).toList();
                if (!quiet && !report.text().isEmpty() && !Sense.click(trigger)) player.line += (player.line > 0 ? Sense.BETWEEN.length() : 0) + ability.name().length() + 2 + report.text().length();
                look((quiet ? "quiet " : "told ") + trigger + " slot " + looking);
                if (!quiet && turn >= lookFrom - 15) for (var thing : report.about()) toldFrom.put(player.id + thing.id(), new int[] {turn, (int) Math.round(Math.hypot(thing.x() - player.x, thing.z() - player.z))});
                if (!quiet) look("told about " + Math.min(4, report.about().size()) + " things");
                // A mark says what it is on, so a player who wants that goes there and may find it gone or not ripe.
                if (!quiet) for (var thing : report.about()) if (player.need != null && player.goal == null
                        && (thing.kind().equals(player.need.name()) || thing.kind().equals(Thing.MARK_OF + player.need.name()))) {
                    boolean mark = thing.id().startsWith(Thing.MARKED);
                    String spotted = mark ? thing.id().substring(Thing.MARKED.length()) : thing.id();
                    String way = Thing.way(thing.x() - player.x, 0, thing.z() - player.z);
                    if (way.isEmpty() || report.text().contains(way) || report.acts().stream().anyMatch(act -> (takes(act) || shows(act)) && act.at().id().equals(thing.id()))) player.goal = player.site.byName.getOrDefault(player.need.name(), List.of()).stream().filter(spot -> id(spot).equals(spotted)).findFirst().orElse(null);
                    if (player.goal != null) { look("led by " + trigger + " slot " + looking); player.leader = worn.number + ability.id(); player.marker = mark ? ecosystem.marks().on(spotted).maker().item() : null; player.markForm = marking.get(spotted); player.form = form(sense, alone, thing.id(), doubted.getOrDefault(ability.id(), Set.of())); }
                }
            }
            if (remembered != null && MARKS && !creature(player, remembered) && stands(player.site, remembered)) {
                marking.put(remembered.id(), marking(sense, new Around(player, item, target, false).alone(), remembered.id(), doubted.getOrDefault(ability.id(), Set.of())));
                ecosystem.marks().leave(WORLD, inWorld(player.site, remembered), new Marks.Maker(item.getArtifactStorageKey(), GenomeRevision.capture(item), ability.id()));
            }
            if (remembered != null) item.setAbilityWaypoint("perception.sense", new obtuseloot.artifacts.ArtifactWaypoint(WORLD, remembered.x(), 64, remembered.z()));
            // Done last: how the sense led here is read from the world as the sense saw it, and a fire that burns is no longer found as unlit.
            if (sense != null) for (var act : acted) {
                act.commit().run(); borrowed.add(new Credit(turn, worn.number, ability.id(), act.at().kind(), null));
                if (terms.doing != null && !act.show()) done.add(new Done(turn, worn.number, ability.id(), filing != null ? filing : target == null ? ActionTarget.NONE : target.kind(), trigger + " " + where(act.at()) + " " + act.name()));
            }
            if (charge != null) item.setAbilityCharge(ability.id(), charge.spent());
            else item.setAbilityReadyAt(ability.id(), tick + recovery);
            // As in the plugin: what was done in answer to the holder counts at once, anything else when the holder deals with it.
            String kind = filing != null ? filing : target == null ? ActionTarget.NONE : target.kind();
            if (did) ecosystem.pool().record(terms.doing == null ? observation(item, ability, here, AbilityOutcomeType.WORLD_INTERACTION, 1, List.of(), recovery, true)
                    : observation(item, ability, here, AbilityOutcomeType.WORLD_INTERACTION, 1, List.of(), recovery, true, answer(ability, trigger)), kind, window);
            else {
                var told = observation(item, ability, here, AbilityOutcomeType.INFORMATION, 1, subjects, recovery, deliberate);
                ecosystem.observe(told, target == null ? null : target.id());
            }
            if (recovery > 0 && charge == null) return true;
        }
        return answered;
    }

    // ------------------------------------------------------------------ how an ability works

    /**
     * How a sense led to something: what it listens to, the way from there to the thing, and what it makes that depend on.
     * Names, values and distances are left out, because the world supplies those: looking for another kind of thing in the
     * same way is no new form. So is every part that did nothing here: other readings, a condition that never failed, a
     * state everything has, steps that cancel out and steps that only move where a search begins. {@code place} is the
     * place it looked at, with names and all, to tell two parts of one ability apart. {@code parts} counts what took part.
     * {@code way} is the text without the conditions.
     */
    record Form(String text, String way, int parts, String place) { }
    /** Conditions that were not met at least once, by ability id. Any other condition makes no difference. */
    private final Map<String, Set<Sense.Condition>> doubted = new HashMap<>();
    private static final Sense.Reading ALWAYS = new Sense.Reading(new Sense.Place(Sense.Origin.HOLDER, List.of()), "light");
    private static final Set<String> SAME_EVERYWHERE = Set.of("light", "biome", "height");

    private static boolean fails(Sense sense, Sense.Condition condition, Around around) {
        return new Sense(sense.input(), List.of(condition), List.of(ALWAYS)).sense(around) == null;
    }
    /** How the last mark on each block came to be. */
    private final Map<String, Form> marking = new HashMap<>();
    private static Form marking(Sense sense, Around around, String marked, Set<Sense.Condition> doubted) {
        var leaving = sense.tell().stream().filter(reading -> reading.property().equals(Sense.REMEMBER)).filter(reading -> {
            var alone = new Sense(sense.input(), List.of(), List.of(reading)).sense(around);
            return alone != null && alone.remember() != null && alone.remember().id().equals(marked);
        }).findFirst().orElseThrow();
        var form = form(sense, leaving, doubted);
        return new Form(form.text() + " leaves a mark", form.way() + " leaves a mark", form.parts() + 1, form.place() + " leaves a mark");
    }
    private static Form form(Sense sense, Around around, String found, Set<Sense.Condition> doubted) {
        var leading = sense.tell().stream().filter(reading -> !reading.property().equals(Sense.REMEMBER)).filter(reading -> {
            var alone = new Sense(sense.input(), List.of(), List.of(reading)).sense(around);
            return alone != null && alone.about().stream().anyMatch(thing -> thing.id().equals(found));
        }).min(Comparator.comparing((Sense.Reading reading) -> reading.act() == null).thenComparing(reading -> !reading.property().equals(Sense.WHERE))).orElseThrow();
        return form(sense, leading, doubted);
    }
    private static Form form(Sense sense, Sense.Reading leading, Set<Sense.Condition> doubted) {
        var parts = new TreeSet<String>();
        for (var condition : doubted) if (sense.when().contains(condition))
            parts.add(way(condition.of().of()) + "." + condition.of().property() + " " + condition.test());
        // Doing something to the thing is another way of leading to it than telling of it.
        String way = way(leading.of()) + (leading.act() == null ? "" : " does " + leading.act());
        return new Form(sense.input() + " " + way + (parts.isEmpty() ? "" : " if " + String.join(" and ", parts)), sense.input() + " " + way,
                (int) way.chars().filter(letter -> letter == '/').count() + 1 + parts.size(), leading.of().toString());
    }
    private static String way(Sense.Place place) {
        var text = new StringBuilder(place.origin().name().toLowerCase(Locale.ROOT));
        int x = 0, y = 0, z = 0;
        for (var step : place.steps()) switch (step) {
            case Sense.Beside beside -> { switch (beside.side()) { case UP -> y++; case DOWN -> y--; case NORTH -> z--; case SOUTH -> z++; case EAST -> x++; case WEST -> x--; } }
            case Sense.Nearest near -> {
                x = y = z = 0;
                text.append(near.kind().name().startsWith(Thing.MARK_OF) ? "/near mark" : near.kind().state().keySet().stream().allMatch(SAME_EVERYWHERE::contains) ? "/near" : "/near in a state");
            }
        }
        return x == 0 && y == 0 && z == 0 ? text.toString() : text.append("/beside").toString();
    }

    // ------------------------------------------------------------------ what abilities do

    private static boolean click(AbilityTrigger trigger) { return Sense.click(trigger); }
    private static String lent(String ability) { return ability.substring(ability.indexOf('.') + 1); }
    private static Spot spot(Site site, Thing thing) {
        for (var spot : site.byName.getOrDefault(thing.kind(), List.of())) if (id(spot).equals(thing.id())) return spot;
        return null;
    }
    private int stage(Spot spot) { int last = spot.sort.values.size() - 1; return last <= 0 ? 0 : Math.min(last, (turn - spot.since) * last / terms.regrowth); }
    /**
     * What a base ability does to a thing of this world, or null. Two have something here to act on: Nurture brings a crop one
     * stage on, and Kindle lights what can be lit. Their cost is the plugin's. The other abilities that act find nothing here
     * that they act on, so they do nothing, cost nothing and earn nothing.
     */
    private Sense.Act act(String name, Spot spot, Thing at) {
        if (catalog.lender(name) == null || !there(spot)) return null;
        int last = spot.sort.values.size() - 1;
        var settings = obtuseloot.config.RuntimeSettings.get();
        return switch (name) {
            case "nurture" -> !spot.sort.crop || stage(spot) >= last ? null
                    : new Sense.Act(name, at, "grows", settings.utilityRecovery("nurture", 40), () -> spot.since -= Math.ceilDiv(terms.regrowth, last));
            case "kindle" -> spot.sort.creature || !spot.sort.property.equals("lit") || stage(spot) >= last ? null
                    : new Sense.Act(name, at, "lit", settings.utilityRecovery("kindle", 60), () -> spot.since = turn - terms.regrowth);
            default -> null;
        };
    }
    /** Whether what the player holds in hand could bring this on: a base ability of theirs, or a sense that has borrowed one for what is clicked. */
    private boolean tends(Player player, Spot spot) {
        var at = thing(spot);
        for (var ability : player.worn[0].abilities) {
            if (ability.sense() == null ? ability.trigger() == AbilityTrigger.ON_BLOCK_INSPECT && act(lent(ability.id()), spot, at) != null
                    : ability.trigger() == AbilityTrigger.ON_BLOCK_INSPECT && ability.sense().tell().stream().anyMatch(reading -> reading.act() != null
                    && reading.of().origin() == Sense.Origin.TARGET && reading.of().steps().isEmpty() && act(reading.act(), spot, at) != null)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ terrain

    private static double distance(Player player, Spot spot) { return Math.hypot(player.x - spot.x, player.z - spot.z); }
    private boolean there(Spot spot) { return !spot.sort.property.isEmpty() || turn - spot.since >= (spot.common ? 10 : terms.regrowth); }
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
    private static boolean creature(Player player, Thing thing) {
        return player.site.byName.getOrDefault(thing.kind(), List.of()).stream().anyMatch(spot -> spot.sort.creature);
    }
    /** All sites lie in one world, far apart. */
    private static Thing inWorld(Site site, Thing thing) { return new Thing(thing.id(), thing.kind(), thing.state(), site.index * 10_000 + thing.x(), thing.y(), thing.z()); }
    private Thing thing(Spot spot) {
        var state = own(spot);
        if (!spot.sort.creature) { state.put("light", "15"); state.put("biome", "plains"); state.put("height", "64"); }
        return new Thing(id(spot), spot.sort.name, state, spot.x, 64, spot.z);
    }
    private boolean stands(Site site, Thing thing) { return site.byName.getOrDefault(thing.kind(), List.of()).stream().anyMatch(spot -> id(spot).equals(thing.id()) && there(spot)); }
    private Thing holder(Player player) {
        var state = new TreeMap<String, String>();
        state.put("health", Long.toString(Math.max(1, Math.round(player.health)))); state.put("food", Integer.toString(10 + turn / 7 % 10)); state.put("light", "15"); state.put("height", "64");
        state.put("biome", "biome_" + player.site.index); state.put("weather", turn / 300 % 4 == 0 ? "rain" : "clear"); state.put("time", turn / 300 % 2 == 0 ? "day" : "night");
        return new Thing(Thing.HOLDER, Thing.HOLDER, state, player.x, 64, player.z);
    }
    private final class Around implements Surroundings {
        final Player player; final Artifact item; final Thing target, holder;
        /** Whether the holder asked by a click. */
        final boolean asked;
        /** The occasion, or null where only something about the world is read. */
        final AbilityTrigger on;
        Around(Player player, Artifact item, Thing target, boolean asked) { this(player, item, target, asked, null); }
        Around(Player player, Artifact item, Thing target, boolean asked, AbilityTrigger on) {
            this.player = player; this.item = item; this.target = target; this.asked = asked; this.on = on; holder = ModeledWorld.this.holder(player);
        }
        @Override public Thing holder() { return holder; }
        /** Asked how a sense works, not what it tells now: then the line is empty. */
        private boolean alone;
        Around alone() { var free = new Around(player, item, target, asked, on); free.alone = true; return free; }
        @Override public int taken() { return SHARED && !alone ? player.line : 0; }
        @Override public Thing target() { return target; }
        @Override public Thing mark() {
            var mark = item.abilityWaypoint("perception.sense");
            return mark == null ? null : new Thing("place:" + mark.x() + ":" + mark.z(), "remembered place", new TreeMap<>(), mark.x(), 64, mark.z());
        }
        @Override public Thing at(double x, double y, double z) {
            if (y == 64) for (var spot : player.site.byPlace.getOrDefault((int) Math.floor(x) * 1000 + (int) Math.floor(z), List.of())) if (there(spot)) return ModeledWorld.this.thing(spot);
            if (y < 63) return null; // the ground hides it
            return new Thing("ground:" + x + ":" + y + ":" + z, y < 64 ? "grass_block" : "air", new TreeMap<>(Map.of("light", "15", "biome", "plains", "height", Long.toString((long) y))), x, y, z);
        }
        @Override public Sense.Act act(String name, Thing at) {
            // As in the plugin: by itself an item does something only to its holder, and nothing here acts on a holder.
            var spot = target == null || !asked ? null : spot(player.site, at);
            return spot == null ? null : ModeledWorld.this.act(name, spot, at);
        }
        /** As the plugin decides it: whom or what a verb may be done to depends on the occasion and on what the thing is. */
        @Override public Sense.Act act(String name, List<String> args, Thing at) {
            var verb = terms.doing == null || catalog.verbs() == null ? null : catalog.verbs().get(name);
            if (verb == null) return args.isEmpty() ? act(name, at) : null;
            if (on == null) return null;
            boolean self = at.id().equals(Thing.HOLDER), about = !self && target != null && target.id().equals(at.id());
            if (!self && nowhere(at)) return null;
            var reaches = verb.skill().reaches();
            // A click here is always one the world had no other use for: nothing in it opens or is placed by a click.
            Sense.Reach reach = self ? obtuseloot.abilities.effects.ServerSurroundings.own(reaches, on, false)
                    : about && shot(at) && reaches.contains(Sense.Reach.OWN) && Sense.Reach.OWN.on(on) ? Sense.Reach.OWN
                    : about && (foe(at) || creature(player, at)) && reaches.contains(Sense.Reach.MET) && Sense.Reach.MET.on(on) ? Sense.Reach.MET : Sense.Reach.TOWARD;
            return reaches.contains(reach) ? verb(player, verb, verb.skill().settled(args), reach, at, on) : null;
        }
        @Override public String single(String act) { return terms.doing == null ? null : ModeledWorld.single(catalog.verbs(), act); }
        @Override public Thing nearest(Thing from, Sense.Nearest near) {
            var wanted = near.kind();
            int range = near.range();
            if (wanted.name().startsWith(Thing.MARK_OF)) {
                var found = ecosystem.marks().nearest(WORLD, inWorld(player.site, from), near, marked -> stands(player.site, marked));
                return found == null ? null : new Thing(found.id(), found.kind(), found.state(), found.x() - player.site.index * 10_000, found.y(), found.z());
            }
            Thing best = null;
            double closest = Double.MAX_VALUE;
            for (var spot : player.site.byName.getOrDefault(wanted.name(), List.of())) {
                double dx = Math.abs(spot.x - from.x()), dz = Math.abs(spot.z - from.z()), far = dx * dx + dz * dz;
                if (dx > range || dz > range || far >= closest || !there(spot) || id(spot).equals(from.id())) continue;
                var thing = ModeledWorld.this.thing(spot);
                if (wanted.fits(thing)) { best = thing; closest = far; }
            }
            // The creature they are fighting is there to be found too.
            var foe = player.foe;
            if (foe != null && !foe.id().equals(from.id()) && wanted.fits(foe) && Math.abs(foe.x() - from.x()) <= range && Math.abs(foe.z() - from.z()) <= range
                    && Math.pow(foe.x() - from.x(), 2) + Math.pow(foe.z() - from.z(), 2) < closest) best = foe;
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
