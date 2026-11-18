package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 伙伴财务快照（契约 05 卷 §5.10 专项族 finance，表 fe_partner_finance，迁移 54）。
 * 20261116-chenweihua：X4 财务健康（资产负债率/现金流/审计意见纳入准入与复审）。种子 24 条 p001–p024（partner_id 9001–9024）。
 *
 * <p>纯 POJO；对外原始字段以附录 A.100.23 为准
 * （partnerId/period/totalAssets/totalLiabilities/operatingCashFlow/revenue/netProfit/auditOpinion/auditor/reportDate）。
 * 附录未列 id、version、partnerName ⇒ partner_id 即主键（非雪花）、无 version、update 不做乐观锁。
 *
 * <p><b>派生字段不落库</b>：debtRatio/profitMargin/level/score/issues/advice 由服务层按 demo finance.ts
 * financeHealthOf 同套阈值计算后填充（契约 §5.10：财务健康等级由后端判定返回，前端只读结论）。
 * 金额单位万元 BigDecimal；比率 0–1 BigDecimal；reportDate yyyy-MM-dd 用 String 承接。
 */
@Data
@Accessors(chain = true)
public class FePartnerFinance implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 伙伴 id（主键，字符串出参） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 报告期（如 2026-Q2） */
    private String period;

    /** 总资产（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal totalAssets;

    /** 总负债（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal totalLiabilities;

    /** 经营活动现金流净额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal operatingCashFlow;

    /** 营业收入（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal revenue;

    /** 净利润（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal netProfit;

    /** 审计意见（中文枚举：无保留意见/带强调事项段/保留意见/无法表示意见/否定意见） */
    private String auditOpinion;

    /** 审计机构 */
    private String auditor;

    /** 报告出具日 yyyy-MM-dd */
    private String reportDate;

    // ==================== 派生字段（服务层填充，不落库） ====================

    /** 资产负债率 0–1（总负债/总资产；总资产为 0 按 1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal debtRatio;

    /** 净利率 0–1（净利润/营收；营收为 0 按 0） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal profitMargin;

    /** 财务健康等级：healthy/warn/risk */
    private String level;

    /** 财务维度自评分 0–100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer score;

    /** 风险/关注事项（每条可读结论，前端直接展示） */
    private List<String> issues;

    /** 建议动作 */
    private String advice;

    @JsonIgnore
    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}