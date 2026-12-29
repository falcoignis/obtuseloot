package com.sk89q.worldedit.bukkit;

import com.sk89q.worldedit.util.Location;
import com.sk89q.worldedit.world.World;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public final class BukkitAdapter {
    private BukkitAdapter() {}
    public static World adapt(org.bukkit.World world) { String name = world.getName(); return () -> name; }
    public static Location adapt(org.bukkit.Location at) { return new Location(adapt(at.getWorld()), at.getX(), at.getY(), at.getZ()); }
}
