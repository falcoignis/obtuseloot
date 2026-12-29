package com.sk89q.worldguard.protection.regions;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public abstract class RegionContainer {
    public abstract RegionQuery createQuery();
}
