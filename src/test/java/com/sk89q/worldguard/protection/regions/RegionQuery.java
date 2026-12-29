package com.sk89q.worldguard.protection.regions;

import com.sk89q.worldedit.util.Location;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.protection.flags.StateFlag;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public abstract class RegionQuery {
    public abstract boolean testBuild(Location at, LocalPlayer player, StateFlag... flags);
    public abstract boolean testState(Location at, LocalPlayer player, StateFlag... flags);
}
