package com.foodmanagement.ui;

import com.foodmanagement.ai.AIRecommendationResult;
import com.foodmanagement.security.SessionManager;
import com.foodmanagement.security.UserSession;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Completed chat turns kept only in memory and only for the current session identity. */
public final class AIChatConversationState implements AutoCloseable {
    private static final int MAX_TURNS = 6;
    public record Turn(String userText, AIRecommendationResult result) { }

    private final SessionManager sessions;
    private final AutoCloseable subscription;
    private UserSession owner;
    private List<Turn> turns = List.of();

    public AIChatConversationState(SessionManager sessions) {
        this.sessions = Objects.requireNonNull(sessions);
        this.owner = sessions.current().orElse(null);
        this.subscription = sessions.addSessionChangeListener(this::sessionChanged);
    }

    public synchronized List<Turn> turnsForCurrentSession() {
        UserSession current = sessions.current().orElse(null);
        if (owner != current) {
            owner = current;
            turns = List.of();
        }
        return List.copyOf(turns);
    }

    public synchronized void append(UserSession session, String userText, AIRecommendationResult result) {
        if (session == null || sessions.current().orElse(null) != session) return;
        if (owner != session) {
            owner = session;
            turns = List.of();
        }
        List<Turn> next = new ArrayList<>(turns);
        next.add(new Turn(userText, Objects.requireNonNull(result)));
        if (next.size() > MAX_TURNS) next.removeFirst();
        turns = List.copyOf(next);
    }

    public synchronized void clear() {
        owner = sessions.current().orElse(null);
        turns = List.of();
    }

    private synchronized void sessionChanged(UserSession current) {
        owner = current;
        turns = List.of();
    }

    @Override
    public void close() {
        try { subscription.close(); }
        catch (Exception ignored) { }
        clear();
    }
}
