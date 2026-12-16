package com.foodmanagement.security;

import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** One in-memory session is sufficient for this single-user desktop application. */
public final class SessionManager {
    private final CopyOnWriteArrayList<Consumer<UserSession>> listeners = new CopyOnWriteArrayList<>();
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

    public void start(UserSession session) {
        synchronized (this) {
            if (current != null) {
                throw new IllegalStateException("Đã có phiên đăng nhập.");
            }
            current = session;
        }
        notifySessionChanged(session);
    }

    public void end() {
        synchronized (this) {
            current = null;
        }
        notifySessionChanged(null);
    }

    /** Ends only the session that was checked, even if another login has since started. */
    public void endIfCurrent(UserSession expected) {
        boolean ended = false;
        synchronized (this) {
            if (current == expected) {
                current = null;
                ended = true;
            }
        }
        if (ended) notifySessionChanged(null);
    }

    public synchronized boolean isCurrent(UserSession expected) {
        return expected != null && current == expected;
    }

    public synchronized void requireCurrent(UserSession expected) {
        if (!isCurrent(expected)) {
            throw new SecurityException("Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.");
        }
    }

    /** Registers a lightweight lifecycle observer; null denotes logout. */
    public AutoCloseable addSessionChangeListener(Consumer<UserSession> listener) {
        listeners.add(java.util.Objects.requireNonNull(listener));
        return () -> listeners.remove(listener);
    }

    private void notifySessionChanged(UserSession session) {
        for (Consumer<UserSession> listener : listeners) {
            try {
                listener.accept(session);
            } catch (RuntimeException ignored) {
                // Session transitions must not be blocked by an optional observer.
            }
        }
    }
}
