package com.griefdefender.api.claim;

/** Stand-in: see {@link com.griefdefender.api.GriefDefender}. */
public final class TrustTypes {
    private TrustTypes() { }
    public static final TrustType ACCESSOR = () -> "accessor", CONTAINER = () -> "container", BUILDER = () -> "builder";
}
