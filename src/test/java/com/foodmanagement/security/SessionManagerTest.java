package com.foodmanagement.security;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {
    @Test
    void startsAndEndsCredentialFreeSession() {
        SessionManager sessions = new SessionManager();
        assertTrue(sessions.current().isEmpty());
        assertThrows(SecurityException.class, sessions::requireSession);
        UserSession session = new UserSession(7, "staff", "Nhân viên", RoleCode.STAFF);
        sessions.start(session);
        assertEquals(session, sessions.requireSession());
        sessions.end();
        assertTrue(sessions.current().isEmpty());
        assertThrows(SecurityException.class, sessions::requireSession);
    }

    @Test
    void notifiesLifecycleObserversAndRemovesThemOnClose() throws Exception {
        SessionManager sessions = new SessionManager();
        List<UserSession> changes = new ArrayList<>();
        AutoCloseable subscription = sessions.addSessionChangeListener(changes::add);
        UserSession first = new UserSession(1, "admin", "Admin", RoleCode.ADMIN);
        sessions.start(first);
        sessions.endIfCurrent(new UserSession(2, "staff", "Other", RoleCode.STAFF));
        sessions.endIfCurrent(first);
        assertEquals(java.util.Arrays.asList(first, null), changes);

        subscription.close();
        sessions.start(new UserSession(2, "staff", "Other", RoleCode.STAFF));
        sessions.end();
        assertEquals(2, changes.size());
    }
}
