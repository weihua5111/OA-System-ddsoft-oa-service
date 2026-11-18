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
 * 绩效方案新增/修改入参（前端 HrPerfPlan，types/api/hr/talent.ts L75-84）。
 * 20261117-chenweihua：cycle 白名单 month/quarter/halfYear/year；scopeDeptIds/items/gradeRatios
 * JSON 整块透传（JsonBlock 桥接），服务层解析逐行校验后归一化回写——
 * items 行项目指标存在且不重复、权重&gt;0 且落指标区间、合计 100（TalentRules.validateWeights，
 * raw 判定不做 round2，plan.vue resolvePlan 口径）；gradeRatios 等级名必填不重复、比例 0~100、
 * 合计 100（同经 validateWeights）；status/processInstanceId 服务端维护（创建置 draft，
 * 启用/关闭动作归 T5，启用前复核权重/分布合计）；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrPerfPlanCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 方案名称（创建必填） */
    private String name;

    /** 考核周期：month / quarter / halfYear / year */
    private String cycle;

    /** 适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds，必选非空），整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scopeDeptIds;

    /** 指标权重 JSON 文本 [{indicatorId, weight}]（契约 items，必配非空），整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String items;

    /** 等级强制分布比例 JSON 文本 [{grade, ratio}]（契约 gradeRatios，必配非空），整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String gradeRatios;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;

    /** KPI 模板行（契约 items 元素 {indicatorId, weight}；weight 百分数 raw 口径不做 round2） */
    @Data
    public static class PlanItem implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 指标 hr_perf_indicator.id */
        @JsonSerialize(using = ToStringSerializer.class)
        private Long indicatorId;

        /** 权重（百分数，>0 且落指标 weightMin~weightMax 区间） */
        private BigDecimal weight;
    }

    /** 强制分布比例行（契约 gradeRatios 元素 {grade, ratio}；等级序即分数线序 S/A/B/C/D） */
    @Data
    public static class GradeRatioRow implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 等级名（必填不重复，trim 落库） */
        private String grade;

        /** 分布比例（百分数 0~100，人数口径） */
        private BigDecimal ratio;
    }
}
