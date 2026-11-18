package org.flowengine.hr.application.talent.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 绩效任务新增/修改入参（前端 HrPerfTask，types/api/hr/talent.ts L85-96）。
 * 20261117-chenweihua：create=单人生成（task.vue saveGenerate 口径：仅启用中方案、权重合计合格、
 * 周期格式随 cycle、同方案同期间同人去重），items 服务端取方案权重快照（target=100/actual=0/score=0，
 * 防客户端漂移），selfScore/managerScore 置 0、grade 空串、status 置 pending，均不接受入参；
 * update 承载评分门状态机（pending→selfDone 自评 / selfDone→managerDone 上级评（grade 由 gradeOf 派生）/
 * managerDone→calibrated 校准定级），calibrated→confirmed 结果确认联动归 T5 confirmPerf 专用端点；
 * planId/userId/period 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrPerfTaskCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 所属绩效方案 hr_perf_plan.id（创建必填，须启用中；不可修改） */
    private Long planId;

    /** 被考核员工 sys_user.user_id（创建必填，在职且落方案适用部门；不可修改） */
    private Long userId;

    /** 考核期间（随方案 cycle：month→YYYY-MM / quarter→YYYY-Qn / halfYear→YYYY-Hn / year→YYYY；不可修改） */
    private String period;

    /** 指标明细快照 JSON 文本 [{indicatorId, target, actual, score, weight}]（契约 items），整块透传；
     * 创建服务端取方案快照，评分修改按既有行合并（权重以真源快照为准防漂移） */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String items;

    /** 自评总分（百分数 0~100；仅 pending→selfDone 自评门接受） */
    private BigDecimal selfScore;

    /** 上级评总分（百分数 0~100；仅 selfDone→managerDone 上级评门接受） */
    private BigDecimal managerScore;

    /** 绩效等级（仅 managerDone→calibrated 校准门接受，限方案 gradeRatios 等级集；评分派生不接受入参） */
    private String grade;

    /** 目标状态（修改携带：selfDone/managerDone/calibrated；confirmed 归 T5 专用端点；创建不接受） */
    private String status;

    /** OKR 引用标识（无引用空串原样存取；创建缺省 OKR-{userId}-{period}） */
    private String okrRef;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;

    /** 指标明细行（契约 items 元素 {indicatorId, target, actual, score, weight}；score/weight 百分数口径） */
    @Data
    public static class TaskItem implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 指标 hr_perf_indicator.id */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long indicatorId;

        /** 目标值（非负有效数字） */
        private BigDecimal target;

        /** 实际值（非负有效数字） */
        private BigDecimal actual;

        /** 得分（0~100） */
        private BigDecimal score;

        /** 权重（百分数，以方案/任务真源快照为准，入参不覆盖） */
        private BigDecimal weight;
    }
}
