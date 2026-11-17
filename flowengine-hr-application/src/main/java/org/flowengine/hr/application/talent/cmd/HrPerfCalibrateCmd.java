package org.flowengine.hr.application.talent.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 绩效校准入参（B3-T5，POST /hr/perfPlan/{id}/calibrate）。
 * 20261117-chenweihua：方案×周期范围内批量任务等级调整（calibration.vue saveCalibrate 的批量承接）；
 * period 必填（分布对照按方案×周期键控，scopeTasks 口径）；adjustments 空列表=只读分布预检零写入。
 * 等级限方案 gradeRatios 等级集由服务层校验（防臆造等级）；taskId 字符串雪花入参 Jackson  coerce Long。
 */
@Data
public class HrPerfCalibrateCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 考核周期（契约 period：季度 yyyy-Qn / 月度 yyyy-MM，随方案 cycle） */
    private String period;

    /** 批量等级调整（可空=只读分布预检） */
    private List<Adjustment> adjustments;

    /** 单任务等级调整行 */
    @Data
    public static class Adjustment implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 考核任务 id */
        private Long taskId;

        /** 校准等级（限方案 gradeRatios 等级集） */
        private String grade;
    }
}