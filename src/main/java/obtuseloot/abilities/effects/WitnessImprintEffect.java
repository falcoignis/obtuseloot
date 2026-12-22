package obtuseloot.abilities.effects;

import obtuseloot.abilities.*;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * The first social ability (owner, 2026-12-21): "seeing" another player means sharing the holder's chunk in the same
 * world. No line of sight or targeting is required; vanished, invisible and spectating players are never
 * reported.
 */
public final class WitnessImprintEffect extends MeasuredUtilityEffect {
    private final Function<Player, List<Player>> sameChunkPlayers;

    public WitnessImprintEffect() { this(WitnessImprintEffect::playersInSameChunk); }
    // Tests substitute the world lookup; the rest of the effect is the production path.
    WitnessImprintEffect(Function<Player, List<Player>> sameChunkPlayers) {
        super("witness-imprint", 3, 100);
        this.sameChunkPlayers = Objects.requireNonNull(sameChunkPlayers);
    }

    @Override protected Report prepare(AbilityDefinition definition, AbilityEventContext context, Player player, double output) {
        var seen = new ArrayList<Player>();
        for (Player other : sameChunkPlayers.apply(player)) {
            if (other == null || other.getUniqueId().equals(player.getUniqueId()) || !other.isOnline()
                    || other.getGameMode() == GameMode.SPECTATOR || other.isInvisible() || !player.canSee(other)) continue;
            seen.add(other);
        }
        if (seen.isEmpty()) return null;
        seen.sort(Comparator.comparing(Player::getName, String.CASE_INSENSITIVE_ORDER));
        var facts = new ArrayList<String>();
        var identities = new ArrayList<String>();
        for (Player other : seen) {
            facts.add(other.getName() + " shares this chunk");
            identities.add(other.getUniqueId().toString());
        }
        // The same company seen again keeps one identity, so repeats stay redundant.
        var report = information("Witness Imprint", facts, identities, output, "witness");
        return report.about(identities.subList(0, (int) report.benefit()));
    }

    // Travelling together stays quiet; meeting the same company again after five minutes apart is announced.
    @Override protected long repeatQuietTicks(AbilityEventContext context) { return 6_000L; }

    public static List<Player> playersInSameChunk(Player holder) {
        var location = holder.getLocation();
        int chunkX = location.getBlockX() >> 4, chunkZ = location.getBlockZ() >> 4;
        var result = new ArrayList<Player>();
        for (Player other : holder.getWorld().getPlayers()) {
            var at = other.getLocation();
            if (at.getBlockX() >> 4 == chunkX && at.getBlockZ() >> 4 == chunkZ) result.add(other);
        }
        return result;
    }
}
