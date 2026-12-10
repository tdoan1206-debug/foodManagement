package com.foodmanagement.security;

import java.util.Optional;

/** One in-memory session is sufficient for this single-user desktop application. */
public final class SessionManager {
    private UserSession current;

    public synchronized Optional<UserSession> current() {
        return Optional.ofNullable(current);
    }

    public synchronized boolean isAuthenticated() {
        return current != null;
    }

    public synchronized UserSession requireSession() {
        if (current == null) {
            throw new SecurityException("Vui lòng đăng nhập để tiếp tục.");
        }
        return current;
    }

    public synchronized void start(UserSession session) {
        if (current != null) {
            throw new IllegalStateException("Đã có phiên đăng nhập.");
        }
        current = session;
    }

    public synchronized void end() {
        current = null;
    }
}
