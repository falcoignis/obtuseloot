package obtuseloot.abilities;

public record AbilityRuntimeContext(AbilitySource source,
                                    boolean intentional,
                                    boolean coalesced,
                                    boolean chunkAware,
                                    Long chunkKey,
                                    String world,
                                    String dimension,
                                    org.bukkit.block.data.BlockData clickedBlockState,
                                    boolean taken) {
    public static AbilityRuntimeContext passive(AbilitySource source) {
        return new AbilityRuntimeContext(source, false, false, false, null, null, null, null, false);
    }

    public static AbilityRuntimeContext passive(AbilitySource source, String world, String dimension) {
        return new AbilityRuntimeContext(source, false, false, false, null, world, dimension, null, false);
    }

    public static AbilityRuntimeContext intentional(AbilitySource source) {
        return new AbilityRuntimeContext(source, true, false, false, null, null, null, null, false);
    }

    public static AbilityRuntimeContext intentional(AbilitySource source, String world, String dimension) {
        return new AbilityRuntimeContext(source, true, false, false, null, world, dimension, null, false);
    }

    /** Carries the clicked block's state as it was when the event fired, before vanilla's interaction changed it. */
    public static AbilityRuntimeContext intentional(AbilitySource source, String world, String dimension,
                                                    org.bukkit.block.data.BlockData clickedBlockState) {
        return new AbilityRuntimeContext(source, true, false, false, null, world, dimension, clickedBlockState, false);
    }

    public static AbilityRuntimeContext chunkAware(AbilitySource source, long chunkKey, boolean coalesced) {
        return new AbilityRuntimeContext(source, false, coalesced, true, chunkKey, null, null, null, false);
    }

    public static AbilityRuntimeContext chunkAware(AbilitySource source, long chunkKey, boolean coalesced, String world, String dimension) {
        return new AbilityRuntimeContext(source, false, coalesced, true, chunkKey, world, dimension, null, false);
    }

    /**
     * The same click, which the game itself had a use for: it opened a door, placed what the other hand held, tilled
     * the ground, raised a shield. Such a click did not ask the item for anything, and what an item does only when
     * asked ({@link obtuseloot.abilities.sense.Sense.Reach#ASKED}) is not done on it.
     */
    public AbilityRuntimeContext taken(boolean taken) {
        return new AbilityRuntimeContext(source, intentional, coalesced, chunkAware, chunkKey, world, dimension, clickedBlockState, taken);
    }
}
