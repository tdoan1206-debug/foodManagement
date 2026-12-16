package com.foodmanagement.ai;

import java.util.List;

/** At most six complete turns (twelve messages), stored in memory only. */
public record AIConversationContext(List<AIConversationMessage> messages) {
    public static final int MAX_TURNS = 6;
    public static final AIConversationContext EMPTY = new AIConversationContext(List.of());

    public AIConversationContext {
        messages = List.copyOf(messages);
        if (messages.size() > MAX_TURNS * 2 || messages.size() % 2 != 0) {
            throw new IllegalArgumentException("Conversation must contain at most six complete turns.");
        }
    }
}
