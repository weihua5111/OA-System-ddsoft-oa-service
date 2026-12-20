package org.flowengine.asset.domain.enums;

/**
 * 使用状态，与资产状态分开：闲置是物理状态，停用是使用状态，二者会交叉。
 */
public enum UseStatus {

    INUSE("INUSE"),
    IDLE("IDLE"),
    DISABLED("DISABLED"),
    SEALED("SEALED");

    private final String code;

    UseStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
