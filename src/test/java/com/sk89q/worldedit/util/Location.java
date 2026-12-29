package com.sk89q.worldedit.util;

import com.sk89q.worldedit.world.World;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public record Location(World world, double x, double y, double z) {}
