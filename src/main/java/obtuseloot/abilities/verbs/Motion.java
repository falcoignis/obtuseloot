package obtuseloot.abilities.verbs;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** How fast to throw something so that it gets where it should, and where the points of a shape are. No server needed. */
public final class Motion {
    private Motion() { }
    /** What the game takes off an upward speed each tick, and what it leaves of it. */
    private static final double GRAVITY = 0.08, DRAG = 0.98, SLOWING = 0.91;

    /** How high something rises that starts upward at that speed, in blocks. */
    static double height(double speed) {
        double height = 0;
        for (double rising = speed; rising > 0; rising = (rising - GRAVITY) * DRAG) height += rising;
        return height;
    }
    /** How many ticks until it is back at the height it started from. */
    public static int flight(double speed) {
        double height = 0, rising = speed;
        int ticks = 0;
        do { height += rising; rising = (rising - GRAVITY) * DRAG; ticks++; } while (height > 0 && ticks < 400);
        return ticks;
    }
    /** The upward speed that carries something that many blocks up. */
    public static double rise(double blocks) {
        double low = 0, high = 4;
        for (int step = 0; step < 40; step++) { double middle = (low + high) / 2; if (height(middle) < blocks) low = middle; else high = middle; }
        return high;
    }
    /** The speed along the ground that carries a player about that many blocks before the air has slowed them down. */
    public static double dash(double blocks) { return blocks * (1 - SLOWING) + 0.25; }
    /** A throw that clears something that tall and comes down that far along {@code toward}, which is level and of length one. */
    public static Vector arc(Vector toward, double far, double tall) {
        double up = rise(Math.max(1.25, tall));
        int ticks = flight(up);
        double along = far * (1 - SLOWING) / (1 - Math.pow(SLOWING, ticks));
        return toward.clone().multiply(along).setY(up);
    }

    static final List<String> SHAPES = List.of("burst", "ring", "column", "halo", "spiral", "trail");
    /**
     * Where the particles of a shape are, from the feet of something that tall. {@code turn} moves on from one showing to
     * the next, so that a spiral winds and a burst is not the same burst twice.
     */
    public static List<Vector> points(String shape, double tall, long turn) {
        var points = new ArrayList<Vector>();
        var random = new java.util.Random(turn * 31 + shape.hashCode());
        switch (shape) {
            case "ring" -> { for (int at = 0; at < 16; at++) points.add(round(0.8, at / 16.0, 0.1)); }
            case "column" -> { for (int at = 0; at < 8; at++) points.add(new Vector(0, 0.1 + (tall + 0.4) * at / 7.0, 0)); }
            case "halo" -> { for (int at = 0; at < 10; at++) points.add(round(0.35, at / 10.0, tall + 0.3)); }
            case "spiral" -> { for (int at = 0; at < 16; at++) points.add(round(0.6, at / 8.0 + turn / 12.0, tall * at / 15.0)); }
            case "trail" -> { for (int at = 0; at < 6; at++) points.add(new Vector(random.nextDouble() * 0.6 - 0.3, 0.1 + random.nextDouble() * 0.3, random.nextDouble() * 0.6 - 0.3)); }
            default -> { for (int at = 0; at < 12; at++) points.add(new Vector(random.nextGaussian() * 0.35, tall / 2 + random.nextGaussian() * 0.35, random.nextGaussian() * 0.35)); }
        }
        return points;
    }
    private static Vector round(double radius, double turns, double height) {
        return new Vector(Math.cos(turns * 2 * Math.PI) * radius, height, Math.sin(turns * 2 * Math.PI) * radius);
    }
}
