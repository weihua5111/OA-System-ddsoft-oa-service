package org.flowengine.im.domain.model.value;

public enum MsgSourceType {
    WEB(1),
    APP(2),
    DESKTOP(3);

    private final int code;
    MsgSourceType(int code) { this.code = code; }
    public int getCode() { return code; }
}
