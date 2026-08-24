package org.flowengine.im.domain.model.value;

import java.util.Arrays;

/**
 * TargetType - Rating Target Type Value Object
 * <p>
 * DDD constraints:
 * - Value object is immutable
 * - Uses record implementation
 * - Static factory methods provide centralized construction
 * - Custom equals/hashCode based on code field
 *
 * @author ChenWeihua
 * @date 2026-05-10
 */
public record TargetType(
    String code,
    String description
) {
    public static final TargetType AUTO_REPLY = new TargetType("AUTO_REPLY", "Auto Reply");
    public static final TargetType ASSISTANT = new TargetType("ASSISTANT", "AI Assistant");
    public static final TargetType WELCOME = new TargetType("WELCOME", "Welcome Message");

    public static TargetType fromCode(String code) {
        if (code == null) {
            return AUTO_REPLY;
        }
        return switch (code) {
            case "AUTO_REPLY" -> AUTO_REPLY;
            case "ASSISTANT" -> ASSISTANT;
            case "WELCOME" -> WELCOME;
            default -> AUTO_REPLY;
        };
    }

    public boolean isAutoReply() {
        return this == AUTO_REPLY;
    }

    public boolean isAssistant() {
        return this == ASSISTANT;
    }

    public boolean isWelcome() {
        return this == WELCOME;
    }

    public static TargetType[] all() {
        return new TargetType[]{AUTO_REPLY, ASSISTANT, WELCOME};
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        TargetType that = (TargetType) o;
        return code != null && code.equals(that.code);
    }

    @Override
    public int hashCode() {
        return code != null ? code.hashCode() : 0;
    }
}
