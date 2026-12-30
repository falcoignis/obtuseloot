package obtuseloot.protection;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Supplier;

/**
 * A claim or region plugin that is asked directly, in its own terms, instead of through an event. Each is found by
 * reflection when this plugin enables, so none of them is needed to build or to run.
 */
interface Hook {
    /** The plugin's name, for the one line that is logged if it cannot be asked. */
    String plugin();

    /**
     * False when the plugin refuses; true when it allows or has nothing to say about this kind of act. Exactly one of
     * {@code block} and {@code entity} is given. Whatever this throws switches the hook off: see {@link ServerWardens}.
     */
    boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception;

    /**
     * The same for a block that is taken away as a hand breaks it and not replaced. A plugin that tells breaking from
     * placing is asked about breaking; one that does not is asked as for any change of a block.
     */
    default boolean allowsBreaking(Player actor, Block block) throws Exception { return allows(ArtifactActEvent.Kind.BUILD, actor, block, null); }

    /**
     * An armor stand arranged by hand. A plugin with a rule of its own for a hand on a stand is asked that one; any
     * other is asked as for a change of the block the stand is in.
     */
    default boolean allowsArranging(Player actor, Entity stand) throws Exception {
        return allows(ArtifactActEvent.Kind.BUILD, actor, stand.getLocation().getBlock(), null);
    }

    /**
     * A seat of the plugin's own taken at that place. True for a plugin with no rule about getting onto things.
     * {@link Unasked} means this one question cannot be put any more and the others can: the hook stays.
     */
    default boolean allowsSeat(Player actor, Location at) throws Exception { return true; }

    /**
     * A boat set down at that place, as with a boat in the hand. A plugin with a rule of its own for that is asked that
     * one; any other is asked as for a change of the block there. {@link Unasked} as for a seat.
     */
    default boolean allowsBoat(Player actor, Location at) throws Exception { return allows(ArtifactActEvent.Kind.BUILD, actor, at.getBlock(), null); }

    /** What of this plugin's rules cannot be asked about, in words for the log; null when all of them can. */
    default String unasked() { return null; }

    /** One question failed and is not put again; the rest of the hook is as good as before. */
    final class Unasked extends Exception {
        Unasked(Throwable cause) { super(cause); }
    }

    /** A question about a seat, where a plugin has one. */
    interface Seat { boolean allows(Player actor, Location at, boolean boat) throws Exception; }

    /**
     * WorldGuard's own rules for a player who gets onto anything, asked as its two listeners for it ask them
     * (read in 7.0.19 after three reviews, 2026-12-29). Where the world's regions are switched off nothing is
     * guarded and anybody may. Somebody it lets pass everything passes. Anybody else may where they may build, or
     * where riding or interacting is allowed, and nowhere that either is denied
     * ({@code RegionProtectionListener.onEntityMount}); and, unless WorldGuard's own watch on moving is switched off,
     * only where they may enter ({@code PlayerMoveListener.onEntityMount}, which counts getting onto something as a
     * move to where it is). Asked of the place the seat will be at. WorldGuard calls off a seating that fails
     * either and tells the player in chat, so the plugin asks first and begins no seat there.
     *
     * <p>Not mirrored: whoever WorldGuard takes for another plugin's made-up player passes there and is asked like
     * anybody here. No such player clicks with an item.
     *
     * <p>Null where this WorldGuard has not these classes, methods and fields: its seats are then not asked about.
     */
    private static Seat worldGuardSeat(Object plugin) {
        try {
            ClassLoader its = plugin.getClass().getClassLoader();
            Class<?> worldGuard = Class.forName("com.sk89q.worldguard.WorldGuard", true, its);
            Class<?> platformType = Class.forName("com.sk89q.worldguard.internal.platform.WorldGuardPlatform", true, its);
            Class<?> localPlayer = Class.forName("com.sk89q.worldguard.LocalPlayer", true, its);
            Class<?> stateFlag = Class.forName("com.sk89q.worldguard.protection.flags.StateFlag", true, its);
            Class<?> flags = Class.forName("com.sk89q.worldguard.protection.flags.Flags", true, its);
            Class<?> place = Class.forName("com.sk89q.worldedit.util.Location", true, its);
            Class<?> worldType = Class.forName("com.sk89q.worldedit.world.World", true, its);
            Class<?> adapter = Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter", true, its);
            Class<?> settingsType = Class.forName("com.sk89q.worldguard.config.ConfigurationManager", true, its);
            Class<?> queryType = Class.forName("com.sk89q.worldguard.protection.regions.RegionQuery", true, its);
            Method wrap = plugin.getClass().getMethod("wrapPlayer", Player.class);
            Method adapt = adapter.getMethod("adapt", Location.class), adaptWorld = adapter.getMethod("adapt", org.bukkit.World.class);
            Method instance = worldGuard.getMethod("getInstance"), platform = worldGuard.getMethod("getPlatform");
            Method container = platformType.getMethod("getRegionContainer"), sessions = platformType.getMethod("getSessionManager");
            Method settings = platformType.getMethod("getGlobalStateManager"), ofWorld = settingsType.getMethod("get", worldType);
            Field watchesMoves = settingsType.getField("usePlayerMove");
            Field regions = Class.forName("com.sk89q.worldguard.config.WorldConfiguration", true, its).getField("useRegions");
            Method createQuery = Class.forName("com.sk89q.worldguard.protection.regions.RegionContainer", true, its).getMethod("createQuery");
            Method testBuild = queryType.getMethod("testBuild", place, localPlayer, stateFlag.arrayType());
            Method testState = queryType.getMethod("testState", place, localPlayer, stateFlag.arrayType());
            Method hasBypass = Class.forName("com.sk89q.worldguard.session.SessionManager", true, its).getMethod("hasBypass", localPlayer, worldType);
            Method world = localPlayer.getMethod("getWorld");
            Object rideOrInteract = java.lang.reflect.Array.newInstance(stateFlag, 2), entry = java.lang.reflect.Array.newInstance(stateFlag, 1), placing = java.lang.reflect.Array.newInstance(stateFlag, 1);
            java.lang.reflect.Array.set(rideOrInteract, 0, flags.getField("RIDE").get(null));
            java.lang.reflect.Array.set(rideOrInteract, 1, flags.getField("INTERACT").get(null));
            java.lang.reflect.Array.set(entry, 0, flags.getField("ENTRY").get(null));
            java.lang.reflect.Array.set(placing, 0, flags.getField("PLACE_VEHICLE").get(null));
            if (watchesMoves.getType() != boolean.class || regions.getType() != boolean.class) return null;
            return (actor, at, boat) -> {
                Object now = platform.invoke(instance.invoke(null)), set = settings.invoke(now);
                if (!regions.getBoolean(ofWorld.invoke(set, adaptWorld.invoke(null, at.getWorld())))) return true;
                Object local = wrap.invoke(plugin, actor);
                if ((boolean) hasBypass.invoke(sessions.invoke(now), local, world.invoke(local))) return true;
                Object query = createQuery.invoke(container.invoke(now)), where = adapt.invoke(null, at);
                // Its listener for whatever is put into the world by somebody: a vehicle where they may build or its flag for vehicles allows it.
                if (boat) return (boolean) testBuild.invoke(query, where, local, placing);
                return (boolean) testBuild.invoke(query, where, local, rideOrInteract)
                        && (!watchesMoves.getBoolean(set) || (boolean) testState.invoke(query, where, local, entry));
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError missing) { return null; }
    }

    /**
     * WorldGuard's own way to ask whether a player may do something, without doing it and without a message to the
     * player. {@code plugin} is its plugin instance. There is no such question for arriving somewhere.
     */
    static Hook worldGuard(Object plugin) throws ReflectiveOperationException {
        Object query = plugin.getClass().getMethod("createProtectionQuery").invoke(plugin);
        Class<?> type = query.getClass();
        Method place = type.getMethod("testBlockPlace", Object.class, Location.class, Material.class);
        Method broken = type.getMethod("testBlockBreak", Object.class, Block.class);
        Method interact = type.getMethod("testBlockInteract", Object.class, Block.class);
        Method tend = type.getMethod("testEntityInteract", Object.class, Entity.class);
        Method harm = type.getMethod("testEntityDamage", Object.class, Entity.class);
        Seat[] seat = { worldGuardSeat(plugin) };
        return new Hook() {
            @Override public String plugin() { return "WorldGuard"; }
            @Override public String unasked() { return seat[0] == null ? "its rules for whoever gets onto something" : null; }
            @Override public boolean allowsSeat(Player actor, Location at) throws Unasked { return put(actor, at, false); }
            @Override public boolean allowsBoat(Player actor, Location at) throws Unasked { return put(actor, at, true); }
            private boolean put(Player actor, Location at, boolean boat) throws Unasked {
                Seat asked = seat[0];
                if (asked == null) return true;
                try { return asked.allows(actor, at, boat); }
                catch (Exception | LinkageError failure) { seat[0] = null; throw new Unasked(failure); }
            }
            @Override public boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception {
                return switch (kind) {
                    case BUILD -> block == null || (boolean) place.invoke(query, actor, block.getLocation(), block.getType());
                    case USE -> block == null || (boolean) interact.invoke(query, actor, block);
                    case TEND -> entity == null || (boolean) tend.invoke(query, actor, entity);
                    case HARM -> entity == null || (boolean) harm.invoke(query, actor, entity);
                    case ENTER -> true;
                };
            }
            // Asked as a placement, a fire would be a fire lit: WorldGuard answers that by its lighter flag.
            @Override public boolean allowsBreaking(Player actor, Block block) throws Exception {
                return block == null || (boolean) broken.invoke(query, actor, block);
            }
            // Its question about a hand on something takes an armor stand for building by itself (read in its code, 2026-12-29).
            @Override public boolean allowsArranging(Player actor, Entity stand) throws Exception { return (boolean) tend.invoke(query, actor, stand); }
        };
    }

    /**
     * GriefPrevention's claims, asked as its own listeners ask them: the claim at the place, and whether the player has
     * the trust the act needs. {@code plugin} is its plugin instance. Ground nobody claimed is free.
     *
     * <p>It is not asked about another player, whom its rules for fights and sieges are about and not its claims, nor
     * about a hostile creature, which it lets anyone fight inside any claim, nor about arriving somewhere.
     */
    static Hook griefPrevention(Object plugin) throws ReflectiveOperationException {
        Field stores = plugin.getClass().getField("dataStore");
        Method found = null;
        for (Method method : stores.getType().getMethods())
            if (method.getName().equals("getClaimAt") && method.getParameterCount() == 3 && method.getParameterTypes()[0] == Location.class
                    && method.getParameterTypes()[1] == boolean.class) found = method;
        if (found == null) throw new NoSuchMethodException("DataStore.getClaimAt(Location, boolean, Claim)");
        Method claimAt = found;
        Method checked = null;
        for (Method method : claimAt.getReturnType().getMethods())
            if (method.getName().equals("checkPermission") && method.getParameterCount() == 3 && method.getParameterTypes()[0] == Player.class
                    && method.getParameterTypes()[1].isEnum() && method.getParameterTypes()[2] == Event.class
                    && Supplier.class.isAssignableFrom(method.getReturnType())) checked = method;
        if (checked == null) throw new NoSuchMethodException("Claim.checkPermission(Player, ClaimPermission, Event)");
        Method check = checked;
        Object build = trust(check, "Build"), inventory = trust(check, "Inventory"), access = trust(check, "Access");
        // Its own two questions about a block a player would break or place: the reason for a refusal, or nothing.
        // They say nothing to the player. Asked this way it also answers for ground nobody claimed in a world where
        // it lets nobody build outside a claim; asked by event it would write that to the player in chat, once for
        // every block and again at every try. A version without them is asked for the trust to build.
        Method allowBreak = own(plugin, "allowBreak", Player.class, Block.class, Location.class);
        Method allowBuild = own(plugin, "allowBuild", Player.class, Location.class, Material.class);
        return new Hook() {
            @Override public String plugin() { return "GriefPrevention"; }
            @Override public boolean allowsBreaking(Player actor, Block block) throws Exception {
                if (block == null) return true;
                return allowBreak == null ? allows(ArtifactActEvent.Kind.BUILD, actor, block, null) : allowBreak.invoke(plugin, actor, block, block.getLocation()) == null;
            }
            // As its own listener asks about a boat in the hand: the trust for things that hold things (read in its code, 2026-12-29).
            @Override public boolean allowsBoat(Player actor, Location at) throws Exception { return trusted(actor, at, inventory); }
            // As its own listener asks about a hand on an armor stand: as about an item frame hung there (read in its code, 2026-12-29).
            @Override public boolean allowsArranging(Player actor, Entity stand) throws Exception {
                return allowBuild == null ? allows(ArtifactActEvent.Kind.BUILD, actor, stand.getLocation().getBlock(), null)
                        : allowBuild.invoke(plugin, actor, stand.getLocation(), Material.ITEM_FRAME) == null;
            }
            @Override public boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception {
                if (kind == ArtifactActEvent.Kind.BUILD && allowBuild != null && block != null)
                    return allowBuild.invoke(plugin, actor, block.getLocation(), block.getType()) == null;
                Object needed = switch (kind) {
                    case BUILD -> build;
                    // What holds things is opened with the trust for chests. Doors, gates, buttons and levers each follow a
                    // setting of GriefPrevention's own (wooden doors are open to everybody as it ships), so nothing is
                    // answered for them here: the question by event that follows gets GriefPrevention's own answer.
                    // A bell is rung with the same trust, by GriefPrevention's own rule for a hand (read in its code
                    // after a review, 2026-12-29). Asked here it says nothing; asked by event it would write its
                    // refusal to the player in chat, once for every bell an ability would ring and again at every try.
                    case USE -> block != null && (block.getState() instanceof Container || block.getType() == Material.BELL) ? inventory : null;
                    // Help for another player is no matter for the claim they happen to stand in.
                    case TEND -> entity instanceof Player ? null : inventory;
                    case HARM -> entity instanceof Player || entity instanceof Enemy ? null : inventory;
                    case ENTER -> null;
                };
                if (needed == null) return true;
                return trusted(actor, block != null ? block.getLocation() : entity.getLocation(), needed);
            }
            private boolean trusted(Player actor, Location at, Object needed) throws Exception {
                Object store = stores.get(plugin);
                Object claim = store == null ? null : claimAt.invoke(store, at, false, null);
                // The answer is the reason for a refusal, and there is none when the player may.
                return claim == null || check.invoke(claim, actor, needed, null) == null;
            }
        };
    }

    /** A public question of the plugin's own that answers with the reason for a refusal; null when this version has none such. */
    private static Method own(Object plugin, String name, Class<?>... asked) {
        try {
            Method method = plugin.getClass().getMethod(name, asked);
            return method.getReturnType() == String.class ? method : null;
        } catch (NoSuchMethodException | LinkageError other) { return null; }
    }

    /**
     * GriefDefender's claims, asked through the questions its API has for exactly this: whether this player may break
     * and place here, use this block, deal with this creature, hurt it. {@code plugin} is its plugin instance.
     *
     * <p>Written from the API of GriefDefender 3.1.10 as its jar declares it. Changing a block is asked as breaking
     * and placing both, since an ability may do either. A block that holds things is asked for with the trust for
     * containers, any other with the trust for doors and buttons, as a right click. A creature is dealt with on the
     * trust for containers, as with GriefPrevention; help for another player is no matter for a claim. Whom one may
     * hurt, players included, is GriefDefender's to say. It is not asked about arriving somewhere.
     */
    static Hook griefDefender(Object plugin) throws ReflectiveOperationException { return griefDefender(plugin.getClass().getClassLoader()); }
    static Hook griefDefender(ClassLoader classes) throws ReflectiveOperationException {
        Method core = Class.forName("com.griefdefender.api.GriefDefender", true, classes).getMethod("getCore");
        Method userOf = core.getReturnType().getMethod("getUser", java.util.UUID.class);
        Class<?> user = userOf.getReturnType();
        Class<?> trust = Class.forName("com.griefdefender.api.claim.TrustType", false, classes);
        Class<?> trusts = Class.forName("com.griefdefender.api.claim.TrustTypes", false, classes);
        Field container = trusts.getField("CONTAINER"), accessor = trusts.getField("ACCESSOR");
        Method canBreak = user.getMethod("canBreak", Object.class);
        Method canPlace = user.getMethod("canPlace", Object.class, Object.class);
        Method canUse = user.getMethod("canUseBlock", Object.class, trust, boolean.class, boolean.class);
        Method canTend = user.getMethod("canInteractWithEntity", Object.class, Object.class, trust);
        Method canHurt = user.getMethod("canHurtEntity", Object.class, Object.class);
        return new Hook() {
            @Override public String plugin() { return "GriefDefender"; }
            @Override public boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception {
                if (kind == ArtifactActEvent.Kind.ENTER || block == null && entity == null) return true;
                if (kind == ArtifactActEvent.Kind.TEND && entity instanceof Player) return true;
                Object running = core.invoke(null);
                // Somebody it does not know has no claim and no trust for it to speak of: the question by event follows.
                Object who = running == null ? null : userOf.invoke(running, actor.getUniqueId());
                if (who == null) return true;
                var held = actor.getInventory().getItemInMainHand();
                return switch (kind) {
                    case BUILD -> block == null || (boolean) canBreak.invoke(who, block.getLocation()) && (boolean) canPlace.invoke(who, block, block.getLocation());
                    case USE -> block == null || (boolean) canUse.invoke(who, block.getLocation(), (block.getState() instanceof Container ? container : accessor).get(null), false, true);
                    case TEND -> entity == null || (boolean) canTend.invoke(who, held, entity, container.get(null));
                    case HARM -> entity == null || (boolean) canHurt.invoke(who, held, entity);
                    case ENTER -> true;
                };
            }
            @Override public boolean allowsBreaking(Player actor, Block block) throws Exception {
                if (block == null) return true;
                Object running = core.invoke(null);
                Object who = running == null ? null : userOf.invoke(running, actor.getUniqueId());
                return who == null || (boolean) canBreak.invoke(who, block.getLocation());
            }
        };
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object trust(Method check, String name) {
        return Enum.valueOf((Class<? extends Enum>) check.getParameterTypes()[1], name);
    }
}
