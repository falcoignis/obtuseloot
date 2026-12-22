package obtuseloot.significance;

public record ArtifactSignificanceProfile(
        String lineage,
        String functionalIdentity,
        String state,
        String distinctness,
        String age
) {
    /** The part that stays true while an item lies in a chest: no age and no comparison with other items. */
    public String title() {
        return lineage + " — " + functionalIdentity + ", " + state;
    }

    public String format() {
        return lineage + " " + functionalIdentity + " — " + state + ", " + distinctness + ", " + age;
    }
}
