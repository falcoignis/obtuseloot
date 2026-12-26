package obtuseloot.abilities.verbs;

/** Lets a test elsewhere read the ground the stage takes for soil. */
public final class StageSoil {
    public static boolean is(org.bukkit.Material ground) { return Stage.SOIL.contains(ground); }
    private StageSoil() { }
}
