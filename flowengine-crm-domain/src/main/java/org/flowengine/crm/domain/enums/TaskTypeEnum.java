package org.flowengine.crm.domain.enums;

import java.util.Arrays;

/**
 * CRM 任务类型。
 * 20261026-chenweihua：普通任务与跟进任务的区别是「是否绑定业务对象」，
 * 跟进任务必须带 biz_type / biz_id，落库时按此校验，避免产生挂不上任何对象的假跟进任务。
 */
public enum TaskTypeEnum {

    /** 普通任务 */
    NORMAL("normal", "普通任务"),
    /** 跟进任务 */
    FOLLOWUP("followup", "跟进任务");

    private final String code;
    private final String label;

    TaskTypeEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static TaskTypeEnum ofCode(String code) {
        return Arrays.stream(values())
                .filter(item -> item.code.equals(code))
                .findFirst()
                .orElse(null);
    }
}
