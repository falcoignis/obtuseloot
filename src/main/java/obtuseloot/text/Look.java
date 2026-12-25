package obtuseloot.text;

/**
 * One look for everything a player reads: on the item, in chat, above the hotbar and from the commands. It is made of
 * the game's own colours and of signs every client can draw, so nobody has to download anything.
 *
 * <p>Each colour means one thing. An item's name has the colour of its rarity. Whatever the plugin names itself, an
 * ability or a heading, is gold. A step in an item's own life is dark aqua. What is told is grey, what it is told
 * about is white, and what only holds a line together is dark grey.
 *
 * <p>Dark grey is for signs only, a dot, a colon, a bar: never for a word. On the dark ground of an item's tooltip and
 * of the chat it can hardly be read, which the pictures of the server kit showed on 2026-12-25 for "Traits" and
 * "Abilities". A word that says what a line holds is grey like anything else that is told.
 */
public final class Look {
    private Look() { }
    /** What is told. */
    public static final String TEXT = "§7";
    /** What it is told about: a name or a value within a line. */
    public static final String VALUE = "§f";
    /** What holds a line together: a sign between words, never a word. */
    public static final String DIM = "§8";
    /** An ability's name and a heading, wherever they stand. */
    public static final String NAMED = "§6";
    /** A step in an item's own life: awakened, converged, drifted. */
    public static final String STEP = "§3";
    /** The story an item tells of itself. */
    public static final String STORY = "§7§o";
    public static final String GOOD = "§a", BAD = "§c";
    /** Between two things on one line. */
    public static final String DOT = " " + DIM + "· ";
    /** Before each ability on an item. */
    public static final String ENTRY = "▸ ";

    /** "Abilities" over a list, "ObtuseLoot commands" over the help. */
    public static String heading(String text) { return NAMED + text; }
    /** A name and what goes with it: "Awakened · Stormcaller", "Springing Leap · 1 of 2 charges". */
    public static String pair(String color, String name, String with) { return color + name + DOT + with; }
    /**
     * What an ability reports, "Name: fact | fact", in the colours of the look. A line without a name is told as it is.
     */
    public static String told(String report) {
        int title = report.indexOf(':');
        if (title < 0) return TEXT + report;
        return NAMED + report.substring(0, title) + DIM + ":" + TEXT + report.substring(title + 1).replace(" | ", " " + DIM + "| " + TEXT);
    }
}
