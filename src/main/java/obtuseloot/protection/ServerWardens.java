package obtuseloot.protection;

import obtuseloot.protection.ArtifactActEvent.Kind;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Marker;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The guards of a running server. Each question goes through the same steps, and the first refusal is the answer:
 *
 * <ol>
 * <li>the plain rules of the game, which no plugin needs to enforce: no blow where the world has no PvP or at somebody
 *     who cannot be seen, nothing done to what is not really a creature, nothing built where spawn is protected;</li>
 * <li>{@link ArtifactActEvent}, for any plugin that wants a say;</li>
 * <li>the claim plugins that are asked directly, when they are installed;</li>
 * <li>the event of the same thing done by hand, which is how every other claim or region plugin is asked.</li>
 * </ol>
 *
 * A player with {@link #BYPASS} is held to the first step only. Asked from the server thread; an answer is remembered
 * for the rest of the tick, so an ability that looks at the same thing twice asks once.
 *
 * <p>An armor stand is no creature and no block. Turning its limbs ({@link #mayArrange}) is asked as building at the
 * block it stands in, but each claim plugin and each event is asked as about a hand on the stand itself.
 *
 * <p>One question goes another way: a seat ({@link #maySit}), and a boat that is set down to be one ({@link
 * #mayLaunch}). Sitting down is nothing a hand does to a block or a creature, so it has no plain rule, raises no
 * {@link ArtifactActEvent}, is put by no made-up event and is not remembered. Only claim plugins that are asked
 * directly are asked, about the seat where they have a rule of their own for getting onto something and about the boat
 * always, and {@link #BYPASS} or {@code protection.hooks} switched off skip that too. The world's own protection of its
 * spawn holds for a boat all the same.
 */
public final class ServerWardens implements Wardens {
    /** Lets abilities act without asking any plugin. Not given to operators unless somebody grants it. */
    public static final String BYPASS = "obtuseloot.protection.bypass";

    private final Logger logger;
    private final Consumer<Event> events;
    private final List<Hook> hooks;
    private final BooleanSupplier useHooks;
    private final java.util.function.Predicate<Kind> askByEvents;
    private final IntSupplier tick;
    private final Function<Player, DamageSource> blow;
    /** Whose record of placed blocks a question about building must leave as it was. */
    private PlacedMarks marks = PlacedMarks.NONE;
    void marks(PlacedMarks marks) { this.marks = Objects.requireNonNull(marks); }

    private record Asked(UUID actor, Kind kind, Object about) { }
    private final Map<Asked, Boolean> answers = new HashMap<>();
    private int answeredAt = Integer.MIN_VALUE;

    /**
     * {@code events} calls an event, {@code tick} tells one tick from the next, and {@code blow} makes the damage source
     * of a blow by the actor, which only a running server can.
     */
    ServerWardens(Logger logger, Consumer<Event> events, List<Hook> hooks, BooleanSupplier useHooks, BooleanSupplier askByEvents,
                  IntSupplier tick, Function<Player, DamageSource> blow) {
        this(logger, events, hooks, useHooks, kind -> askByEvents.getAsBoolean(), tick, blow);
    }
    /** {@code askByEvents} says for each kind of act whether it is asked about by event. */
    ServerWardens(Logger logger, Consumer<Event> events, List<Hook> hooks, BooleanSupplier useHooks, java.util.function.Predicate<Kind> askByEvents,
                  IntSupplier tick, Function<Player, DamageSource> blow) {
        this.logger = Objects.requireNonNull(logger); this.events = Objects.requireNonNull(events);
        this.hooks = new CopyOnWriteArrayList<>(hooks);
        this.useHooks = Objects.requireNonNull(useHooks); this.askByEvents = Objects.requireNonNull(askByEvents);
        this.tick = Objects.requireNonNull(tick); this.blow = Objects.requireNonNull(blow);
    }

    /**
     * The guards of this server: finds the claim plugins that are installed and registers the listener that takes the
     * questions back. A plugin that is there but cannot be asked is named once in the log and left to the events.
     */
    public static ServerWardens start(Plugin plugin, BooleanSupplier useHooks, BooleanSupplier askByEvents) {
        return start(plugin, useHooks, kind -> askByEvents.getAsBoolean());
    }
    public static ServerWardens start(Plugin plugin, BooleanSupplier useHooks, java.util.function.Predicate<Kind> askByEvents) {
        var manager = plugin.getServer().getPluginManager();
        var hooks = new ArrayList<Hook>();
        found(plugin, "WorldGuard", Hook::worldGuard, hooks);
        found(plugin, "GriefPrevention", Hook::griefPrevention, hooks);
        found(plugin, "GriefDefender", Hook::griefDefender, hooks);
        manager.registerEvents(new Questions(), plugin);
        var wardens = new ServerWardens(plugin.getLogger(), manager::callEvent, hooks, useHooks, askByEvents, Bukkit::getCurrentTick,
                actor -> DamageSource.builder(DamageType.PLAYER_ATTACK).withCausingEntity(actor).withDirectEntity(actor).build());
        wardens.marks(PlacedMarks.auraSkills(manager.getPlugin("AuraSkills"), plugin.getLogger()));
        return wardens;
    }

    private interface Finder { Hook find(Object plugin) throws ReflectiveOperationException; }
    private static void found(Plugin plugin, String name, Finder finder, List<Hook> hooks) {
        var other = plugin.getServer().getPluginManager().getPlugin(name);
        if (other == null || !other.isEnabled()) return;
        try {
            Hook hook = finder.find(other);
            hooks.add(hook);
            plugin.getLogger().info(name + " found: abilities ask it before they act on a block or a creature.");
            if (hook.unasked() != null) plugin.getLogger().warning(name + " cannot be asked about " + hook.unasked()
                    + " in this version: where it refuses that, it says so itself.");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            plugin.getLogger().warning(name + " is installed but could not be asked directly (" + failure
                    + "). It is still asked by events while protection.ask-by-events is on.");
        }
    }

    /** The claim plugins that are asked directly just now, by name. */
    public List<String> hooks() { return hooks.stream().map(Hook::plugin).toList(); }

    @Override public boolean mayBuild(Player actor, Block block) { return block != null && ask(Kind.BUILD, actor, block, null, null, Form.GROUND); }
    @Override public boolean mayChange(Player actor, Block block) { return block != null && ask(Kind.BUILD, actor, block, null, null, Form.CHANGED); }
    @Override public boolean mayBreak(Player actor, Block block) { return block != null && ask(Kind.BUILD, actor, block, null, null, Form.BROKEN); }

    /**
     * The four ways a question about building is put. {@code GROUND}: whose ground is it, for an act that changes no
     * block. {@code CHANGED}: a block is changed as a hand would change it, so the game's rule for a hand holds too.
     * {@code BROKEN}: a block is taken away as a hand breaks it, which guards are asked as a break and not a placement.
     * {@code ARRANGED}: no block is changed but an armor stand in one, which guards are asked as a hand on the stand.
     */
    private enum Form { GROUND, CHANGED, BROKEN, ARRANGED }
    @Override public boolean mayUse(Player actor, Block block) { return block != null && ask(Kind.USE, actor, block, null, null, Form.GROUND); }
    @Override public boolean mayTend(Player actor, Entity creature) { return creature != null && ask(Kind.TEND, actor, null, creature, null, Form.GROUND); }
    @Override public boolean mayArrange(Player actor, Entity stand) { return stand != null && ask(Kind.BUILD, actor, stand.getLocation().getBlock(), stand, null, Form.ARRANGED); }
    @Override public boolean mayHarm(Player actor, Entity target) { return target != null && ask(Kind.HARM, actor, null, target, null, Form.GROUND); }
    @Override public boolean mayEnter(Player actor, Location place) { return place != null && place.getWorld() != null && ask(Kind.ENTER, actor, null, null, place, Form.GROUND); }

    @Override public boolean maySit(Player actor, Location place) { return seated(actor, place, false); }
    @Override public boolean mayLaunch(Player actor, Location place) { return seated(actor, place, true); }
    /** {@code boat}: the seat is a boat that is set down there first. */
    private boolean seated(Player actor, Location place, boolean boat) {
        if (actor == null || place == null || place.getWorld() == null) return false;
        if (boat && spawnProtected(actor, place.getBlock())) return false;
        if (actor.hasPermission(BYPASS) || !useHooks.getAsBoolean()) return true;
        for (Hook hook : hooks) {
            try { if (!hook.allowsSeat(actor, place) || boat && !hook.allowsBoat(actor, place)) return false; }
            catch (Hook.Unasked gone) {
                logger.log(Level.WARNING, hook.plugin() + " could not be asked about a seat and is not asked about seats again until the next start. "
                        + "It is still asked about everything else. Where it would not have somebody seated it now says so itself.", gone.getCause());
            }
            catch (Exception | LinkageError failure) { lost(hook, failure); }
        }
        return true;
    }

    private boolean ask(Kind kind, Player actor, Block block, Entity entity, Location place, Form form) {
        if (actor == null) return false;
        int now = tick.getAsInt();
        if (now != answeredAt) { answers.clear(); answeredAt = now; }
        Object about = entity != null ? entity.getUniqueId()
                : block != null ? List.of(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ(), form)
                : List.of(place.getWorld().getUID(), place.getBlockX(), place.getBlockY(), place.getBlockZ());
        var asked = new Asked(actor.getUniqueId(), kind, about);
        Boolean known = answers.get(asked);
        if (known != null) return known;
        boolean answer = answer(kind, actor, block, entity, place, form);
        answers.put(asked, answer);
        return answer;
    }

    private boolean answer(Kind kind, Player actor, Block block, Entity entity, Location place, Form form) {
        boolean broken = form == Form.BROKEN, arranged = form == Form.ARRANGED;
        // A figure another plugin put there, or a stand nobody is meant to touch.
        if (arranged && (entity.hasMetadata("NPC") || entity.isInvulnerable())) return false;
        if (!plain(kind, actor, block, entity)) return false;
        // In adventure mode the game lets a hand place and break nothing. (A tool the server made for breaking some
        // block there is not looked at: an ability is not that tool.) An act that only needs ground the holder may
        // build on, and changes none of it, is not a hand at a block. An armor stand is held to the same: the game lets
        // nobody in adventure mode take one down.
        if (form != Form.GROUND && actor.getGameMode() == GameMode.ADVENTURE) return false;
        if (actor.hasPermission(BYPASS)) return true;
        var own = new ArtifactActEvent(actor, kind, block, entity, place);
        events.accept(own);
        if (own.isCancelled()) return false;
        // Nobody can be asked directly about arriving somewhere; the teleport that follows is that question.
        if (kind != Kind.ENTER && useHooks.getAsBoolean()) for (Hook hook : hooks) if (!allows(hook, kind, actor, block, entity, form)) return false;
        return !(askByEvents.test(kind) || hookLost) || (broken ? brokenByEvent(actor, block) : arranged ? arrangedByEvent(actor, entity) : byEvent(kind, actor, block, entity));
    }

    /**
     * A hook that fails is no reason for an ability to fail: it is named once and not asked again. From then on
     * questions are asked by events whatever the setting says, so that the ground it guarded is not left open.
     */
    private boolean hookLost;
    private boolean allows(Hook hook, Kind kind, Player actor, Block block, Entity entity, Form form) {
        try { return form == Form.BROKEN ? hook.allowsBreaking(actor, block) : form == Form.ARRANGED ? hook.allowsArranging(actor, entity) : hook.allows(kind, actor, block, entity); }
        catch (Exception | LinkageError failure) { lost(hook, failure); return true; }
    }
    private void lost(Hook hook, Throwable failure) {
        if (hooks.remove(hook)) logger.log(Level.WARNING, hook.plugin() + " could not be asked and is not asked directly again until the next start. "
                + "Until then it is asked by events, also where protection.ask-by-events is off.", failure);
        hookLost = true;
    }

    /** What the game itself would not let a hand do, whoever guards the ground. */
    private static boolean plain(Kind kind, Player actor, Block block, Entity entity) {
        return switch (kind) {
            case BUILD, USE -> !spawnProtected(actor, block);
            case HARM -> entity instanceof Player other ? fair(actor, other) : creature(entity);
            case TEND -> entity instanceof Player other ? !other.hasMetadata("NPC") && other.getGameMode() != GameMode.SPECTATOR && actor.canSee(other) : creature(entity);
            case ENTER -> true;
        };
    }

    /** A blow at another player is fair where the world allows fights, at somebody who is there to be fought. */
    private static boolean fair(Player actor, Player other) {
        return !other.hasMetadata("NPC") && other.getWorld().getPVP() && !other.isInvulnerable() && actor.canSee(other)
                && (other.getGameMode() == GameMode.SURVIVAL || other.getGameMode() == GameMode.ADVENTURE);
    }

    /** A creature of the world: not a figure another plugin put there, and not something that only looks like one. */
    private static boolean creature(Entity entity) {
        return !entity.hasMetadata("NPC") && !entity.isInvulnerable() && !(entity instanceof Display) && !(entity instanceof Marker)
                && !(entity instanceof ArmorStand) && !(entity instanceof Mannequin);
    }

    /**
     * The server's spawn protection: around the spawn of the overworld only those who run the server change anything.
     * The game checks this for a hand and not for a plugin, so it is checked here.
     */
    public static boolean spawnProtected(Player player, Block block) {
        int radius = Bukkit.getSpawnRadius();
        if (player.isOp() || radius <= 0 || block.getWorld().getEnvironment() != World.Environment.NORMAL) return false;
        var spawn = block.getWorld().getSpawnLocation();
        return Math.max(Math.abs((long) block.getX() - spawn.getBlockX()), Math.abs((long) block.getZ() - spawn.getBlockZ())) <= radius;
    }

    /** The block broken by the actor's hand: what every such plugin takes for its being taken away. Nothing is broken. */
    private boolean brokenByEvent(Player actor, Block block) {
        var question = new BlockBreakEvent(block, actor);
        return Questions.ask(question, events, () -> !question.isCancelled());
    }

    /**
     * The two events a hand on an armor stand is: one for the spot on it that was clicked, and one for the stand. A
     * plugin that guards stands may listen to either.
     */
    private boolean arrangedByEvent(Player actor, Entity stand) {
        var spot = new PlayerInteractAtEntityEvent(actor, stand, new org.bukkit.util.Vector(0, stand.getHeight() / 2, 0), EquipmentSlot.HAND);
        if (!Questions.ask(spot, events, () -> !spot.isCancelled())) return false;
        var hand = new PlayerInteractEntityEvent(actor, stand, EquipmentSlot.HAND);
        return Questions.ask(hand, events, () -> !hand.isCancelled());
    }

    private boolean byEvent(Kind kind, Player actor, Block block, Entity entity) {
        switch (kind) {
            case BUILD -> {
                // The block put where it already is: what every such plugin takes for a hand changing it.
                var question = new BlockPlaceEvent(block, block.getState(), block.getRelative(BlockFace.DOWN),
                        actor.getInventory().getItemInMainHand(), actor, true, EquipmentSlot.HAND);
                boolean marked = marks.marked(block);
                boolean allowed = Questions.ask(question, events, () -> Questions.built(question));
                // Nothing was placed, so a record of placed blocks is left as it was.
                if (!marked && marks.marked(block)) marks.unmark(block);
                return allowed;
            }
            case USE -> {
                // An empty hand, so that the answer is about the block and not about what the player happens to hold.
                var question = new PlayerInteractEvent(actor, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND);
                boolean sat = actor.isInsideVehicle();
                boolean allowed = Questions.ask(question, events, () -> Questions.used(question));
                // A plugin that seats whoever clicks a stair with an empty hand took the question for a click: seen with
                // GSit, which sat the player down and cancelled the click. Such a plugin acts only on a click nobody
                // before it refused, so the seat is the answer: nobody refused. The player is stood up again.
                if (!sat && actor.isInsideVehicle()) { actor.leaveVehicle(); return true; }
                return allowed;
            }
            case TEND -> {
                var question = new PlayerInteractEntityEvent(actor, entity, EquipmentSlot.HAND);
                return Questions.ask(question, events, () -> !question.isCancelled());
            }
            case HARM -> {
                // A blow that takes nothing: whoever would stop the actor from hurting this one stops it all the same.
                var question = new EntityDamageByEntityEvent(actor, entity, EntityDamageEvent.DamageCause.ENTITY_ATTACK, blow.apply(actor), 0.0);
                return Questions.ask(question, events, () -> !question.isCancelled());
            }
            default -> { return true; }
        }
    }
}
