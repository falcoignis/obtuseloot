package com.sk89q.worldguard.internal.platform;

import com.sk89q.worldguard.config.ConfigurationManager;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.session.SessionManager;

/**
 * A stand-in with the name and the shape the plugin looks up when it asks WorldGuard about a seat, for
 * {@code ServerWardensTest}. Nothing of WorldGuard's or WorldEdit's own code is here.
 */
public interface WorldGuardPlatform {
    ConfigurationManager getGlobalStateManager();
    SessionManager getSessionManager();
    RegionContainer getRegionContainer();
}
