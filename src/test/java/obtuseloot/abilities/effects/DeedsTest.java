package obtuseloot.abilities.effects;

import com.destroystokyo.paper.entity.Pathfinder;
import com.google.common.base.Functions;
import obtuseloot.abilities.*;
import obtuseloot.abilities.genome.ArtifactGenome;
import obtuseloot.abilities.genome.GenomeTrait;
import obtuseloot.artifacts.Artifact;
import obtuseloot.artifacts.ArtifactStorageKeys;
import obtuseloot.artifacts.EquipmentArchetype;
import obtuseloot.config.RuntimeSettings;
import obtuseloot.ecology.WorldPosition;
import obtuseloot.events.LootInsertionListener;
import obtuseloot.events.ReactionAbilityListener;
import org.bukkit.*;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Furnace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Candle;
import org.bukkit.block.data.type.Door;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.*;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent.DamageModifier;
import org.bukkit.event.entity.EntityTargetEvent.TargetReason;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static obtuseloot.abilities.AbilityExecutionStatus.SUCCESS;
import static obtuseloot.abilities.AbilityExecutionStatus.SUPPRESSED;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The abilities that act on the world. What each should do is taken from its hint and its comment, not from its code.
 * The holder stands at 0,64,0 and looks along +z; whatever is named "bystander ..." must be left alone.
 * Clean Blood's own case needs the game's registry of effects and is checked nowhere but in the code review.
 */
class DeedsTest {
    /** Sets the world up and returns what happens in it. */
    interface Scene { Event of(Fixture f) throws Exception; }
    interface Check { void on(Fixture f); }
    /** What a stand-in answers when asked: from the arguments, or as things stand when it is asked. */
    interface Answer { Object to(Object[] args); }
    interface Now { Object value(); }
    static Now now(Now value) { return value; }
    static Answer when(Answer answer) { return answer; }
    static Arguments use(String id, Scene scene, Check then) { return Arguments.of(id, scene, then); }
    static Arguments idle(String id, String why, Scene scene) { return Arguments.of(id, why, scene); }

    /** These answer something that goes on all the time, so their hints leave no room for a rest. */
    static final Set<String> ALWAYS = Set.of("survival.hardy_skin", "gathering.reapers_reach", "gathering.magnet_hands", "engineering.twin_doors",
            "survival.light_step", "stealth.averted_gaze", "survival.unhaunted", "social.hive_friend", "engineering.smelters_touch");
    /** These ask the game's registry something on their way, and no test without a server can follow them there. */
    static final Map<String, String> REGISTRY = Map.of("survival.clean_blood", "its event carries a PotionEffectType");

    static Stream<Arguments> uses() {
        return Stream.of(
                use("survival.feather_landing", f -> f.hurt(DamageCause.FALL, 10), f -> assertEquals(4, f.harm())),
                use("mobility.soft_wings", f -> f.hurt(DamageCause.FLY_INTO_WALL, 10), f -> assertEquals(2, f.harm())),
                use("survival.hardy_skin", f -> f.hurt(DamageCause.FREEZE, 1), f -> { assertEquals(0, f.harm()); f.sees("Holder.setFreezeTicks(0)"); }),
                use("survival.deep_breath", f -> f.hurt(DamageCause.DROWNING, 2), f -> { assertEquals(0, f.harm()); f.sees("Holder.setRemainingAir(100)"); }),
                use("survival.quench", f -> f.hurt(DamageCause.FIRE_TICK, 1), f -> { assertEquals(0, f.harm()); f.sees("Holder.setFireTicks(0)"); }),
                use("survival.second_wind", f -> { f.health = 10; return f.hurt(DamageCause.ENTITY_ATTACK, 5); }, f -> f.sees("Holder gets speed")),
                use("stealth.smoke_veil", f -> {
                    f.health = 10;
                    f.around(f.creature("hunter", Zombie.class, EntityType.ZOMBIE, 3, 0, "getTarget", f.holder), f.creature("bystander cow", Cow.class, EntityType.COW, 2, 0),
                            f.creature("bystander after a friend", Zombie.class, EntityType.ZOMBIE, 4, 0, "getTarget", f.player("Friend", 6, 0)));
                    return f.hurt(DamageCause.ENTITY_ATTACK, 5);
                }, f -> f.sees("hunter.setTarget(null)")),
                use("combat.shield_shove", f -> { f.blocking = true; return f.blocked(f.creature("attacker", Zombie.class, EntityType.ZOMBIE, 3, 0)); },
                        f -> assertTrue(f.vector("attacker.setVelocity").getX() > 0 && f.vector("attacker.setVelocity").getZ() == 0, "away from the holder")),
                use("combat.returned_fire", f -> { f.blocking = true; return f.blocked(f.creature("shot", Arrow.class, EntityType.ARROW, 3, 0, "getVelocity", new Vector(-2, 0.1, 0))); },
                        f -> {
                            assertTrue(f.vector("shot.setVelocity").getX() > 0 && f.vector("shot.setVelocity").getY() < 0, "back the way it came");
                            assertTrue(f.vector("shot.setVelocity").length() <= 1.5 * new Vector(-2, 0.1, 0).length() + 1e-9, "and not much faster");
                            f.sees("shown electric_spark ring item.shield.block");
                            assertEquals(List.of(), f.asked, "whoever shot struck first");
                        }),
                use("combat.marking_strike", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0)), f -> f.sees("target gets glowing")),
                use("combat.staggering_blow", f -> f.strike(f.creature("target", Cow.class, EntityType.COW, 2, 0)), f -> f.sees("target gets slowness")),
                use("combat.grapple_strike", f -> { f.sneaking = true; return f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 4, 0)); },
                        f -> assertTrue(f.vector("target.setVelocity").getX() < 0 && f.vector("target.setVelocity").getZ() == 0, "toward the holder")),
                use("support.guardian_strike", f -> {
                    var hunting = new ArrayList<Entity>();
                    var friend = f.player("Friend", 4, 0, "getNearbyEntities", hunting);
                    hunting.addAll(List.of(f.creature("second hunter", Zombie.class, EntityType.ZOMBIE, 5, 0, "getTarget", friend), f.creature("bystander cow", Cow.class, EntityType.COW, 6, 0),
                            f.creature("bystander after somebody else", Zombie.class, EntityType.ZOMBIE, 6, 2, "getTarget", f.player("Stranger", 9, 0))));
                    return f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "getTarget", friend));
                }, f -> f.sees("target.setTarget(Holder)", "second hunter.setTarget(Holder)")),
                use("gathering.reapers_reach", f -> { f.lying.add(f.dropped("flesh", Material.ROTTEN_FLESH, 2)); return f.death(10, new Stack(Material.ROTTEN_FLESH, 2)); }, f -> {
                    assertEquals(1, ((EntityDeathEvent) f.event).getDrops().size(), "the drops are left as they were made");
                    f.sees("flesh.teleport(@0,64,0)", "flesh.setPickupDelay(0)");
                }),
                use("precision.arrow_recall", f -> f.shot(f.arrow(Arrow.class, 5, AbstractArrow.PickupStatus.ALLOWED)), f -> {
                    f.sees("arrow.remove()", "world.dropItem(1 ARROW, @0,64,0)", "drop.setPickupDelay(0)");
                    assertEquals(1, f.count("world.dropItem"));
                }),
                use("gathering.magnet_hands", f -> f.broke(Material.STONE, Material.STONE, f.dropped("stone", Material.COBBLESTONE, 1)),
                        f -> f.sees("stone.teleport(@0,64,0)", "stone.setPickupDelay(0)")),
                use("engineering.smelters_touch", f -> f.broke(Material.IRON_ORE, Material.STONE, f.dropped("ore", Material.RAW_IRON, 3)), f -> f.sees("ore.setItemStack(3 IRON_INGOT)")),
                use("survival.nursery", f -> f.bred(f.creature("calf", Cow.class, EntityType.COW, 2, 0, "isAdult", false, "getAge", -24000)),
                        f -> assertTrue(f.number("calf.setAge") > -24000 && f.number("calf.setAge") <= 0)),
                use("social.shepherds_call", f -> f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                        List.of(f.walker("other cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 9, 64, 0)), f.creature("bystander sheep", Sheep.class, EntityType.SHEEP, 3, 0)))), f -> f.sees("other cow comes(Holder")),
                use("social.soothing_hand", f -> f.click(f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", true, "getTarget", f.holder)),
                        f -> f.sees("wolf.setAngry(false)", "wolf.setTarget(null)")),
                use("support.menders_touch", f -> f.click(f.player("Friend", 2, 0, "getHealth", 10.0)), f -> {
                    assertTrue(f.number("Friend.heal") > 0);
                    assertEquals(20 - f.number("Friend.heal"), f.number("Holder.setHealth"));
                }),
                use("social.pack_order", f -> f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, true, "getNearbyEntities", List.of(
                        f.pet("standing wolf", Wolf.class, EntityType.WOLF, f.holder, false), f.pet("standing cat", Cat.class, EntityType.CAT, f.holder, false),
                        f.pet("bystander sitting already", Wolf.class, EntityType.WOLF, f.holder, true),
                        f.pet("bystander of a friend", Wolf.class, EntityType.WOLF, f.player("Friend", 4, 0), false)))),
                        f -> f.sees("standing wolf.setSitting(true)", "standing cat.setSitting(true)")),
                use("survival.kindle", f -> f.rightClick(f.fire(Material.CAMPFIRE, false, false)), f -> { assertTrue(f.lit); assertEquals(List.of("change", "BlockIgniteEvent"), f.asked); }),
                use("survival.nurture", f -> { f.sneaking = true; return f.rightClick(f.crop(Material.WHEAT, 3, 7)); }, f -> {
                    assertEquals(4, f.cropAge);
                    assertTrue(f.number("Holder.setFoodLevel") < 20 && f.number("Holder.setFoodLevel") >= 18, "a little hungrier");
                    assertEquals(List.of("change", "BlockFertilizeEvent"), f.asked);
                }),
                use("engineering.twin_doors", f -> f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false)), f -> assertTrue(f.otherOpen)),
                use("social.town_crier", f -> {
                    f.players.add(f.player("Friend", 10, 0)); f.players.add(f.player("bystander far away", 500, 0));
                    return f.rightClick(f.block("bell", Material.BELL, 0, 0));
                }, f -> assertTrue(f.told.stream().anyMatch(line -> line.startsWith("Friend: ") && line.contains("Holder") && line.contains("west")), f.told.toString())),
                use("engineering.stoke", f -> f.rightClick(f.furnace(100, 50, 200)),
                        f -> { assertTrue(f.number("furnace.setCookTime") > 50 && f.number("furnace.setCookTime") < 200); f.sees("furnace.update("); }),
                use("mobility.glide_burst", f -> { f.gliding = true; f.velocity = new Vector(0, -.2, .4); return f.sneak(true); },
                        f -> f.sees("Holder.boost")),
                use("mobility.ground_slam", f -> {
                    f.fall = 5;
                    f.around(f.creature("cow", Cow.class, EntityType.COW, 2, 0, "isInsideVehicle", false), f.creature("kept cow", Cow.class, EntityType.COW, 0, 2, "isInsideVehicle", false),
                            f.dropped("gem", Material.DIAMOND, 1));
                    f.guards = (kind, about) -> !String.valueOf(about).equals("kept cow");
                    return f.sneak(true);
                }, f -> {
                    assertTrue(f.vector("Holder.dive").getY() < -1 && f.vector("Holder.dive").getX() == 0, "straight down");
                    assertTrue(f.vector("cow.setVelocity").getY() > 0, "tossed up");
                    assertEquals(0, f.count("kept cow.setVelocity"), "one that may not be harmed stays put");
                    assertEquals(0, f.count("gem."), "and so does what does not live");
                    assertEquals(List.of("harm", "harm"), f.asked);
                    f.sees("shown dust_plume ring item.mace.smash_ground");
                }),
                use("mobility.wall_kick", f -> { f.airborne = true; f.fall = 6; f.standsOn = Material.STONE; return f.sneak(true); }, f -> {
                    var kick = f.vector("Holder.setVelocity");
                    assertTrue(kick.getX() > 0 && kick.getZ() > 0 && kick.getY() > .4, "off the walls to the west and north, and up: " + kick);
                    assertTrue(kick.length() < 1.3, "no harder than a strong jump: " + kick);
                    f.sees("Holder.setFallDistance(0");
                    assertEquals(List.of(), f.asked, "it moves only the holder");
                }),
                use("mobility.slide", f -> { f.sprinting = true; f.velocity = new Vector(0, -.08, .2); return f.sneak(true); }, f -> {
                    var slide = f.vector("Holder.setVelocity");
                    assertTrue(slide.getZ() > .2 && slide.getX() == 0 && slide.getY() <= 0, "forward along the ground: " + slide);
                }),
                use("sensing.night_eyes", f -> { f.light = 2; return f.sneak(true); }, f -> f.sees("Holder gets night_vision")),
                use("survival.light_step", f -> f.tread(Material.FARMLAND), f -> assertEquals(Event.Result.DENY, ((PlayerInteractEvent) f.event).useInteractedBlock())),
                use("stealth.averted_gaze", f -> f.noticed(EntityType.ENDERMAN, TargetReason.CLOSEST_PLAYER), f -> assertTrue(((Cancellable) f.event).isCancelled())),
                use("survival.unhaunted", f -> f.noticed(EntityType.PHANTOM, TargetReason.CLOSEST_PLAYER), f -> assertTrue(((Cancellable) f.event).isCancelled())),
                use("social.hive_friend", f -> f.noticed(EntityType.BEE, TargetReason.CLOSEST_PLAYER), f -> assertTrue(((Cancellable) f.event).isCancelled())),
                use("support.companions_pace", f -> { f.players.add(f.player("Friend", 3, 3)); f.players.add(f.player("bystander in another chunk", 40, 0)); return null; },
                        f -> { f.sees("Friend gets speed"); assertEquals(0, f.count("Holder gets")); }));
    }

    @ParameterizedTest(name = "{0}") @MethodSource("uses")
    void doesWhatItsHintSaysCountsOnceAndRests(String id, Scene scene, Check then) throws Exception { worksAndRests(id, scene, then); }

    static Stream<Arguments> usesOfWhatIsCarried() {
        return Stream.of(
                use("survival.sapling_promise", f -> { f.pockets.put(4, new Stack(Material.OAK_SAPLING, 3)); return f.broke(Material.OAK_LOG, Material.DIRT); }, f -> {
                    assertEquals(Material.OAK_SAPLING, f.ground);
                    assertEquals(2, f.pockets.get(4).getAmount());
                    assertEquals(List.of("change", "BlockPlaceEvent"), f.asked, "the guards first, then the planting itself for whoever keeps a record");
                }),
                use("social.shared_meal", f -> { f.around(f.player("Friend", 2, 0, "getFoodLevel", 10)); return f.meal(); },
                        f -> assertTrue(f.number("Friend.setFoodLevel") > 10 && f.number("Friend.setFoodLevel") <= 20)),
                use("social.open_hand", f -> {
                    f.sneaking = true; f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.BREAD, 5));
                    return f.click(f.player("Friend", 2, 0));
                }, f -> { f.sees("world.dropItem(1 BREAD, @2,64,0)", "drop.setOwner(", "drop.setPickupDelay(0)"); assertEquals(4, f.pockets.get(EquipmentSlot.OFF_HAND).getAmount()); }));
    }

    @ParameterizedTest(name = "{0}") @MethodSource("usesOfWhatIsCarried")
    void doesWhatItsHintSaysWithWhatIsCarried(String id, Scene scene, Check then) throws Exception { worksAndRests(id, scene, then); }

    private static void worksAndRests(String id, Scene scene, Check then) throws Exception {
        try (var f = new Fixture()) {
            var item = f.item(.5);
            var first = used(f.run(id, item, 100, scene.of(f)));
            then.on(f);
            assertTrue(Stream.concat(f.did.stream(), f.told.stream()).noneMatch(line -> line.startsWith("bystander")), () -> f.did + " " + f.told);
            long rest = first.performance().recoveryTicks();
            assertEquals(ALWAYS.contains(id), rest == 0, "rests for " + rest + " ticks");
            assertEquals(100 + rest, item.abilitiesReadyAt());
            if (rest > 0) {
                var before = List.copyOf(f.did);
                f.clear();
                var early = f.run(id, item, 99 + rest, scene.of(f));
                assertEquals(SUPPRESSED, early.status());
                assertEquals("ability-recovering", early.suppressionReason());
                assertEquals(before, f.did);
                assertFalse(f.event instanceof Cancellable touched && touched.isCancelled());
            }
            f.clear();
            used(f.run(id, item, 100 + rest, scene.of(f)));
        }
    }

    static Stream<Arguments> idles() {
        return Stream.of(
                idle("survival.feather_landing", "lava is not a fall", f -> f.hurt(DamageCause.LAVA, 10)),
                idle("survival.feather_landing", "a fall that does no harm", f -> f.hurt(DamageCause.FALL, 0)),
                idle("mobility.soft_wings", "a fall is not a crash", f -> f.hurt(DamageCause.FALL, 10)),
                idle("survival.hardy_skin", "flames are not a hot floor", f -> f.hurt(DamageCause.FIRE, 1)),
                idle("survival.deep_breath", "buried, not drowning", f -> f.hurt(DamageCause.SUFFOCATION, 1)),
                idle("survival.quench", "still in the flames", f -> f.hurt(DamageCause.FIRE, 1)),
                idle("survival.quench", "in lava", f -> f.hurt(DamageCause.LAVA, 4)),
                idle("survival.second_wind", "plenty of health left", f -> f.hurt(DamageCause.ENTITY_ATTACK, 5)),
                idle("survival.second_wind", "the blow kills", f -> { f.health = 4; return f.hurt(DamageCause.ENTITY_ATTACK, 5); }),
                idle("stealth.smoke_veil", "nobody is hunting", f -> {
                    f.health = 10;
                    f.around(f.creature("cow", Cow.class, EntityType.COW, 2, 0), f.creature("after a friend", Zombie.class, EntityType.ZOMBIE, 4, 0, "getTarget", f.player("Friend", 6, 0)));
                    return f.hurt(DamageCause.ENTITY_ATTACK, 5);
                }),
                idle("stealth.smoke_veil", "plenty of health left", f -> { f.around(f.creature("hunter", Zombie.class, EntityType.ZOMBIE, 3, 0, "getTarget", f.holder)); return f.hurt(DamageCause.ENTITY_ATTACK, 5); }),
                idle("survival.clean_blood", "harm is not an affliction", f -> f.hurt(DamageCause.POISON, 1)),
                idle("survival.clean_blood", "an effect that wears off", f -> new EntityPotionEffectEvent(f.holder, null, null, null, EntityPotionEffectEvent.Cause.EXPIRATION, EntityPotionEffectEvent.Action.REMOVED, false)),
                idle("combat.shield_shove", "the shield is not raised", f -> f.blocked(f.creature("attacker", Zombie.class, EntityType.ZOMBIE, 3, 0))),
                idle("combat.shield_shove", "the blow got through", f -> {
                    f.blocking = true;
                    return new EntityDamageByEntityEvent(f.creature("attacker", Zombie.class, EntityType.ZOMBIE, 3, 0), f.holder, DamageCause.ENTITY_ATTACK, f.source, 5);
                }),
                idle("combat.returned_fire", "the shield is not raised", f -> f.blocked(f.creature("shot", Arrow.class, EntityType.ARROW, 3, 0, "getVelocity", new Vector(-2, 0.1, 0)))),
                idle("combat.returned_fire", "a blow is no shot", f -> { f.blocking = true; return f.blocked(f.creature("attacker", Zombie.class, EntityType.ZOMBIE, 3, 0)); }),
                idle("combat.returned_fire", "the shot got through", f -> {
                    f.blocking = true;
                    return new EntityDamageByEntityEvent(f.creature("shot", Arrow.class, EntityType.ARROW, 3, 0, "getVelocity", new Vector(-2, 0.1, 0)), f.holder, DamageCause.PROJECTILE, f.source, 5);
                }),
                idle("combat.marking_strike", "it glows already", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "isGlowing", true))),
                idle("combat.marking_strike", "the blow kills", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "getHealth", 2.0))),
                idle("combat.staggering_blow", "it was after you already", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "getTarget", f.holder))),
                idle("combat.grapple_strike", "not sneaking", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 4, 0))),
                idle("combat.grapple_strike", "it is beside you already", f -> { f.sneaking = true; return f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, .5, 0)); }),
                idle("support.guardian_strike", "it is after nobody", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0))),
                idle("support.guardian_strike", "it is after you", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "getTarget", f.holder))),
                idle("gathering.reapers_reach", "slain at your feet", f -> f.death(1, new Stack(Material.ROTTEN_FLESH, 2))),
                idle("gathering.reapers_reach", "it drops nothing", f -> f.death(10)),
                idle("precision.arrow_recall", "it hit a creature", f -> new ProjectileHitEvent(f.arrow(Arrow.class, 5, AbstractArrow.PickupStatus.ALLOWED), f.creature("target", Zombie.class, EntityType.ZOMBIE, 5, 0), null, null)),
                idle("precision.arrow_recall", "nobody may pick it up", f -> f.shot(f.arrow(Arrow.class, 5, AbstractArrow.PickupStatus.CREATIVE_ONLY))),
                idle("precision.arrow_recall", "a trident is no arrow", f -> f.shot(f.arrow(Trident.class, 5, AbstractArrow.PickupStatus.ALLOWED))),
                idle("precision.arrow_recall", "too far away", f -> f.shot(f.arrow(Arrow.class, 500, AbstractArrow.PickupStatus.ALLOWED))),
                idle("gathering.magnet_hands", "nothing dropped", f -> f.broke(Material.STONE, Material.STONE)),
                idle("engineering.smelters_touch", "no ore", f -> f.broke(Material.STONE, Material.STONE, f.dropped("stone", Material.COBBLESTONE, 1))),
                idle("engineering.smelters_touch", "what a broken chest held", f -> f.broke(Material.CHEST, Material.STONE, f.dropped("ore", Material.RAW_IRON, 64))),
                idle("support.guardian_strike", "nobody else hunts them: the one struck turns anyway", f -> f.strike(f.creature("target", Zombie.class, EntityType.ZOMBIE, 2, 0, "getTarget", f.player("Friend", 4, 0)))),
                idle("survival.second_wind", "a blow that did nothing", f -> { f.health = 5; return f.hurt(DamageCause.ENTITY_ATTACK, 0); }),
                idle("precision.arrow_recall", "it lies at your feet", f -> f.shot(f.arrow(Arrow.class, 2, AbstractArrow.PickupStatus.ALLOWED))),
                idle("social.shepherds_call", "no other of its kind", f -> f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities", List.of(f.creature("sheep", Sheep.class, EntityType.SHEEP, 3, 0))))),
                idle("social.soothing_hand", "a golem would be angry again at once", f -> f.click(f.creature("golem", org.bukkit.entity.IronGolem.class, EntityType.IRON_GOLEM, 2, 0, "getTarget", f.holder))),
                idle("survival.light_step", "a pressure plate", f -> f.tread(Material.STONE_PRESSURE_PLATE)),
                idle("survival.sapling_promise", "no sapling", f -> f.broke(Material.OAK_LOG, Material.DIRT)),
                idle("survival.sapling_promise", "the sapling of another tree", f -> { f.pockets.put(4, new Stack(Material.BIRCH_SAPLING, 3)); return f.broke(Material.OAK_LOG, Material.DIRT); }),
                idle("survival.sapling_promise", "not the foot of the tree", f -> { f.pockets.put(4, new Stack(Material.OAK_SAPLING, 3)); return f.broke(Material.OAK_LOG, Material.OAK_LOG); }),
                idle("survival.sapling_promise", "not a tree", f -> { f.pockets.put(4, new Stack(Material.OAK_SAPLING, 3)); return f.broke(Material.STONE, Material.DIRT); }),
                idle("social.shared_meal", "not eating", f -> f.sneak(true)),
                idle("survival.nursery", "nothing that grows up", f -> f.bred(f.fake("child", LivingEntity.class))),
                idle("social.shepherds_call", "they are all here already", f -> f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                        List.of(f.walker("other cow", Cow.class, EntityType.COW, "getLocation", new Location(f.world, 1, 64, 1)))))),
                idle("social.shepherds_call", "not a farm animal", f -> f.click(f.creature("zombie", Zombie.class, EntityType.ZOMBIE, 2, 0))),
                idle("social.soothing_hand", "it is calm", f -> f.click(f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", false))),
                idle("social.soothing_hand", "a monster", f -> f.click(f.creature("zombie", Zombie.class, EntityType.ZOMBIE, 2, 0, "getTarget", f.holder))),
                idle("support.menders_touch", "not hurt", f -> f.click(f.player("Friend", 2, 0))),
                idle("support.menders_touch", "the pet of somebody else", f -> f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.player("Friend", 4, 0), false, "getHealth", 4.0))),
                idle("support.menders_touch", "a wild animal", f -> f.click(f.creature("cow", Cow.class, EntityType.COW, 2, 0, "getHealth", 4.0))),
                idle("support.menders_touch", "no health to spare", f -> { f.health = 2; return f.click(f.player("Friend", 2, 0, "getHealth", 10.0)); }),
                idle("social.open_hand", "not sneaking", f -> { f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.BREAD, 5)); return f.click(f.player("Friend", 2, 0, "getInventory", f.bag(3))); }),
                idle("social.open_hand", "the other hand is empty", f -> { f.sneaking = true; return f.click(f.player("Friend", 2, 0, "getInventory", f.bag(3))); }),
                idle("social.open_hand", "not a player", f -> { f.sneaking = true; f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.BREAD, 5)); return f.click(f.creature("cow", Cow.class, EntityType.COW, 2, 0)); }),
                idle("social.pack_order", "no other pets near", f -> f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, true, "getNearbyEntities", List.of()))),
                idle("social.pack_order", "they do so already", f -> f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, true, "getNearbyEntities",
                        List.of(f.pet("sitting", Wolf.class, EntityType.WOLF, f.holder, true))))),
                idle("social.pack_order", "not your pet", f -> f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.player("Friend", 4, 0), true, "getNearbyEntities",
                        List.of(f.pet("standing", Wolf.class, EntityType.WOLF, f.holder, false))))),
                idle("survival.kindle", "lit already", f -> f.rightClick(f.fire(Material.CAMPFIRE, true, false))),
                idle("survival.kindle", "under water", f -> f.rightClick(f.fire(Material.CANDLE, false, true))),
                idle("survival.kindle", "not a campfire or candle", f -> f.rightClick(f.fire(Material.FURNACE, false, false))),
                idle("survival.kindle", "refused", f -> { f.allow = false; return f.rightClick(f.fire(Material.CAMPFIRE, false, false)); }),
                idle("survival.nurture", "fully grown", f -> { f.sneaking = true; return f.rightClick(f.crop(Material.WHEAT, 7, 7)); }),
                idle("survival.nurture", "not sneaking", f -> f.rightClick(f.crop(Material.WHEAT, 3, 7))),
                idle("survival.nurture", "too hungry", f -> { f.sneaking = true; f.food = 1; return f.rightClick(f.crop(Material.WHEAT, 3, 7)); }),
                idle("survival.nurture", "refused", f -> { f.sneaking = true; f.allow = false; return f.rightClick(f.crop(Material.WHEAT, 3, 7)); }),
                idle("survival.nurture", "not a crop", f -> { f.sneaking = true; return f.rightClick(f.crop(Material.SUGAR_CANE, 3, 15)); }),
                idle("engineering.twin_doors", "a single door", f -> f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, null, true, false))),
                idle("engineering.twin_doors", "the other wing stands so already", f -> f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, true))),
                idle("engineering.twin_doors", "an iron door", f -> { f.doorType = Material.IRON_DOOR; return f.rightClick(f.doors(BlockFace.NORTH, Door.Hinge.LEFT, BlockFace.EAST, true, false)); }),
                idle("social.town_crier", "nobody around to hear", f -> { f.players.add(f.player("far away", 500, 0)); return f.rightClick(f.block("bell", Material.BELL, 0, 0)); }),
                idle("social.town_crier", "not a bell", f -> { f.players.add(f.player("Friend", 10, 0)); return f.rightClick(f.block("stone", Material.STONE, 0, 0)); }),
                idle("engineering.stoke", "the fire is out", f -> f.rightClick(f.furnace(0, 50, 200))),
                idle("engineering.stoke", "nothing is cooking", f -> f.rightClick(f.furnace(100, 0, 200))),
                idle("engineering.stoke", "all but done", f -> f.rightClick(f.furnace(100, 199, 200))),
                idle("mobility.glide_burst", "not gliding", f -> f.sneak(true)),
                idle("mobility.glide_burst", "standing up again", f -> { f.gliding = true; return f.sneak(false); }),
                idle("mobility.ground_slam", "not falling", f -> f.sneak(true)),
                idle("mobility.ground_slam", "a short drop", f -> { f.fall = 2; return f.sneak(true); }),
                idle("mobility.ground_slam", "gliding", f -> { f.fall = 5; f.gliding = true; return f.sneak(true); }),
                idle("mobility.ground_slam", "getting up again", f -> { f.fall = 5; return f.sneak(false); }),
                idle("mobility.wall_kick", "standing on the ground", f -> { f.standsOn = Material.STONE; return f.sneak(true); }),
                idle("mobility.wall_kick", "no wall near", f -> { f.airborne = true; return f.sneak(true); }),
                idle("mobility.wall_kick", "gliding", f -> { f.airborne = f.gliding = true; f.standsOn = Material.STONE; return f.sneak(true); }),
                idle("mobility.wall_kick", "getting up again", f -> { f.airborne = true; f.standsOn = Material.STONE; return f.sneak(false); }),
                idle("mobility.slide", "not sprinting", f -> f.sneak(true)),
                idle("mobility.slide", "gliding", f -> { f.sprinting = f.gliding = true; return f.sneak(true); }),
                idle("mobility.slide", "looking straight down", f -> { f.sprinting = true; f.pitch = 90; return f.sneak(true); }),
                idle("sensing.night_eyes", "light enough", f -> { f.light = 12; return f.sneak(true); }),
                idle("survival.light_step", "a click is not a step", f -> f.rightClick(f.block("soil", Material.FARMLAND, 0, 0))),
                idle("stealth.averted_gaze", "you struck it", f -> f.noticed(EntityType.ENDERMAN, TargetReason.TARGET_ATTACKED_ENTITY)),
                idle("stealth.averted_gaze", "not an enderman", f -> f.noticed(EntityType.ZOMBIE, TargetReason.CLOSEST_PLAYER)),
                idle("survival.unhaunted", "not a phantom", f -> f.noticed(EntityType.ENDERMAN, TargetReason.CLOSEST_PLAYER)),
                idle("social.hive_friend", "not a bee", f -> f.noticed(EntityType.PHANTOM, TargetReason.CLOSEST_PLAYER)),
                idle("support.companions_pace", "nobody in your chunk", f -> { f.players.add(f.player("far away", 40, 0)); return null; }));
    }

    @ParameterizedTest(name = "{0}: {1}") @MethodSource("idles")
    void withNothingToDoItChangesNothingAndCostsNothing(String id, String why, Scene scene) throws Exception { changesNothing(id, scene); }

    static Stream<Arguments> idlesOfWhatIsCarried() {
        return Stream.of(
                idle("social.shared_meal", "a spectator's items do nothing", f -> { f.mode = GameMode.SPECTATOR; f.around(f.player("Friend", 2, 0, "getFoodLevel", 10)); return f.meal(); }),
                idle("social.shared_meal", "nobody beside you", Fixture::meal),
                idle("social.shared_meal", "drinking is not eating", f -> { f.around(f.player("Friend", 2, 0, "getFoodLevel", 10));
                    return new PlayerItemConsumeEvent(f.holder, new Stack(Material.OMINOUS_BOTTLE, 1), EquipmentSlot.HAND); }),
                idle("social.shared_meal", "the one beside you is full", f -> { f.around(f.player("Friend", 2, 0)); return f.meal(); }),
                idle("social.shared_meal", "the one beside you does not eat", f -> { f.around(f.player("Friend", 2, 0, "getFoodLevel", 10, "getGameMode", GameMode.CREATIVE)); return f.meal(); }),
                idle("social.shared_meal", "refused", f -> { f.allow = false; f.around(f.player("Friend", 2, 0, "getFoodLevel", 10)); return f.meal(); }),
                idle("social.open_hand", "an artifact never changes hands", f -> {
                    f.sneaking = f.artifact = true; f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.DIAMOND_AXE, 1));
                    return f.click(f.player("Friend", 2, 0, "getInventory", f.bag(3)));
                }));
    }

    @ParameterizedTest(name = "{0}: {1}") @MethodSource("idlesOfWhatIsCarried")
    void changesNothingWithWhatIsCarried(String id, String why, Scene scene) throws Exception { changesNothing(id, scene); }

    private static void changesNothing(String id, Scene scene) throws Exception {
        try (var f = new Fixture()) {
            var item = f.item(.5);
            var result = f.run(id, item, 100, scene.of(f));
            assertNotEquals(SUCCESS, result.status());
            assertFalse(result.meaningfulOutcome());
            assertEquals(List.of(), f.did);
            assertEquals(List.of(), f.told);
            assertEquals(Material.AIR, f.ground);
            assertEquals(0, item.abilitiesReadyAt());
            assertFalse(f.event instanceof Cancellable touched && touched.isCancelled());
            if (f.event instanceof EntityDamageEvent hurt) assertEquals(hurt.getOriginalDamage(DamageModifier.BASE), hurt.getDamage());
        }
    }

    @Test void everyAbilityThatActsIsRegisteredWithAHintAndTestedHere() {
        var catalog = new AbilityRegistry();
        var deeds = catalog.registrations().stream().filter(entry -> entry.liveEffect() instanceof Deed).toList();
        var worn = catalog.registrations().stream().filter(entry -> entry.passiveEffect() instanceof AttributeBonus).toList();
        assertEquals(41, deeds.size());
        assertEquals(7, worn.size());
        Stream.concat(deeds.stream(), worn.stream()).forEach(entry -> assertFalse(entry.playerHint() == null || entry.playerHint().isBlank(), entry.template().id()));
        var ids = deeds.stream().map(entry -> entry.template().id()).collect(Collectors.toCollection(TreeSet::new));
        var used = Stream.concat(uses(), usesOfWhatIsCarried()).map(row -> (String) row.get()[0]).collect(Collectors.toCollection(TreeSet::new));
        used.addAll(REGISTRY.keySet());
        assertEquals(ids, used);
        assertEquals(ids, idles().map(row -> (String) row.get()[0]).collect(Collectors.toCollection(TreeSet::new)));
    }

    // ------------------------------------------------------------------ wards

    @ParameterizedTest @CsvSource({"survival.feather_landing, FALL, 6, 200", "mobility.soft_wings, FLY_INTO_WALL, 8, 200", "survival.hardy_skin, CONTACT, 2, 0",
            "survival.deep_breath, DROWNING, 4, 600", "survival.quench, FIRE_TICK, 2, 200"})
    void aWardHasTheStrengthAndRecoveryOfTheRegistryAndNeverRaisesDamage(String id, DamageCause cause, double strength, long recovery) throws Exception {
        try (var f = new Fixture()) {
            var plain = used(f.run(id, f.item(.5), 100, f.hurt(cause, 100)));
            assertEquals(100 - strength, f.harm());
            assertEquals(recovery, plain.performance().recoveryTicks());
            for (double gene : new double[]{0, .5, 1}) for (double damage : new double[]{.25, 1, 2.5, 7, 40}) {
                used(f.run(id, f.item(gene), 100, f.hurt(cause, damage)));
                assertTrue(f.harm() >= 0 && f.harm() < damage, damage + " became " + f.harm());
            }
        }
    }

    @ParameterizedTest @EnumSource(value = DamageCause.class, names = {"CONTACT", "HOT_FLOOR", "CAMPFIRE", "FREEZE"})
    void hardySkinTakesAllTheHarmOutOfWhatItNamesWithoutAWord(DamageCause cause) throws Exception {
        try (var f = new Fixture()) {
            for (double gene : new double[]{0, .5, 1}) {
                used(f.run("survival.hardy_skin", f.item(gene), 100, f.hurt(cause, 1)));
                assertEquals(0, f.harm());
            }
            assertEquals(List.of(), f.told);
        }
    }

    @Test void genesTradeMoreEffectForALongerRest() throws Exception {
        try (var f = new Fixture()) {
            var low = used(f.run("survival.feather_landing", f.item(0), 100, f.hurt(DamageCause.FALL, 20)));
            double lowHarm = f.harm();
            var high = used(f.run("survival.feather_landing", f.item(1), 100, f.hurt(DamageCause.FALL, 20)));
            assertTrue(f.harm() < lowHarm);
            assertTrue(high.performance().recoveryTicks() > low.performance().recoveryTicks());
        }
    }

    @Test void whatAlwaysHoldsDoesNotWaitForAnotherAbilityOfTheItem() throws Exception {
        try (var f = new Fixture()) {
            var item = f.item(.5);
            item.setAbilityReadyAt("sensing.night_eyes", 300);
            used(f.run("survival.hardy_skin", item, 100, f.hurt(DamageCause.CONTACT, 1)));
            assertEquals(0, f.harm());
        }
    }

    // ------------------------------------------------------------------ the server's part

    /** Deed: "It counts as used only when it changed something, and costs recovery only then." */
    @ParameterizedTest @CsvSource({"survival.second_wind", "combat.marking_strike", "combat.staggering_blow", "sensing.night_eyes", "support.companions_pace"})
    void anEffectThatIsHeldAlreadyIsNotCounted(String id) throws Exception {
        try (var f = new Fixture()) {
            f.granted = false;
            var item = f.item(.5);
            Scene scene = (Scene) uses().filter(row -> row.get()[0].equals(id)).findFirst().orElseThrow().get()[1];
            var result = f.run(id, item, 100, scene.of(f));
            assertNotEquals(SUCCESS, result.status());
            assertEquals(0, item.abilitiesReadyAt());
            assertEquals(List.of(), f.told);
        }
    }

    // ------------------------------------------------------------------ strikes

    @Test void anArrowSomebodyTookInTheMeantimeIsNotGivenTwice() throws Exception {
        try (var f = new Fixture()) {
            f.hold = true;
            used(f.run("precision.arrow_recall", f.item(.5), 100, f.shot(f.arrow(Arrow.class, 5, AbstractArrow.PickupStatus.ALLOWED))));
            assertEquals(List.of(), f.did); // the game is not finished with the arrow yet
            f.arrowThere = false;
            f.settle();
            assertEquals(List.of(), f.did);
        }
    }

    @Test void anArrowStaysWhereItIsWhenItsOwnerHasLeft() throws Exception {
        try (var f = new Fixture()) {
            f.hold = true;
            f.run("precision.arrow_recall", f.item(.5), 100, f.shot(f.arrow(Arrow.class, 5, AbstractArrow.PickupStatus.ALLOWED)));
            f.online = false;
            f.settle();
            assertEquals(List.of(), f.did);
        }
    }

    @Test void reapersReachMovesOnlyWhatTheKillDroppedAndNothingWhenTheHolderLeavesOrTheDeathIsUndone() throws Exception {
        try (var f = new Fixture()) {
            var beside = f.death(1, new Stack(Material.ROTTEN_FLESH, 2));
            f.lying.add(f.dropped("flesh", Material.ROTTEN_FLESH, 2));
            assertNotEquals(SUCCESS, f.run("gathering.reapers_reach", f.item(.5), 100, beside).status());
            assertEquals(List.of(), f.did);
            f.lying.addAll(List.of(f.dropped("ingot", Material.IRON_INGOT, 1), f.dropped("bystander arrow that lay there", Material.ARROW, 1),
                    f.dropped("bystander flesh that lay there for long", Material.ROTTEN_FLESH, 1, "getTicksLived", 400)));
            var afar = f.death(10, new Stack(Material.ROTTEN_FLESH, 2), new Stack(Material.IRON_INGOT, 1));
            used(f.run("gathering.reapers_reach", f.item(.5), 100, afar));
            assertEquals(2, afar.getDrops().size());
            assertEquals(List.of("flesh.teleport(@0,64,0)", "flesh.setPickupDelay(0)", "ingot.teleport(@0,64,0)", "ingot.setPickupDelay(0)"), f.did);
            for (boolean leaves : new boolean[]{true, false}) {
                f.did.clear(); f.hold = true; f.online = true;
                var next = f.death(10, new Stack(Material.ROTTEN_FLESH, 2));
                used(f.run("gathering.reapers_reach", f.item(.5), 100, next));
                if (leaves) f.online = false; else next.setCancelled(true); // another plugin kept the creature alive after all
                f.settle();
                assertEquals(List.of(), f.did);
            }
        }
    }

    /** LootInsertionListener.onMonsterDrops promises a monster's own gear an artifact from the drops of its death, so they have to be there. */
    @Test void reapersReachLeavesAMonstersOwnGearToBecomeAnArtifact() throws Exception {
        try (var f = new Fixture()) {
            assertEquals(EventPriority.MONITOR, priority(ReactionAbilityListener.class, "onSlay"), "it only watches the death");
            var worn = f.fake("worn", org.bukkit.inventory.meta.Damageable.class, "hasDamage", true);
            var sword = new ItemStack() {
                @Override public Material getType() { return Material.IRON_SWORD; }
                @Override public int getAmount() { return 1; }
                @Override public boolean hasItemMeta() { return true; }
                @Override public org.bukkit.inventory.meta.ItemMeta getItemMeta() { return worn; }
                @Override public boolean isSimilar(ItemStack other) { return other == this; }
                @Override public String toString() { return "worn sword"; }
            };
            var gear = f.fake("gear", EntityEquipment.class, "getDropChance", 0.085f, "getItem", when(args -> args[0] == EquipmentSlot.HAND ? sword : new Stack(Material.AIR, 1)));
            Set<ItemStack> promised = Collections.newSetFromMap(new IdentityHashMap<>());
            var loot = new LootInsertionListener(null, item -> false, (item, artifact) -> { }, promised::add, promised::contains, java.util.logging.Logger.getLogger("deeds"));
            for (double away : new double[]{1, 10}) {
                var death = new EntityDeathEvent(f.creature("slain", Zombie.class, EntityType.ZOMBIE, away, 0, "getEquipment", gear), f.source, new ArrayList<>(List.of(sword)));
                promised.clear();
                loot.onMonsterDrops(death);
                f.run("gathering.reapers_reach", f.item(.5), 100, death);
                assertTrue(promised.contains(sword) && death.getDrops().stream().anyMatch(drop -> drop == sword), "slain " + away + " blocks away");
            }
        }
    }
    private static EventPriority priority(Class<?> listener, String handler) throws Exception {
        return listener.getMethod(handler, EntityDeathEvent.class).getAnnotation(EventHandler.class).priority();
    }

    // ------------------------------------------------------------------ harvests

    @ParameterizedTest @CsvSource({"RAW_IRON, IRON_INGOT", "RAW_GOLD, GOLD_INGOT", "RAW_COPPER, COPPER_INGOT"})
    void smeltersTouchSmeltsEachOreAndNothingElse(Material raw, Material smelted) throws Exception {
        try (var f = new Fixture()) {
            used(f.run("engineering.smelters_touch", f.item(.5), 100, f.broke(Material.valueOf(raw.name().substring(4) + "_ORE"), Material.STONE, f.dropped("ore", raw, 2), f.dropped("bystander stone", Material.COBBLESTONE, 1))));
            assertEquals(List.of("ore.setItemStack(2 " + smelted + ")"), f.did);
        }
    }

    @ParameterizedTest @CsvSource({"OAK_LOG, OAK_SAPLING, DIRT", "DARK_OAK_LOG, DARK_OAK_SAPLING, GRASS_BLOCK", "CHERRY_LOG, CHERRY_SAPLING, PODZOL", "MANGROVE_LOG, MANGROVE_PROPAGULE, MUD"})
    void saplingPromisePlantsTheSaplingOfTheTreeAndTakesTheLastOneToo(Material log, Material sapling, Material soil) throws Exception {
        try (var f = new Fixture()) {
            f.pockets.put(7, new Stack(sapling, 1));
            used(f.run("survival.sapling_promise", f.item(.5), 100, f.broke(log, soil)));
            assertEquals(sapling, f.ground);
            assertNull(f.pockets.get(7));
        }
    }

    @Test void saplingPromisePutsTheBlockBackAndKeepsTheSaplingWhenThePlacementIsRefused() throws Exception {
        try (var f = new Fixture()) {
            f.allow = false;
            f.pockets.put(4, new Stack(Material.OAK_SAPLING, 3));
            var item = f.item(.5);
            var refused = f.run("survival.sapling_promise", item, 100, f.broke(Material.OAK_LOG, Material.DIRT));
            assertEquals(obtuseloot.abilities.AbilityExecutionStatus.SUPPRESSED, refused.status());
            assertEquals(obtuseloot.protection.Ask.REASON, refused.suppressionReason());
            assertEquals(List.of("change"), f.asked, "nothing stood there even for a moment, and no placement was announced");
            assertEquals(Material.AIR, f.ground);
            assertEquals(3, f.pockets.get(4).getAmount());
            assertEquals(List.of(), f.did);
            assertEquals(0, item.abilitiesReadyAt());
        }
    }

    @Test void sharedMealFeedsTheNearestHungryPlayerAndNeverBeyondFull() throws Exception {
        try (var f = new Fixture()) {
            f.around(f.player("bystander farther off", 4, 0, "getFoodLevel", 5), f.player("Friend", 2, 0, "getFoodLevel", 19), f.player("bystander who is full", 1, 0));
            used(f.run("social.shared_meal", f.item(.5), 100, f.meal()));
            assertEquals(List.of("Friend.setFoodLevel(20)"), f.did);
            assertEquals(List.of("FoodLevelChangeEvent"), f.asked);
            assertTrue(f.told.stream().anyMatch(line -> line.startsWith("Friend: ") && line.contains("Holder")), f.told.toString());
        }
    }

    @Test void nurseryLeavesAnAnimalAloneThatHasGrownUpInTheMeantime() throws Exception {
        try (var f = new Fixture()) {
            boolean[] adult = {false};
            f.hold = true;
            f.run("survival.nursery", f.item(.5), 100, f.bred(f.creature("calf", Cow.class, EntityType.COW, 2, 0, "isAdult", now(() -> adult[0]), "getAge", 0)));
            adult[0] = true;
            f.settle();
            assertEquals(List.of(), f.did);
        }
    }

    // ------------------------------------------------------------------ gestures

    @Test void shepherdsCallHasNobodyToCallFromALoneAnimal() throws Exception {
        try (var f = new Fixture()) {
            var item = f.item(.5);
            var result = f.run("social.shepherds_call", item, 100, f.click(f.walker("cow", Cow.class, EntityType.COW, "getNearbyEntities",
                    List.of(f.creature("bystander sheep", Sheep.class, EntityType.SHEEP, 3, 0)))));
            assertNotEquals(SUCCESS, result.status());
            assertEquals(0, item.abilitiesReadyAt());
        }
    }

    @Test void soothingHandCalmsABeeAsWell() throws Exception {
        try (var f = new Fixture()) {
            used(f.run("social.soothing_hand", f.item(.5), 100, f.click(f.creature("bee", Bee.class, EntityType.BEE, 2, 0, "getAnger", 400))));
            f.sees("bee.setAnger(0)");
        }
    }

    /** Whole points only: never more than is missing, never below one heart, and what one loses the other gains. */
    @ParameterizedTest @CsvSource({"20, 10, 1, 10", "3, 10, 1, 1", "2.5, 10, 0, 0.5", "2, 10, 0, 0", "1, 10, 0, 0", "20, 19, 1, 1", "20, 18.5, 1, 1.5", "20, 19.5, 0, 0.5", "20, 20, 0, 0"})
    void mendersTouchGivesOnlyWhatIsMissingAndWhatTheHolderCanSpare(double holder, double friend, double least, double most) throws Exception {
        try (var f = new Fixture()) {
            f.health = holder;
            var result = f.run("support.menders_touch", f.item(.5), 100, f.click(f.player("Friend", 2, 0, "getHealth", friend)));
            double given = result.status() == SUCCESS ? f.number("Friend.heal") : 0;
            assertTrue(given >= least && given <= most, "gave " + given);
            if (given > 0) {
                assertEquals(holder - given, f.number("Holder.setHealth"));
                assertTrue(f.number("Holder.setHealth") >= 2);
            } else assertEquals(List.of(), f.did);
        }
    }

    @Test void mendersTouchHealsTheHoldersOwnPet() throws Exception {
        try (var f = new Fixture()) {
            used(f.run("support.menders_touch", f.item(.5), 100, f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, false, "getHealth", 5.0, "getMaxHealth", 8.0))));
            assertTrue(f.number("wolf.heal") > 0 && f.number("wolf.heal") <= 3);
        }
    }

    @Test void openHandGivesTheLastOneAndLeavesTheHandEmpty() throws Exception {
        try (var f = new Fixture()) {
            f.sneaking = true;
            f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.BREAD, 1));
            used(f.run("social.open_hand", f.item(.5), 100, f.click(f.player("Friend", 2, 0))));
            f.sees("world.dropItem(1 BREAD, @2,64,0)");
            assertEquals(1, f.count("world.dropItem"));
            assertNull(f.pockets.get(EquipmentSlot.OFF_HAND));
            assertTrue(f.told.stream().anyMatch(line -> line.startsWith("Friend: ")));
        }
    }

    /** An artifact never changes hands through an ability, and somebody a plugin plays is nobody to give to. */
    @ParameterizedTest @CsvSource({"true, false", "false, true"})
    void openHandKeepsAnArtifactAndGivesNothingToAStandIn(boolean artifact, boolean standIn) throws Exception {
        try (var f = new Fixture()) {
            f.sneaking = true; f.artifact = artifact;
            f.pockets.put(EquipmentSlot.OFF_HAND, new Stack(Material.SHIELD, 1));
            var item = f.item(.5);
            assertNotEquals(SUCCESS, f.run("social.open_hand", item, 100, f.click(f.player("Friend", 2, 0, "hasMetadata", standIn))).status());
            assertEquals(List.of(), f.did);
            assertEquals(1, f.pockets.get(EquipmentSlot.OFF_HAND).getAmount());
            assertEquals(0, item.abilitiesReadyAt());
        }
    }

    /** Nobody learns of a hidden player through an ability. */
    @ParameterizedTest @CsvSource({"support.companions_pace", "social.town_crier", "social.shared_meal"})
    void aHiddenPlayerIsNeitherToldNorCounted(String id) throws Exception {
        try (var f = new Fixture()) {
            var hidden = f.player("Hidden", 2, 0, "isInvisible", true, "getFoodLevel", 5);
            f.players.add(hidden); f.around(hidden);
            var item = f.item(.5);
            var about = id.equals("social.town_crier") ? f.rightClick(f.block("bell", Material.BELL, 0, 0)) : id.equals("social.shared_meal") ? f.meal() : null;
            assertNotEquals(SUCCESS, f.run(id, item, 100, about).status());
            assertEquals(List.of(), f.did);
            assertEquals(List.of(), f.told);
            assertEquals(0, item.abilitiesReadyAt());
        }
    }

    @Test void packOrderTellsTheOthersToStandUpToo() throws Exception {
        try (var f = new Fixture()) {
            used(f.run("social.pack_order", f.item(.5), 100, f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, false, "getNearbyEntities", List.of(
                    f.pet("sitting wolf", Wolf.class, EntityType.WOLF, f.holder, true), f.pet("bystander standing already", Wolf.class, EntityType.WOLF, f.holder, false))))));
            assertEquals(List.of("sitting wolf.setSitting(false)"), f.did);
        }
    }

    /**
     * Found while round 23 was written (2026-12-29): the server gives a pet the order to sit though another plugin will
     * not have it sit, and an animal under that order follows nobody. It is ordered to do as it does.
     */
    @Test void packOrderLeavesNoOrderWithAPetAnotherPluginWillNotHaveSit() throws Exception {
        try (var f = new Fixture()) {
            f.stubborn.add("stubborn wolf");
            used(f.run("social.pack_order", f.item(.5), 100, f.click(f.pet("wolf", Wolf.class, EntityType.WOLF, f.holder, true, "getNearbyEntities", List.of(
                    f.pet("stubborn wolf", Wolf.class, EntityType.WOLF, f.holder, false), f.pet("cat", Cat.class, EntityType.CAT, f.holder, false))))));
            assertEquals(List.of("stubborn wolf.setSitting(true)", "stubborn wolf.setSitting(false)", "cat.setSitting(true)"), f.did);
        }
    }

    /** A wing hinged on the left has its partner on its right as one looks the way the door faces. */
    @ParameterizedTest @CsvSource({"NORTH, LEFT, EAST", "EAST, LEFT, SOUTH", "SOUTH, LEFT, WEST", "WEST, LEFT, NORTH", "NORTH, RIGHT, WEST", "EAST, RIGHT, NORTH", "SOUTH, RIGHT, EAST", "WEST, RIGHT, SOUTH"})
    void twinDoorsFindsTheOtherWingWhicheverWayTheDoorFacesAndClosesItToo(BlockFace facing, Door.Hinge hinge, BlockFace partner) throws Exception {
        try (var f = new Fixture()) {
            used(f.run("engineering.twin_doors", f.item(.5), 100, f.rightClick(f.doors(facing, hinge, partner, true, false))));
            assertTrue(f.otherOpen);
            used(f.run("engineering.twin_doors", f.item(.5), 100, f.rightClick(f.doors(facing, hinge, partner, false, true))));
            assertFalse(f.otherOpen);
            assertEquals(List.of(), f.told);
        }
    }

    @Test void kindleLightsACandle() throws Exception {
        try (var f = new Fixture()) {
            used(f.run("survival.kindle", f.item(.5), 100, f.rightClick(f.fire(Material.RED_CANDLE, false, false))));
            assertTrue(f.lit);
        }
    }

    @Test void stokeHurriesTheCookingButNeverFinishesIt() throws Exception {
        try (var f = new Fixture()) {
            used(f.run("engineering.stoke", f.item(1), 100, f.rightClick(f.furnace(100, 190, 200))));
            assertTrue(f.number("furnace.setCookTime") > 190 && f.number("furnace.setCookTime") < 200);
        }
    }

    // ------------------------------------------------------------------ moves

    @Test void lightStepLeavesAPressurePlateAlone() throws Exception {
        try (var f = new Fixture()) {
            var step = f.tread(Material.STONE_PRESSURE_PLATE);
            assertNotEquals(SUCCESS, f.run("survival.light_step", f.item(.5), 100, step).status());
            assertEquals(Event.Result.ALLOW, step.useInteractedBlock());
        }
    }

    @ParameterizedTest @CsvSource({"stealth.averted_gaze, ENDERMAN", "survival.unhaunted, PHANTOM", "social.hive_friend, BEE"})
    void aCreatureWithAnyOtherReasonStillTurnsOnTheHolder(String id, EntityType kind) throws Exception {
        try (var f = new Fixture()) {
            for (var reason : TargetReason.values()) {
                var noticed = f.noticed(kind, reason);
                var result = f.run(id, f.item(.5), 100, noticed);
                assertEquals(reason == TargetReason.CLOSEST_PLAYER, noticed.isCancelled(), reason.name());
                assertEquals(reason == TargetReason.CLOSEST_PLAYER, result.status() == SUCCESS, reason.name());
            }
            assertEquals(List.of(), f.told);
        }
    }

    // ------------------------------------------------------------------ lent to what evolution builds

    @Test void sevenAbilitiesLendWhatTheyDoAndACatalogWithoutOneLendsItNoLonger() throws Exception {
        try (var f = new Fixture()) {
            var names = f.registry.registrations().stream().filter(entry -> entry.liveEffect() instanceof Lendable lends && lends.lends())
                    .map(entry -> entry.template().id()).collect(Collectors.toCollection(TreeSet::new));
            assertEquals(new TreeSet<>(Set.of("survival.kindle", "survival.nurture", "engineering.stoke", "social.shepherds_call", "social.soothing_hand", "support.menders_touch", "sensing.night_eyes")), names);
            for (String id : names) assertEquals(id, f.registry.lender(id.substring(id.indexOf('.') + 1)).own().id());
            assertEquals(obtuseloot.abilities.sense.Sense.Reach.HOLDER, f.registry.lender("night_eyes").effect().reach());
            assertEquals(obtuseloot.abilities.sense.Sense.Reach.FOUND, f.registry.lender("kindle").effect().reach());
            assertEquals(obtuseloot.abilities.sense.Sense.Reach.FOUND, f.registry.lender("stoke").effect().reach());
            for (String creature : List.of("shepherds_call", "soothing_hand", "menders_touch"))
                assertEquals(obtuseloot.abilities.sense.Sense.Reach.CLICKED, f.registry.lender(creature).effect().reach(), creature);
            assertNull(f.registry.lender("twin_doors"), "not everything that acts lends");
            var without = new AbilityRegistry(f.registry.registrations().stream().filter(entry -> !entry.template().id().equals("survival.kindle")).toList());
            assertNull(without.lender("kindle"));
            assertNotNull(without.lender("nurture"));
        }
    }

    /** As the base ability: the same guards, the same words, its own cost, and nothing done before the sense has its turn. */
    @Test void aLentActAsksWhoeverGuardsTheGroundAndCostsWhatTheAbilityCosts() throws Exception {
        try (var f = new Fixture()) {
            var doing = f.lend("kindle", f.fire(Material.CAMPFIRE, false, false));
            assertEquals("lit the campfire", doing.done());
            assertEquals(60, doing.ticks());
            assertEquals(List.of("change", "BlockIgniteEvent"), f.asked);
            assertFalse(f.lit);
            doing.commit().run();
            assertTrue(f.lit);
            assertNull(f.lend("kindle", f.fire(Material.CAMPFIRE, true, false)), "burning already");
            assertNull(f.lend("kindle", f.holder), "a holder is nothing to light");
            f.allow = false;
            assertNull(f.lend("kindle", f.fire(Material.CAMPFIRE, false, false)), "refused");
        }
    }

    /** The click was let through for the block that was clicked. For any other block somebody has to be asked. */
    @Test void aLentActOnABlockThatWasNotClickedAsksWhoeverGuardsIt() throws Exception {
        try (var f = new Fixture()) {
            var oven = f.furnace(100, 50, 200);
            assertEquals("stoked the fire", f.lend("stoke", oven, f.rightClick(oven)).done());
            assertEquals(List.of(), f.asked, "the click itself was the question");
            var found = f.furnace(100, 50, 200);
            var doing = f.lend("stoke", found, f.rightClick(oven));
            assertEquals(List.of("use"), f.asked, "hurrying a fire is a use of the furnace");
            assertEquals(100, doing.ticks());
            f.allow = false;
            assertNull(f.lend("stoke", f.furnace(100, 50, 200), f.rightClick(oven)), "refused");
            assertNull(f.lend("stoke", f.furnace(0, 50, 200), f.rightClick(oven)), "nothing to do, and nobody is asked for nothing");
            assertEquals(List.of("use", "use"), f.asked);
        }
    }

    /** The click and the sneaking belong to the gesture, not to what it does. */
    @Test void aLentActNeedsNeitherTheClickNorTheSneaking() throws Exception {
        try (var f = new Fixture()) {
            var growing = f.lend("nurture", f.crop(Material.WHEAT, 3, 7));
            assertEquals("the wheat grows", growing.done());
            growing.commit().run();
            assertEquals(4, f.cropAge);
            assertNull(f.lend("nurture", f.crop(Material.WHEAT, 7, 7)));
            f.clear(); f.did.clear();
            var wolf = f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", true, "getTarget", f.holder);
            assertNull(f.lend("soothing_hand", wolf), "nobody clicked it");
            assertNull(f.lend("soothing_hand", wolf, f.click(f.creature("other", Wolf.class, EntityType.WOLF, 3, 0, "isAngry", true))), "another was clicked");
            var calm = f.lend("soothing_hand", wolf, f.click(wolf));
            assertEquals("calmed the wolf", calm.done());
            assertEquals(List.of(), f.did);
            calm.commit().run();
            f.sees("wolf.setAngry(false)");
            var tame = f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0, "isAngry", false);
            assertNull(f.lend("soothing_hand", tame, f.click(tame)));
            f.light = 12;
            assertNull(f.lend("night_eyes", f.holder), "light enough");
            f.light = 2;
            assertNull(f.lend("night_eyes", f.creature("wolf", Wolf.class, EntityType.WOLF, 2, 0)), "it is the holder who sees");
            var eyes = f.lend("night_eyes", f.holder);
            assertEquals("your eyes open to the dark", eyes.done());
            eyes.commit().run();
            f.sees("Holder gets night_vision");
        }
    }

    // ------------------------------------------------------------------ worn

    @ParameterizedTest @CsvSource({"mobility.sure_step, step_height, 0.5", "mobility.tide_runner, water_movement_efficiency, 0.33", "engineering.long_reach, block_interaction_range, 1",
            "stealth.soft_tread, sneaking_speed, 0.15", "survival.deep_lungs, oxygen_bonus, 1", "gathering.divers_pick, submerged_mining_speed, 0.4", "mobility.mire_walker, movement_efficiency, 0.5"})
    void aWornAbilityAddsToItsAttributeAndTakesOnlyItsOwnAwayAgain(String id, String attribute, double amount) throws Exception {
        try (var f = new Fixture()) {
            var theirs = new AttributeModifier(new NamespacedKey("other", "boots"), 2, AttributeModifier.Operation.ADD_NUMBER);
            var held = new ArrayList<>(List.of(theirs));
            f.attribute = f.fake("attribute", AttributeInstance.class, "getModifiers", held,
                    "addTransientModifier", when(args -> held.add((AttributeModifier) args[0])),
                    "removeModifier", when(args -> held.removeIf(one -> args[0] instanceof AttributeModifier gone ? one == gone : one.getKey().equals(args[0]))));
            var effect = f.registry.registrationById(id).passiveEffect();
            var item = f.item(.5);
            var contribution = effect.contribution(f.holder, item, f.definition(id));
            assertEquals(attribute, f.attributeAsked);
            assertEquals(amount, contribution.strength());
            var lease = contribution.apply().get();
            contribution.apply().get(); // what a server that stopped without warning left behind is not added to
            assertEquals(2, held.size());
            assertEquals(amount, held.get(1).getAmount());
            assertEquals(AttributeModifier.Operation.ADD_NUMBER, held.get(1).getOperation());
            lease.release();
            assertEquals(List.of(theirs), held);
            contribution.apply().get();
            effect.cleanupPlayer(f.holder);
            assertEquals(List.of(theirs), held);
            assertEquals(List.of(), f.did); // the base value, for one, was never set
            f.attribute = null;
            assertNull(effect.contribution(f.holder, item, f.definition(id)));
        }
    }

    static AbilityExecutionResult used(AbilityExecutionResult result) {
        assertEquals(SUCCESS, result.status(), () -> result.abilityId() + " " + result.suppressionReason());
        assertEquals(1, result.observedAmount());
        return result;
    }

    /** An item stack without the server behind it. */
    static final class Stack extends ItemStack {
        private final Material type; private int amount;
        Stack(Material type, int amount) { this.type = type; this.amount = amount; }
        @Override public Material getType() { return type; }
        @Override public int getAmount() { return amount; }
        @Override public void setAmount(int amount) { this.amount = amount; }
        @Override public boolean hasItemMeta() { return false; }
        @Override public ItemStack withType(Material other) { return new Stack(other, amount); }
        @Override public ItemStack asOne() { return new Stack(type, 1); }
        @Override public boolean isSimilar(ItemStack other) { return other != null && other.getType() == type; }
        @Override public ItemStack clone() { return new Stack(type, amount); }
        @Override public boolean equals(Object other) { return this == other; }
        @Override public int hashCode() { return System.identityHashCode(this); }
        @Override public String toString() { return amount + " " + type; }
    }

    /**
     * A world of stand-ins. One that is asked something it has no answer for fails the test; what it is told to do is
     * written to {@link #did} as "name.method(arguments)", and what a player is told to {@link #told}.
     */
    static final class Fixture implements AutoCloseable {
        static final UUID WORLD = new UUID(0, 1), HOLDER = new UUID(0, 2);
        final List<String> did = new ArrayList<>(), told = new ArrayList<>(), asked = new ArrayList<>();
        final Map<String, Object[]> last = new HashMap<>();
        /** {@code lying} is what lies where a creature fell. */
        final List<Entity> near = new ArrayList<>(), lying = new ArrayList<>();
        final List<Player> players = new ArrayList<>();
        /** What the block is that a place lies in, wherever no test block was put. */
        org.bukkit.Material standsOn = org.bukkit.Material.AIR;
        final Map<Object, ItemStack> pockets = new HashMap<>();
        final Deque<Runnable> later = new ArrayDeque<>();
        /**
         * {@code hold} keeps what was put off until {@link #settle}; {@code granted} is whether an effect takes; {@code allow}
         * whether other plugins agree. What whoever guards the ground is asked goes to {@link #asked} as the kind of the
         * question; what is asked by an event of its own goes there as the name of the event. {@code guards} answers for the
         * guards alone when a test wants them to differ from the rest.
         */
        java.util.function.BiPredicate<String, Object> guards = (kind, about) -> this.allow;
        boolean allow = true, granted = true, artifact, hold, online = true, sneaking, gliding, sprinting, blocking, arrowThere = true, lit, otherOpen, airborne;
        double health = 20;
        float pitch, fall;
        int food = 20, light, cropAge, creatures;
        Vector velocity = new Vector();
        Material ground = Material.AIR, doorType = Material.OAK_DOOR;
        GameMode mode = GameMode.SURVIVAL;
        AttributeInstance attribute;
        String attributeAsked;
        Event event;
        final DamageSource source = fake("source", DamageSource.class);
        final World world;
        final Player holder;
        final AbilityRegistry registry;
        final AbilityExecutor executor;
        private final Field serverField, settingsField;
        private final Object previousServer, previousSettings;

        Fixture() throws Exception {
            serverField = Bukkit.class.getDeclaredField("server"); serverField.setAccessible(true); previousServer = serverField.get(null);
            settingsField = RuntimeSettings.class.getDeclaredField("current"); settingsField.setAccessible(true); previousSettings = settingsField.get(null);
            RuntimeSettings.load(new YamlConfiguration());
            registry = new AbilityRegistry(new DeedServer() {
                @Override public boolean effect(LivingEntity on, String name, int ticks, int level) {
                    if (granted) { did.add(on + " gets " + name); last.put(on + " gets " + name, new Object[]{ticks, level}); }
                    return granted;
                }
                @Override public boolean has(LivingEntity on, String name) { return !granted; }
                @Override public boolean boost(Player player) { note(player + ".boost"); return true; }
                @Override public void later(Runnable task) { later.add(task); }
                @Override public boolean dive(Player player, Vector down, Runnable landed) { note(player + ".dive", down); later.add(landed); return true; }
                @Override public void shown(Player source, Location at, double tall, String particle, String shape, String sound, float pitch) { did.add("shown " + particle + " " + shape + " " + sound); }
                @Override public boolean allowed(Event about) { asked.add(about.getClass().getSimpleName()); return allow; }
                @Override public AttributeInstance attribute(Player player, String name) { attributeAsked = name; return attribute; }
                @Override public boolean artifact(ItemStack stack) { return artifact; }
                @Override public boolean food(ItemStack stack) { return stack.getType() == Material.BREAD; }
            });
            executor = new AbilityExecutor(registry);
            obtuseloot.protection.Wardens.set(new obtuseloot.protection.Wardens() {
                private boolean answer(String kind, Object about) { asked.add(kind); return guards.test(kind, about); }
                @Override public boolean mayBuild(Player actor, Block block) { return answer("build", block); }
                // Its own word, so that a test tells an act that changes a block from one that only asks whose ground it is.
                @Override public boolean mayChange(Player actor, Block block) { return answer("change", block); }
                @Override public boolean mayBreak(Player actor, Block block) { return answer("break", block); }
                @Override public boolean mayUse(Player actor, Block block) { return answer("use", block); }
                @Override public boolean mayTend(Player actor, Entity creature) { return answer("tend", creature); }
                @Override public boolean mayArrange(Player actor, Entity stand) { return answer("arrange", stand); }
                @Override public boolean mayHarm(Player actor, Entity target) { return answer("harm", target); }
                @Override public boolean mayEnter(Player actor, Location place) { return answer("enter", place); }
                @Override public boolean maySit(Player actor, Location place) { return answer("sit", place); }
                @Override public boolean mayLaunch(Player actor, Location place) { return answer("launch", place); }
            });
            world = fake("world", World.class, "getUID", WORLD, "getPlayers", players, "getEnvironment", World.Environment.NORMAL,
                    "isChunkLoaded", true, "getMaxHeight", 320, "getHighestBlockYAt", 319,
                    "getBlockAt", fake("the air at eye height", Block.class, "getLightLevel", now(() -> light), "getType", now(() -> standsOn), "isPassable", now(() -> standsOn == org.bukkit.Material.AIR)), "getNearbyEntities", lying,
                    "dropItem", when(args -> {
                        note("world.dropItem", args[1], args[0]);
                        var drop = fake("drop", Item.class);
                        @SuppressWarnings("unchecked") var with = (Consumer<Item>) args[2];
                        with.accept(drop);
                        return drop;
                    }));
            holder = creature("Holder", Player.class, EntityType.PLAYER, 0, 0, "getUniqueId", HOLDER, "hasPermission", true, "isOp", false,
                    "getLocation", now(() -> new Location(world, 0, 64, 0, 0, pitch)), "getEyeLocation", now(() -> new Location(world, 0, 65.6, 0, 0, pitch)),
                    "isOnline", now(() -> online), "isOnGround", now(() -> !airborne), "getFallDistance", now(() -> fall), "isSneaking", now(() -> sneaking), "isGliding", now(() -> gliding), "isSprinting", now(() -> sprinting),
                    "isSwimming", false, "isFlying", false, "isInsideVehicle", false, "canSee", true, "isBlocking", now(() -> blocking), "getHealth", now(() -> health),
                    "getFoodLevel", now(() -> food), "getGameMode", now(() -> mode), "getVelocity", now(() -> velocity.clone()), "getMaximumAir", 300,
                    "getStatistic", 1000, "collidesAt", false, "getNearbyEntities", near, "getInventory", fake("pockets", PlayerInventory.class, "getItemInMainHand", new Stack(Material.DIAMOND_AXE, 1),
                            "getContents", now(() -> { var all = new ItemStack[41]; pockets.forEach((slot, stack) -> { if (slot instanceof Integer index) all[index] = stack; }); return all; }),
                            "first", when(args -> pockets.entrySet().stream().filter(slot -> slot.getKey() instanceof Integer && slot.getValue().getType() == args[0])
                                    .map(Map.Entry::getKey).findFirst().orElse(-1)),
                            "getItem", when(args -> pockets.get(args[0])),
                            "setItem", when(args -> { note("pockets.setItem", args); return args[1] == null ? pockets.remove(args[0]) : pockets.put(args[0], (ItemStack) args[1]); })));
            players.add(holder);
            serverField.set(null, fake("server", Server.class, "isPrimaryThread", true, "getPlayer", holder, "getSpawnRadius", 0));
        }
        @Override public void close() throws Exception {
            obtuseloot.protection.Wardens.set(obtuseloot.protection.Wardens.NONE);
            serverField.set(null, previousServer); settingsField.set(null, previousSettings);
        }

        // ---- running

        Artifact item(double gene) {
            var item = new Artifact(HOLDER, EquipmentArchetype.DIAMOND_AXE);
            item.setArtifactStorageKey(ArtifactStorageKeys.create()); item.setArtifactSeed(19);
            var traits = new EnumMap<GenomeTrait, Double>(GenomeTrait.class);
            for (var trait : GenomeTrait.values()) traits.put(trait, gene);
            item.setGenome(new ArtifactGenome(19, traits));
            return item;
        }
        AbilityDefinition definition(String id) {
            var t = registry.templateById(id);
            return new AbilityDefinition(t.id(), t.name(), t.family(), t.trigger(), t.mechanic(), t.effectPattern(),
                    "", "", "", "", "", List.of(), List.of(), t.metadata(), "1", "2", "3", "4", "5");
        }
        AbilityExecutionResult run(String id, Artifact item, long tick, Event about) {
            event = about;
            var definition = definition(id);
            var result = executor.execute(definition, new AbilityEventContext(definition.trigger(), item, item.getItemReputation(), 1, "deeds",
                    AbilityRuntimeContext.intentional(AbilitySource.OTHER), about, true, new WorldPosition(WORLD, 0, 0)).withGameTick(tick), 1);
            if (!hold) settle();
            return result;
        }
        /** What an evolved ability would get from the base ability of that name for this block, creature or holder. */
        obtuseloot.abilities.sense.Sense.Act lend(String name, Object thing) { return lend(name, thing, null); }
        /** {@code click}: what the holder clicked to ask for it, if anything. */
        obtuseloot.abilities.sense.Sense.Act lend(String name, Object thing, Event click) {
            var lender = registry.lender(name);
            var item = item(.5);
            var context = new AbilityEventContext(click instanceof PlayerInteractEntityEvent ? AbilityTrigger.ON_ENTITY_INSPECT : click == null ? AbilityTrigger.ON_WORLD_SCAN : AbilityTrigger.ON_BLOCK_INSPECT,
                    item, item.getItemReputation(), 1, "deeds", AbilityRuntimeContext.passive(AbilitySource.OTHER), click, true, new WorldPosition(WORLD, 0, 0)).withGameTick(100);
            return lender.effect().lend(lender.own(), context, holder, new obtuseloot.abilities.sense.Thing("thing", "thing", new TreeMap<>(), 0, 64, 0), thing);
        }
        /** The game has finished with the event. */
        void settle() { while (!later.isEmpty()) later.poll().run(); }
        /** Takes the last scene away; what was done stays on record. */
        void clear() { near.clear(); lying.clear(); players.clear(); players.add(holder); pockets.clear(); asked.clear(); }

        // ---- reading the record

        void note(String what, Object... args) { did.add(what + "(" + (args == null ? "" : show(args)) + ")"); last.put(what, args); }
        static String show(Object value) {
            return switch (value) {
                case null -> "null";
                case Object[] many -> Arrays.stream(many).map(Fixture::show).collect(Collectors.joining(", "));
                case Location at -> "@" + at.getBlockX() + "," + at.getBlockY() + "," + at.getBlockZ();
                case Double whole when whole == Math.rint(whole) -> String.valueOf(whole.longValue());
                default -> String.valueOf(value);
            };
        }
        void sees(String... starts) {
            for (String start : starts) assertTrue(did.stream().anyMatch(line -> line.startsWith(start)), () -> start + " is not among " + did);
        }
        long count(String start) { return did.stream().filter(line -> line.startsWith(start)).count(); }
        double number(String what) { assertTrue(last.containsKey(what), () -> what + " is not among " + did); return ((Number) last.get(what)[0]).doubleValue(); }
        Vector vector(String what) { assertTrue(last.containsKey(what), () -> what + " is not among " + did); return (Vector) last.get(what)[0]; }
        /** What the damage at hand still does. */
        double harm() { var hurt = (EntityDamageEvent) event; return hurt.isCancelled() ? 0 : hurt.getFinalDamage(); }

        // ---- stand-ins

        <T> T fake(String name, Class<T> type, Object... pairs) {
            var answers = new HashMap<String, Object>();
            for (int i = 0; i < pairs.length; i += 2) answers.put((String) pairs[i], pairs[i + 1]);
            return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
                String call = method.getName();
                if (call.equals("equals")) return proxy == args[0];
                if (call.equals("hashCode")) return System.identityHashCode(proxy);
                if (call.equals("toString")) return name;
                if (answers.containsKey(call)) {
                    Object answer = answers.get(call);
                    return fit(answer instanceof Answer given ? given.to(args) : answer instanceof Now given ? given.value() : answer, method.getReturnType());
                }
                if (call.equals("sendActionBar") || call.equals("sendMessage")) { told.add(name + ": " + String.valueOf(args[0]).replaceAll("§.", "")); return null; }
                if (method.getReturnType() == void.class) { note(name + "." + call, args); return null; }
                throw new AssertionError("Unexpected API access: " + name + "." + call);
            }));
        }
        /** Lets a test write 100 where the game wants a short or a byte. */
        private static Object fit(Object answer, Class<?> wanted) {
            if (wanted == void.class) return null;
            if (!(answer instanceof Number number)) return answer;
            if (wanted == byte.class) return number.byteValue();
            if (wanted == short.class) return number.shortValue();
            if (wanted == int.class) return number.intValue();
            if (wanted == float.class) return number.floatValue();
            if (wanted == double.class) return number.doubleValue();
            return answer;
        }
        Answer noted(String what, Object result) { return args -> { note(what, args); return result; }; }
        private static Object[] with(Object[] first, Object[] more) {
            var all = Arrays.copyOf(first, first.length + more.length);
            System.arraycopy(more, 0, all, first.length, more.length);
            return all;
        }
        /** Alive, well, after nobody and in the holder's world unless {@code more} says otherwise. */
        <T extends Entity> T creature(String name, Class<T> type, EntityType kind, double x, double z, Object... more) {
            return fake(name, type, with(new Object[]{"getType", kind, "getUniqueId", new UUID(7, ++creatures), "getName", name, "getWorld", world, "isValid", true,
                    "isDead", false, "isOnline", true, "getLocation", now(() -> new Location(world, x, 64, z)), "getHealth", 20.0, "getMaxHealth", 20.0,
                    "isGlowing", false, "getTarget", null, "isLeashed", false, "getFoodLevel", 20, "getGameMode", GameMode.SURVIVAL, "isInvisible", false,
                    "hasMetadata", false, "getTicksLived", 1, "getNearbyEntities", List.of()}, more));
        }
        Player player(String name, double x, double z, Object... more) { return creature(name, Player.class, EntityType.PLAYER, x, z, more); }
        <T extends Entity> T pet(String name, Class<T> type, EntityType kind, Player owner, boolean sitting, Object... more) {
            // It sits or stands as it was last told to, unless another plugin will not have it (stubborn).
            boolean[] sits = {sitting};
            return creature(name, type, kind, 2, 0, with(new Object[]{"isTamed", true, "getOwnerUniqueId", owner.getUniqueId(), "isSitting", now(() -> sits[0]),
                    "setSitting", when(args -> { note(name + ".setSitting", args); if (!stubborn.contains(name)) sits[0] = (boolean) args[0]; return null; })}, more));
        }
        final java.util.Set<String> stubborn = new java.util.HashSet<>();
        /** A creature that can be sent somewhere. */
        <T extends Entity> T walker(String name, Class<T> type, EntityType kind, Object... more) {
            return creature(name, type, kind, 2, 0, with(new Object[]{"getPathfinder", fake(name + " path", Pathfinder.class, "moveTo", noted(name + " comes", true))}, more));
        }
        void around(Entity... those) { near.addAll(List.of(those)); }
        PlayerInventory bag(int firstEmpty) { return fake("bag", PlayerInventory.class, "firstEmpty", firstEmpty, "addItem", noted("bag.addItem", new HashMap<>())); }
        AbstractArrow arrow(Class<? extends AbstractArrow> type, double x, AbstractArrow.PickupStatus pickup) {
            return creature("arrow", type, EntityType.ARROW, x, 0, "getPickupStatus", pickup, "getItemStack", new Stack(Material.ARROW, 1), "isValid", now(() -> arrowThere));
        }
        Item dropped(String name, Material type, int amount, Object... more) {
            ItemStack[] lying = {new Stack(type, amount)};
            return creature(name, Item.class, EntityType.ITEM, 5, 0, with(new Object[]{"getItemStack", now(() -> lying[0]), "teleport", noted(name + ".teleport", true),
                    "setItemStack", when(args -> { note(name + ".setItemStack", args); return lying[0] = (ItemStack) args[0]; })}, more));
        }
        Block block(String name, Material type, int x, int z, Object... more) {
            return fake(name, Block.class, with(new Object[]{"getType", type, "getX", x, "getY", 64, "getZ", z, "getWorld", world,
                    "getLocation", now(() -> new Location(world, x, 64, z)), "getState", now(() -> fake(name + " as it is", BlockState.class)),
                    "getRelative", now(() -> fake("beneath " + name, Block.class))}, more));
        }
        Block fire(Material type, boolean burning, boolean wet) {
            lit = burning;
            return block("fire", type, 0, 0, "setBlockData", when(args -> { note("fire.setBlockData"); return lit = ((Lightable) args[0]).isLit(); }),
                    "getBlockData", now(() -> {
                        boolean[] flame = {lit}; // a copy, as the game hands out: only setBlockData reaches the world
                        return fake("flame", Candle.class, "isLit", now(() -> flame[0]), "setLit", when(args -> flame[0] = (boolean) args[0]), "isWaterlogged", wet);
                    }));
        }
        Block crop(Material type, int age, int stages) {
            cropAge = age;
            BlockData[] next = new BlockData[1];
            return block("crop", type, 0, 0, "getBlockData", now(() -> stage(cropAge, stages)), "getState", now(() -> fake("crop as it was", BlockState.class,
                    "setBlockData", when(args -> next[0] = (BlockData) args[0]),
                    "update", when(args -> { note("crop.update"); cropAge = ((org.bukkit.block.data.Ageable) next[0]).getAge(); return true; }))));
        }
        private org.bukkit.block.data.Ageable stage(int age, int stages) {
            int[] at = {age};
            return fake("stage", org.bukkit.block.data.Ageable.class, "getAge", now(() -> at[0]), "getMaximumAge", stages,
                    "setAge", when(args -> at[0] = (int) args[0]), "clone", now(() -> stage(at[0], stages)));
        }
        /** The clicked wing as the game left it, and its partner on {@code side}, if there is one. */
        Block doors(BlockFace facing, Door.Hinge hinge, BlockFace side, boolean open, boolean partnerOpen) {
            otherOpen = partnerOpen;
            var partner = block("other wing", Material.OAK_DOOR, 1, 0, "getBlockData", now(() -> wing(facing, hinge == Door.Hinge.LEFT ? Door.Hinge.RIGHT : Door.Hinge.LEFT, otherOpen)),
                    "setBlockData", when(args -> { note("other wing.setBlockData"); return otherOpen = ((Door) args[0]).isOpen(); }));
            var nothing = block("air", Material.AIR, 0, 0, "getBlockData", fake("air", BlockData.class));
            return block("wing", doorType, 0, 0, "getBlockData", now(() -> wing(facing, hinge, open)), "getRelative", when(args -> args[0] == side ? partner : nothing));
        }
        private Door wing(BlockFace facing, Door.Hinge hinge, boolean open) {
            boolean[] is = {open};
            return fake("door", Door.class, "getHalf", Bisected.Half.BOTTOM, "getFacing", facing, "getHinge", hinge, "isOpen", now(() -> is[0]),
                    "setOpen", when(args -> is[0] = (boolean) args[0]));
        }
        Block furnace(int burning, int cooked, int needed) {
            return block("oven", Material.FURNACE, 0, 0, "getState", now(() -> fake("furnace", Furnace.class, "getBurnTime", burning, "getCookTime", cooked,
                    "getCookTimeTotal", needed, "update", noted("furnace.update", true))));
        }

        // ---- what happens

        EntityDamageEvent hurt(DamageCause cause, double damage) { return new EntityDamageEvent(holder, cause, source, damage); }
        EntityDamageByEntityEvent strike(LivingEntity target) { return new EntityDamageByEntityEvent(holder, target, DamageCause.ENTITY_ATTACK, source, 3); }
        /** A blow of five that the shield took all of. */
        EntityDamageByEntityEvent blocked(Entity attacker) {
            var none = Functions.<Double>constant(-0.0);
            return new EntityDamageByEntityEvent(attacker, holder, DamageCause.ENTITY_ATTACK, source,
                    new EnumMap<>(Map.of(DamageModifier.BASE, 5.0, DamageModifier.BLOCKING, -5.0)),
                    new EnumMap<>(Map.of(DamageModifier.BASE, none, DamageModifier.BLOCKING, none)), false);
        }
        EntityDeathEvent death(double x, ItemStack... drops) {
            return new EntityDeathEvent(creature("slain", Zombie.class, EntityType.ZOMBIE, x, 0), source, new ArrayList<>(List.of(drops)));
        }
        ProjectileHitEvent shot(Projectile arrow) { return new ProjectileHitEvent(arrow, null, block("wall", Material.STONE, 5, 0), BlockFace.WEST); }
        /** The holder has just broken a block of {@code was} that stood on {@code under}, at 5,64,0. */
        BlockDropItemEvent broke(Material was, Material under, Item... drops) {
            ground = Material.AIR;
            var spot = block("spot", null, 5, 0, "getType", now(() -> ground), "isEmpty", now(() -> ground == Material.AIR), "getRelative", block("under", under, 5, 0), "setType", when(args -> ground = (Material) args[0]),
                    "getState", now(() -> {
                        Material then = ground;
                        return fake("spot as it was", BlockState.class, "getType", then, "update", when(args -> { ground = then; return true; }));
                    }));
            return new BlockDropItemEvent(spot, fake("what stood there", BlockState.class, "getType", was), holder, new ArrayList<>(List.of(drops)));
        }
        PlayerItemConsumeEvent meal() { return new PlayerItemConsumeEvent(holder, new Stack(Material.BREAD, 1), EquipmentSlot.HAND); }
        EntityBreedEvent bred(LivingEntity child) {
            return new EntityBreedEvent(child, creature("bystander mother", Cow.class, EntityType.COW, 2, 1), creature("bystander father", Cow.class, EntityType.COW, 2, -1), holder, null, 0);
        }
        PlayerInteractEntityEvent click(Entity clicked) { return new PlayerInteractEntityEvent(holder, clicked, EquipmentSlot.HAND); }
        PlayerInteractEvent rightClick(Block block) { return new PlayerInteractEvent(holder, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND); }
        /** A step has no hand. */
        PlayerInteractEvent tread(Material on) { return new PlayerInteractEvent(holder, Action.PHYSICAL, null, block("soil", on, 0, 0), BlockFace.SELF, null); }
        PlayerToggleSneakEvent sneak(boolean down) { return new PlayerToggleSneakEvent(holder, down); }
        EntityTargetLivingEntityEvent noticed(EntityType kind, TargetReason why) { return new EntityTargetLivingEntityEvent(creature("watcher", Mob.class, kind, 3, 0), holder, why); }
    }
}
