package org.flowengine.im.domain.model.value;

public enum MessageContentType {
    TEXT(1),
    IMAGE(2),
    FILE(3),
    VOICE(4),
    VIDEO(5);

    private final int code;
    MessageContentType(int code) { this.code = code; }
    public int getCode() { return code; }
}
