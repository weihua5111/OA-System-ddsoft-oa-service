package org.flowengine.workflow.common.enums;

/**
 * 数据操作触发时机枚举
 */
public enum TriggerTimingEnum {

    START("START", "流程启动时"),
    END("END", "流程结束时"),
    TRANSITION("TRANSITION", "流程流转时"),
    STEP_ENTER("STEP_ENTER", "进入步骤时"),
    STEP_EXIT("STEP_EXIT", "离开步骤时"),
    TASK_CREATE("TASK_CREATE", "任务创建时"),
    TASK_COMPLETE("TASK_COMPLETE", "任务完成时");

    private final String code;
    private final String desc;

    TriggerTimingEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    public static TriggerTimingEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (TriggerTimingEnum timing : values()) {
            if (timing.code.equals(code)) {
                return timing;
            }
        }
        return null;
    }
}
