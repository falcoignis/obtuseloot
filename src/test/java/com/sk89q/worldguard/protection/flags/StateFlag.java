package com.sk89q.worldguard.protection.flags;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public final class StateFlag {
    private final String name;
    public StateFlag(String name) { this.name = name; }
    public String getName() { return name; }
}
