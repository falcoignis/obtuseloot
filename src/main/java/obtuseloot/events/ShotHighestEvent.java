package obtuseloot.events;

import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.entity.EntityEvent;

/**
 * A player's shot has stopped rising. The game has no event for this, so the plugin watches the shots of players whose
 * items care and calls this one. Cancelling it keeps the plugin's abilities from answering.
 */
public final class ShotHighestEvent extends EntityEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player shooter;
    private boolean cancelled;
    public ShotHighestEvent(Player shooter, Projectile shot) { super(shot); this.shooter = shooter; }
    public Player getShooter() { return shooter; }
    @Override public Projectile getEntity() { return (Projectile) entity; }
    @Override public boolean isCancelled() { return cancelled; }
    @Override public void setCancelled(boolean cancel) { cancelled = cancel; }
    @Override public HandlerList getHandlers() { return HANDLERS; }
    public static HandlerList getHandlerList() { return HANDLERS; }
}
