package obtuseloot.abilities.sense;

/** What a sense can look at. The plugin reads the server; experiments supply a modeled world. Absent things are null. */
public interface Surroundings {
    Thing holder();
    /** What the input was about: the clicked block or creature, the harvested crop, the player who came near. */
    Thing target();
    /** The place this item was told to remember. */
    Thing mark();
    Thing at(double x, double y, double z);
    /** The nearest other thing of that kind and state that the holder can see, or the nearest such mark. */
    Thing nearest(Thing from, Sense.Nearest wanted);
    /** What the base ability of that name would do to the thing now; null when there is nothing to do, or nobody may. */
    default Sense.Act act(String name, Thing at) { return null; }
    /** The same for an act that takes arguments, such as how far or how long. */
    default Sense.Act act(String name, java.util.List<String> args, Thing at) { return args.isEmpty() ? act(name, at) : null; }
    /** Whether one body has one of that act at a time, so that naming it twice for the same thing is doing it once. */
    default boolean once(String name) { return false; }
    /** What that act would keep up on the holder for as long as the item is worn; null when it cannot, or nobody may. */
    default Sense.Kept keep(String name, java.util.List<String> args) { return null; }
    /**
     * How many characters other senses have put on the holder's line above the hotbar at this very moment. A player sees
     * one such line at a time, so what several worn items tell at once shares it.
     */
    default int taken() { return 0; }
}
