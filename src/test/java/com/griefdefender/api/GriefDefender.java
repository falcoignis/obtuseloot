package com.griefdefender.api;

/** A stand-in with the shape of GriefDefender 3.1.10's entry point, for the test of the hook. Not GriefDefender's code. */
public final class GriefDefender {
    private GriefDefender() { }
    public static Core core;
    public static Core getCore() { return core; }
}
