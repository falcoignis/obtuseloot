package obtuseloot.abilities.effects;

/** Player-readable lengths of game time (20 ticks per second at full speed). */
final class GameDurations {
    private GameDurations() {
    }

    static String describeTicks(long ticks) {
        long seconds = Math.max(0L, ticks) / 20L;
        if (seconds < 1L) return "under 1 s";
        long hours = seconds / 3600L, minutes = (seconds % 3600L) / 60L, rest = seconds % 60L;
        if (hours > 0L) return minutes > 0L ? hours + " h " + minutes + " min" : hours + " h";
        if (minutes > 0L) return rest > 0L ? minutes + " min " + rest + " s" : minutes + " min";
        return rest + " s";
    }
}
