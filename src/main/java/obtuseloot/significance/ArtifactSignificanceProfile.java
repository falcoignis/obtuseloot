package obtuseloot.significance;

public record ArtifactSignificanceProfile(
        String title,
        String lineage,
        String functionalIdentity,
        String state,
        String distinctness,
        String age
) {
    /** The whole profile for administrators; players are shown the title, which holds no internal terms. */
    public String format() {
        return lineage + " " + functionalIdentity + " — " + state + ", " + distinctness + ", " + age;
    }
}
