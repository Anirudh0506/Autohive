package com.autohive.users.service;

import java.util.UUID;

/** Implemented by the auth module so the users module can end sessions without depending on auth internals. */
public interface SessionRevoker {
    void revokeAllSessions(UUID userId);
}
