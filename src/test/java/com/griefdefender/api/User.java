package com.griefdefender.api;

import com.griefdefender.api.claim.TrustType;

/** Stand-in: see {@link GriefDefender}. The questions as GriefDefender 3.1.10 declares them. */
public interface User {
    boolean canBreak(Object location);
    boolean canPlace(Object placed, Object location);
    boolean canUseBlock(Object location, TrustType trust, boolean leftClick, boolean rightClick);
    boolean canInteractWithEntity(Object with, Object entity, TrustType trust);
    boolean canHurtEntity(Object with, Object entity);
}
