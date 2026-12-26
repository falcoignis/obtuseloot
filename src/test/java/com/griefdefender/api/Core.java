package com.griefdefender.api;

import java.util.UUID;

/** Stand-in: see {@link GriefDefender}. */
public interface Core {
    User getUser(UUID id);
}
