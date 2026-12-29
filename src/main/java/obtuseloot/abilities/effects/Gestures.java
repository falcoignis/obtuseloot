package obtuseloot.abilities.effects;

import obtuseloot.abilities.AbilityDefinition;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.AbilityOutcomeType;
import obtuseloot.abilities.LiveAbilityEffect;
import obtuseloot.abilities.sense.Thing;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Furnace;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.block.data.type.Door;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.PigZombie;
import org.bukkit.entity.Player;
import org.bukkit.entity.Sittable;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Wolf;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** What a right-click with the item in hand does to the creature, player or block clicked. */
public final class Gestures {
    private Gestures() { }

    private abstract static class OnCreature extends Deed {
        OnCreature(DeedServer server, String key, double output, long recovery) { super(server, key, output, recovery); }
        static Entity clicked(AbilityEventContext context) {
            return context.liveEvent() instanceof PlayerInteractEntityEvent event && event.getRightClicked().isValid() && !event.getRightClicked().isDead() ? event.getRightClicked() : null;
        }
        @Override public boolean applicable(AbilityEventContext context) { return clicked(context) != null && fits(clicked(context), context); }
        abstract boolean fits(Entity clicked, AbilityEventContext context);
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var clicked = clicked(context);
            return clicked == null || !clicked.getWorld().equals(player.getWorld()) || !fits(clicked, context) ? null : act(definition, context, player, clicked, output);
        }
        abstract Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output);
        /** Only to the creature that was clicked: that click is all that asks whoever guards it. */
        @Override public obtuseloot.abilities.sense.Sense.Reach reach() { return obtuseloot.abilities.sense.Sense.Reach.CLICKED; }
        @Override public obtuseloot.abilities.sense.Sense.Act lend(AbilityDefinition own, AbilityEventContext context, Player player, Thing at, Object thing) {
            return !lends() || !(thing instanceof Entity entity) || entity != clicked(context) || !entity.getWorld().equals(player.getWorld()) || !fits(entity, context) ? null
                    : lent(own, at, act(own, context, player, entity, setOutput()));
        }
    }

    private static boolean ownPet(Entity entity, Player player) {
        return entity instanceof Tameable pet && pet.isTamed() && player.getUniqueId().equals(pet.getOwnerUniqueId());
    }

    /** Clicking a farm animal calls the others of its kind around it to the holder. */
    public static LiveAbilityEffect shepherdsCall(DeedServer server) {
        return new OnCreature(server, "shepherds-call", 4, 100) {
            @Override public boolean lends() { return true; }
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Animals; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                double reach = 4 + 2 * output;
                var flock = new ArrayList<Mob>(List.of((Mob) clicked));
                for (Entity near : clicked.getNearbyEntities(reach, 4, reach)) if (near instanceof Mob mob && near.getType() == clicked.getType() && !mob.isLeashed()) flock.add(mob);
                if (flock.size() < 2) return null; // nobody else to call
                // The click asked for the animal that was clicked. Whoever guards each of the others is asked, and one that may
                // not be called stays where it is. One that stands here already is asked about as well: it is held in its
                // place as long as the others walk. With nobody left to call, nothing was done.
                // Where nobody would come, nobody is troubled with a question.
                if (flock.stream().noneMatch(mob -> comes(mob, player))) return null;
                var free = flock.stream().filter(mob -> mob == clicked || mayTend(player, mob)).toList();
                if (free.size() < flock.size()) {
                    flock.retainAll(free);
                    if (flock.stream().noneMatch(mob -> mob != clicked && comes(mob, player))) return null;
                }
                // A pet that was told to sit stays, and whoever is here already has nowhere to come to.
                int coming = (int) flock.stream().filter(mob -> away(mob, player) && !(mob instanceof org.bukkit.entity.Sittable pet && pet.isSitting())).count();
                if (coming == 0) return null;
                return did(definition, count(coming, words(clicked.getType().name()) + " comes", many(words(clicked.getType().name())) + " come") + " to you",
                        clicked.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.WORLD_INTERACTION,
                        () -> {
                            // Long enough for the farthest to walk here: about ten ticks a block at this pace, and two seconds over.
                            // Those already here are held as long, so that none of them walks into the way of one still coming.
                            int ticks = 0;
                            for (Mob mob : flock) if (mob.isValid() && away(mob, player)) ticks = Math.max(ticks, lasting(mob, player));
                            for (Mob mob : flock) if (mob.isValid() && mob.getWorld().equals(player.getWorld()) && !(mob instanceof org.bukkit.entity.Sittable pet && pet.isSitting()))
                                server.summon(mob, player, 1.2, ticks);
                        });
            }
            private static int lasting(Mob mob, Player player) { return Math.min(240, 40 + (int) Math.ceil(10 * mob.getLocation().distance(player.getLocation()))); }
            private static boolean away(Mob mob, Player player) { return mob.getWorld().equals(player.getWorld()) && mob.getLocation().distanceSquared(player.getLocation()) > 9; }
            private static boolean comes(Mob mob, Player player) { return away(mob, player) && !(mob instanceof org.bukkit.entity.Sittable pet && pet.isSitting()); }
        };
    }

    private static boolean angry(Entity entity) {
        return entity instanceof Mob mob && (mob.getTarget() != null || mob instanceof Wolf wolf && wolf.isAngry() || mob instanceof Bee bee && bee.getAnger() > 0
                || mob instanceof PigZombie piglin && piglin.isAngry());
    }
    /** The creatures whose anger the game lets a plugin take away for good. A golem or a bear would be angry again at once. */
    private static final Set<String> TEMPERED = Set.of("WOLF", "BEE", "ZOMBIFIED_PIGLIN");

    /** Clicking an angry wolf, bee or zombified piglin calms it. */
    public static LiveAbilityEffect soothingHand(DeedServer server) {
        return new OnCreature(server, "soothing-hand", 1, 200) {
            @Override public boolean lends() { return true; }
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return TEMPERED.contains(clicked.getType().name()) && angry(clicked); }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                // A wolf may be somebody's guard: whoever keeps it is asked before its anger is taken away.
                if (!mayTend(player, clicked)) return null;
                return did(definition, "calmed " + named(clicked), clicked.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.WORLD_INTERACTION, () -> {
                    ((Mob) clicked).setTarget(null);
                    if (clicked instanceof Wolf wolf) wolf.setAngry(false);
                    if (clicked instanceof Bee bee) bee.setAnger(0);
                    if (clicked instanceof PigZombie piglin) piglin.setAngry(false);
                });
            }
        };
    }

    /** Clicking a hurt player or one of the holder's own animals gives them some of the holder's health. */
    public static LiveAbilityEffect mendersTouch(DeedServer server) {
        return new OnCreature(server, "menders-touch", 4, 100) {
            @Override public boolean lends() { return true; }
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Player || clicked instanceof Tameable; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                if (!(clicked instanceof Player) && !ownPet(clicked, player)) return null;
                var hurt = (LivingEntity) clicked;
                double given = Math.floor(Math.min(output, Math.min(hurt.getMaxHealth() - hurt.getHealth(), player.getHealth() - 2)));
                if (given < 1) return null;
                return did(definition, "gave " + count((int) given, "point", "points") + " of your health to " + named(hurt), hurt.getUniqueId() + ":" + context.gameTick(),
                        AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                            player.setHealth(player.getHealth() - given);
                            hurt.heal(given);
                            if (hurt instanceof Player other) obtuseloot.integrations.StateLine.send(other, chat(definition.name() + ": " + player.getName() + " gave you some of their health"));
                        });
            }
        };
    }

    /** Sneaking and clicking a player hands them one of what the holder's other hand holds. */
    public static LiveAbilityEffect openHand(DeedServer server) {
        return new OnCreature(server, "open-hand", 1, 20) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) {
                return clicked instanceof Player && ((PlayerInteractEntityEvent) context.liveEvent()).getPlayer().isSneaking();
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                var other = (Player) clicked;
                var from = ((PlayerInteractEntityEvent) context.liveEvent()).getHand() == EquipmentSlot.HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND;
                var held = player.getInventory().getItem(from);
                // Somebody a plugin plays is nobody to give to.
                if (held == null || held.getType() == Material.AIR || held.getAmount() < 1 || server.artifact(held) || other.hasMetadata("NPC")) return null;
                String what = words(held.getType().name());
                return did(definition, "gave " + what + " to " + other.getName(), other.getUniqueId() + ":" + context.gameTick(), AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                    // Laid at their feet for them alone, so that they take it up as they take up anything, and whatever
                    // decides what a player may pick up decides this too.
                    var gift = held.asOne();
                    held.setAmount(held.getAmount() - 1);
                    player.getInventory().setItem(from, held.getAmount() > 0 ? held : null);
                    other.getWorld().dropItem(other.getLocation(), gift, item -> { item.setOwner(other.getUniqueId()); item.setPickupDelay(0); });
                    obtuseloot.integrations.StateLine.send(other, chat(definition.name() + ": " + player.getName() + " gave you " + what));
                });
            }
        };
    }

    private static final java.util.Map<Entity, Boolean> SAT = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /**
     * To be told of a click on a creature before the game acts on it. The game takes an order to sit at once, but the
     * animal sits down some ticks later, so afterwards nothing says what it was told except what it did before.
     */
    public static void clicked(Entity entity) { if (entity instanceof Sittable pet) SAT.put(entity, pet.isSitting()); }
    /** Whether a pet its owner has just clicked is to sit now: the other thing than it did before. */
    public static boolean told(Sittable pet) {
        Boolean before = SAT.get((Entity) pet);
        return before == null ? pet.isSitting() : !before;
    }

    /**
     * The pet sits or gets up. Where another plugin will not have it ({@link io.papermc.paper.event.entity.EntityToggleSitEvent}),
     * the server has given the order all the same: the animal would stand where it is and follow nobody, until it is
     * told again. So it is ordered to do as it does.
     */
    private static void settle(Sittable pet, boolean sit) {
        pet.setSitting(sit);
        if (pet.isSitting() != sit) pet.setSitting(!sit);
    }

    /** Telling one of the holder's animals to sit or stand tells all of them nearby. */
    public static LiveAbilityEffect packOrder(DeedServer server) {
        return new OnCreature(server, "pack-order", 2, 40) {
            @Override boolean fits(Entity clicked, AbilityEventContext context) { return clicked instanceof Sittable && clicked instanceof Tameable pet && pet.isTamed(); }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Entity clicked, double output) {
                if (!ownPet(clicked, player)) return null;
                boolean sit = told((Sittable) clicked);
                double reach = 8 + 2 * output;
                var pack = clicked.getNearbyEntities(reach, 4, reach).stream().filter(near -> near instanceof Sittable other && other.isSitting() != sit && ownPet(near, player)).toList();
                if (pack.isEmpty()) return null;
                return did(definition, (sit ? count(pack.size(), "more companion sits down", "more companions sit down") : count(pack.size(), "more companion stands up", "more companions stand up")), clicked.getUniqueId() + ":" + context.gameTick(),
                        AbilityOutcomeType.WORLD_INTERACTION, () -> pack.forEach(pet -> settle((Sittable) pet, sit)));
            }
        };
    }

    // ------------------------------------------------------------------ blocks

    private abstract static class OnBlock extends Deed {
        OnBlock(DeedServer server, String key, double output, long recovery, boolean quiet) { super(server, key, output, recovery, quiet); }
        static Block clicked(AbilityEventContext context) {
            return context.liveEvent() instanceof PlayerInteractEvent event && event.getAction() == Action.RIGHT_CLICK_BLOCK ? event.getClickedBlock() : null;
        }
        @Override public boolean applicable(AbilityEventContext context) { return clicked(context) != null && fits(clicked(context), ((PlayerInteractEvent) context.liveEvent()).getPlayer()); }
        abstract boolean fits(Block block, Player player);
        /** Whether the block is one for this, whatever the holder does at the moment. */
        boolean suits(Block block, Player player) { return fits(block, player); }
        /** Whether {@link #act} itself asks whoever guards the block. */
        boolean asks() { return false; }
        /** Asked for a block nobody clicked, by an ability that does not ask of itself. Changing it is the stricter question. */
        boolean may(Player player, Block block) { return mayBuild(player, block); }
        @Override public obtuseloot.abilities.sense.Sense.Act lend(AbilityDefinition own, AbilityEventContext context, Player player, Thing at, Object thing) {
            if (!lends() || !(thing instanceof Block block) || !block.getWorld().equals(player.getWorld()) || !suits(block, player)) return null;
            var doing = act(own, context, player, block, setOutput());
            // The click was let through for the block that was clicked. For any other block somebody has to be asked.
            return doing == null || !asks() && !block.equals(clicked(context)) && !may(player, block) ? null : lent(own, at, doing);
        }
        @Override protected final Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
            var block = clicked(context);
            return block == null || !block.getWorld().equals(player.getWorld()) || !fits(block, player) ? null : act(definition, context, player, block, output);
        }
        abstract Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output);
    }

    /** Clicking an unlit campfire or candle lights it, as flint and steel would. */
    public static LiveAbilityEffect kindle(DeedServer server) {
        return new OnBlock(server, "kindle", 1, 60, false) {
            @Override public boolean lends() { return true; }
            @Override boolean asks() { return true; }
            @Override boolean fits(Block block, Player player) {
                String type = block.getType().name();
                return (type.endsWith("CAMPFIRE") || type.endsWith("CANDLE")) && block.getBlockData() instanceof Lightable flame && !flame.isLit()
                        && !(block.getBlockData() instanceof Waterlogged wet && wet.isWaterlogged());
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                if (!mayBuild(player, block) || !server.allowed(new BlockIgniteEvent(block, BlockIgniteEvent.IgniteCause.FLINT_AND_STEEL, player))) return null;
                return did(definition, context, "lit the " + words(block.getType().name()), () -> {
                    if (block.getBlockData() instanceof Lightable flame) { flame.setLit(true); block.setBlockData(flame); }
                });
            }
        };
    }

    private static final Set<Material> TENDED = EnumSet.of(Material.WHEAT, Material.CARROTS, Material.POTATOES, Material.BEETROOTS, Material.NETHER_WART,
            Material.COCOA, Material.SWEET_BERRY_BUSH, Material.MELON_STEM, Material.PUMPKIN_STEM, Material.TORCHFLOWER_CROP);

    /** Sneaking and clicking a growing plant brings it one stage on, for a little of the holder's own food. */
    public static LiveAbilityEffect nurture(DeedServer server) {
        return new OnBlock(server, "nurture", 1, 40, false) {
            @Override public boolean lends() { return true; }
            @Override boolean asks() { return true; }
            @Override boolean fits(Block block, Player player) { return player.isSneaking() && suits(block, player); }
            @Override boolean suits(Block block, Player player) {
                return TENDED.contains(block.getType()) && block.getBlockData() instanceof Ageable plant && plant.getAge() < plant.getMaximumAge();
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                boolean fed = player.getGameMode() == GameMode.CREATIVE;
                if (!fed && player.getFoodLevel() < 2) return null;
                var grown = (Ageable) block.getBlockData().clone();
                grown.setAge(grown.getAge() + 1);
                var state = block.getState();
                state.setBlockData(grown);
                // As bone meal: that event names the player, so whatever guards the field can refuse them. A guard may refuse
                // by taking the block out of the list in place of cancelling, as WorldGuard does, so the list can be changed
                // and is looked at afterwards.
                var grows = new ArrayList<org.bukkit.block.BlockState>(List.of(state));
                if (!mayBuild(player, block) || !server.allowed(new org.bukkit.event.block.BlockFertilizeEvent(block, player, grows)) || !grows.contains(state)) return null;
                return did(definition, context, "the " + words(block.getType().name()) + " grows", () -> {
                    state.update(true);
                    if (!fed) player.setFoodLevel(player.getFoodLevel() - 1);
                });
            }
        };
    }

    private static BlockFace rightOf(BlockFace facing) {
        return switch (facing) { case NORTH -> BlockFace.EAST; case EAST -> BlockFace.SOUTH; case SOUTH -> BlockFace.WEST; default -> BlockFace.NORTH; };
    }

    /** Opening or closing one wing of a double door moves the other with it. The game has moved the clicked wing already. */
    public static LiveAbilityEffect twinDoors(DeedServer server) {
        return new OnBlock(server, "twin-doors", 1, 0, true) {
            @Override boolean fits(Block block, Player player) { return block.getBlockData() instanceof Door && block.getType() != Material.IRON_DOOR; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                var foot = ((Door) block.getBlockData()).getHalf() == org.bukkit.block.data.Bisected.Half.TOP ? block.getRelative(BlockFace.DOWN) : block;
                if (!(foot.getBlockData() instanceof Door wing)) return null;
                var side = wing.getHinge() == Door.Hinge.LEFT ? rightOf(wing.getFacing()) : rightOf(wing.getFacing()).getOppositeFace();
                var beside = foot.getRelative(side);
                if (beside.getType() == Material.IRON_DOOR || !(beside.getBlockData() instanceof Door other) || other.getFacing() != wing.getFacing()
                        || other.getHinge() == wing.getHinge() || other.isOpen() == wing.isOpen()) return null;
                // The click opened the wing that was clicked. The other one may stand on somebody else's ground.
                if (!mayUse(player, beside)) return null;
                boolean open = wing.isOpen();
                return did(definition, "both wings " + (open ? "open" : "close"), foot.getX() + "," + foot.getY() + "," + foot.getZ(),
                        AbilityOutcomeType.WORLD_INTERACTION, () -> { other.setOpen(open); beside.setBlockData(other); });
            }
        };
    }

    /** Ringing a bell tells every player around where it rang and who rang it. */
    public static LiveAbilityEffect townCrier(DeedServer server) {
        return new OnBlock(server, "town-crier", 3, 200, false) {
            @Override boolean fits(Block block, Player player) { return block.getType() == Material.BELL; }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                double reach = 8 * output;
                var hearers = block.getWorld().getPlayers().stream().filter(other -> !other.equals(player) && seen(player, other)
                        && other.getLocation().distanceSquared(block.getLocation()) <= reach * reach).toList();
                if (hearers.isEmpty()) return null;
                return did(definition, "the bell is heard", block.getX() + "," + block.getY() + "," + block.getZ() + ":" + context.gameTick(),
                        AbilityOutcomeType.SOCIAL_SIGNAL, () -> {
                            // A click on the wrong part of a bell does not ring it. The message says it rang, so it does.
                            if (block.getState() instanceof org.bukkit.block.Bell bell && !bell.isShaking()) bell.ring(player);
                            for (Player hearer : hearers) {
                                var at = hearer.getLocation();
                                String way = Thing.way(block.getX() + .5 - at.getX(), block.getY() - at.getY(), block.getZ() + .5 - at.getZ());
                                obtuseloot.integrations.StateLine.send(hearer, chat(String.format(Locale.ROOT, "%s: %s rings the bell%s", definition.name(), player.getName(), way.isEmpty() ? " beside you" : " " + way)));
                            }
                        });
            }
        };
    }

    /** Clicking a burning furnace hurries what is cooking in it. */
    public static LiveAbilityEffect stoke(DeedServer server) {
        return new OnBlock(server, "stoke", 3, 100, false) {
            @Override public boolean lends() { return true; }
            // Hurrying a fire takes nothing out and puts nothing in: it is a use of the furnace, as opening it is.
            @Override boolean may(Player player, Block block) { return mayUse(player, block); }
            @Override boolean fits(Block block, Player player) {
                return block.getType() == Material.FURNACE || block.getType() == Material.BLAST_FURNACE || block.getType() == Material.SMOKER;
            }
            @Override Report act(AbilityDefinition definition, AbilityEventContext context, Player player, Block block, double output) {
                if (!(block.getState() instanceof Furnace furnace) || furnace.getBurnTime() <= 0 || furnace.getCookTime() <= 0
                        || furnace.getCookTime() >= furnace.getCookTimeTotal() - 1) return null;
                short cooked = (short) Math.min(furnace.getCookTimeTotal() - 1, furnace.getCookTime() + (long) (20 * output));
                return did(definition, context, "stoked the fire", () -> {
                    // Read anew: the first look is a copy, and writing that back would undo what went in or out since.
                    if (block.getState() instanceof Furnace now && now.getCookTime() > 0) { now.setCookTime((short) Math.max(now.getCookTime(), cooked)); now.update(); }
                });
            }
        };
    }
}
