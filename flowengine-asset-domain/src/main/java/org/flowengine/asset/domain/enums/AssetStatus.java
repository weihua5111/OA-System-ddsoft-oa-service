package org.flowengine.asset.domain.enums;

/**
 * 资产状态。以 varchar 落库：改枚举不需要 DDL，且历史值仍可读。
 */
public enum AssetStatus {

    INUSE("INUSE"),
    IDLE("IDLE"),
    REPAIR("REPAIR"),
    SCRAPPED("SCRAPPED"),
    DISPOSED("DISPOSED");

    private final String code;

    AssetStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
