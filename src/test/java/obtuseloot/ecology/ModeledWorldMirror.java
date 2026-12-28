package obtuseloot.ecology;

/** What of the test world's mirror of the plugin's rules a test outside this package may ask. */
public final class ModeledWorldMirror {
    private ModeledWorldMirror() { }
    public static String single(obtuseloot.abilities.verbs.Verbs verbs, String act) { return ModeledWorld.single(verbs, act); }
}
