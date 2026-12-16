package com.foodmanagement.ai;

import java.util.Objects;

public record AIConversationMessage(Role role, String content) {
    public AIConversationMessage {
        Objects.requireNonNull(role);
        Objects.requireNonNull(content);
    }

    public enum Role { USER, ASSISTANT }
}
