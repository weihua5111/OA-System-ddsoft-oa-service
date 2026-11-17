package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.cmd.HrPerfCalibrateCmd;
import org.flowengine.hr.application.talent.support.TalentRules;

import java.math.BigDecimal;
import java.util.List;

/**
 * 绩效结果联动服务（B3-T5，FR-PER-05）。
 * 20261117-chenweihua：前端语义真源 D:\dev\oa-web\src\views\hr\demo\talent-effects.ts
 * confirmPerf(L262)/perfCoefficientOf(L175) + calibration.vue 校准/分布对照的后端单事务承接。
 * 通用 CRUD 无副作用红线：确认联动/系数/调薪建议/留痕只在本专用服务写。
 */
public interface PerfEffectService {

    /**
     * 结果确认（calibrated→confirmed，审批预留——确认即终态，Flowable 接通后由回调驱动）：
     * grade 落位校验 + perfCoefficientOf 系数 + 连续优秀调薪建议（hr_salary_history
     * sourceDoc='绩效建议'，留痕掩码）+ 档案时间线 + 处分提示；confirmed 幂等短路零写入。
     */
    ConfirmResult confirm(Long taskId);

    /**
     * 批量校准（hr:perf:calibrate 端点）：方案×周期范围任务等级调整 managerDone→calibrated +
     * distributionCheck 强制分布对照（calibration.vue 口径：超限警示不阻断——前端 saveCalibrate
     * 不受 overGrades 门控，分布是校准参考而非硬门）；calibrated 同等级幂等跳过，
     * calibrated 异等级/confirmed 终态冻结拒（T4-R1 Important-2 同口径）。
     */
    CalibrateResult calibrate(Long planId, HrPerfCalibrateCmd cmd);

    /** 确认结果：系数 + 调薪建议（金额按 SALARY_VIEW 掩码出参）+ 处分提示 */
    record ConfirmResult(String message, BigDecimal coefficient, Suggestion suggestion, String punishmentTip) {
    }

    /** 调薪建议投影（before/after 出参字符串：持 SALARY_VIEW 明文，否则「****」，R49 展示侧） */
    record Suggestion(String historyId, String before, String after) {
    }

    /** 校准结果：调整笔数 + 分布对照行（人数口径）+ 是否超限（警示不阻断） */
    record CalibrateResult(String message, int adjusted, boolean over, List<TalentRules.DistributionRow> distribution) {
    }
}