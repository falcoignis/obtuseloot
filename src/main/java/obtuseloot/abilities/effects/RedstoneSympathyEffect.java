package obtuseloot.abilities.effects;

import obtuseloot.abilities.*;
import org.bukkit.Material;
import org.bukkit.block.data.*;
import org.bukkit.block.data.type.*;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import java.util.ArrayList;
import java.util.Locale;

/** Target-local block data only: no inventories, neighboring machines, chunk loads or circuit edits. */
public final class RedstoneSympathyEffect extends MeasuredUtilityEffect {
    public RedstoneSympathyEffect() { super("redstone-sympathy", 4, 80); }
    @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
        if (!(context.liveEvent() instanceof PlayerInteractEvent event) || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.getClickedBlock() == null) return null;
        var block = event.getClickedBlock();
        if (!block.getWorld().getUID().equals(player.getWorld().getUID())
                || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) return null;
        // Report the state the player clicked, not the state vanilla's interaction left behind.
        var clicked = context.runtimeContext() == null ? null : context.runtimeContext().clickedBlockState();
        if (clicked != null && clicked.getMaterial() != block.getType()) return null;
        var data = clicked != null ? clicked : block.getBlockData();
        // Candles, furnaces and campfires can be lit too, but not by redstone.
        boolean redstoneLight = switch (block.getType()) {
            case REDSTONE_TORCH, REDSTONE_WALL_TORCH, REDSTONE_LAMP -> data instanceof Lightable;
            default -> false;
        };
        if (!(data instanceof AnaloguePowerable || data instanceof Powerable || data instanceof Switch
                || data instanceof Repeater || data instanceof org.bukkit.block.data.type.Comparator
                || data instanceof Piston || data instanceof Hopper || data instanceof Dispenser
                || data instanceof Crafter || redstoneLight)) return null;
        var facts = new ArrayList<String>();
        facts.add(block.getType().name().toLowerCase(Locale.ROOT).replace('_', ' '));
        if (data instanceof AnaloguePowerable power) facts.add("signal " + power.getPower() + " of " + power.getMaximumPower());
        if (data instanceof Powerable power) facts.add(power.isPowered() ? "powered" : "not powered");
        if (data instanceof Repeater repeater) {
            facts.add("delay " + repeater.getDelay() + " of " + repeater.getMaximumDelay()); facts.add(repeater.isLocked() ? "locked" : "not locked");
        }
        if (data instanceof org.bukkit.block.data.type.Comparator comparator) facts.add(comparator.getMode().name().toLowerCase(Locale.ROOT) + " mode");
        if (data instanceof Piston piston) facts.add(piston.isExtended() ? "extended" : "retracted");
        if (data instanceof Hopper hopper) facts.add(hopper.isEnabled() ? "running" : "stopped by redstone");
        if (data instanceof Dispenser dispenser) facts.add(dispenser.isTriggered() ? "triggered" : "not triggered");
        if (data instanceof Crafter crafter) facts.add(crafter.isTriggered() ? "triggered" : "not triggered");
        if (redstoneLight) facts.add(((Lightable) data).isLit() ? "lit" : "not lit");
        if (data instanceof Directional facing) facts.add("facing " + facing.getFacing().name().toLowerCase(Locale.ROOT));
        if (data instanceof RedstoneWire wire) {
            // One fact for each way of connecting, not one for each side: four sides in full ran to a line and a half of chat.
            var sides = new ArrayList<String>(); var climbs = new ArrayList<String>();
            for (var face : wire.getAllowedFaces().stream().sorted().toList()) switch (wire.getFace(face)) {
                case UP -> climbs.add(face.name().toLowerCase(Locale.ROOT));
                case SIDE -> sides.add(face.name().toLowerCase(Locale.ROOT));
                case NONE -> { }
            }
            if (!sides.isEmpty()) facts.add("connects " + String.join(", ", sides));
            if (!climbs.isEmpty()) facts.add("climbs " + String.join(", ", climbs));
            if (sides.isEmpty() && climbs.isEmpty()) facts.add("connected to nothing");
        }
        return information("Redstone Sympathy", facts, output,
                "block:" + block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ())
                .about(java.util.List.of(ServerSurroundings.subject(block)));
    }
}
