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
import java.util.Map;
import java.util.Random;
import java.util.Set;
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
        var by = trial(proven, "on_hurt: holder push up");
        pool.proved(new Fortunes.Trial(by.item(), by.genome(), by.ability(), by.occasion(), by.holder(), by.where(), by.deed(), List.of(2, 0)), "zombie", 0.7, 24000);
        assertEquals(new obtuseloot.abilities.Proven(Map.of(by.ability().id(), Set.of(0, 2))), pool.proven(proven.getArtifactStorageKey(), by.genome(), 24000), "by the parts that did it");
        assertThrows(IllegalArgumentException.class, () -> pool.proved(trial(proven, "x"), "zombie", 0, 24000));
        assertEquals("", LocalInheritancePool.decode(new LocalInheritancePool().encode()).trials());
    }

    /** What is tried together: the occasion and what is done to whom in which way, and nothing of how much, when or how often. */
    @Test void aDeedIsNamedApartFromNumbersConditionsAndPace() {
        var leap = Sense.parse("on_hurt tell holder.do-push-up-3");
        assertEquals("on_hurt: holder push up", leap.deed(act -> false));
        assertEquals(leap.deed(act -> false), Sense.parse("on_hurt when holder.health below 8 tell holder.do-push-up-1").deed(act -> false));
        assertNotEquals(leap.deed(act -> false), Sense.parse("on_hurt tell holder.do-push-from-3").deed(act -> false));
        assertNotEquals(leap.deed(act -> false), Sense.parse("on_jump tell holder.do-push-up-3").deed(act -> false));
        assertNotEquals(leap.deed(act -> false), Sense.parse("on_hurt tell target.do-push-up-3").deed(act -> false));
        assertNull(Sense.parse("on_hurt tell holder.light").deed(act -> false), "it only tells");
        assertNull(leap.deed(act -> true), "it only shows");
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
