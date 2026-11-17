package org.flowengine.partner.application.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 配额异常结论出参（契约 04 卷 §4.6.8 GET /partner/quota/issues：{ quotaId, issues[] }[]）。
 * 20261116-chenweihua：只返回有非空 issues 的条目；结论由 QuotaCalc.issuesOf 统一计算，
 * 前端只展示不自算。侧边栏徽标数 = metrics.overCount + metrics.warnCount。
 */
@Data
public class PartnerQuotaIssueVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 配额 id */
    private Long quotaId;

    /** 异常结论（逐条与前端 quotaIssuesOf 一致） */
    private List<String> issues;
}