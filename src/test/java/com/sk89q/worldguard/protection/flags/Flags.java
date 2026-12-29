package com.sk89q.worldguard.protection.flags;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public final class Flags {
    public static final StateFlag INTERACT = new StateFlag("interact");
    public static final StateFlag RIDE = new StateFlag("ride");
    public static final StateFlag ENTRY = new StateFlag("entry");
    public static final StateFlag PLACE_VEHICLE = new StateFlag("vehicle-place");
    private Flags() {}
}
