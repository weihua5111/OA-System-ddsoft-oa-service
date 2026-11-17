package org.flowengine.hr.application.payroll.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 一键核算结果出参（前端 PayrollOutcome 契约：ok/msg/issues，payroll-effects.ts L46-50）。
 * 20261117-chenweihua：阻断异常（block）整批拒绝 ok=false 但 HTTP 仍 200 携带 issues
 * （前端按 level 分级展示，ServiceException 外壳装不下 issues 数组）；警告（warn）不阻断随成功返回。
 * 跨月顺序 warn 的 userId 承载 run id、userName 承载月份（前端 L358-374 同口径）。
 */
@Data
public class PayrollRunResultVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 是否执行成功（存在 block 异常时 false，核算未执行） */
    private boolean ok;

    /** 结果文案（前端 msg 同口径） */
    private String msg;

    /** 异常分级清单（block 阻断 / warn 警告） */
    private List<PayrollIssueVo> issues = new ArrayList<>();

    /** 核算明细人数（成功时；失败 0） */
    private int detailCount;

    /** 异常行（前端 PayrollIssue 逐字：userId/userName/level/reason） */
    @Data
    public static class PayrollIssueVo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /** 员工 id（跨月顺序 warn 时为 run id，前端同口径） */
        private String userId;

        /** 员工姓名（跨月顺序 warn 时为月份） */
        private String userName;

        /** 分级：block 阻断 / warn 警告 */
        private String level;

        /** 原因文案（前端逐字） */
        private String reason;

        public static PayrollIssueVo of(String userId, String userName, String level, String reason) {
            PayrollIssueVo vo = new PayrollIssueVo();
            vo.setUserId(userId);
            vo.setUserName(userName);
            vo.setLevel(level);
            vo.setReason(reason);
            return vo;
        }
    }
}