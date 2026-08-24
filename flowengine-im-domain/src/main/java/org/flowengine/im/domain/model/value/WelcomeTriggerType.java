package org.flowengine.im.domain.model.value;

/**
 * Welcome Trigger Type - Trigger type for welcome messages
 *
 * @author 陈伟华
 */
public enum WelcomeTriggerType {

    /**
     * Join group - triggered when user joins a group
     */
    JOIN_GROUP("join_group", "Join Group"),

    /**
     * First login - triggered on first user login
     */
    FIRST_LOGIN("first_login", "First Login"),

    /**
     * Add friend - triggered when adding a friend
     */
    ADD_FRIEND("add_friend", "Add Friend"),

    /**
     * Daily - triggered daily at configured time
     */
    DAILY("daily", "Daily");

    private final String code;
    private final String description;

    WelcomeTriggerType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public static WelcomeTriggerType fromCode(String code) {
        for (WelcomeTriggerType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
