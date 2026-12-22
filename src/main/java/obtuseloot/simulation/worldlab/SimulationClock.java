package obtuseloot.simulation.worldlab;

public class SimulationClock {
    private int day;

    public void advanceDay() {
        day++;
    }

    public int day() {
        return day;
    }

    /** A simulated session is one Minecraft day of game time, the same clock the server runs its ecology on. */
    public long gameTimeMs() {
        return (day + 1L) * 24_000L * 50L;
    }

    public int week() {
        return Math.max(1, (day / 7) + 1);
    }
}
