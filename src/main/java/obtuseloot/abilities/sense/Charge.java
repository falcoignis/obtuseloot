package obtuseloot.abilities.sense;

import java.util.Objects;
import java.util.UUID;

/**
 * How much of an ability's own charges is spent, as an item keeps it. {@code used} counts charges and parts of one, so a
 * charge that is half back is 0.5. {@code stamp} is when time was last counted: the clock in milliseconds for charges that
 * return while the holder is away, the holder's own ticks of play for those that return only while they play. Play is
 * always somebody's, so {@code holder} says whose it was.
 */
public record Charge(double used, long stamp, UUID holder) {
    public static final Charge FULL = new Charge(0, 0, null);
    public Charge {
        if (!(used >= 0)) throw new IllegalArgumentException("Not a charge");
    }

    /**
     * The same after the time that has passed. {@code price} is what one charge costs in ticks. By the clock a tick is a
     * twentieth of a second whether or not anyone is there; a tick of play pays double, as it only runs while the holder
     * does. Play that was someone else's brings nothing back.
     */
    public Charge settled(Sense.Pace pace, long price, long clockMillis, long playTicks, UUID now) {
        if (!(pace.by() instanceof Sense.Wait wait)) return capped(pace);
        long time = wait.away() ? clockMillis : playTicks;
        UUID whose = wait.away() ? null : now;
        if (used <= 0 || stamp <= 0 || !Objects.equals(whose, holder)) return new Charge(Math.min(used, pace.charges()), time, whose);
        double ticks = wait.away() ? (time - stamp) / 50.0 : (time - stamp) * 2.0;
        return new Charge(Math.max(0, Math.min(used, pace.charges()) - Math.max(0, ticks) / Math.max(1, price)), time, whose);
    }
    /** After something the holder did that pays that many ticks of a charge. */
    public Charge paid(Sense.Pace pace, long ticks, long price) {
        return new Charge(Math.max(0, Math.min(used, pace.charges()) - Math.max(0, ticks) / (double) Math.max(1, price)), stamp, holder);
    }
    private Charge capped(Sense.Pace pace) { return used <= pace.charges() ? this : new Charge(pace.charges(), stamp, holder); }
    /** Whole charges ready to be spent. */
    public int left(Sense.Pace pace) { return (int) Math.floor(pace.charges() - Math.min(used, pace.charges()) + 1e-9); }
    public Charge spent() { return new Charge(used + 1, stamp, holder); }

    public String encode() { return used + ";" + stamp + ";" + (holder == null ? "" : holder); }
    public static Charge parse(String text) {
        String[] parts = text.split(";", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Not a charge: " + text);
        return new Charge(Double.parseDouble(parts[0]), Long.parseLong(parts[1]), parts[2].isEmpty() ? null : UUID.fromString(parts[2]));
    }
}
