package obtuseloot.artifacts;

/**
 * How much an item tells or does beside what the server has made lately. It is worked out when the item's abilities
 * are first known and again when they change, and is kept with the item, so it stays true while the item lies in a
 * chest. It is a label and nothing else: no ability and no choice of a parent reads it.
 *
 * <p>The four are the game's own, with the game's colours, so the name of an item looks like any rare thing a player
 * knows. Each has a sign of its own for whoever cannot tell the colours apart.
 */
public enum Rarity {
    COMMON("Common", "§f", "◇"), UNCOMMON("Uncommon", "§e", "◆"), RARE("Rare", "§b", "✦"), EPIC("Epic", "§d", "★");

    private final String word, color, sign;
    Rarity(String word, String color, String sign) { this.word = word; this.color = color; this.sign = sign; }
    public String word() { return word; }
    public String color() { return color; }
    /** "✦ Rare" in its colour. */
    public String label() { return color + sign + " " + word; }

    /**
     * From the share of the items made lately that tell or do at least as much: at most one in two is uncommon, one in
     * eight rare, one in thirty-two epic.
     */
    public static Rarity of(double share) { return share <= 1 / 32.0 ? EPIC : share <= 1 / 8.0 ? RARE : share <= 1 / 2.0 ? UNCOMMON : COMMON; }
}
