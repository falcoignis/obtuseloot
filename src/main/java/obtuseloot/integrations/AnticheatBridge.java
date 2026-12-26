package obtuseloot.integrations;

import obtuseloot.movement.Moved;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tells an anticheat that a movement it is about to complain of was ours. Some anticheats announce each complaint as a
 * Bukkit event that can be cancelled, and a cancelled complaint counts for nothing. Which events those are is named in
 * config.yml, by class, so no anticheat is needed to build this plugin and a new one needs no change here.
 *
 * <p>A complaint is taken back only when it is about a player this plugin {@linkplain Moved has just moved}. Such events
 * may come from a thread of the anticheat's own, so nothing here touches the server: only what any thread may read.
 */
public final class AnticheatBridge {
    /** Binds one event class to what is done when it is called. Tests have no plugin manager and bring their own. */
    public interface Binder { void bind(Class<? extends Event> type, EventExecutor executor); }

    private final Listener owner;
    private final Map<String, String> state = new LinkedHashMap<>();
    private final Map<String, LongAdder> excused = new ConcurrentHashMap<>();
    private final AtomicBoolean failed = new AtomicBoolean();
    private final BooleanSupplier enabled;
    private final Logger logger;

    /** {@code enabled} is asked for every complaint, so the setting can change while the server runs. */
    public AnticheatBridge(List<String> eventClasses, ClassLoader classes, Binder binder, BooleanSupplier enabled, Logger logger) {
        this(new Listener() { }, eventClasses, classes, binder, enabled, logger);
    }
    private AnticheatBridge(Listener owner, List<String> eventClasses, ClassLoader classes, Binder binder, BooleanSupplier enabled, Logger logger) {
        this.owner = owner; this.enabled = enabled; this.logger = logger;
        for (String listed : eventClasses) {
            String name = listed == null ? "" : listed.trim();
            if (name.isEmpty() || state.containsKey(name)) continue;
            String found = bind(name, classes, binder);
            state.put(name, found);
            // One line each, whichever way it went: an anticheat that is not installed is nothing to worry about.
            logger.info("Anticheat flag event " + name + ": " + found);
        }
    }

    public static AnticheatBridge start(Plugin plugin, List<String> eventClasses, BooleanSupplier enabled) {
        // The listener is made before the bridge: the bridge binds while it is being made, and a binder that reached
        // for the bridge's own listener then found no bridge yet. That failed only where an anticheat was installed.
        var owner = new Listener() { };
        return new AnticheatBridge(owner, eventClasses, plugin.getClass().getClassLoader(),
                // First of all listeners, so that whoever acts on a complaint later does not act on one that was ours.
                (type, executor) -> plugin.getServer().getPluginManager().registerEvent(type, owner, EventPriority.LOWEST, executor, plugin, true),
                enabled, plugin.getLogger());
    }
    public void stop() { HandlerList.unregisterAll(owner); }

    private String bind(String name, ClassLoader classes, Binder binder) {
        Class<?> type;
        try { type = Class.forName(name, false, classes); }
        catch (ClassNotFoundException | LinkageError absent) { return "not installed"; }
        if (!Event.class.isAssignableFrom(type) || !Cancellable.class.isAssignableFrom(type)) return "not an event that can be cancelled";
        Method who;
        try { who = type.getMethod("getPlayer"); }
        catch (NoSuchMethodException none) { return "does not name a player"; }
        Whose whose = whose(who.getReturnType());
        if (whose == null) return "does not name a player";
        var count = excused.computeIfAbsent(name, made -> new LongAdder());
        try {
            binder.bind(type.asSubclass(Event.class), (listener, event) -> {
                if (!type.isInstance(event) || !enabled.getAsBoolean()) return;
                try {
                    if (Moved.lately(whose.of(who.invoke(event)))) {
                        ((Cancellable) event).setCancelled(true);
                        count.increment();
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    if (failed.compareAndSet(false, true)) logger.log(Level.WARNING, "Could not read " + name + "; complaints of that kind are left as they are", failure);
                }
            });
        } catch (RuntimeException | LinkageError failure) {
            excused.remove(name);
            return "could not be listened to (" + failure + ")";
        }
        return "listening";
    }

    /** Whose complaint it is, from what the event calls its player. */
    private interface Whose { UUID of(Object named) throws ReflectiveOperationException; }
    /**
     * Most such events hand out the server's own player. Some hand out the anticheat's record of them instead, which
     * knows whose it is. Looked up once, on the type the event declares, so that reading it later needs no search.
     */
    private static Whose whose(Class<?> named) {
        if (OfflinePlayer.class.isAssignableFrom(named)) return player -> player == null ? null : ((OfflinePlayer) player).getUniqueId();
        if (named == UUID.class) return id -> (UUID) id;
        try {
            Method id = named.getMethod("getUniqueId");
            return id.getReturnType() == UUID.class ? user -> user == null ? null : (UUID) id.invoke(user) : null;
        } catch (NoSuchMethodException none) { return null; }
    }

    /** Each named event with how it stands and how many complaints of it were taken back, for the debug command. */
    public List<String> status() {
        return state.entrySet().stream().map(entry -> entry.getKey() + ": " + entry.getValue()
                + (excused.containsKey(entry.getKey()) ? ", " + excused.get(entry.getKey()).sum() + " excused" : "")).toList();
    }
    /** How many complaints of this event class were taken back. */
    public long excused(String eventClass) { var count = excused.get(eventClass); return count == null ? 0 : count.sum(); }
}
