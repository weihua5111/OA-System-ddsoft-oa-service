package org.flowengine.okr.domain.enums;

/**
 * OKR 通用关联的「源侧」类型。
 * <p>源侧被硬性限制为 OKR 内的两类对象：关联是从目标/关键结果出发挂外部业务对象，
 * 反过来（项目 → 目标）不属于本功能，前端没有入口，若放开会让「谁对齐谁」失去唯一解释口径。
 * 库里存小写 code 字符串（与 blocker_status/confidence 等枚举列同一套约定，便于 SQL 直读）。
 * <p>20261110-chenweihua：新增，配合 fe_okr_relation。
 */
public enum RelationSourceTypeEnum {

    OBJECTIVE("objective", "目标"),
    KEY_RESULT("key_result", "关键结果");

    private final String code;
    private final String label;

    RelationSourceTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 按 code 找枚举，未知 code 兜底返回 {@link #OBJECTIVE}，不抛异常。
     * 兜底而不是抛异常，是为了「库里的历史脏值 / 前端漏传」不让整个读链路 500；
     * 写入侧的合法性校验走 {@link #contains(String)}，由应用服务抛业务异常给出中文提示。
     */
    public static RelationSourceTypeEnum ofCode(String code) {
        for (RelationSourceTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return OBJECTIVE;
    }

    /** 写入校验用：code 是否是受支持的源类型（大小写不敏感，方便前端传错 casing 时给出可读提示）。 */
    public static boolean contains(String code) {
        for (RelationSourceTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }
}
