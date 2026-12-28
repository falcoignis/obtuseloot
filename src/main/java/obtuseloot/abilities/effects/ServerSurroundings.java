package obtuseloot.abilities.effects;

import java.util.HashMap;
import obtuseloot.ObtuseLoot;
import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.AbilityEventContext;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Surroundings;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.artifacts.ArtifactWaypoint;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Breedable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.TreeMap;

/**
 * The server around one holder. Blocks are described by their own state text and creatures by what anyone can see of
 * them, so nothing here lists what may be sensed. Only loaded chunks are read, and only what the holder can see is found.
 */
public final class ServerSurroundings implements Surroundings {
    /** Hidden candidates cost a ray each, so a wall of the wanted block gives up after this many. */
    private static final int RAYS = 24;
    private final Player player;
    private final AbilityEventContext context;
    private final ArtifactWaypoint mark;
    private final Thing holder;
    private final java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders;

    private final obtuseloot.abilities.verbs.Verbs verbs;

    public ServerSurroundings(Player player, AbilityEventContext context, ArtifactWaypoint mark) { this(player, context, mark, name -> null); }
    public ServerSurroundings(Player player, AbilityEventContext context, ArtifactWaypoint mark,
                              java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders) {
        this(player, context, mark, lenders, null);
    }
    /** {@code context} is null for an ability that is kept up while worn: nothing set it off, so there is nothing it is about. */
    public ServerSurroundings(Player player, AbilityEventContext context, ArtifactWaypoint mark,
                              java.util.function.Function<String, obtuseloot.abilities.AbilityRegistry.Lender> lenders, obtuseloot.abilities.verbs.Verbs verbs) {
        this.player = player; this.context = context; this.mark = mark; this.holder = holder(player); this.lenders = lenders; this.verbs = verbs;
    }

    /**
     * One of the plain things an evolved ability can do, under the verb's own permission. What it may be done to is the
     * same as for a base ability's act, and a little wider: a creature the holder struck or was struck by has met them
     * as much as one they clicked, a shot is theirs to do with as they like, and anything at all may be leapt over or
     * looked from, since that leaves it as it is.
     */
    @Override public Sense.Act act(String name, java.util.List<String> args, Thing at) {
        var verb = verbs == null ? null : verbs.get(name);
        if (verb == null) return args.isEmpty() ? act(name, at) : null;
        var stage = obtuseloot.abilities.verbs.Stage.live();
        if (stage == null || context == null || !player.hasPermission(verb.permission())) return null;
        boolean self = at.id().equals(Thing.HOLDER);
        var about = self ? null : target();
        Object subject = self ? player : about != null && about.id().equals(at.id()) ? subject() : found(at);
        if (subject == null) return null;
        var reaches = verb.skill().reaches();
        Sense.Reach reach;
        if (self) reach = own(reaches, context.trigger(), context.runtimeContext() != null && context.runtimeContext().taken());
        else if (about != null && about.id().equals(at.id()) && subject instanceof org.bukkit.entity.Projectile shot && player.equals(shot.getShooter())
                && reaches.contains(Sense.Reach.OWN) && Sense.Reach.OWN.on(context.trigger())) reach = Sense.Reach.OWN;
        else if (about != null && about.id().equals(at.id()) && subject instanceof LivingEntity met && reaches.contains(Sense.Reach.MET)
                && Sense.Reach.MET.on(context.trigger()) && met(met)) reach = Sense.Reach.MET;
        else reach = Sense.Reach.TOWARD;
        if (!reaches.contains(reach)) return null;
        return verb.act(stage, new obtuseloot.abilities.verbs.Verb.Doing(player, context.trigger(), at, subject, reach), verb.skill().settled(args));
    }
    /**
     * The reach of an act on the holder themselves. Asked is a click the game had no use of its own for: one that
     * opened a door or placed a torch ({@code taken}) asked for that. An act that may be done to the holder on any
     * occasion is done so, asked or not. The test world asks this same question, with no click ever taken.
     */
    public static Sense.Reach own(java.util.Set<Sense.Reach> reaches, obtuseloot.abilities.AbilityTrigger on, boolean taken) {
        boolean asked = Sense.Reach.ASKED.on(on) && !taken;
        return reaches.contains(Sense.Reach.HOLDER) || !asked ? Sense.Reach.HOLDER : Sense.Reach.ASKED;
    }
    @Override public String single(String act) { return single(verbs, act); }
    /** What an act is one of, when one body has one of those at a time: its verb, where the verb says so. */
    public static String single(obtuseloot.abilities.verbs.Verbs verbs, String act) {
        var verb = verbs == null ? null : verbs.get(act);
        return verb != null && verb.once() ? verb.name() : null;
    }
    /**
     * A click is no leave to do something to another player, or to an animal that is somebody else's: only a blow that
     * the guards of the ground let pass is. The dead are past having anything done to them.
     */
    private boolean met(LivingEntity creature) {
        if (!creature.isValid() || creature.isDead()) return false;
        if (context.trigger() != AbilityTrigger.ON_ENTITY_INSPECT) return true;
        return !(creature instanceof Player) && !(creature instanceof Tameable pet && pet.isTamed() && !player.getUniqueId().equals(pet.getOwnerUniqueId()));
    }
    @Override public Sense.Kept keep(String name, java.util.List<String> args) {
        var verb = verbs == null ? null : verbs.get(name);
        var stage = obtuseloot.abilities.verbs.Stage.live();
        return verb == null || stage == null || !verb.skill().keeps() || !player.hasPermission(verb.permission()) ? null : verb.keep(stage, player, verb.skill().settled(args));
    }
    /** The block or creature a sense found, as the server has it; null when it is gone or out of sight. */
    private Object found(Thing at) {
        if (at.id().startsWith("block:")) {
            String[] parts = at.id().split(":");
            return parts.length != 5 || !parts[1].equals(player.getWorld().getUID().toString()) ? null
                    : block(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
        }
        java.util.UUID id;
        try { id = java.util.UUID.fromString(at.id()); } catch (IllegalArgumentException notACreature) { return null; }
        var entity = player.getServer().getEntity(id);
        return entity != null && entity.getWorld().equals(player.getWorld()) && visible(entity) ? entity : null;
    }
    /** What the occasion at hand is about, as the server has it: the creature struck, the shot, the block; null when it is about nothing one could touch. */
    private Object subject() {
        return switch (context.liveEvent()) {
            case PlayerInteractEvent click -> click.getClickedBlock();
            case PlayerInteractEntityEvent click -> click.getRightClicked();
            case BlockDropItemEvent broken -> broken.getBlock();
            case org.bukkit.event.entity.EntityDamageByEntityEvent blow -> context.trigger() == AbilityTrigger.ON_STRIKE || context.trigger() == AbilityTrigger.ON_PROJECTILE_HIT ? blow.getEntity() : striker(blow);
            case org.bukkit.event.entity.EntityDeathEvent death -> death.getEntity();
            case org.bukkit.event.entity.EntityShootBowEvent shot -> shot.getProjectile();
            case com.destroystokyo.paper.event.player.PlayerLaunchProjectileEvent thrown -> thrown.getProjectile();
            case org.bukkit.event.entity.ProjectileHitEvent landed -> landed.getEntity();
            case obtuseloot.events.ShotHighestEvent highest -> highest.getEntity();
            case org.bukkit.event.entity.EntityBreedEvent bred -> bred.getEntity();
            case org.bukkit.event.entity.EntityTargetLivingEntityEvent noticed -> noticed.getEntity();
            case null, default -> null;
        };
    }
    /** Whoever dealt the blow: the one who shot, for a shot. */
    private static Entity striker(org.bukkit.event.entity.EntityDamageByEntityEvent blow) {
        return blow.getDamager() instanceof org.bukkit.entity.Projectile shot && shot.getShooter() instanceof Entity shooter ? shooter : blow.getDamager();
    }
    private static Thing made(org.bukkit.inventory.ItemStack stack) {
        return stack == null || stack.getType().isAir() ? null : new Thing("item:" + stack.getType().name().toLowerCase(Locale.ROOT), stack.getType().name().toLowerCase(Locale.ROOT), new TreeMap<>(), 0, 0, 0);
    }
    private int taken;
    /** Other senses have put that many characters on the holder's line at this moment. */
    public ServerSurroundings beside(int taken) { this.taken = taken; return this; }
    @Override public int taken() { return taken; }

    /**
     * The base ability does it, under its own rules and its own permission. By itself an item does something only to its
     * holder. Anything done to the world needs the holder's click: to the creature that was clicked, or to a block in a
     * loaded chunk that the holder can see. A mark or a remembered place is nothing one can do something to.
     */
    @Override public Sense.Act act(String name, Thing at) {
        var lender = lenders.apply(name);
        if (lender == null || !player.hasPermission("obtuseloot.ability." + lender.own().catalogId())) return null;
        var reach = lender.effect().reach();
        boolean self = at.id().equals(Thing.HOLDER);
        if (self != (reach == Sense.Reach.HOLDER) || !reach.on(context.trigger())) return null;
        if (reach == Sense.Reach.CLICKED) { var clicked = target(); if (clicked == null || !clicked.id().equals(at.id())) return null; }
        Object thing;
        if (self) thing = player;
        else if (at.id().startsWith("block:")) {
            String[] parts = at.id().split(":");
            if (parts.length != 5 || !parts[1].equals(player.getWorld().getUID().toString())) return null;
            thing = block(Integer.parseInt(parts[2]), Integer.parseInt(parts[3]), Integer.parseInt(parts[4]));
        } else {
            java.util.UUID id;
            try { id = java.util.UUID.fromString(at.id()); } catch (IllegalArgumentException notACreature) { return null; }
            var entity = player.getServer().getEntity(id);
            thing = entity != null && entity.getWorld().equals(player.getWorld()) && visible(entity) ? entity : null;
        }
        return thing == null ? null : lender.effect().lend(lender.own(), context, player, at, thing);
    }

    @Override public Thing holder() { return holder; }

    @Override public Thing target() {
        if (context == null) return null;
        return switch (context.liveEvent()) {
            case PlayerInteractEvent click when click.getClickedBlock() != null -> {
                // The state that was clicked, not the one the click left behind.
                var clicked = context.runtimeContext() == null ? null : context.runtimeContext().clickedBlockState();
                yield thing(click.getClickedBlock(), clicked != null ? clicked : click.getClickedBlock().getBlockData());
            }
            case PlayerInteractEntityEvent click -> visible(click.getRightClicked()) ? thing(click.getRightClicked()) : null;
            case BlockDropItemEvent harvest -> thing(harvest.getBlock(), harvest.getBlockState().getBlockData());
            // What was made or eaten is known by what it is; it is nowhere, and nothing can be done to it.
            case org.bukkit.event.inventory.CraftItemEvent craft -> made(craft.getRecipe().getResult());
            case org.bukkit.event.player.PlayerItemConsumeEvent eaten -> made(eaten.getItem());
            // The slain are still told of, as what they were and where they fell.
            case org.bukkit.event.entity.EntityDeathEvent death -> thing(death.getEntity());
            case org.bukkit.event.entity.EntityDamageByEntityEvent blow when context.trigger() != AbilityTrigger.ON_STRIKE && context.trigger() != AbilityTrigger.ON_PROJECTILE_HIT -> {
                var striker = striker(blow);
                yield striker.equals(player) || !visible(striker) ? null : thing(striker);
            }
            case org.bukkit.event.entity.EntityDamageEvent hurt when !(hurt instanceof org.bukkit.event.entity.EntityDamageByEntityEvent) -> null;
            case org.bukkit.event.Event other when subject() instanceof Entity entity -> entity.equals(player) || !entity.isValid() ? null : thing(entity);
            case null, default -> context.trigger() != AbilityTrigger.ON_PLAYER_WITNESS ? null
                    : WitnessImprintEffect.playersInSameChunk(player).stream().filter(other -> visible(other) && player.hasLineOfSight(other))
                    .min(Comparator.comparingDouble(other -> other.getLocation().distanceSquared(player.getLocation())))
                    .map(ServerSurroundings::thing).orElse(null);
        };
    }

    @Override public Thing mark() {
        return mark == null || !mark.world().equals(player.getWorld().getUID()) ? null
                : new Thing(place(mark), "remembered place", new TreeMap<>(), mark.x(), mark.y(), mark.z());
    }

    @Override public Thing at(double x, double y, double z) {
        var block = block((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
        return block == null || !visible(block) ? null : thing(block, block.getBlockData());
    }

    @Override public Thing nearest(Thing from, Sense.Nearest near) {
        var wanted = near.kind();
        int range = near.range();
        if (wanted.name().startsWith(Thing.MARK_OF)) return ObtuseLoot.get().getLocalEcosystem().marks()
                .nearest(player.getWorld().getUID(), from, near, marked -> stands(player.getWorld(), marked));
        Material material = Material.matchMaterial(wanted.name());
        return material != null && material.isBlock() ? nearestBlock(from, wanted, material, range) : nearestCreature(from, wanted, range);
    }

    /** Whether a block is still of that kind; null when its chunk is not loaded, because nobody loads one to find out. */
    static Boolean stands(World world, Thing thing) {
        int x = (int) Math.floor(thing.x()), y = (int) Math.floor(thing.y()), z = (int) Math.floor(thing.z());
        return !world.isChunkLoaded(x >> 4, z >> 4) ? null : world.getType(x, y, z).name().equalsIgnoreCase(thing.kind());
    }

    private Thing nearestBlock(Thing from, Sense.Kind wanted, Material material, int range) {
        World world = player.getWorld();
        int x = (int) Math.floor(from.x()), y = (int) Math.floor(from.y()), z = (int) Math.floor(from.z());
        record Found(int x, int y, int z, int far) { }
        var spots = new ArrayList<Found>();
        var fitting = new HashMap<BlockData, Boolean>(); // a block type has few states, however many blocks there are
        var look = look(world, x, y, z).widen(range);
        // Only the blocks of that kind are gone through, and a block's state is read once a tick however many readings ask.
        look.each(material, range, (bx, by, bz) -> {
            int far = (bx - x) * (bx - x) + (by - y) * (by - y) + (bz - z) * (bz - z);
            if (far > 0 && (wanted.state().isEmpty()
                    || fitting.computeIfAbsent(look.<BlockData>more(bx, by, bz, () -> world.getBlockData(bx, by, bz)), data -> wanted.fits(state(data)))))
                spots.add(new Found(bx, by, bz, far));
        });
        // The nearest first; of two as near, the one further west, then north, then down. Only the first few are ever looked at.
        var nearest = new java.util.PriorityQueue<Found>(Math.max(1, spots.size()),
                Comparator.comparingInt(Found::far).thenComparingInt(Found::x).thenComparingInt(Found::z).thenComparingInt(Found::y));
        nearest.addAll(spots);
        int rays = RAYS;
        for (var spot = nearest.poll(); spot != null; spot = nearest.poll()) {
            var block = world.getBlockAt(spot.x, spot.y, spot.z);
            // The look may be from earlier in this tick, and something may have been broken, used up or grown since.
            if (block.getType() != material) continue;
            var data = block.getBlockData();
            if (!wanted.state().isEmpty() && !wanted.fits(state(data))) continue;
            if (rays-- == 0) return null;
            if (visible(block)) return thing(block, data);
        }
        return null;
    }

    /**
     * Everything that asks about the blocks around one spot within one tick reads them once: all the readings of a sense,
     * and all the items that answer the same moment. So a sense that looks for ten kinds of block reads the world once,
     * as one that looks for a single kind does. Each reading goes through the blocks of its kind only, and looks along the
     * rays to the nearest of them; creatures and marks are searched for anew each time.
     * What is found is checked against the world again before it is told, so nothing is told that was broken or used up
     * since. A block that became the kind looked for later in the same tick is found from the next tick on.
     */
    private static final Look.Shared<Spot, Material> LOOKS = new Look.Shared<>(32);
    private record Spot(java.util.UUID world, int x, int y, int z) { }
    private static Look<Material> look(World world, int x, int y, int z) {
        return LOOKS.at(org.bukkit.Bukkit.getCurrentTick(), new Spot(world.getUID(), x, y, z), () -> {
            int low = world.getMinHeight(), high = world.getMaxHeight();
            // A look outlives the call by up to a tick, and longer on a quiet server; it must not keep a world that was unloaded.
            var held = new java.lang.ref.WeakReference<>(world);
            return new Look<>(x, y, z, Sense.MAX_RANGE, new Look.Reader<>() {
                private int chunkX = Integer.MIN_VALUE, chunkZ;
                private boolean loaded;
                @Override public Material at(int bx, int by, int bz) {
                    World here = held.get();
                    if (here == null || by < low || by >= high) return null;
                    if (bx >> 4 != chunkX || bz >> 4 != chunkZ) { chunkX = bx >> 4; chunkZ = bz >> 4; loaded = here.isChunkLoaded(chunkX, chunkZ); }
                    return loaded ? here.getType(bx, by, bz) : null;
                }
            });
        });
    }

    private Thing nearestCreature(Thing from, Sense.Kind wanted, int range) {
        var center = new Location(player.getWorld(), from.x(), from.y(), from.z());
        return player.getWorld().getNearbyEntities(center, range, range, range, entity -> entity != player && kind(entity).equals(wanted.name())
                        && !entity.getUniqueId().toString().equals(from.id())).stream()
                .sorted(Comparator.comparingDouble(entity -> entity.getLocation().distanceSquared(center))).limit(RAYS)
                .filter(entity -> visible(entity) && player.hasLineOfSight(entity)).map(ServerSurroundings::thing)
                .filter(wanted::fits).findFirst().orElse(null);
    }

    /** Nothing in the way counts as seen: flowers stand off the middle of their block, and vines leave it empty. */
    private boolean visible(Block block) {
        var eye = player.getEyeLocation();
        var shape = block.getBoundingBox();
        var to = (shape.getVolume() > 0 ? shape.getCenter() : block.getLocation().toCenterLocation().toVector()).subtract(eye.toVector());
        double distance = to.length();
        if (distance < 0.5) return true;
        var hit = player.getWorld().rayTraceBlocks(eye, to, distance, FluidCollisionMode.NEVER, false);
        return hit == null || block.equals(hit.getHitBlock());
    }
    /** The same rule as for Witness Imprint: vanished, invisible and spectating players are never reported. */
    private boolean visible(Entity entity) {
        return entity.isValid() && player.canSee(entity) && !(entity instanceof LivingEntity living && living.isInvisible())
                && !(entity instanceof Player other && (other.equals(player) || !other.isOnline() || other.getGameMode() == GameMode.SPECTATOR));
    }

    private Block block(int x, int y, int z) {
        World world = player.getWorld();
        return y < world.getMinHeight() || y >= world.getMaxHeight() || !world.isChunkLoaded(x >> 4, z >> 4) ? null : world.getBlockAt(x, y, z);
    }

    // ------------------------------------------------------------------ descriptions

    public static String subject(Block block) {
        return "block:" + block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }
    public static String subject(Entity entity) { return entity.getUniqueId().toString(); }
    public static String place(ArtifactWaypoint point) {
        return "place:" + point.world() + ":" + (int) Math.floor(point.x()) + ":" + (int) Math.floor(point.y()) + ":" + (int) Math.floor(point.z());
    }
    /** Within three blocks of a remembered place. */
    public static boolean arrived(Location at, String place) {
        String[] parts = place.split(":");
        if (!parts[1].equals(at.getWorld().getUID().toString())) return false;
        double dx = Double.parseDouble(parts[2]) + 0.5 - at.getX(), dy = Double.parseDouble(parts[3]) - at.getY(), dz = Double.parseDouble(parts[4]) + 0.5 - at.getZ();
        return dx * dx + dy * dy + dz * dz <= 9;
    }
    private static String kind(Entity entity) { return entity.getType().name().toLowerCase(Locale.ROOT); }

    /** What an item can learn about a block: its own state only, as light and height belong to the place. */
    public static Thing seen(Block block, BlockData data) {
        var own = state(data != null && data.getMaterial() != null ? data : block.getBlockData());
        return new Thing(subject(block), own.kind(), own.state(), block.getX() + 0.5, block.getY(), block.getZ() + 0.5);
    }
    private static Thing state(BlockData data) {
        var state = new TreeMap<String, String>();
        String text = data.getAsString();
        int open = text == null ? -1 : text.indexOf('[');
        if (open >= 0) for (String pair : text.substring(open + 1, text.length() - 1).split(",")) {
            int equals = pair.indexOf('=');
            if (equals > 0) state.put(pair.substring(0, equals), pair.substring(equals + 1));
        }
        return new Thing("", data.getMaterial().name().toLowerCase(Locale.ROOT), state, 0, 0, 0);
    }
    private static Thing thing(Block block, BlockData data) {
        var seen = seen(block, data);
        var state = new TreeMap<>(seen.state());
        state.putIfAbsent("light", Integer.toString(block.getLightLevel()));
        state.putIfAbsent("biome", block.getBiome().getKey().getKey());
        state.putIfAbsent("height", Integer.toString(block.getY()));
        return new Thing(seen.id(), seen.kind(), state, seen.x(), seen.y(), seen.z());
    }

    public static Thing thing(Entity entity) {
        var state = new TreeMap<String, String>();
        if (entity instanceof LivingEntity living) state.put("health", Long.toString(Math.round(living.getHealth())));
        if (entity instanceof Ageable grown) state.put("adult", Boolean.toString(grown.isAdult()));
        if (entity instanceof Breedable parent) state.put("ready_to_breed", Boolean.toString(parent.canBreed()));
        if (entity instanceof Animals animal) state.put("in_love", Boolean.toString(animal.isLoveMode()));
        if (entity instanceof Tameable pet) state.put("tamed", Boolean.toString(pet.isTamed()));
        if (entity instanceof Villager villager) state.put("profession", villager.getProfession().getKey().getKey());
        if (entity instanceof Player other) state.put("name", other.getName());
        var at = entity.getLocation();
        return new Thing(subject(entity), kind(entity), state, at.getX(), at.getY(), at.getZ());
    }

    public static Thing holder(Player player) {
        var state = new TreeMap<String, String>();
        World world = player.getWorld();
        var at = player.getLocation();
        state.put("health", Long.toString(Math.round(player.getHealth())));
        state.put("food", Integer.toString(player.getFoodLevel()));
        state.put("weather", world.isThundering() && world.hasStorm() ? "thunder" : world.hasStorm() ? "rain" : "clear");
        state.put("time", world.getTime() < 12_000 ? "day" : "night");
        state.put("light", Integer.toString(at.getBlock().getLightLevel()));
        state.put("biome", at.getBlock().getBiome().getKey().getKey());
        state.put("height", Integer.toString(at.getBlockY()));
        // How they hold themselves, so that an ability can be one its holder asks for by it: loosed crouching, worn gliding.
        state.put("stance", player.isGliding() ? "gliding" : player.isSwimming() ? "swimming" : player.isSneaking() ? "sneaking" : player.isSprinting() ? "sprinting" : "standing");
        return new Thing(Thing.HOLDER, Thing.HOLDER, state, at.getX(), at.getY(), at.getZ());
    }
}
