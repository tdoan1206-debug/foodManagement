package com.foodmanagement.security;

import org.junit.jupiter.api.Test;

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
}
