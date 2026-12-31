package obtuseloot.abilities.verbs;

import obtuseloot.abilities.AbilityTrigger;
import obtuseloot.abilities.sense.Sense;
import obtuseloot.abilities.sense.Thing;
import obtuseloot.config.RuntimeSettings;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * One plain thing an evolved ability can do: throw its holder, hold a shot in the air, change a size. What it is done to,
 * on what occasion and with what {@link Sense.Dial dials} is the ability's own, inherited and varied like the rest of it.
 * Nothing here knows any ability, and a verb never decides when it is used.
 *
 * <p>What one use costs is set by hand: a base amount, which a server can change, and a second of recovery for every unit
 * of the dial that makes it more: a block further, a second longer. So a stronger act comes back more slowly.
 */
public abstract class Verb {
    /** Whom it is about to be done by, on what occasion, to what: the thing as the ability sees it and as the server has it. */
    public record Doing(Player player, AbilityTrigger occasion, Thing at, Object subject, Sense.Reach reach) {
        public boolean self() { return reach == Sense.Reach.HOLDER || reach == Sense.Reach.ASKED; }
    }

    private final Sense.Skill skill;
    private final long base, each;
    private final String sized;

    /** {@code sized} names the dial each unit of which costs {@code each} ticks more; null when nothing does. */
    protected Verb(Sense.Skill skill, long base, long each, String sized) {
        this.skill = skill; this.base = base; this.each = each; this.sized = sized;
    }
    public final Sense.Skill skill() { return skill; }
    public final String name() { return skill.name(); }
    /** Players have every verb unless a server takes one away. */
    public final String permission() { return "obtuseloot.verb." + name(); }
    /** What one use costs, in ticks of recovery. */
    public final long ticks(List<String> args) {
        if (skill.show()) return 0;
        return Math.max(0, RuntimeSettings.get().utilityRecovery("verb_" + name(), base)) + (sized == null ? 0 : each * skill.count(sized, args));
    }
    protected final int count(String dial, List<String> args) { return skill.count(dial, args); }
    protected final String value(String dial, List<String> args) { return skill.value(dial, args); }

    /** As a player reads it: "vaults you over it". {@code self}: done to the holder with regard to nothing else. {@code kept}: for as long as the item is worn. */
    public abstract String says(List<String> args, boolean self, boolean kept);
    /** A word to name an ability after: "Vault". */
    public abstract String noun(List<String> args);
    /** What it would do now, or null when there is nothing it could do. Nothing changes before the act is committed. */
    public abstract Sense.Act act(Stage stage, Doing doing, List<String> args);
    /**
     * Whether one body has one of these at a time, so that a second in the same ability could never do anything: the
     * first is not begun yet when the second is weighed, and both would be paid for.
     */
    public boolean once() { return false; }
    /** What it keeps up on a holder for as long as the item is worn; null for a verb that keeps nothing up. */
    public Sense.Kept keep(Stage stage, Player player, List<String> args) { return null; }

    /** The occasions on which a blow passed between the holder and the creature at hand. */
    private static final java.util.Set<AbilityTrigger> BLOWS = java.util.EnumSet.of(AbilityTrigger.ON_STRIKE, AbilityTrigger.ON_HURT,
            AbilityTrigger.ON_BLOCKED, AbilityTrigger.ON_PROJECTILE_HIT);
    /**
     * Whether this may be done to a creature the holder met. Nobody is asked about one they have just traded a blow
     * with: the game and whoever guards the two let that blow pass. A click is no such leave. Then the guards are asked,
     * as for a blow when it is done {@code against} the creature's will and as for a helping hand when it is not.
     * The holder, and a shot of their own, are theirs to do with as they like.
     */
    protected static boolean may(Doing doing, org.bukkit.entity.Entity other, boolean against) {
        if (doing.reach() != Sense.Reach.MET || other == doing.player() || BLOWS.contains(doing.occasion())) return true;
        return against ? obtuseloot.protection.Ask.harm(doing.player(), other) : obtuseloot.protection.Ask.tend(doing.player(), other);
    }

    /** Seen, not told: what a verb does needs no line of text. */
    protected final Sense.Act doing(Doing doing, List<String> args, Runnable commit) {
        return new Sense.Act(name(), doing.at(), "", ticks(args), commit, false, skill.show(), doing.reach() == Sense.Reach.TOWARD);
    }
    static String seconds(int seconds) { return seconds + " s"; }
    static String blocks(double blocks) {
        String number = blocks == Math.rint(blocks) ? Long.toString((long) blocks) : Double.toString(blocks);
        return number + (blocks == 1 ? " block" : " blocks");
    }
    static String words(String name) { return name.replace('_', ' ').replace('.', ' '); }
    static String title(String name) {
        var title = new StringBuilder();
        for (String word : name.split("[_. ]+")) if (!word.isEmpty()) title.append(title.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return title.toString();
    }
}
