package obtuseloot.abilities;

public enum AbilityTrigger {
    ON_HIT,
    ON_KILL,
    ON_MULTI_KILL,
    ON_BOSS_KILL,
    ON_MOVEMENT,
    ON_LOW_HEALTH,
    ON_REPOSITION,
    ON_CHAIN_COMBAT,
    ON_DRIFT_MUTATION,
    ON_AWAKENING,
    ON_CONVERGENCE,
    ON_MEMORY_EVENT,
    ON_WORLD_SCAN,
    ON_STRUCTURE_SENSE,
    ON_BLOCK_HARVEST,
    ON_ENTITY_INSPECT,
    ON_BLOCK_INSPECT,
    ON_RITUAL_INTERACT,
    ON_SOCIAL_INTERACT,
    ON_WITNESS_EVENT,
    ON_CHUNK_ENTER,
    ON_BIOME_CHANGE,
    ON_STRUCTURE_DISCOVERY,
    ON_RESOURCE_HARVEST_STREAK,
    ON_ITEM_PICKUP,
    ON_REPEATED_BLOCK_PATTERN,
    ON_RITUAL_COMPLETION,
    ON_TIME_OF_DAY_TRANSITION,
    ON_PLAYER_WITNESS,
    ON_PLAYER_GROUP_ACTION,
    ON_PLAYER_TRADE,
    ON_WEATHER_CHANGE,
    ON_STRUCTURE_PROXIMITY,
    ON_ELEVATION_CHANGE,
    ON_AIR_JUMP,
    /** The holder is about to take damage or a harmful effect. */
    ON_HURT,
    /** A creature is about to turn on the holder. */
    ON_NOTICED,
    /** The holder's own blow landed on a creature. */
    ON_STRIKE,
    ON_SLAY,
    /** A block the holder broke is about to drop its items. */
    ON_BLOCK_BREAK,
    /** An arrow of the holder hit a block. */
    ON_PROJECTILE_LAND,
    ON_EAT,
    ON_BREED,
    ON_SNEAK,
    /** The holder stepped on something that gives way, such as farmland. */
    ON_TREAD;

    /**
     * Each of these is one real event that the ability answers at once, and its own recovery paces it. A budget on top
     * would let a fall through unsoftened now and then.
     */
    public boolean reaction() {
        return switch (this) {
            case ON_HURT, ON_NOTICED, ON_STRIKE, ON_SLAY, ON_BLOCK_BREAK, ON_PROJECTILE_LAND, ON_EAT, ON_BREED, ON_SNEAK, ON_TREAD -> true;
            default -> false;
        };
    }
}
