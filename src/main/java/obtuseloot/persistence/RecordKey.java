package obtuseloot.persistence;

import java.util.Locale;

/** Names one stored record: what kind of record it is, and which one of that kind. */
record RecordKey(Kind kind, String id) {
    enum Kind { ITEM_PROFILE, STATE, LINEAGE, PLAYER_FILE, PLAYER_ARTIFACT, PLAYER_REPUTATION, SPECIES }

    @Override public String toString() {
        return kind.name().toLowerCase(Locale.ROOT).replace('_', ' ') + " " + id;
    }
}
