package obtuseloot.ecology;

import java.util.Objects;

/**
 * One thing an item does although nobody asked: which ability did it, the kind of thing the occasion was about, and when
 * in the game. Whatever it begins can keep this and say later that the holder wanted none of it
 * ({@link LocalEcosystem#refused}).
 */
public record Unasked(Fortunes.Trial trial, String kind, long tick) {
    public Unasked { Objects.requireNonNull(trial); }
    /** What is being done just now. Everything an ability does is done on the server's own thread, one thing at a time. */
    private static Unasked doing;
    /** What is being done unasked just now, or null when somebody asked for it. */
    public static Unasked doing() { return doing; }
    /** Does it as this; null when it was asked for. */
    public static void during(Unasked what, Runnable deed) {
        var before = doing;
        doing = what;
        try { deed.run(); } finally { doing = before; }
    }
}
