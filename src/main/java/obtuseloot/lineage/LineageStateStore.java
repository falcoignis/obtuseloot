package obtuseloot.lineage;

/** Keeps what each lineage has learned, one record per lineage, so only lineages in use have to be in memory. */
public interface LineageStateStore {
    /** Returns null only when nothing was ever saved for this lineage; a record that cannot be read throws. */
    String loadLineageState(String lineageId);

    void saveLineageState(String lineageId, String state);

    /**
     * Saves many records as one transaction, so that the server waits for the disk once and not once for each record.
     * A store that can do this runs {@code writes} and returns true once all of it is stored. If it throws, none of it
     * was stored: whoever called then saves the records one by one, so that a record that cannot be written holds up
     * only itself. A store without transactions (files) runs nothing and returns false, and the caller saves the
     * records one by one as it always did.
     */
    default boolean inOneTransaction(Runnable writes) { return false; }
}
