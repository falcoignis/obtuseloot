package obtuseloot.protection;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Asked before an ability of an artifact acts on something that may be somebody's: a block, a creature, another player
 * or the place its holder is about to be carried to. Cancel it and the ability does nothing and costs nothing.
 *
 * <p>It is called on the server thread, before anything has changed, and may be called for an act that then does not
 * happen because somebody asked later refuses it. It is for plugins that guard something in a way the game's own
 * events do not tell: nothing needs to listen for an ability to work.
 */
public final class ArtifactActEvent extends Event implements Cancellable {
    /** What is about to be done. One kind for each question of {@link Wardens}. */
    public enum Kind {
        /** A block is changed, placed or taken away; or an armor stand is arranged, and then both the stand and the block it stands in are given. */
        BUILD,
        /** A block is used as a hand would use it: a door, a furnace, a lever. */
        USE,
        /** A creature is helped or called. */
        TEND,
        /** A creature or a player is moved, held, changed or hurt against its will. */
        HARM,
        /** The actor is carried to a place. */
        ENTER
    }

    private static final HandlerList HANDLERS = new HandlerList();
    private final Player actor;
    private final Kind kind;
    private final Block block;
    private final Entity entity;
    private final Location place;
    private boolean cancelled;

    public ArtifactActEvent(Player actor, Kind kind, Block block, Entity entity, Location place) {
        this.actor = java.util.Objects.requireNonNull(actor, "actor");
        this.kind = java.util.Objects.requireNonNull(kind, "kind");
        if (block == null && entity == null && place == null) throw new IllegalArgumentException("An act is done to something");
        this.block = block; this.entity = entity; this.place = place == null ? null : place.clone();
    }

    /** Whose artifact is about to act. */
    public Player getActor() { return actor; }
    public Kind getKind() { return kind; }
    /** The block asked about; null when the act is on a creature or a place. For an armor stand, the one it stands in. */
    public Block getBlock() { return block; }
    /** The creature, player or armor stand asked about; null when the act is on a block or a place. */
    public Entity getEntity() { return entity; }
    /** Where the act happens: the place itself, or where the block or the creature is. */
    public Location getPlace() { return place != null ? place.clone() : block != null ? block.getLocation() : entity.getLocation(); }

    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
