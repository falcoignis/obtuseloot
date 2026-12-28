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
        return new Hook() {
            @Override public String plugin() { return "WorldGuard"; }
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
            @Override public boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception {
                if (kind == ArtifactActEvent.Kind.BUILD && allowBuild != null && block != null)
                    return allowBuild.invoke(plugin, actor, block.getLocation(), block.getType()) == null;
                Object needed = switch (kind) {
                    case BUILD -> build;
                    // What holds things is opened with the trust for chests. Doors, gates, buttons and levers each follow a
                    // setting of GriefPrevention's own (wooden doors are open to everybody as it ships), so nothing is
                    // answered for them here: the question by event that follows gets GriefPrevention's own answer.
                    case USE -> block != null && block.getState() instanceof Container ? inventory : null;
                    // Help for another player is no matter for the claim they happen to stand in.
                    case TEND -> entity instanceof Player ? null : inventory;
                    case HARM -> entity instanceof Player || entity instanceof Enemy ? null : inventory;
                    case ENTER -> null;
                };
                if (needed == null) return true;
                Location at = block != null ? block.getLocation() : entity.getLocation();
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
