package obtuseloot.lineage;

/** Keeps what each lineage has learned, one record per lineage, so only lineages in use have to be in memory. */
public interface LineageStateStore {
    /** Returns null only when nothing was ever saved for this lineage; a record that cannot be read throws. */
    String loadLineageState(String lineageId);

    void saveLineageState(String lineageId, String state);
}
