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
     * WorldGuard's own way to ask whether a player may do something, without doing it and without a message to the
     * player. {@code plugin} is its plugin instance. There is no such question for arriving somewhere.
     */
    static Hook worldGuard(Object plugin) throws ReflectiveOperationException {
        Object query = plugin.getClass().getMethod("createProtectionQuery").invoke(plugin);
        Class<?> type = query.getClass();
        Method place = type.getMethod("testBlockPlace", Object.class, Location.class, Material.class);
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
        return new Hook() {
            @Override public String plugin() { return "GriefPrevention"; }
            @Override public boolean allows(ArtifactActEvent.Kind kind, Player actor, Block block, Entity entity) throws Exception {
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

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object trust(Method check, String name) {
        return Enum.valueOf((Class<? extends Enum>) check.getParameterTypes()[1], name);
    }
}
