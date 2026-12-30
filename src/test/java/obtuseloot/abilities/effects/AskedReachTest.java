package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityRegistry;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.ecology.ModeledWorldMirror;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * An act that is done only when its holder asked for it with a click (a bench), as the plugin and the test world both
 * decide it. Two reviews of round 17 found the rule right in one place and missing or dead in another, so the rule is
 * one function now and this pins it.
 */
class AskedReachTest {
    private static final Set<Sense.Reach> ASKED = Set.of(Sense.Reach.ASKED), HOLDER = Set.of(Sense.Reach.HOLDER);

    @Test void anActThatMustBeAskedForIsDoneOnAClickTheGameHadNoUseFor() {
        assertEquals(Sense.Reach.ASKED, ServerSurroundings.own(ASKED, AbilityTrigger.ON_BLOCK_INSPECT, false));
        assertEquals(Sense.Reach.ASKED, ServerSurroundings.own(ASKED, AbilityTrigger.ON_ENTITY_INSPECT, false));
        // What comes back otherwise is a reach the act does not have, so it is refused.
        assertEquals(Sense.Reach.HOLDER, ServerSurroundings.own(ASKED, AbilityTrigger.ON_BLOCK_INSPECT, true), "the click opened a door or placed a torch");
        assertEquals(Sense.Reach.HOLDER, ServerSurroundings.own(ASKED, AbilityTrigger.ON_ENTITY_INSPECT, true), "or fed the creature");
        for (var unasked : new AbilityTrigger[] {AbilityTrigger.ON_SNEAK, AbilityTrigger.ON_JUMP, AbilityTrigger.ON_HURT, AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_WORLD_SCAN})
            assertEquals(Sense.Reach.HOLDER, ServerSurroundings.own(ASKED, unasked, false), "never by itself: " + unasked);
    }

    @Test void whatMayBeDoneToTheHolderOnAnyOccasionIsNotChangedByAnyOfIt() {
        for (var on : AbilityTrigger.values()) for (boolean taken : new boolean[] {false, true})
            assertEquals(Sense.Reach.HOLDER, ServerSurroundings.own(HOLDER, on, taken));
        assertEquals(Sense.Reach.HOLDER, ServerSurroundings.own(Set.of(Sense.Reach.HOLDER, Sense.Reach.ASKED), AbilityTrigger.ON_BLOCK_INSPECT, false), "the wider reach has its way");
    }

    /**
     * Of what one body has one of at a time, both worlds answer the same. The test world names an act by its verb and
     * what it makes; the first mirror looked the whole name up and so never found a verb.
     */
    @Test void bothWorldsSayTheSameOfWhatIsDoneOnce() {
        var verbs = new AbilityRegistry().implementedOnly().verbs();
        for (var verb : verbs.all()) {
            String here = ServerSurroundings.single(verbs, verb.name()), there = ModeledWorldMirror.single(verbs, verb.name() + ":Anything It Makes");
            assertEquals(here, there, verb.name());
            assertEquals(verb.once() ? verb.name() : null, here, verb.name());
        }
        // Every act that refuses while one of its own runs, or that a second of could find nothing left to do for, is
        // one of these. A review (2026-12-28) found weight, slide, reach, vantage and gauge missing: an ability that
        // named one of them twice paid for both and had the second alone.
        assertEquals(Set.of("bench", "hush", "stride", "weight", "slide", "reach", "vantage", "gauge", "douse", "soak", "dye", "camp", "peal", "rest", "perch", "keep", "stash", "trail", "court", "skiff", "pose", "ghost", "model", "ruins"),
                verbs.all().stream().filter(obtuseloot.abilities.verbs.Verb::once).map(obtuseloot.abilities.verbs.Verb::name).collect(java.util.stream.Collectors.toSet()));
        assertEquals("bench", ModeledWorldMirror.single(verbs, "bench:Field Loom"));
        assertEquals(ModeledWorldMirror.single(verbs, "bench:Field Loom"), ModeledWorldMirror.single(verbs, "bench:Field Stonecutter"), "two benches of different kinds are one screen");
        assertNull(ModeledWorldMirror.single(verbs, "push:Lunge"));
        assertNull(ModeledWorldMirror.single(verbs, "kindle"), "what a base ability lends is not a verb");
        assertNull(ServerSurroundings.single(verbs, "kindle"));
    }
}
