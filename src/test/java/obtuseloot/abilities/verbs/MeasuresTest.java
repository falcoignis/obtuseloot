package obtuseloot.abilities.verbs;

import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Another weight, another hold on the ground and a longer reach, with a server that only writes down what it is asked. */
class MeasuresTest {
    /** A body of which nothing is there but what {@link Measures} asks. */
    private static final class Body {
        boolean there = true, weighs = true, reaches = true;
        /** Whether a player rides it. */
        boolean ridden;
        /** Whether it is a player who crouches. */
        boolean crouches;
        double high = 100;
        final UUID id = UUID.randomUUID();
        final LivingEntity entity;
        Body(Class<? extends LivingEntity> as, String name) {
            entity = (LivingEntity) Proxy.newProxyInstance(as.getClassLoader(), new Class<?>[]{as}, (proxy, method, args) -> switch (method.getName()) {
                case "getUniqueId" -> id;
                case "hashCode" -> id.hashCode();
                case "equals" -> proxy == args[0];
                case "toString" -> name;
                default -> throw new UnsupportedOperationException(method.getName());
            });
        }
    }
    private static final class World implements Measures.Server {
        final List<String> did = new ArrayList<>();
        final Map<LivingEntity, Body> bodies = new HashMap<>();
        final Measures measures = new Measures(this);
        int sparks;
        Body player() { var body = new Body(Player.class, "Bearer"); bodies.put(body.entity, body); return body; }
        Body creature() { var body = new Body(LivingEntity.class, "sheep"); bodies.put(body.entity, body); return body; }
        void ticks(int many) { for (int tick = 0; tick < many; tick++) measures.tick(); }
        List<String> done() { var done = List.copyOf(did); did.clear(); return done; }
        /** Every value the measure was set to since the last look, in thousandths. */
        List<Long> set(String kind) {
            var values = did.stream().filter(line -> line.startsWith("set " + kind + " ")).map(line -> Long.parseLong(line.substring(line.lastIndexOf(' ') + 1))).toList();
            did.removeIf(line -> line.startsWith("set " + kind + " "));
            return values;
        }
        @Override public void cue(LivingEntity body, Measures.Cue cue) { did.add("cue " + cue); }
        @Override public void spark(LivingEntity body, Measures.Kind kind) { sparks++; }
        @Override public boolean has(LivingEntity body, Measures.Kind kind) { var known = bodies.get(body); return kind == Measures.Kind.REACH ? known.reaches : known.weighs; }
        @Override public boolean there(LivingEntity body) { return bodies.get(body).there; }
        @Override public void set(LivingEntity body, Measures.Kind kind, double value) { did.add("set " + kind + " " + Math.round(value * 1000)); }
        @Override public void unhurt(LivingEntity body, boolean on) { did.add("unhurt " + on); }
        @Override public void anew(LivingEntity body) { did.add("anew"); }
        @Override public void moved(LivingEntity body, int ticks) {
            if (body instanceof Player) did.add("moved " + ticks);
            if (bodies.get(body).ridden) did.add("rider moved " + ticks);
        }
        @Override public void spare(Player player, double fall, long ticks) { did.add("spare " + Math.round(fall) + " " + ticks); }
        @Override public double height(LivingEntity body) { return bodies.get(body).high; }
        @Override public boolean crouched(LivingEntity body) { return bodies.get(body).crouches; }
    }

    @Test void aLighterBodyEasesThereComesDownUnhurtWhileItLastsAndItsFallBeginsAnewWhenTheWeightIsBack() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        assertTrue(world.measures.has(player, Measures.Kind.WEIGHT));
        assertFalse(world.measures.changed(player, Measures.Kind.WEIGHT));
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 100);
        assertTrue(world.measures.changed(player, Measures.Kind.WEIGHT), "one at a time: a second has nothing to add");
        assertEquals(List.of(), world.done(), "nothing happens before the next tick");

        world.ticks(1);
        assertEquals(List.of("unhurt true", "cue LIGHT", "moved 60", "set WEIGHT 1000"), world.done(), "falls stop hurting first, then it is shown and marked, and the weight begins to go");
        world.ticks(Measures.EASE);
        var eased = world.set("WEIGHT");
        assertEquals(Measures.EASE, eased.size(), "a step every tick");
        for (int at = 1; at < eased.size(); at++) assertTrue(eased.get(at) < eased.get(at - 1), "never a jump back: " + eased);
        assertEquals(250L, eased.getLast());
        assertTrue(eased.getFirst() > 900, "it begins gently: " + eased);
        assertEquals(List.of(), world.done());

        // It stays, marked again every second, with a trail.
        world.ticks(100 - 1 - Measures.EASE - 1);
        assertEquals(List.of("moved 60", "moved 60", "moved 60", "moved 60"), world.done(), "nothing is set again while it lasts");
        assertTrue(world.sparks >= 12, "a trail while it lasts: " + world.sparks);
        assertTrue(world.measures.changed(player, Measures.Kind.WEIGHT));

        // Its time is up: shown, marked for the way down, eased back, and only then do falls hurt again, from nothing.
        world.ticks(1);
        assertFalse(world.measures.changed(player, Measures.Kind.WEIGHT));
        assertEquals(List.of("cue WEIGHT_BACK", "moved 60", "set WEIGHT 250"), world.done());
        world.ticks(Measures.EASE - 1);
        assertEquals(List.of(), world.done().stream().filter(line -> !line.startsWith("set WEIGHT")).toList(), "still light on the way back: no fall hurts yet");
        world.ticks(1);
        assertEquals(List.of("set WEIGHT 1000", "unhurt false", "anew"), world.done(), "the weight is back: what was fallen while light does not count");
        world.ticks(60);
        assertEquals(List.of(), world.done(), "and nothing is left to do");
    }

    @Test void aHeavierBodyFallsAsItAlwaysDid() {
        var world = new World();
        var sheep = world.creature();
        world.measures.lend(sheep.entity, Measures.Kind.WEIGHT, 2, 60);
        world.ticks(1 + Measures.EASE);
        var done = world.done();
        assertEquals("cue HEAVY", done.getFirst());
        assertEquals("set WEIGHT 2000", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("unhurt") || line.startsWith("moved") || line.equals("anew")), "no fall is spared, and a creature is nobody to mark: " + done);
        world.ticks(60 + Measures.EASE);
        done = world.done();
        assertEquals("cue WEIGHT_BACK", done.getFirst());
        assertEquals("set WEIGHT 1000", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("unhurt") || line.equals("anew")), done.toString());
    }

    @Test void aChangeBegunWhileAnotherEasesBackGoesOnFromWhereItIsAndFallsStayUnhurtUntilTheWeightIsReallyBack() {
        var world = new World();
        var body = world.player();
        world.measures.lend(body.entity, Measures.Kind.WEIGHT, 0.5, 20);
        world.ticks(20 + 4);
        assertFalse(world.measures.changed(body.entity, Measures.Kind.WEIGHT), "it ran out and is on its way back");
        world.done();
        // Heavier now, from somewhere between half and whole.
        world.measures.lend(body.entity, Measures.Kind.WEIGHT, 3, 40);
        world.ticks(1);
        var done = world.done();
        assertEquals(List.of("cue HEAVY", "moved 60"), done.subList(0, 2));
        long from = Long.parseLong(done.getLast().substring("set WEIGHT ".length()));
        assertTrue(from > 500 && from < 1000, "from where it was: " + from);
        world.ticks(Measures.EASE);
        done = world.done();
        assertEquals(List.of("set WEIGHT 3000", "unhurt false", "anew"), done.subList(done.size() - 3, done.size()), "once it is heavier than its own, falls hurt again from nothing");
    }

    @Test void groundThatIsSlickUnderABodyIsMarkedForAsLongAsItLastsAndHasNothingToDoWithFalls() {
        var world = new World();
        var body = world.player();
        var sheep = world.creature();
        world.measures.lend(body.entity, Measures.Kind.GRIP, 0.05, 60);
        world.measures.lend(sheep.entity, Measures.Kind.GRIP, 0.5, 60);
        assertTrue(world.measures.changed(body.entity, Measures.Kind.GRIP));
        assertFalse(world.measures.changed(body.entity, Measures.Kind.WEIGHT), "each measure by itself: a weight may still begin");
        world.ticks(1);
        assertEquals(List.of("cue SLICK", "moved 60", "set GRIP 1000", "cue SLICK", "set GRIP 1000"), world.done(), "the player is marked ahead, the creature is nobody to mark");
        world.ticks(Measures.EASE);
        var eased = world.set("GRIP");
        assertEquals(50L, eased.get(eased.size() - 2));
        assertEquals(500L, eased.getLast());
        world.ticks(60 - 1 - Measures.EASE - 1);
        assertEquals(List.of("moved 60", "moved 60"), world.done(), "marked again every second while it lasts");
        assertTrue(world.sparks >= 10, "a trail under both: " + world.sparks);
        world.ticks(1 + Measures.EASE);
        var done = world.done();
        assertEquals(List.of("cue GRIP_BACK", "moved 60"), done.subList(0, 2));
        assertEquals(List.of("set GRIP 1000", "set GRIP 1000"), done.subList(done.size() - 2, done.size()));
        assertFalse(done.stream().anyMatch(line -> line.startsWith("unhurt") || line.equals("anew")), done.toString());
        world.ticks(40);
        assertEquals(List.of(), world.done());
    }

    /**
     * Round 18. Where a player's view from behind stands is lent and worn as a reach is. It changes nothing about how
     * they move, so nobody is told to expect a move.
     */
    @Test void aViewFromFurtherBackRunsOutOrIsWornAndNobodyIsToldToExpectAMove() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        Runnable four = world.measures.keep(player, Measures.Kind.VIEW, 4);
        assertEquals(4, world.measures.kept(player, Measures.Kind.VIEW));
        assertFalse(world.measures.changed(player, Measures.Kind.VIEW), "what is worn is no change that runs out");
        world.ticks(1 + Measures.EASE);
        var done = world.done();
        assertEquals("cue DRAWN_BACK", done.getFirst());
        assertEquals("set VIEW 4000", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("moved") || line.startsWith("unhurt") || line.equals("anew") || line.startsWith("spark")), done.toString());
        world.ticks(200);
        assertEquals(List.of(), world.done(), "it does not run out, and nothing is said again");
        // Further back for a while: it has its way, and when it runs out what is worn is still there.
        world.measures.lend(player, Measures.Kind.VIEW, 10, 40);
        assertTrue(world.measures.changed(player, Measures.Kind.VIEW));
        world.ticks(1 + Measures.EASE);
        assertEquals("set VIEW 10000", world.done().getLast());
        world.ticks(40 + Measures.EASE);
        done = world.done();
        assertEquals("set VIEW 4000", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("moved")), done.toString());
        four.run();
        world.ticks(1 + Measures.EASE);
        done = world.done();
        assertEquals("cue VIEW_BACK", done.getFirst());
        assertEquals("set VIEW 0", done.getLast());

        var vantage = new MoreVerbs.Vantage();
        assertEquals("vantage", vantage.name());
        assertEquals("sets your view from behind 4 blocks further back", vantage.says(List.of("4", "60"), true, true));
        assertEquals("sets your view from behind 12 blocks further back for 30 s", vantage.says(List.of("12", "30"), true, false));
        assertEquals("Vantage", vantage.noun(List.of("4", "60")));
        assertEquals(List.of("2", "10"), vantage.skill().settled(List.of("40", "1")), "what it cannot be is its least: two blocks, ten seconds");
        assertEquals(List.of("12", "120"), vantage.skill().settled(List.of("12", "120")), "twelve blocks and two minutes are its most");
        assertTrue(vantage.skill().keeps());
        assertFalse(vantage.skill().show());
        assertTrue(vantage.once(), "one view for one holder: a second in the same ability is not done and not paid for");
        assertEquals(Set_HOLDER, vantage.skill().reaches(), "only ever the holder's own view");
    }

    @Test void aLongerReachRunsOutOrIsWornAndOfTheTwoTheLongerHasItsWay() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        assertEquals(0, world.measures.kept(player, Measures.Kind.REACH));
        Runnable three = world.measures.keep(player, Measures.Kind.REACH, 3);
        assertEquals(3, world.measures.kept(player, Measures.Kind.REACH));
        assertFalse(world.measures.changed(player, Measures.Kind.REACH), "what is worn is no change that runs out");
        world.ticks(1 + Measures.EASE);
        var done = world.done();
        assertEquals(List.of("cue REACHING", "moved 40"), done.subList(0, 2), "marked as a change of size is, and not for as long as it is worn");
        assertEquals("set REACH 3000", done.getLast());
        world.ticks(200);
        assertEquals(List.of(), world.done(), "it does not run out, and nothing is said again");

        // A longer one for a while: it has its way, and when it runs out what is worn is still there.
        world.measures.lend(player, Measures.Kind.REACH, 6, 40);
        world.ticks(1 + Measures.EASE);
        done = world.done();
        assertEquals("cue REACHING", done.getFirst());
        assertEquals("set REACH 6000", done.getLast());
        world.ticks(40 + Measures.EASE);
        done = world.done();
        assertEquals("cue REACHING", done.getFirst(), "back to what is worn, which is still a longer reach");
        assertEquals("set REACH 3000", done.getLast());

        // A shorter one for a while changes nothing: whoever asks is told so before it is paid for, and here it is simply not shown.
        world.measures.lend(player, Measures.Kind.REACH, 2, 40);
        world.ticks(60);
        assertEquals(List.of(), world.done());

        // Another item takes over; the first takes back only its own, which is no longer there to take.
        Runnable five = world.measures.keep(player, Measures.Kind.REACH, 5);
        three.run(); three.run();
        world.ticks(1 + Measures.EASE);
        assertEquals("set REACH 5000", world.done().getLast());
        five.run();
        world.ticks(1 + Measures.EASE);
        done = world.done();
        assertEquals(List.of("cue REACH_BACK", "moved 40"), done.subList(0, 2));
        assertEquals("set REACH 0", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("unhurt") || line.equals("anew")), "a reach has nothing to do with falls");
        world.ticks(40);
        assertEquals(List.of(), world.done());
    }

    @Test void aHigherStepEasesThereIsMarkedAsAChangeOfMovingIsAndIsTheBodysOwnAgainWhenItRunsOut() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        assertEquals(0.5, MoreVerbs.Stride.more(1), "a player steps a little over half a block by themselves: half a block more walks up one");
        assertEquals(2.5, MoreVerbs.Stride.more(3));
        world.measures.lend(player, Measures.Kind.STRIDE, MoreVerbs.Stride.more(2), 100);
        assertTrue(world.measures.changed(player, Measures.Kind.STRIDE));
        world.ticks(1 + Measures.EASE);
        var done = world.done();
        assertEquals(List.of("cue STRIDING", "moved " + Measures.AHEAD), done.subList(0, 2), "said for the anticheat as every change of moving is");
        assertEquals("set STRIDE 1500", done.getLast());
        assertFalse(done.stream().anyMatch(line -> line.startsWith("unhurt") || line.equals("anew")), "a step has nothing to do with falls");
        world.ticks(100 - 1 - Measures.EASE - 1);
        done = world.done();
        assertFalse(done.isEmpty());
        assertTrue(done.stream().allMatch(line -> line.equals("moved " + Measures.AHEAD)), "marked again every second while it lasts, and nothing else is said");
        world.ticks(2 + Measures.EASE);
        done = world.done();
        assertEquals("cue STRIDE_BACK", done.getFirst());
        assertEquals("set STRIDE 0", done.getLast());
        assertFalse(world.measures.changed(player, Measures.Kind.STRIDE));
        world.ticks(100);
        assertEquals(List.of(), world.done(), "and nothing is left of it");

        // A creature strides too, and whoever dies has their own step back at once.
        var sheep = world.creature();
        world.measures.lend(sheep.entity, Measures.Kind.STRIDE, 0.5, 100);
        world.measures.lend(player, Measures.Kind.STRIDE, 0.5, 100);
        world.ticks(1 + Measures.EASE);
        world.done();
        world.measures.ended(player);
        assertTrue(world.done().contains("set STRIDE 0"));
        assertFalse(world.measures.changed(player, Measures.Kind.STRIDE));
        assertTrue(world.measures.changed(sheep.entity, Measures.Kind.STRIDE));

        // A review found that the game holds a crouching player back only from drops higher than their step: with a
        // higher step they walked off ledges it kept them on. Whoever crouches steps as they always did, at once and
        // not eased, and strides again when they stand up; what runs out while they crouch is over without another word.
        world.measures.ended(sheep.entity);
        world.done();
        world.measures.lend(player, Measures.Kind.STRIDE, 1.5, 200);
        world.ticks(1 + Measures.EASE);
        world.done();
        body.crouches = true;
        world.ticks(1);
        done = world.done();
        // A second review: a crouch is no end of it and is shown and sounded to nobody, or whoever taps the key
        // sounds it to everybody near twenty times a second. It is still marked as a change of how they move.
        assertFalse(done.stream().anyMatch(line -> line.startsWith("cue ")), done.toString());
        assertTrue(done.contains("moved 60"));
        assertEquals(List.of("set STRIDE 0"), done.stream().filter(line -> line.startsWith("set ")).toList(), "in the tick it is seen, in one step");
        assertTrue(world.measures.changed(player, Measures.Kind.STRIDE), "it still lasts, so a second is not begun");
        world.ticks(40);
        assertFalse(world.done().stream().anyMatch(line -> line.startsWith("set ") || line.startsWith("cue ")), "and stays so for as long as they crouch");
        body.crouches = false;
        world.ticks(1 + Measures.EASE);
        done = world.done();
        assertFalse(done.stream().anyMatch(line -> line.startsWith("cue ")), done.toString());
        assertEquals("set STRIDE 1500", done.getLast());
        assertTrue(done.stream().filter(line -> line.startsWith("set ")).count() > 3, "standing up it eases back, as it began");
        body.crouches = true;
        world.ticks(200);
        assertEquals(List.of("cue STRIDE_BACK"), world.done().stream().filter(line -> line.startsWith("cue ")).toList(), "its end is said when it ends, crouching or not");
        assertFalse(world.measures.changed(player, Measures.Kind.STRIDE), "what ran out while they crouched is over");
        body.crouches = false;
        world.ticks(20);
        assertEquals(List.of(), world.done(), "and nothing comes back when they stand up");
        // Begun while crouching, as an ability that answers a crouch begins it: nothing until they stand.
        body.crouches = true;
        world.measures.lend(player, Measures.Kind.STRIDE, 0.5, 100);
        world.ticks(5);
        done = world.done();
        assertFalse(done.stream().anyMatch(line -> line.startsWith("set ")));
        assertEquals(List.of("cue STRIDING"), done.stream().filter(line -> line.startsWith("cue ")).toList(), "its beginning is said when it begins");
        body.crouches = false;
        world.ticks(1 + Measures.EASE);
        assertEquals("set STRIDE 500", world.done().getLast());
        world.measures.ended(player);
        world.done();

        // A second review: whoever crouches while a stride that ran out still eases away has their own step at once
        // too. Before, the easing went on for up to eleven ticks more, and a crouch at a ledge held nobody.
        world.measures.lend(player, Measures.Kind.STRIDE, 2.5, 40);
        world.ticks(38);
        world.done();
        for (int tick = 0; tick < 5 && !world.did.contains("cue STRIDE_BACK"); tick++) world.ticks(1);
        assertTrue(world.done().contains("cue STRIDE_BACK"));
        world.ticks(2);
        var easing = world.done().stream().filter(line -> line.startsWith("set STRIDE ")).mapToInt(line -> Integer.parseInt(line.substring(11))).toArray();
        assertTrue(easing.length == 2 && easing[1] > 0 && easing[1] < 2500, "on its way down: " + java.util.Arrays.toString(easing));
        body.crouches = true;
        world.ticks(1);
        assertEquals(List.of("set STRIDE 0"), world.done().stream().filter(line -> line.startsWith("set ")).toList(), "their own in the tick the crouch is seen");
        body.crouches = false;
        world.ticks(20);
        assertEquals(List.of(), world.done(), "and it is over");

        // Tapping the key: twenty crouches in twenty ticks, and nobody near is shown or sounded one of them.
        world.measures.lend(player, Measures.Kind.STRIDE, 1.5, 200);
        world.ticks(1 + Measures.EASE);
        world.done();
        for (int tap = 0; tap < 20; tap++) { body.crouches = tap % 2 == 0; world.ticks(1); }
        assertFalse(world.done().stream().anyMatch(line -> line.startsWith("cue ")));
        body.crouches = false;
        world.ticks(1 + Measures.EASE);
        world.done();

        var stride = new MoreVerbs.Stride();
        assertEquals("lets you walk up ledges 2 blocks high for 20 s", stride.says(stride.skill().settled(List.of("2", "20")), true, false));
        assertEquals("lets it walk up ledges 1 block high for 5 s", stride.says(stride.skill().settled(List.of("9", "x")), false, false), "what cannot be read is the first of its dial");
        assertEquals(80 + 4 * 20, stride.ticks(stride.skill().settled(List.of("2", "20"))));
    }

    /** Something of which only what a stride asks before it is done is there. */
    private static <T> T being(Class<T> as, Map<String, Object> answers) {
        return as.cast(Proxy.newProxyInstance(as.getClassLoader(), new Class<?>[]{as}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "getPassengers" -> answers.getOrDefault("getPassengers", List.of());
            default -> answers.get(method.getName());
        }));
    }

    /**
     * A wall keeps out what would hurt whoever lives behind it, so nothing that hunts players is helped over one. A
     * second review found that looking at the struck body alone is not enough: a jockey's chicken is the zombie's
     * legs. And no player but the holder is given a step they did not ask for.
     */
    @Test void aStrideIsRefusedForWhatHuntsPlayersWhateverItRidesAndForEveryPlayerButTheHolder() {
        var holder = being(Player.class, Map.of());
        var zombie = being(org.bukkit.entity.Zombie.class, Map.of());
        assertTrue(MoreVerbs.Stride.refused(zombie, holder));
        var cow = being(org.bukkit.entity.Cow.class, Map.of());
        assertFalse(MoreVerbs.Stride.refused(cow, holder), "a cow is nobody's enemy");
        assertFalse(MoreVerbs.Stride.refused(holder, holder), "nor is the holder");
        assertTrue(MoreVerbs.Stride.refused(being(org.bukkit.entity.Chicken.class, Map.of("getPassengers", List.of(zombie))), holder), "a jockey's mount");
        assertTrue(MoreVerbs.Stride.refused(being(org.bukkit.entity.Cow.class, Map.of("getVehicle", zombie)), holder), "and what rides an enemy");
        assertFalse(MoreVerbs.Stride.refused(being(org.bukkit.entity.Horse.class, Map.of("getPassengers", List.of(holder))), holder), "the holder's own horse is theirs to help");
        assertTrue(MoreVerbs.Stride.refused(being(org.bukkit.entity.Wolf.class, Map.of("getTarget", holder)), holder), "what is after a player now, whatever it is");
        assertFalse(MoreVerbs.Stride.refused(being(org.bukkit.entity.Wolf.class, Map.of("getTarget", cow)), holder), "a wolf after a cow is not");
        assertTrue(MoreVerbs.Stride.refused(being(Player.class, Map.of()), holder), "another player did not ask for it");
        // A wolf that is after nobody is not refused. It turns on whoever struck it only after the blow, and then its
        // stride is taken back (below, and R17-52 on a server).
        assertFalse(MoreVerbs.Stride.refused(being(org.bukkit.entity.Wolf.class, Map.of()), holder));
        // And the holder has their own, whatever they carry or ride: the plugin's own acts put a zombie on their shoulders.
        var carrier = new Player[1];
        carrier[0] = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "getPassengers" -> List.of(zombie);
            case "getVehicle" -> zombie;
            default -> null;
        });
        assertFalse(MoreVerbs.Stride.refused(carrier[0], carrier[0]), "the holder who carries or rides an enemy is still the holder");
    }

    /**
     * A third review: a wolf, a bee or a golem turns on whoever struck it only after the blow, which is after the
     * stride was given. What a creature may do later cannot be asked of the game beforehand (on some servers a cow
     * carries the same marks of it as a wolf), so a stride is ended when its creature takes a player for its mark:
     * as it would have ended by itself, eased back and sounded.
     */
    @Test void aStrideIsOverWhenItIsEndedEarlyAndGoesAsItWouldHaveGone() {
        var world = new World();
        var body = world.player();
        world.measures.lend(body.entity, Measures.Kind.STRIDE, 1.5, 600);
        world.ticks(1 + Measures.EASE);
        assertTrue(world.measures.changed(body.entity, Measures.Kind.STRIDE));
        world.done();
        world.measures.end(body.entity, Measures.Kind.STRIDE);
        assertFalse(world.measures.changed(body.entity, Measures.Kind.STRIDE), "another may be given at once, to whoever may have one");
        world.ticks(1);
        var first = world.done();
        assertTrue(first.contains("cue STRIDE_BACK") && first.stream().anyMatch(line -> line.startsWith("moved ")), first.toString());
        world.ticks(Measures.EASE);
        assertEquals("set STRIDE 0", world.done().getLast());
        world.measures.end(body.entity, Measures.Kind.STRIDE);
        world.ticks(2);
        assertEquals(List.of(), world.done(), "ended twice, over once");
        // When that is: the game says a creature has taken a player for its mark. It says the same of a cow that
        // follows the wheat in a player's hand, which a fourth review found took the cow's stride away.
        var reasons = org.bukkit.event.entity.EntityTargetEvent.TargetReason.class;
        var someone = being(Player.class, Map.of());
        assertTrue(MoreVerbs.Stride.turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason.TARGET_ATTACKED_ENTITY, someone));
        assertTrue(MoreVerbs.Stride.turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason.CLOSEST_PLAYER, someone), "a goat that picks a player to ram");
        assertFalse(MoreVerbs.Stride.turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason.TEMPT, someone), "tempted is not after anybody");
        assertFalse(MoreVerbs.Stride.turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason.TARGET_ATTACKED_ENTITY, being(org.bukkit.entity.Cow.class, Map.of())), "nor is what is after a cow");
        assertFalse(MoreVerbs.Stride.turned(org.bukkit.event.entity.EntityTargetEvent.TargetReason.FORGOT_TARGET, null));
        for (var reason : reasons.getEnumConstants()) assertEquals(reason != org.bukkit.event.entity.EntityTargetEvent.TargetReason.TEMPT, MoreVerbs.Stride.turned(reason, someone), reason.name());
        // What an item keeps up is not what this ends.
        Player player = (Player) body.entity;
        world.measures.keep(player, Measures.Kind.REACH, 3);
        world.ticks(1 + Measures.EASE);
        world.done();
        world.measures.end(player, Measures.Kind.REACH);
        world.ticks(2);
        assertEquals(List.of(), world.done());
    }

    /**
     * What a worn item keeps up comes back after a world change, and that is shown and sounded as its beginning, with
     * or without a timed one beside it. A third review found the second fix had made it depend on that.
     */
    @Test void aWornReachThatComesBackAfterAWorldChangeIsShownAsABeginning() {
        var world = new World();
        Player player = (Player) world.player().entity;
        world.measures.keep(player, Measures.Kind.REACH, 3);
        world.ticks(2 + Measures.EASE);
        world.done();
        world.measures.ended(player);
        world.ticks(1);
        var after = world.done();
        assertTrue(after.contains("cue REACHING"), after.toString());
        assertEquals(1, after.stream().filter(line -> line.startsWith("cue ")).count(), after.toString());
    }

    @Test void whoeverDiesHasTheirOwnMeasuresBackAtOnceAndWhoeverGoesOnAliveFallsAnew() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 200);
        world.measures.lend(player, Measures.Kind.REACH, 4, 200);
        world.ticks(1 + Measures.EASE);
        world.done();
        // Dead: nothing eases, and there is no fall to begin anew.
        body.there = false;
        world.measures.ended(player);
        assertEquals(List.of("set WEIGHT 1000", "unhurt false", "set REACH 0"), world.done());
        assertFalse(world.measures.changed(player, Measures.Kind.WEIGHT) || world.measures.changed(player, Measures.Kind.REACH));
        body.there = true;
        world.ticks(40);
        assertEquals(List.of(), world.done(), "nothing comes back by itself");

        // In another world, or leaving: alive where they are, so the fall they are in begins anew and the way down is marked.
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.5, 200);
        world.ticks(1 + Measures.EASE);
        world.done();
        world.measures.ended(player);
        assertEquals(List.of("set WEIGHT 1000", "unhurt false", "anew", "moved 60"), world.done());
    }

    @Test void aBodyThatIsNoLongerThereIsLetGoOfAndAStopLeavesNothingOnAnybody() {
        var world = new World();
        var sheep = world.creature();
        var body = world.player();
        world.measures.lend(sheep.entity, Measures.Kind.WEIGHT, 0.25, 200);
        world.measures.lend(body.entity, Measures.Kind.WEIGHT, 0.25, 200);
        Runnable worn = world.measures.keep((Player) body.entity, Measures.Kind.REACH, 3);
        world.ticks(1 + Measures.EASE);
        world.done();
        // The creature died or its place was put away.
        sheep.there = false;
        world.ticks(1);
        assertEquals(List.of("set WEIGHT 1000", "unhurt false"), world.done(), "only what was ours is taken off it, once");
        world.ticks(20);
        assertEquals(List.of("moved 60"), world.done(), "the player is still light and still marked");

        // The plugin stops 34 ticks into the 200: what the lightness still spared is kept as a spared fall, as far as a quarter of their weight comes down in the 166 left.
        world.measures.stop();
        assertEquals(List.of("spare " + falls(0, 0.25, 166) + " 166", "set WEIGHT 1000", "unhurt false", "anew", "moved 60", "set REACH 0"), world.done(),
                "everybody is their own weight and reach again, and whoever is in the air falls anew");
        worn.run();
        world.ticks(20);
        assertEquals(List.of(), world.done());
    }

    @Test void whatAnItemKeepsUpOutlastsADeathThatIsCalledOffAndAWorldChange() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        Runnable worn = world.measures.keep(player, Measures.Kind.REACH, 3);
        world.measures.lend(player, Measures.Kind.REACH, 6, 200);
        world.ticks(1 + Measures.EASE);
        world.done();
        // Everything that runs out is over; what is worn is their own for the moment, and comes again without anybody asking.
        world.measures.ended(player);
        assertEquals(List.of("set REACH 0"), world.done());
        assertFalse(world.measures.changed(player, Measures.Kind.REACH));
        assertEquals(3, world.measures.kept(player, Measures.Kind.REACH));
        world.ticks(1 + Measures.EASE);
        var back = world.done();
        assertEquals(List.of("cue REACHING", "moved 40"), back.subList(0, 2));
        assertEquals("set REACH 3000", back.getLast(), "the worn reach is there again, not the one that ran out");
        // Whoever keeps track of worn items lets go of it: then it is gone and nothing is left behind.
        worn.run();
        world.ticks(1 + Measures.EASE);
        assertEquals("set REACH 0", world.done().getLast());
        world.ticks(5);
        world.measures.ended(player);
        assertEquals(List.of(), world.done());
    }
    /** How far a body comes down in that many ticks, tick by tick as the game does it: what it came down the tick before and its pull more, less the air's two hundredths. */
    private static long falls(double before, double weight, int ticks) {
        double down = before, sum = 0;
        for (int tick = 0; tick < ticks; tick++) { down = (down + 0.08 * weight) * 0.98; sum += down; }
        return Math.round(sum);
    }
    @Test void whoeverLeavesLighterIsOwedTheFallThatWouldStillHaveBeenSparedAndNoMore() {
        var world = new World();
        var body = world.player();
        Player player = (Player) body.entity;
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.5, 100);
        world.ticks(40);
        world.done();
        world.measures.left(player);
        assertEquals(List.of("spare " + falls(0, 0.5, 60) + " 60", "set WEIGHT 1000", "unhurt false", "anew", "moved 60"), world.done(),
                "as far as half their weight comes down from standing in the 60 ticks left, for those 60 ticks");
        assertEquals(50, falls(0, 0.5, 60), "50 blocks: far short of the 118 that the fastest such a body falls would make of 60 ticks");

        // Whoever was already coming down is owed as far as they would have come from that speed; whoever was rising, that much less.
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 200);
        world.ticks(20);
        for (int tick = 0; tick < 20; tick++) { body.high -= 0.9; world.ticks(1); }
        world.done();
        world.measures.left(player);
        assertEquals("spare " + falls(0.9, 0.25, 160) + " 160", world.done().getFirst(), "from nine tenths of a block a tick, a little under the fastest a quarter of their weight falls");
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 200);
        world.ticks(20);
        for (int tick = 0; tick < 3; tick++) { body.high += 0.4; world.ticks(1); }
        world.done();
        world.measures.left(player);
        assertEquals("spare " + falls(-0.4, 0.25, 177) + " 177", world.done().getFirst(), "rising: the way up is not spared twice");
        assertTrue(falls(-0.4, 0.25, 177) < falls(0, 0.25, 177));
        // A jump with three ticks left comes down nowhere below where they stand: nothing is owed.
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 26);
        world.ticks(20);
        for (int tick = 0; tick < 3; tick++) { body.high += 0.4; world.ticks(1); }
        world.done();
        world.measures.left(player);
        assertFalse(world.done().stream().anyMatch(line -> line.startsWith("spare")), "three ticks of a rise are no fall");

        // Heavier, or a lightness whose time is up and that only eases back: nothing was being spared, so nothing is owed.
        world.measures.lend(player, Measures.Kind.WEIGHT, 3, 100);
        world.ticks(40);
        world.done();
        world.measures.left(player);
        assertFalse(world.done().stream().anyMatch(line -> line.startsWith("spare")));
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 30);
        world.ticks(34);
        world.done();
        world.measures.left(player);
        assertEquals(List.of("set WEIGHT 1000", "unhurt false", "anew", "moved 60"), world.done(), "easing back: their own weight at once, and nothing owed");

        // A creature is owed nothing, and neither is whoever is no longer there.
        var sheep = world.creature();
        world.measures.lend(sheep.entity, Measures.Kind.WEIGHT, 0.25, 100);
        world.measures.lend(player, Measures.Kind.WEIGHT, 0.25, 100);
        world.ticks(20);
        world.done();
        body.there = false;
        world.measures.stop();
        assertFalse(world.done().stream().anyMatch(line -> line.startsWith("spare")));
    }
    @Test void whoeverRidesAChangedCreatureIsMarkedAsItWouldBe() {
        var world = new World();
        var horse = world.creature();
        horse.ridden = true;
        world.measures.lend(horse.entity, Measures.Kind.WEIGHT, 0.25, 60);
        world.ticks(1);
        assertEquals(List.of("unhurt true", "cue LIGHT", "rider moved 60", "set WEIGHT 1000"), world.done());
        world.ticks(Measures.EASE);
        world.done();
        world.ticks(40);
        assertEquals(List.of("rider moved 60", "rider moved 60"), world.done(), "again every second while it lasts");
        // Nobody on it any more: nobody to mark.
        horse.ridden = false;
        world.ticks(40);
        assertFalse(world.done().stream().anyMatch(line -> line.contains("moved")));
    }

    @Test void aBodyWithoutThatMeasureOrNotThereCannotBeChanged() {
        var world = new World();
        var sheep = world.creature();
        sheep.reaches = false;
        assertFalse(world.measures.has(sheep.entity, Measures.Kind.REACH), "a sheep has no hands");
        world.measures.lend(sheep.entity, Measures.Kind.REACH, 4, 100);
        sheep.there = false;
        assertFalse(world.measures.has(sheep.entity, Measures.Kind.WEIGHT));
        world.measures.lend(sheep.entity, Measures.Kind.WEIGHT, 0.5, 100);
        sheep.there = true;
        world.measures.lend(sheep.entity, Measures.Kind.WEIGHT, 0.5, 0);
        world.ticks(40);
        assertEquals(List.of(), world.done());
    }

    @Test void theThreeVerbsSayWhatTheyDoAndReadNothingOutsideTheirDials() {
        var weight = new MoreVerbs.Weight();
        assertEquals(List.of("as", "lasts"), weight.skill().dials().stream().map(dial -> dial.name()).toList());
        assertEquals("makes you a quarter of your weight for 8 s", weight.says(List.of("quarter", "8"), true, false));
        assertEquals("makes it a third of its weight for 5 s", weight.says(List.of("third", "5"), false, false));
        assertEquals("makes you half your weight for 3 s", weight.says(List.of("half", "3"), true, false));
        assertEquals("makes it twice its weight for 10 s", weight.says(List.of("double", "10"), false, false));
        assertEquals("makes it three times its weight for 20 s", weight.says(List.of("triple", "20"), false, false));
        assertEquals("Lightness", weight.noun(List.of("half", "5")));
        assertEquals("Ballast", weight.noun(List.of("double", "5")), "not the name of what lifts a creature onto one's shoulders");
        assertFalse(new MoreVerbs.Carry().noun(List.of("21")).equals(weight.noun(List.of("double", "5"))));
        assertEquals(List.of("quarter", "3"), weight.skill().settled(List.of("feather", "99")), "what cannot be read is the first of its dial");
        assertEquals(0.25, MoreVerbs.Weight.factor("quarter"));
        assertEquals(1 / 3.0, MoreVerbs.Weight.factor("third"));
        assertEquals(3, MoreVerbs.Weight.factor("triple"));
        for (String as : MoreVerbs.Weight.WEIGHTS) assertTrue(MoreVerbs.Weight.factor(as) * 0.08 <= 1 && MoreVerbs.Weight.factor(as) > 0, "within what the game lets a body weigh: " + as);
        assertEquals(100 + 20 * 8, weight.ticks(List.of("quarter", "8")));
        // Neither can be kept up without a pause: each costs more recovery than it lasts, however long it is made to last.
        for (int lasts = 3; lasts <= 20; lasts++) {
            assertTrue(weight.ticks(List.of("quarter", String.valueOf(lasts))) > lasts * 20, "weight for " + lasts + " s");
            assertTrue(new MoreVerbs.Slide().ticks(List.of("ice", String.valueOf(lasts))) > lasts * 20, "slide for " + lasts + " s");
        }
        assertFalse(weight.skill().keeps(), "a weight is never worn: it always runs out");

        var slide = new MoreVerbs.Slide();
        assertEquals("makes any ground as slick as ice under it for 6 s", slide.says(List.of("ice", "6"), false, false));
        assertEquals("makes any ground as slick as blue ice under you for 10 s", slide.says(List.of("blue_ice", "10"), true, false));
        assertEquals("Skid", slide.noun(List.of("slime", "5")));
        assertEquals(List.of("ice", "3"), slide.skill().settled(List.of("mud", "0")));
        // What the game makes of it: plain ground keeps six tenths of a body's speed each tick, and what is left of its hold says how much of the rest is lost.
        assertEquals(0.98, 1 - (1 - 0.6) * MoreVerbs.Slide.grip("ice"), 1e-9, "as ice");
        assertEquals(0.8, 1 - (1 - 0.6) * MoreVerbs.Slide.grip("slime"), 1e-9, "as slime");
        assertEquals(0.989, 1 - (1 - 0.6) * MoreVerbs.Slide.grip("blue_ice"), 1e-9, "as blue ice");
        assertFalse(slide.skill().keeps() || slide.skill().show(), "it always runs out, and it is not for show");

        var reach = new MoreVerbs.Longer();
        assertEquals("reach", reach.name());
        assertEquals("lets your hands reach blocks 3 blocks further off", reach.says(List.of("3", "60"), true, true));
        assertEquals("lets your hands reach blocks 1 block further off for 30 s", reach.says(List.of("1", "30"), true, false));
        assertEquals("Long Arms", reach.noun(List.of("3", "60")));
        assertEquals(List.of("1", "5"), reach.skill().settled(List.of("9", "4")), "no further than eight blocks, no shorter than five seconds");
        assertTrue(reach.skill().keeps());
        assertEquals(Set_HOLDER, reach.skill().reaches(), "only ever the holder's own hands");

        var tint = new MoreVerbs.Tint();
        assertEquals("keeps the edges of your sight faintly red", tint.says(List.of("faint", "10"), true, true));
        assertEquals("reddens the edges of your sight deeply for 10 s", tint.says(List.of("deep", "10"), true, false));
        assertEquals(List.of("Unease", "Dread", "Doom"), MoreVerbs.Tint.DEPTHS.stream().map(how -> tint.noun(List.of(how, "10"))).toList());
        double last = 0;
        for (String how : MoreVerbs.Tint.DEPTHS) { double depth = MoreVerbs.Tint.depth(how); assertTrue(depth > last && depth < 1, how); last = depth; }
        assertTrue(tint.skill().keeps());
        assertEquals(Set_HOLDER, tint.skill().reaches(), "only ever the holder's own sight");
        assertFalse(weight.skill().show() || reach.skill().show() || tint.skill().show());
    }
    private static final java.util.Set<obtuseloot.abilities.sense.Sense.Reach> Set_HOLDER = java.util.Set.of(obtuseloot.abilities.sense.Sense.Reach.HOLDER);

    @Test void aBorderWarnsFromFarEnoughOffThatTheGameShowsTheRedAskedForAndNeverNearerThanTheWorldsOwn() {
        // The game shows one less the share of the warning distance somebody still has to go to the border.
        for (double edge : new double[] {40, 5_000, 29_999_984}) for (double depth : new double[] {0.3, 0.55, 0.8}) {
            int warns = Stage.warning(edge, depth, 5);
            double shown = 1 - edge / warns;
            assertTrue(shown >= depth - 1e-9 && shown <= depth + 0.012, edge + " blocks off, " + depth + " asked: " + shown);
        }
        assertEquals(5, Stage.warning(0, 0.5, 5), "at the border itself the world's own warning is all there is");
        assertEquals(29, Stage.warning(1, 0, 29), "and no red asked for is the world's own warning too");
        assertTrue(Stage.warning(29_999_984, 0.999, 5) > 0, "nothing overflows");
        // In steps, so that walking does not send a new one every few paces.
        assertEquals(Stage.warning(10_000, 0.3, 5), Stage.warning(10_010, 0.3, 5));
        assertTrue(Stage.warning(10_000, 0.3, 5) < Stage.warning(11_000, 0.3, 5), "but it follows them");
        // Three blocks from the border the world's own warning is redder than a faint one of ours: it stays.
        assertEquals(5, Stage.warning(3, 0.3, 5));
    }
}
