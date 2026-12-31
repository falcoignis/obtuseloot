package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityExecutionResult;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.AbilityProfile;
import obtuseloot.abilities.AbilityRuntimeContext;
import obtuseloot.abilities.AbilitySource;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.ItemAbilityManager;
import obtuseloot.abilities.effects.DeedsTest.Fixture;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Surroundings;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.abilities.verbs.Verb;
import obtuseloot.artifacts.Artifact;
import obtuseloot.ecology.WorldPosition;
import obtuseloot.evolution.ArtifactUsageTracker;
import obtuseloot.protection.Ask;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Cow;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Wolf;
import org.bukkit.event.Event;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.TreeMap;

import static obtuseloot.abilities.AbilityExecutionStatus.SUCCESS;
import static obtuseloot.abilities.AbilityExecutionStatus.SUPPRESSED;
import static org.junit.jupiter.api.Assertions.*;

/**
 * What an ability does to something that may be somebody's when whoever guards it says no: nothing, at no cost. The
 * guards here are a stand-in that writes down each question by its kind; what the real ones ask is checked where they
 * are built.
 */
class GuardedActsTest {
    /** Not allowed is not the same as nothing to do: it is no attempt, and it starts no recovery. */
    static void refused(Fixture f, Artifact item, AbilityExecutionResult result) {
        assertEquals(SUPPRESSED, result.status());
        assertEquals(Ask.REASON, result.suppressionReason());
        assertFalse(result.meaningfulOutcome());
        assertEquals(List.of(), f.did, "nothing was done");
        assertEquals(List.of(), f.told, "and nothing said by the ability itself");
        assertEquals(0, item.abilitiesReadyAt(), "no recovery was started");
    }

    // ------------------------------------------------------------------ what a base ability does

    @Test void shepherdsCallAsksForEachAnimalItWouldCallAndLeavesTheOneItMayNot() throws Exception {
        try (var f = new Fixture()) {
            var free = f.walker("free cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 9, 64, 0));
            var kept = f.walker("kept cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 0, 64, 9));
            var beside = f.walker("cow beside you", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 1, 64, 0));
            f.guards = (kind, about) -> about != kept;
            var item = f.item(.5);
            var result = f.run("social.shepherds_call", item, 100, f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities", List.of(free, kept, beside))));
            assertEquals(SUCCESS, result.status());
            f.sees("free cow comes(Holder");
            assertEquals(0, f.count("kept cow comes"));
            assertEquals(List.of("tend", "tend", "tend"), f.asked, "the clicked animal was asked for by the click; one that is here already is held where it stands, so it is asked about too");
            assertTrue(item.abilitiesReadyAt() > 100);
        }
    }

    @Test void shepherdsCallDoesNothingAndCostsNothingWhenNoneMayBeCalled() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var item = f.item(.5);
            refused(f, item, f.run("social.shepherds_call", item, 100, f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                    List.of(f.walker("other cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 9, 64, 0)))))));
            assertEquals(List.of("tend"), f.asked);
            // The same click where it is allowed works at once: the refusal left nothing behind.
            f.allow = true;
            assertEquals(SUCCESS, f.run("social.shepherds_call", item, 101, f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                    List.of(f.walker("other cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 9, 64, 0)))))).status());
        }
    }

    @Test void twinDoorsLeaveTheOtherWingAsItStandsWhenItMayNotBeUsed() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var item = f.item(.5);
            refused(f, item, f.run("engineering.twin_doors", item, 100, f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false))));
            assertFalse(f.otherOpen);
            assertEquals(List.of("use"), f.asked, "the other wing is used, not changed: a door is anybody's to open where a chest is not");
            f.allow = true;
            assertEquals(SUCCESS, f.run("engineering.twin_doors", item, 101, f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false))).status());
            assertTrue(f.otherOpen);
        }
    }

    @Test void soothingHandLeavesAnAnimalItMayNotTend() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var item = f.item(.5);
            refused(f, item, f.run("social.soothing_hand", item, 100, f.click(f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", true, "getTarget", f.holder))));
            assertEquals(List.of("tend"), f.asked);
        }
    }

    /** Where there is nothing to do, nobody is troubled with a question. */
    @Test void nobodyIsAskedWhenThereIsNothingToDo() throws Exception {
        try (var f = new Fixture()) {
            f.run("engineering.twin_doors", f.item(.5), 100, f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, true)));
            f.run("social.soothing_hand", f.item(.5), 100, f.click(f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", false)));
            f.run("social.shepherds_call", f.item(.5), 100, f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                    List.of(f.walker("cow beside you", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 1, 64, 0))))));
            assertEquals(List.of(), f.asked);
        }
    }

    /** What the item learns from is what it tried. A refusal is neither a success nor a failure of the ability. */
    @Test void aRefusalIsNoAttemptForTheItemToLearnFrom() throws Exception {
        try (var f = new Fixture()) {
            var tracker = new ArtifactUsageTracker();
            var doors = f.definition("engineering.twin_doors");
            var manager = new ItemAbilityManager((item, reputation) -> new AbilityProfile("test", List.of(doors)), f.registry, tracker);
            var item = f.item(.5);
            f.allow = false;
            var click = manager.resolveDispatch(context(f, doors.trigger(), item, 100, f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false))));
            assertEquals(Ask.REASON, click.executions().getFirst().suppressionReason());
            assertTrue(tracker.profileFor(item).utilitySignalsByMechanic().isEmpty(), "nothing was tried");
            f.allow = true;
            Thread.sleep(80); // the budget's own spacing between two clicks
            click = manager.resolveDispatch(context(f, doors.trigger(), item, 101, f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false))));
            assertEquals(SUCCESS, click.executions().getFirst().status());
            assertEquals(1, tracker.profileFor(item).utilitySignalsByMechanic().values().iterator().next().attempts());
        }
    }

    // ------------------------------------------------------------------ what an evolved ability does

    static AbilityEventContext context(Fixture f, AbilityTrigger trigger, Artifact item, long tick, Event about) {
        f.event = about;
        return new AbilityEventContext(trigger, item, item.getItemReputation(), 1, "deeds", AbilityRuntimeContext.intentional(AbilitySource.OTHER),
                about, true, new WorldPosition(Fixture.WORLD, 0, 0)).withGameTick(tick);
    }
    static AbilityDefinition evolved(Fixture f, String program) {
        var stored = obtuseloot.abilities.AbilityChoiceFixture.sense(f.registry, Sense.parse(program));
        return stored.ability(stored.entries().getFirst().id(), f.registry);
    }
    /**
     * An evolved ability as the plugin runs it, shown a world of one thing: what the occasion is about. The server's own
     * view needs the game's registries; what it would hand to an act is handed over here in the same form, and the acts
     * are the real ones. No stage is running, so an act that is allowed can be weighed but not carried out.
     */
    static SenseEffect sense(Fixture f, Object subject, Sense.Reach reach, double x, double z) {
        var holder = new Thing(Thing.HOLDER, Thing.HOLDER, new TreeMap<>(), 0, 64, 0);
        var target = new Thing("the thing at hand", "thing", new TreeMap<>(), x, 64, z);
        return new SenseEffect(f.registry::lender, f.registry.verbs(), f.registry.acts(), (player, context, mark, taken) -> new Surroundings() {
            @Override public Thing holder() { return holder; }
            @Override public Thing target() { return target; }
            @Override public Thing mark() { return null; }
            @Override public Thing at(double x, double y, double z) { return null; }
            @Override public Thing nearest(Thing from, Sense.Nearest wanted) { return null; }
            @Override public Sense.Act act(String name, List<String> args, Thing at) {
                boolean self = at.id().equals(Thing.HOLDER);
                var verb = f.registry.verbs().get(name);
                if (verb != null) return verb.act(null, new Verb.Doing(player, context.trigger(), at, self ? player : subject, self ? Sense.Reach.HOLDER : reach), verb.skill().settled(args));
                var lender = f.registry.lender(name);
                return lender == null ? null : lender.effect().lend(lender.own(), context, player, at, self ? player : subject);
            }
        });
    }

    @Test void aTossByClickDoesNothingAndCostsNothingWhenTheCreatureMayNotBeHarmed() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false);
            var toss = evolved(f, "on_entity_inspect holds 2 by clock tell target.do-toss-up-3");
            var item = f.item(.5);
            var charges = item.abilityCharge(toss.id());
            refused(f, item, sense(f, cow, Sense.Reach.MET, 3, 0).execute(toss, context(f, AbilityTrigger.ON_ENTITY_INSPECT, item, 100, f.click(cow)), 1));
            assertEquals(List.of("harm"), f.asked, "moving a creature against its will is asked as a blow would be");
            assertEquals(2, item.abilityCharge(toss.id()).left(toss.sense().pace()), "no charge was spent");
            assertEquals(charges.used(), item.abilityCharge(toss.id()).used());
        }
    }

    /** The blow itself went through the game and through whoever guards the two. Nobody is asked a second time. */
    @Test void whatFollowsABlowAsksNobodyAndWhatFollowsAClickDoes() throws Exception {
        try (var f = new Fixture()) {
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false);
            var at = new Thing("cow", "cow", new TreeMap<>(), 3, 64, 0);
            var toss = f.registry.verbs().get("toss");
            var far = toss.skill().settled(List.of("up", "3"));
            for (var blow : List.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT, AbilityTrigger.ON_BLOCKED, AbilityTrigger.ON_PROJECTILE_HIT))
                assertNotNull(toss.act(null, new Verb.Doing(f.holder, blow, at, cow, Sense.Reach.MET), far), blow.name());
            assertEquals(List.of(), f.asked);
            assertNotNull(toss.act(null, new Verb.Doing(f.holder, AbilityTrigger.ON_ENTITY_INSPECT, at, cow, Sense.Reach.MET), far));
            assertEquals(List.of("harm"), f.asked);
            // A shot of the holder's own is theirs to do with as they like, whatever set the ability off.
            assertNotNull(toss.act(null, new Verb.Doing(f.holder, AbilityTrigger.ON_ENTITY_INSPECT, at, cow, Sense.Reach.OWN), far));
            assertEquals(List.of("harm"), f.asked);
            f.allow = false;
            Ask.begin();
            assertNull(toss.act(null, new Verb.Doing(f.holder, AbilityTrigger.ON_ENTITY_INSPECT, at, cow, Sense.Reach.MET), far));
            assertTrue(Ask.refused());
            assertEquals(List.of(), f.did);
        }
    }

    /**
     * What counts at once is what the holder asked for (2026-12-31). A click that fed a cow asked for that: what the
     * ability does to its holder on it came about by itself, as after a jump, and what it does to the cow was meant for
     * the cow all the same.
     */
    @Test void whatHappensToTheHolderOnAClickTheGameTookWasNotAskedFor() throws Exception {
        try (var f = new Fixture()) {
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false, "getHeight", 1.4);
            var self = evolved(f, "on_entity_inspect tell holder.do-push-up-3");
            var other = evolved(f, "on_entity_inspect tell target.do-toss-up-3");
            var over = evolved(f, "on_entity_inspect tell target.do-push-over-3");
            for (boolean taken : new boolean[] {false, true}) for (var ability : List.of(self, other, over)) {
                var item = f.item(.5);
                f.event = f.click(cow);
                var context = new AbilityEventContext(AbilityTrigger.ON_ENTITY_INSPECT, item, item.getItemReputation(), 1, "deeds", AbilityRuntimeContext.intentional(AbilitySource.OTHER).taken(taken),
                        f.event, true, new WorldPosition(Fixture.WORLD, 0, 0)).withGameTick(100);
                var report = sense(f, cow, ability == over ? Sense.Reach.TOWARD : Sense.Reach.MET, 3, 0).prepare(ability, context, f.holder, 1);
                assertNotNull(report.deed(), "it is done either way");
                assertEquals(List.of(0), report.by().did(), "and it is known which part did it");
                assertEquals(List.of(0), MeasuredUtilityEffect.trial(ability, context, f.holder, report).parts(), "also when it is tried");
                assertEquals(taken && ability != other ? AbilityOutcomeType.INFORMATION : AbilityOutcomeType.WORLD_INTERACTION, report.type(), ability.sense() + (taken ? " on a click the game took" : " on a free click"));
            }
        }
    }

    /** Remembering a place takes a way of its own through the effect, and there too it is known which part did what (2026-12-31). */
    @Test void anAbilityThatRemembersKnowsItsPartsToo() throws Exception {
        try (var f = new Fixture()) {
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false, "getHeight", 1.4);
            var both = evolved(f, "on_entity_inspect tell holder.remember + target.do-toss-up-3");
            f.event = f.click(cow);
            var report = sense(f, cow, Sense.Reach.MET, 3, 0).prepare(both, context(f, AbilityTrigger.ON_ENTITY_INSPECT, f.item(.5), 100, f.event), f.holder, 1);
            assertEquals(List.of(1), report.by().did());
            assertEquals(List.of(1), report.by().to(report.subjects().getFirst()).did());
        }
    }

    /** What is tried, and paid for when it is shown to help, is what is done this time and not all the ability could do (2026-12-31). */
    @Test void whatFindsNothingToDoIsNotTried() throws Exception {
        try (var f = new Fixture()) {
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false, "getHeight", 1.4);
            for (String more : List.of("", "holder.remember + ")) {
                var both = evolved(f, "on_strike tell " + more + "holder/near:pig[]:8.do-push-up-3 + target.do-toss-up-3");
                var report = sense(f, cow, Sense.Reach.MET, 3, 0).prepare(both, context(f, AbilityTrigger.ON_STRIKE, f.item(.5), 100, null), f.holder, 1);
                assertEquals("on_strike: other toss up", report.deed(), "there is no pig to push");
            }
        }
    }

    @Test void putAsksForThePlaceAndCostsNothingWhenTheHolderMayNotArriveThere() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var stone = f.block("stone", Material.STONE, 5, 0);
            var put = evolved(f, "on_block_inspect holds 2 by clock tell target.do-put-8");
            var item = f.item(.5);
            refused(f, item, sense(f, stone, Sense.Reach.TOWARD, 5.5, 0.5).execute(put, context(f, AbilityTrigger.ON_BLOCK_INSPECT, item, 100, f.rightClick(stone)), 1));
            assertEquals(List.of("enter"), f.asked);
            assertEquals(2, item.abilityCharge(put.id()).left(put.sense().pace()), "no charge was spent");
            // Where the holder may arrive, the act is there to be done; the teleport itself is the stage's.
            f.allow = true;
            var verb = f.registry.verbs().get("put");
            assertNotNull(verb.act(null, new Verb.Doing(f.holder, AbilityTrigger.ON_BLOCK_INSPECT, new Thing("stone", "stone", new TreeMap<>(), 5.5, 64, 0.5), stone, Sense.Reach.TOWARD),
                    verb.skill().settled(List.of("8"))));
            assertEquals(List.of("enter", "enter"), f.asked);
        }
    }

    /** The other is carried off against its will, and the holder arrives where it stood: two questions, and either may say no. */
    @Test void aSwapAsksForTheOtherAndForThePlace() throws Exception {
        try (var f = new Fixture()) {
            var cow = f.creature("cow", Cow.class, EntityType.COW, 3, 0, "isInsideVehicle", false);
            var at = new Thing("cow", "cow", new TreeMap<>(), 3, 64, 0);
            var swap = f.registry.verbs().get("swap");
            var click = new Verb.Doing(f.holder, AbilityTrigger.ON_ENTITY_INSPECT, at, cow, Sense.Reach.MET);
            assertNotNull(swap.act(null, click, List.of()));
            assertEquals(List.of("harm", "enter"), f.asked);
            f.asked.clear();
            f.guards = (kind, about) -> !kind.equals("enter");
            assertNull(swap.act(null, click, List.of()), "the place is refused");
            assertEquals(List.of("harm", "enter"), f.asked);
            f.asked.clear();
            f.guards = (kind, about) -> !kind.equals("harm");
            assertNull(swap.act(null, click, List.of()), "the creature is refused");
            assertEquals(List.of("harm"), f.asked);
            // After a blow the creature is not asked for again, but the place still is: the blow was no leave to go there.
            f.asked.clear();
            f.guards = (kind, about) -> true;
            assertNotNull(swap.act(null, new Verb.Doing(f.holder, AbilityTrigger.ON_STRIKE, at, cow, Sense.Reach.MET), List.of()));
            assertEquals(List.of("enter"), f.asked);
        }
    }

    /** What a base ability lends is asked for as the base ability asks, and a refusal costs the evolved ability nothing either. */
    @Test void anEvolvedAbilityWhoseLentActIsRefusedCostsNothing() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            var wolf = f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", true, "getTarget", f.holder);
            var calm = evolved(f, "on_entity_inspect holds 2 by clock tell target.do-soothing_hand");
            var item = f.item(.5);
            refused(f, item, sense(f, wolf, Sense.Reach.MET, 2, 0).execute(calm, context(f, AbilityTrigger.ON_ENTITY_INSPECT, item, 100, f.click(wolf)), 1));
            assertEquals(List.of("tend"), f.asked);
            assertEquals(2, item.abilityCharge(calm.id()).left(calm.sense().pace()));
        }
    }

    /** One part refused, another done: the ability was used, and only what was allowed happened. */
    @Test void anEvolvedAbilityDoesThePartItMayAndLeavesTheRestOut() throws Exception {
        try (var f = new Fixture()) {
            f.guards = (kind, about) -> !kind.equals("harm");
            var wolf = f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", true, "getTarget", f.holder, "isInsideVehicle", false);
            var both = evolved(f, "on_entity_inspect tell target.do-toss-up-3 + target.do-soothing_hand");
            var item = f.item(.5);
            var click = new PlayerInteractEntityEvent(f.holder, wolf, org.bukkit.inventory.EquipmentSlot.HAND);
            var result = sense(f, wolf, Sense.Reach.MET, 2, 0).execute(both, context(f, AbilityTrigger.ON_ENTITY_INSPECT, item, 100, click), 1);
            assertEquals(SUCCESS, result.status());
            assertEquals(List.of("harm", "tend"), f.asked);
            assertEquals(List.of(1), result.parts().did(), "the use is noted with the part that did it");
            f.sees("wolf.setAngry(false)", "wolf.setTarget(null)");
            assertEquals(0, f.count("wolf.setVelocity"));
            assertTrue(item.abilitiesReadyAt() > 100, "it was used, and rests as after any use");
        }
    }
}
