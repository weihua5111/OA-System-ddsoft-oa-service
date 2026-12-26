package org.flowengine.audit.domain.model.stat;

import lombok.Data;

/**
 * 看板趋势月度单元：月份键 + 各业务动作当月计数。缺月份由应用层补 0。
 */
@Data
public class TrendPoint {

    /** 月份键，ISO 格式 `yyyy-MM` */
    private String period;

    /** 风险评估记录次数（audit_risk_assess.assessed_at） */
    private Long riskAssess;

    /** 控制测试次数（audit_control_test.created_at） */
    private Long controlTest;

    /** 新增缺陷数（audit_deficiency.created_at） */
    private Long deficiencyNew;

    /** 关闭缺陷数（audit_deficiency.closed_at） */
    private Long deficiencyClosed;

    /** CSA 已提交（完成）任务数（audit_csa_task.submitted_at） */
    private Long csaDone;

    public TrendPoint() {
    }

    public TrendPoint(String period, Long riskAssess, Long controlTest, Long deficiencyNew,
                       Long deficiencyClosed, Long csaDone) {
        this.period = period;
        this.riskAssess = riskAssess;
        this.controlTest = controlTest;
        this.deficiencyNew = deficiencyNew;
        this.deficiencyClosed = deficiencyClosed;
        this.csaDone = csaDone;
    }

    public long riskAssess() {
        return riskAssess == null ? 0L : riskAssess;
    }

    public long controlTest() {
        return controlTest == null ? 0L : controlTest;
    }

    public long deficiencyNew() {
        return deficiencyNew == null ? 0L : deficiencyNew;
    }

    public long deficiencyClosed() {
        return deficiencyClosed == null ? 0L : deficiencyClosed;
    }

    public long csaDone() {
        return csaDone == null ? 0L : csaDone;
    }
}
