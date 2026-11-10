package org.flowengine.okr.domain.enums;

/**
 * OKR 通用关联的「目标侧」类型。
 * <p>八档是产品明确要求的范围：task / project / schedule / flow_instance / contract / customer
 * 是 OKR 外部业务对象，objective / key_result 用于「目标↔目标、KR↔KR」的横向对齐。
 * 外部对象只存 id 不校验存在性（OKR 域没有这些对象的读网关，跨域写/查违反规范 §5.4），
 * 因此这里的 code 同时是库里 target_type 列的取值白名单。
 * <p>20261110-chenweihua：新增，配合 fe_okr_relation。
 */
public enum RelationTargetTypeEnum {

    TASK("task", "任务"),
    PROJECT("project", "项目"),
    SCHEDULE("schedule", "日程"),
    FLOW_INSTANCE("flow_instance", "流程实例"),
    CONTRACT("contract", "合同"),
    CUSTOMER("customer", "客户"),
    OBJECTIVE("objective", "目标"),
    KEY_RESULT("key_result", "关键结果");

    private final String code;
    private final String label;

    RelationTargetTypeEnum(String code, String label) {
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
     * 按 code 找枚举，未知 code 兜底返回 {@link #TASK}，不抛异常。
     * 兜底理由同 RelationSourceTypeEnum#ofCode：读链路不因脏值整条 500，
     * 写入校验用 {@link #contains(String)}。
     */
    public static RelationTargetTypeEnum ofCode(String code) {
        for (RelationTargetTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return e;
            }
        }
        return TASK;
    }

    /** 写入校验用：code 是否是受支持的目标类型。 */
    public static boolean contains(String code) {
        for (RelationTargetTypeEnum e : values()) {
            if (e.code.equalsIgnoreCase(code)) {
                return true;
            }
        }
        return false;
    }
}
