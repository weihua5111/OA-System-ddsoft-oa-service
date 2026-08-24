package org.flowengine.workflow.common.enums;

/**
 * 数据操作类型枚举
 */
public enum DataOperationTypeEnum {

    UPDATE_FIELD("UPDATE_FIELD", "更新字段"),
    SET_VARIABLE("SET_VARIABLE", "设置变量"),
    CALL_API("CALL_API", "调用API"),
    EXECUTE_SQL("EXECUTE_SQL", "执行SQL"),
    INSERT_RECORD("INSERT_RECORD", "插入记录"),
    DELETE_RECORD("DELETE_RECORD", "删除记录"),
    COPY_FIELD("COPY_FIELD", "复制字段");

    private final String code;
    private final String desc;

    DataOperationTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static DataOperationTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (DataOperationTypeEnum type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
