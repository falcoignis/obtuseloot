package obtuseloot.text;

import obtuseloot.artifacts.Artifact;

/** The chat message for a lasting change: which item changed, what it became, and one line of story. */
public final class TransitionMessage {
    private TransitionMessage() {
    }

    /** Names the kind of equipment, not the artifact, because the change also gives the artifact a new name. */
    public static String of(String color, Artifact artifact, String change, String result, String story) {
        return color + "Your " + ReadableNames.kind(artifact.getItemCategory()) + " " + change + ": §f"
                + ReadableNames.title(result) + "\n§7§o" + story;
    }
}
