package com.sk89q.worldguard;

import com.sk89q.worldguard.internal.platform.WorldGuardPlatform;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public final class WorldGuard {
    /** Set by the test: what the stand-in answers, and what it was asked. */
    public static volatile WorldGuardPlatform platform;
    private static final WorldGuard INSTANCE = new WorldGuard();
    private WorldGuard() {}
    public static WorldGuard getInstance() { return INSTANCE; }
    public WorldGuardPlatform getPlatform() { return platform; }
}
