package org.flowengine.hr.application.talent.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 绩效指标新增/修改入参（前端 HrPerfIndicator，types/api/hr/talent.ts L66-74）。
 * 20261117-chenweihua：dataSource 白名单 manual/system/okr；weightMin/weightMax 百分数 0~100
 * 且上限&gt;0、下限≤上限（indicator.vue indicatorFieldsError 口径）；名称全库唯一（排除自身）；
 * 指标权重和=100 校验（TalentRules.validateWeights）消费于 perfPlan 行项目引用侧，不在本资源；
 * revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrPerfIndicatorCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 指标名称（创建必填，全库唯一） */
    private String name;

    /** 取数与评分口径说明（长文本） */
    private String definition;

    /** 取数方式：manual 手工录入 / system 系统取数 / okr OKR 引用 */
    private String dataSource;

    /** 权重下限（百分数 0~100） */
    private BigDecimal weightMin;

    /** 权重上限（百分数 0~100，须>0 且≥下限） */
    private BigDecimal weightMax;

    /** 适用序列（中文枚举照 B0 hr_job_level）：管理 / 专业 / 技术 / 操作 */
    private String sequence;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}
