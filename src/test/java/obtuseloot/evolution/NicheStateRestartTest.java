package obtuseloot.evolution;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/** The niches a server has grown, and how far each one has come, survive a restart. */
class NicheStateRestartTest {
    // Not a world scan: that would make terrain awareness, which is in neither child, the main work of both items.
    private static final String ROUTE = "NAVIGATION_ANCHOR@ON_BLOCK_INSPECT";
    private static final String FRONTIER = "TRAIL_SENSE@ON_WORLD_SCAN";
    private static final int ZERO_WINDOWS_TO_COLLAPSE = 3;

    private final AtomicLong clock = new AtomicLong();

    private int sustainedWindows = 1;

    private NichePopulationTracker tracker() {
        return new NichePopulationTracker(new EcosystemRoleClassifier(), new EcosystemSaturationModel(),
                new NicheBifurcationRegistry(sustainedWindows, ZERO_WINDOWS_TO_COLLAPSE, 0, clock::get));
    }

    private NichePopulationTracker restarted(NichePopulationTracker before) {
        var after = tracker();
        after.restoreState(before.encodeState());
        return after;
    }

    private static Map<String, MechanicUtilitySignal> signals(double route, double frontier, double budget) {
        return Map.of(ROUTE, signal(ROUTE, route, budget), FRONTIER, signal(FRONTIER, frontier, budget));
    }

    private static MechanicUtilitySignal signal(String key, double utility, double budget) {
        return new MechanicUtilitySignal(key, utility, 1.0D, 1.0D, 0.0D, 0.0D, 0.0D, (long) budget, 1L, budget);
    }

    private void split(NichePopulationTracker tracker, int interval) {
        tracker.recordTelemetry(1L, "route-line", signals(4.0D * interval, interval, 10.0D * interval));
        tracker.recordTelemetry(2L, "frontier-line", signals(interval, 4.0D * interval, 10.0D * interval));
        tracker.evaluateBifurcations(clock.addAndGet(5_000L));
    }

    @Test
    void everythingTheNextEvaluationNeedsSurvives() {
        var before = tracker();
        for (int interval = 1; interval <= 4; interval++) {
            split(before, interval);
        }
        assertEquals(2, before.bifurcationRegistry().dynamicNicheCount());
        var after = restarted(before);
        assertEquals(before.encodeState(), after.encodeState());
        assertTrue(before.encodeState().contains("route-line"), "lineage affinities are part of the state");
        assertEquals(before.bifurcationRegistry().dynamicNiches(), after.bifurcationRegistry().dynamicNiches());
        assertEquals(1, after.analyticsSnapshot().get("bifurcationCount"));
        for (String child : before.bifurcationRegistry().dynamicNiches()) {
            assertEquals(before.bifurcationRegistry().variantFor(child), after.bifurcationRegistry().variantFor(child));
        }
    }

    @Test
    void anItemReturnsToTheSameChildNiche() {
        sustainedWindows = 3;
        var before = tracker();
        split(before, 1);
        split(before, 2);
        String child = before.effectiveNicheName(1L);
        assertTrue(before.bifurcationRegistry().isDynamicNiche(child));

        var after = restarted(before);
        after.restore(1L, "route-line", signals(8.0D, 2.0D, 20.0D));
        after.restore(2L, "frontier-line", signals(2.0D, 8.0D, 20.0D));
        split(after, 3);
        assertEquals(child, after.effectiveNicheName(1L));
        split(after, 4);
        assertEquals(child, after.effectiveNicheName(1L));
        assertEquals(1, after.bifurcationRegistry().bifurcationCount(), "no second split for niches that already exist");
    }

    @Test
    void emptyWindowsBeforeTheRestartStillCountTowardsDyingOut() {
        var before = tracker();
        split(before, 1);
        before.markOutOfPlay(1L);
        before.markOutOfPlay(2L);
        before.evaluateBifurcations(clock.addAndGet(5_000L)); // closes the interval the items were still used in
        for (int empty = 1; empty < ZERO_WINDOWS_TO_COLLAPSE; empty++) {
            before.evaluateBifurcations(clock.addAndGet(5_000L));
        }
        int alive = before.bifurcationRegistry().dynamicNicheCount();
        var after = restarted(before);
        assertEquals(alive, after.bifurcationRegistry().dynamicNicheCount());
        while (before.bifurcationRegistry().dynamicNicheCount() > 0) {
            before.evaluateBifurcations(clock.addAndGet(5_000L));
            after.evaluateBifurcations(clock.get());
            assertEquals(before.bifurcationRegistry().dynamicNiches(), after.bifurcationRegistry().dynamicNiches());
        }
        split(after, 1);
        assertTrue(after.bifurcationRegistry().dynamicNiches().stream().allMatch(child -> child.endsWith("2")),
                "numbering goes on where it stopped, so a new niche never takes the name of an extinct one");
    }

    @Test
    void nichesAgeInGameTimeOnly() {
        var tracker = tracker();
        clock.set(5_000L);
        tracker.recordTelemetry(1L, "route-line", signals(4.0D, 1.0D, 10.0D));
        String state = tracker.encodeState();
        for (int use = 2; use < 50; use++) {
            tracker.recordTelemetry(1L, "route-line", signals(4.0D * use, use, 10.0D * use));
        }
        assertEquals(state, tracker.encodeState(), "no window closes while the game clock stands still");
        clock.addAndGet(5_000L);
        tracker.recordTelemetry(1L, "route-line", signals(400.0D, 100.0D, 1_000.0D));
        assertNotEquals(state, tracker.encodeState());
    }

    @Test
    void theFirstUseAfterARestartOpensAFullInterval() {
        var before = tracker();
        clock.set(900_000_000L);
        split(before, 1);
        for (long gameTime : new long[]{950_000_000L, 0L}) { // later on, or with the saved game time lost
            clock.set(gameTime);
            var after = restarted(before);
            String state = after.encodeState();
            after.recordTelemetry(1L, "route-line", signals(4.0D, 1.0D, 10.0D));
            assertEquals(state, after.encodeState(), "nothing has been measured yet, so no window closes");
            clock.addAndGet(5_000L);
            after.recordTelemetry(1L, "route-line", signals(8.0D, 2.0D, 20.0D));
            assertNotEquals(state, after.encodeState());
        }
    }

    @Test
    void damagedStateIsRefusedInsteadOfStartingOver() {
        var before = tracker();
        split(before, 1);
        String state = before.encodeState();
        tracker().restoreState(null);
        for (String damaged : List.of("", "version: 1\n", "{", state.replace("version: 1", "version: 9"),
                state.replace("sequence: 1", "sequence: 0"), state.replaceFirst("established: (true|false)", "established: maybe"),
                state.replaceFirst("birth-window: \\d+", "birth-window: -4"), state.replaceFirst("score: \\S+", "score: .nan"))) {
            assertNotEquals(state, damaged);
            assertThrows(IllegalStateException.class, () -> tracker().restoreState(damaged), damaged);
        }
    }
}
