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
    ON_TREAD,
    /** The holder let fly an arrow, a trident or anything else that is thrown or shot. */
    ON_SHOOT,
    /** A shot of the holder's has stopped rising. */
    ON_PROJECTILE_APEX,
    /** The holder's raised shield took a blow. */
    ON_BLOCKED,
    ON_JUMP,
    /** The holder made something at a crafting grid. */
    ON_CRAFT,
    /** No event: what an evolved ability keeps up for as long as its item is worn. */
    ON_WORN,
    /** A shot of the holder's struck a creature and the server let it hurt. */
    ON_PROJECTILE_HIT;

    /**
     * Each of these is one real event that the ability answers at once, and its own recovery paces it. A budget on top
     * would let a fall through unsoftened now and then.
     */
    public boolean reaction() {
        return switch (this) {
            case ON_HURT, ON_NOTICED, ON_STRIKE, ON_SLAY, ON_BLOCK_BREAK, ON_PROJECTILE_LAND, ON_EAT, ON_BREED, ON_SNEAK, ON_TREAD,
                 ON_SHOOT, ON_PROJECTILE_APEX, ON_PROJECTILE_HIT, ON_BLOCKED, ON_JUMP, ON_CRAFT -> true;
            default -> false;
        };
    }

    /**
     * Whether the holder asks for something by it: a click with the item on a block or a creature, or a jump pressed in
     * the air, which does nothing else. Only then does what an ability does count as of use at once. Whatever an item
     * does by itself, in answer to a jump from the ground, a blow or a broken block, came unasked, and nothing in the
     * game says whether its holder wanted it.
     */
    public boolean asked() {
        return switch (this) {
            case ON_BLOCK_INSPECT, ON_ENTITY_INSPECT, ON_RITUAL_INTERACT, ON_SOCIAL_INTERACT, ON_AIR_JUMP -> true;
            default -> false;
        };
    }
}
