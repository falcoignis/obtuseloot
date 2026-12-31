package obtuseloot.ecology;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.genome.GenomeRevision;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.EquipmentArchetype;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FortunesTest {
    private static final UUID HOLDER = new UUID(0, 5);
    private static final WorldPosition HERE = new WorldPosition(new UUID(0, 6), 0, 0);
    private static final Fortunes.Standing WHOLE = new Fortunes.Standing(20, 20, 0, 0);

    /** A blow that costs four hearts unless the deed is done, and a deed that changes nothing, tried side by side. */
    @Test void aDeedThatSparesItsHolderIsShownToHelpAndOneThatDoesNothingIsNot() {
        var fortunes = new Fortunes();
        var random = new Random(1);
        var spares = trial(item(), "on_hurt: holder push up");
        var nothing = trial(item(), "on_hurt: holder sound");
        long tick = 0;
        for (int occasion = 0; occasion < 600; occasion++, tick += Fortunes.WINDOW_TICKS) {
            var tried = occasion % 2 == 0 ? spares : nothing;
            boolean held = fortunes.holdsBack(tried, "zombie", tick, WHOLE, 10, random);
            double lost = tried == spares && !held ? 0 : 4 + random.nextGaussian();
            var after = new Fortunes.Standing(20 - lost, 20, 0, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertTrue(fortunes.worth("on_hurt: holder push up") > 0.5, "sparing four hearts each time shows: " + fortunes.tried());
        assertEquals(0, fortunes.worth("on_hurt: holder sound"), "a deed that changes nothing: " + fortunes.tried());
        assertEquals(0, fortunes.worth("never tried"));
        assertEquals(fortunes.worth("on_hurt: holder push up"), fortunes.worth("on_hurt: holder sound + holder push up"), 1e-9, "an ability is worth what its deeds are worth");
        assertEquals(List.of("on_hurt: holder push up", "on_hurt: other hold"), Fortunes.deeds("on_hurt: holder push up + other hold"));
        assertEquals(List.of("survival.feather_landing"), Fortunes.deeds("survival.feather_landing"));
        var health = fortunes.tried().stream().filter(one -> one.deed().equals("on_hurt: holder push up") && one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        assertTrue(health.passed() >= Fortunes.ENOUGH && health.answered() > 5 * health.passed(), "about one in ten was let pass: " + health);
        assertTrue(fortunes.tried().stream().noneMatch(one -> one.measure() == Fortunes.Measure.FOOD), "food never changed, so it measures nothing");

        var read = Fortunes.decode(fortunes.encode());
        assertEquals(fortunes.worth("on_hurt: holder push up"), read.worth("on_hurt: holder push up"), 1e-9, "kept over a restart");
        assertEquals(fortunes.tried(), read.tried());
        assertEquals(List.of(), Fortunes.decode("nonsense\nx\tHEALTH\t1\t-1\t0\t0\nx\tSPEED\t1\t1\t1\t1\nx\tHEALTH\t99\t1\t0\t1\n").tried(), "what cannot be true is left out");
        assertEquals(List.of(), Fortunes.decode(null).tried());
    }

    /** A holder pays for every passed occasion, so once a deed is known it is tried ten times more rarely. */
    @Test void aDeedLetPassOftenEnoughIsTriedTenTimesMoreRarely() {
        var fortunes = new Fortunes();
        var random = new Random(3);
        var deed = trial(item(), "on_hurt: holder push up");
        long tick = 0;
        int passed = 0, occasions = 0;
        for (; !fortunes.known("on_hurt: holder push up"); occasions++, tick += Fortunes.WINDOW_TICKS) {
            assertTrue(occasions < 5_000, "never known");
            if (fortunes.holdsBack(deed, "zombie", tick, WHOLE, 10, random)) passed++;
            var after = new Fortunes.Standing(16 - random.nextGaussian(), 20, 0, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertTrue(passed >= Fortunes.KNOWN && occasions > 300 && occasions < 1_200, passed + " passed of " + occasions);
        int later = 0;
        for (int occasion = 0; occasion < 2_000; occasion++, tick += Fortunes.WINDOW_TICKS) {
            if (fortunes.holdsBack(deed, "zombie", tick, WHOLE, 10, random)) later++;
            var after = new Fortunes.Standing(16 - random.nextGaussian(), 20, 0, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertTrue(later >= 5 && later <= 45, "about one in a hundred of 2,000, and it was " + later);
        assertFalse(fortunes.known("on_hurt: holder push up + other hold"), "an answer is known when everything it does is");
        assertFalse(fortunes.known("never tried"));
    }

    /** Four items that share a deed are one observation of one blow, and when the deed passes none of the four does it. */
    @Test void anOccasionCountsOnceForADeedHoweverManyItemsShareItAndTheyPassTogether() {
        var fortunes = new Fortunes();
        var random = new Random(5);
        var four = List.of(trial(item(), "on_hurt: holder push up"), trial(item(), "on_hurt: holder push up"),
                trial(item(), "on_hurt: holder push up + other hold"), trial(item(), "on_hurt: holder push up"));
        long tick = 0;
        int occasions = 400, mixed = 0;
        for (int occasion = 0; occasion < occasions; occasion++, tick += Fortunes.WINDOW_TICKS) {
            int held = 0, pushed = 0;
            for (int i = 0; i < four.size(); i++) {
                boolean passes = fortunes.holdsBack(four.get(i), "zombie", tick, WHOLE, 10, random);
                if (passes) held++; else if (i != 2) pushed++;
            }
            // The one that also holds may pass for that deed alone; the push is done or not done by all the others.
            if (pushed != 0 && pushed != 3) mixed++;
            if (held == 4) assertEquals(0, pushed);
            var after = new Fortunes.Standing(16 - random.nextGaussian(), 20, 0, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertEquals(0, mixed, "the push passes for every item or for none");
        var push = fortunes.tried().stream().filter(one -> one.deed().equals("on_hurt: holder push up") && one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        // The first eight occasions only set the scale.
        assertEquals(occasions - Fortunes.ENOUGH, push.answered() + push.passed(), "one observation for each occasion, not four: " + push);
        assertTrue(push.passed() >= 20 && push.passed() <= 70, "about one in ten: " + push);
    }

    /** What a deed is shown to cost is taken from what it is shown to spare. */
    @Test void aDeedThatSparesHealthAndCostsAsMuchExperienceIsWorthNothing() {
        var fortunes = new Fortunes();
        var random = new Random(7);
        var spares = trial(item(), "on_hurt: holder push up");
        var trades = trial(item(), "on_hurt: holder put");
        long tick = 0;
        for (int occasion = 0; occasion < 1_200; occasion++, tick += Fortunes.WINDOW_TICKS) {
            var tried = occasion % 2 == 0 ? spares : trades;
            boolean held = fortunes.holdsBack(tried, "zombie", tick, new Fortunes.Standing(20, 20, 100, 0), 10, random);
            double lost = held ? 4 + random.nextGaussian() : random.nextGaussian() * .2;
            double paid = tried == trades && !held ? 4 + random.nextGaussian() : random.nextGaussian() * .2;
            var after = new Fortunes.Standing(20 - lost, 20, 100 - paid, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertTrue(fortunes.worth("on_hurt: holder push up") > 0.3, "sparing alone shows: " + fortunes.tried());
        var cost = fortunes.tried().stream().filter(one -> one.deed().equals("on_hurt: holder put") && one.measure() == Fortunes.Measure.EXPERIENCE).findFirst().orElseThrow();
        var gain = fortunes.tried().stream().filter(one -> one.deed().equals("on_hurt: holder put") && one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        assertTrue(cost.worth() < 0 && gain.worth() > 0, "shown to cost and shown to spare: " + cost + " " + gain);
        assertTrue(fortunes.worth("on_hurt: holder put") < gain.worth(), "the cost is taken off");
        assertEquals(Math.max(0, gain.worth() + cost.worth()), fortunes.worth("on_hurt: holder put"), 1e-9);
    }

    /** With too few passed nothing shows, however large the difference looks. */
    @Test void aFewLuckyOccasionsProveNothing() {
        var fortunes = new Fortunes();
        var deed = trial(item(), "on_hurt: holder push up");
        long tick = 0;
        // Twelve to set the scale, of which chance lets exactly as many pass as the sequence below says.
        var passesFirstSeven = new java.util.random.RandomGenerator() {
            int asked;
            @Override public long nextLong() { return 0; }
            @Override public int nextInt(int bound) { return asked++ < 7 ? 0 : 1; }
        };
        for (int occasion = 0; occasion < 60; occasion++, tick += Fortunes.WINDOW_TICKS) {
            boolean held = fortunes.holdsBack(deed, "zombie", tick, WHOLE, 10, passesFirstSeven);
            var after = new Fortunes.Standing(held ? 10 + occasion % 2 : 20 - occasion % 2, 20, 0, 0);
            fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after);
        }
        assertEquals(0, fortunes.worth("on_hurt: holder push up"), "seven passed are fewer than enough: " + fortunes.tried());
    }

    @Test void theSameAnswerWithinOneTickAndNoTrialWithoutAStandingOrAChance() {
        var fortunes = new Fortunes();
        var deed = trial(item(), "on_jump: holder push up");
        var always = new Random() { @Override public int nextInt(int bound) { return 0; } };
        var never = new Random() { @Override public int nextInt(int bound) { return 1; } };
        assertFalse(fortunes.holdsBack(deed, "none", 5, WHOLE, 0, always), "turned off");
        assertFalse(fortunes.holdsBack(deed, "none", 5, WHOLE, 1, always), "one in one would silence it for good");
        assertFalse(fortunes.holdsBack(deed, "none", 5, null, 10, always), "a holder who is not there");
        assertFalse(fortunes.holdsBack(trial(item(), null), "none", 5, WHOLE, 10, always), "something that only tells");
        assertTrue(fortunes.holdsBack(deed, "none", 5, WHOLE, 10, always));
        assertTrue(fortunes.holdsBack(deed, "none", 5, WHOLE, 10, never), "asked again in the same tick");
        assertFalse(fortunes.holdsBack(deed, "none", 6, WHOLE, 10, never));
        assertFalse(fortunes.holdsBack(deed, "none", 6, WHOLE, 10, always), "asked again in the same tick");
    }

    /** Dying is the worst an occasion can end, and leaving teaches nothing. */
    @Test void deathEndsEveryWatchedOccasionWithNoHealthAndLeavingForgetsThem() {
        var fortunes = new Fortunes();
        var random = new Random(3);
        var deed = trial(item(), "on_hurt: other push from");
        long tick = 0;
        for (int occasion = 0; occasion < 400; occasion++, tick += Fortunes.WINDOW_TICKS) {
            boolean held = fortunes.holdsBack(deed, "zombie", tick, WHOLE, 4, random);
            if (occasion % 50 == 49) { fortunes.forget(HOLDER); continue; }
            // Held back, it kills one time in two; done, it never does.
            if (held && random.nextBoolean()) fortunes.died(HOLDER);
            else { var after = new Fortunes.Standing(20 - random.nextInt(3), 20, 0, 0); fortunes.settle(tick + Fortunes.WINDOW_TICKS, holder -> after); }
        }
        assertTrue(fortunes.worth("on_hurt: other push from") > 0, fortunes.tried().toString());
        var health = fortunes.tried().stream().filter(one -> one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        assertTrue(health.answered() + health.passed() < 400 - 8, "the forgotten ones and the first few, which set the scale, are not in it: " + health);
    }

    /** What the ecosystem does with it: a proven deed is a measured use of the item that did it, and of no other. */
    @Test void doingAProvenDeedIsAMeasuredUseForTheKindOfThingItWasAbout() {
        var pool = new LocalInheritancePool();
        var proven = item();
        pool.proved(trial(proven, "on_hurt: holder push up"), "zombie", 0.7, 24000);
        pool.proved(trial(proven, "on_hurt: holder push up"), "zombie", 0.7, 24000);
        var candidates = pool.selectionCandidates(HERE, HOLDER, 20, 24000, candidate -> true);
        assertEquals(1, candidates.size());
        assertEquals(proven.getArtifactStorageKey(), candidates.getFirst().storageKey());
        pool.trials("on_hurt: holder push up\tHEALTH\t10.0\t20.0\t-5.0\t10.0\n");
        var read = LocalInheritancePool.decode(pool.encode());
        assertEquals(pool.trials(), read.trials(), "the trials are saved with the rest");
        assertEquals(1, read.selectionCandidates(HERE, HOLDER, 20, 24000, candidate -> true).size(), "and so is the use");
        assertThrows(IllegalArgumentException.class, () -> pool.proved(trial(proven, "x"), "zombie", 0, 24000));
        assertEquals("", LocalInheritancePool.decode(new LocalInheritancePool().encode()).trials());
    }

    /** Being taken out of the game is worth nothing by itself, however many blows it spares; what follows is as it always was. */
    @Test void theTimeAHolderIsAwayCountsNeitherForNorAgainst() {
        for (boolean away : new boolean[]{false, true}) {
            var fortunes = new Fortunes();
            var random = new Random(3);
            var view = trial(item(), "on_hurt: other view");
            long tick = 0;
            for (int occasion = 0; occasion < 600; occasion++) {
                boolean held = fortunes.holdsBack(view, "zombie", tick, WHOLE, 4, random);
                // The foe takes four hearts, give or take, in the five seconds after either way. Looking on takes eight more, in which three hearts and a loaf come back.
                double blows = 6 + random.nextInt(5);
                long came = tick + (held ? 0 : 160), over = came + Fortunes.WINDOW_TICKS;
                for (long now = tick + 1; now <= over; now++) {
                    boolean looks = !held && now < came;
                    var stands = looks ? now < tick + 80 ? WHOLE : new Fortunes.Standing(26, 25, 0, 0) : held ? new Fortunes.Standing(now < over - 20 ? 20 : 20 - blows, 20, 0, 0)
                            : new Fortunes.Standing(now < over - 20 ? 26 : 26 - blows, 25, 0, 0);
                    fortunes.settle(now, holder -> stands, holder -> away && looks);
                }
                tick = over + 1;
            }
            assertTrue(fortunes.tried().stream().anyMatch(one -> one.answered() > 400 && one.passed() > 50), fortunes.tried().toString());
            if (away) for (var one : fortunes.tried()) assertEquals(0, one.better(), 3 * Math.sqrt(1.0 / one.answered() + 1.0 / one.passed()), one.toString());
            else assertTrue(fortunes.worth("on_hurt: other view") > 0, "counted as time in the game it is shown to help: " + fortunes.tried());
        }
    }
    /**
     * The test world does several things in one step, so an occasion can bear a later tick than the absence that follows
     * from it. The blow it began with was taken in the game and counts; the five seconds run from the return.
     */
    @Test void theBlowThatAnOccasionBeganWithCountsWhateverTickItBears() {
        var fortunes = new Fortunes();
        var random = new Random(5);
        for (int occasion = 0; occasion < 600; occasion++) {
            long tick = occasion * 400L, back = tick + 120, due = back + Fortunes.WINDOW_TICKS;
            boolean held = fortunes.holdsBack(trial(item(), "on_hurt: other view"), "zombie", tick + 30, WHOLE, 4, random);
            var struck = new Fortunes.Standing(20 - 6 - random.nextInt(5), 20, 0, 0);
            fortunes.settle(tick + 1, holder -> struck, holder -> !held);
            fortunes.settle(back, holder -> struck, holder -> false);
            if (!held) fortunes.settle(due - 1, holder -> struck, holder -> false);
            int before = tries(fortunes, "on_hurt: other view");
            fortunes.settle(due, holder -> struck, holder -> false);
            if (occasion >= Fortunes.ENOUGH && !held) assertEquals(before + 1, tries(fortunes, "on_hurt: other view"), "Not closed five seconds after the return, occasion " + occasion);
        }
        showsNothing(fortunes, "on_hurt: other view");
    }
    /** A blow that fetches a holder back strikes them in the game: told of the return first, the trial counts it. */
    @Test void theBlowThatEndsAnAbsenceCounts() {
        for (boolean told : new boolean[]{false, true}) {
            var fortunes = new Fortunes();
            var random = new Random(7);
            for (int occasion = 0; occasion < 600; occasion++) {
                long tick = occasion * 400L;
                boolean held = fortunes.holdsBack(trial(item(), "on_jump: other view"), "zombie", tick, WHOLE, 4, random);
                var struck = new Fortunes.Standing(20 - 6 - random.nextInt(5), 20, 0, 0);
                if (!held) {
                    fortunes.settle(tick + 1, holder -> WHOLE, holder -> true);
                    if (told) fortunes.back(HOLDER, tick + 40, WHOLE);
                    fortunes.settle(tick + 41, holder -> struck, holder -> false);
                }
                fortunes.settle(tick + 300, holder -> struck, holder -> false);
            }
            if (told) showsNothing(fortunes, "on_jump: other view");
            else assertTrue(fortunes.worth("on_jump: other view") > 0, "taken for part of the absence it seems spared: " + fortunes.tried());
        }
    }
    /** Whoever dies while they look on lost all they had, as anybody who dies. */
    @Test void whoeverDiesWhileAwayLostAllTheyHad() {
        var fortunes = new Fortunes();
        var random = new Random(9);
        for (int occasion = 0; occasion < 600; occasion++) {
            long tick = occasion * 400L;
            boolean held = fortunes.holdsBack(trial(item(), "on_jump: other view"), "zombie", tick, WHOLE, 4, random);
            if (held) { var after = new Fortunes.Standing(18 + random.nextInt(3), 20, 0, 0); fortunes.settle(tick + 100, holder -> after); }
            else { fortunes.settle(tick + 1, holder -> WHOLE, holder -> true); fortunes.died(HOLDER); }
        }
        var health = fortunes.tried().stream().filter(one -> one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        assertTrue(health.better() < -1, health.toString());
    }
    /** Neither better nor worse in health than chance alone would have it. */
    private static void showsNothing(Fortunes fortunes, String deed) {
        var health = fortunes.tried().stream().filter(one -> one.deed().equals(deed) && one.measure() == Fortunes.Measure.HEALTH).findFirst().orElseThrow();
        assertTrue(health.answered() > 300 && health.passed() > 50, health.toString());
        assertEquals(0, health.better(), 3 * Math.sqrt(1.0 / health.answered() + 1.0 / health.passed()), health.toString());
    }
    private static int tries(Fortunes fortunes, String deed) {
        return fortunes.tried().stream().filter(one -> one.deed().equals(deed) && one.measure() == Fortunes.Measure.HEALTH).mapToInt(one -> one.answered() + one.passed()).sum();
    }
    @Test void whoeverIsGoneWhenTheyWereAwayTeachesNothing() {
        for (boolean gone : new boolean[]{true, false}) {
            var fortunes = new Fortunes();
            var random = new Random(1);
            for (int occasion = 0; occasion < 40; occasion++) {
                long tick = occasion * 1_000L;
                fortunes.holdsBack(trial(item(), "on_hurt: other view"), "zombie", tick, WHOLE, 4, random);
                var after = new Fortunes.Standing(10 + random.nextInt(8), 20, 0, 0);
                // The first twenty stay, so that it is known how such an occasion goes.
                boolean leaves = gone && occasion >= 20;
                if (occasion >= 20) { fortunes.settle(tick + 1, holder -> WHOLE, holder -> true); fortunes.settle(tick + 90, holder -> leaves ? null : WHOLE, holder -> false); }
                fortunes.settle(tick + 900, holder -> after);
            }
            assertEquals(gone ? 12 : 32, tries(fortunes, "on_hurt: other view"));
        }
    }

    /** Whoever crouches out of a view that nobody asked for counts it against the ability (owner, 2026-12-31). */
    @Test void whatAHolderEndsOfTheirOwnWillCountsAgainstTheItemAndItsAbility() {
        var pool = new LocalInheritancePool();
        Artifact minded = item(), other = item();
        var view = trial(minded, "on_hurt: other view");
        java.util.function.ToDoubleFunction<Artifact> fitness = item -> pool.candidates(HERE, 20, 24000).stream()
                .filter(one -> one.storageKey().equals(item.getArtifactStorageKey())).mapToDouble(LocalInheritancePool.ParentCandidate::fitness).sum();
        java.util.function.Predicate<Artifact> inUse = item -> pool.inUse(HERE, 20, 24000, one -> one.storageKey().equals(item.getArtifactStorageKey())).size() == 1;
        for (int answer = 0; answer < 3; answer++) {
            pool.advanceTick(24000);
            pool.proved(view, "zombie", 0.7, 24000);
            pool.proved(trial(other, "on_hurt: other view"), "zombie", 0.7, 24000);
        }
        assertEquals(2.1, fitness.applyAsDouble(minded), 1e-9);
        long began = pool.gameTick();
        for (int i = 0; i < 40; i++) pool.advanceTick(24000);
        pool.refused(view, "zombie", began, 24000);
        assertEquals(1.4 * 1.4 / 2.4, fitness.applyAsDouble(minded), 1e-9, "what that answer earned is taken back, and of the rest the share stands that is not refused");
        assertEquals(2.1, fitness.applyAsDouble(other), 1e-9, "nobody else's");
        assertTrue(inUse.test(minded), "it was of more use than it was refused");
        pool.refused(view, "zombie", pool.gameTick(), 24000);
        assertEquals(1.4 * 1.4 / 3.4, fitness.applyAsDouble(minded), 1e-9);
        assertFalse(inUse.test(minded), "refused more than it was of use");
        assertTrue(inUse.test(other));
        // Births go by the shares: of the zombie's uses the one had 1.4 in 3.5 and the other 2.1, and the first is cut to what stands.
        java.util.function.ToDoubleFunction<Artifact> chance = item -> pool.selectionCandidates(HERE, HOLDER, 20, 24000, any -> true).stream()
                .filter(one -> one.storageKey().equals(item.getArtifactStorageKey())).mapToDouble(LocalInheritancePool.ParentCandidate::fitness).sum();
        assertEquals(0.4 * 1.4 / 3.4, chance.applyAsDouble(minded), 1e-9);
        assertEquals(0.6, chance.applyAsDouble(other), 1e-9);
        assertEquals(pool.candidates(HERE, 20, 24000), LocalInheritancePool.decode(pool.encode()).candidates(HERE, 20, 24000), "it outlasts a restart");
        // Nothing but refusals makes nobody a parent, takes nothing below zero and is no sign of what the holder deals with.
        var never = new LocalInheritancePool();
        never.refused(view, "zombie", 0, 24000);
        assertEquals(List.of(), never.candidates(HERE, 20, 24000));
        assertEquals(java.util.Set.of(), never.kindsOf(HOLDER, 24000));
        // A refusal under a low roof does not make that the only kind of place that counts for a birth there.
        var roofs = new LocalInheritancePool();
        java.util.function.IntFunction<WorldPosition> under = roof -> new WorldPosition(HERE.worldId(), 0, 0, new HabitatContext(roof));
        roofs.proved(new Fortunes.Trial(other, view.genome(), view.ability(), view.occasion(), HOLDER, under.apply(7), view.deed()), "zombie", 0.7, 24000);
        roofs.refused(new Fortunes.Trial(minded, view.genome(), view.ability(), view.occasion(), HOLDER, under.apply(4), view.deed()), "zombie", 0, 24000);
        assertEquals(List.of(other.getArtifactStorageKey()), roofs.selectionCandidates(under.apply(4), HOLDER, 20, 24000, any -> true).stream()
                .map(LocalInheritancePool.ParentCandidate::storageKey).toList());
    }
    @Test void whatIsBeingDoneUnaskedIsKnownOnlyWhileItIsDone() {
        var what = new Unasked(trial(item(), "on_hurt: other view"), "zombie", 5);
        var seen = new java.util.ArrayList<Unasked>();
        Unasked.during(what, () -> { seen.add(Unasked.doing()); Unasked.during(null, () -> seen.add(Unasked.doing())); seen.add(Unasked.doing()); });
        assertThrows(IllegalStateException.class, () -> Unasked.during(what, () -> { throw new IllegalStateException(); }));
        assertEquals(java.util.Arrays.asList(what, null, what), seen);
        assertNull(Unasked.doing());
    }

    /** What is tried together: the occasion and what is done to whom in which way, and nothing of how much, when or how often. */
    @Test void aDeedIsNamedApartFromNumbersConditionsAndPace() {
        var leap = Sense.parse("on_hurt tell holder.do-push-up-3");
        assertEquals("on_hurt: holder push up", OpenEndedness.deed(leap, act -> false));
        assertEquals(OpenEndedness.deed(leap, act -> false), OpenEndedness.deed(Sense.parse("on_hurt when holder.health below 8 tell holder.do-push-up-1"), act -> false));
        assertNotEquals(OpenEndedness.deed(leap, act -> false), OpenEndedness.deed(Sense.parse("on_hurt tell holder.do-push-from-3"), act -> false));
        assertNotEquals(OpenEndedness.deed(leap, act -> false), OpenEndedness.deed(Sense.parse("on_jump tell holder.do-push-up-3"), act -> false));
        assertNotEquals(OpenEndedness.deed(leap, act -> false), OpenEndedness.deed(Sense.parse("on_hurt tell target.do-push-up-3"), act -> false));
        assertNull(OpenEndedness.deed(Sense.parse("on_hurt tell holder.light"), act -> false), "it only tells");
        assertNull(OpenEndedness.deed(leap, act -> true), "it only shows");
    }

    private static Fortunes.Trial trial(Artifact item, String deed) {
        var t = new AbilityRegistry().templateById("survival.feather_landing");
        var definition = new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), "", "", "", "", "", "",
                List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        return new Fortunes.Trial(item, GenomeRevision.capture(item), definition, AbilityTrigger.ON_HURT, HOLDER, HERE, deed);
    }
    private static Artifact item() {
        var item = new Artifact(HOLDER, EquipmentArchetype.IRON_BOOTS);
        item.setArtifactStorageKey(ArtifactStorageKeys.create());
        item.setArtifactSeed(7);
        return item;
    }
}
