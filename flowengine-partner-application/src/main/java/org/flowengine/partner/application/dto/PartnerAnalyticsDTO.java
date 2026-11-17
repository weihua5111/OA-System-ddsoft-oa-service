package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 伙伴 360 分析视图（契约 05 卷 §5.10 GET /partner/analytics/list，附录 A.100.24 PartnerAnalytics 逐字 17 字段）。
 * 20261116-chenweihua：派生投影（非持久化资源），由 fe_partner_contribution 原始贡献跨域合成
 * （主档/记分卡/参与度/财务/复审），demo analytics.ts analyticsList 逐字。list 按 contribution 降序。
 *
 * <p>比率 0–1 BigDecimal；strength/risk 0–100 Integer；performanceScore 无记分卡为 null；
 * financeLevel 无财务快照为 unknown。concentrationRisk 按附录语义实算（任一角色占比&gt;0.3，§5.13 裁决：
 * demo analyticsList 硬编码 false 为 stub，后端按 concentrationGroups 同套阈值判定）。
 */
@Data
@Accessors(chain = true)
public class PartnerAnalyticsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 伙伴简称，无则回退 partnerId 字符串（demo partnerNameOf 逐字） */
    private String partnerName;

    /** 最近一次采购距今天数归一分 0–1（越大越近） */
    private BigDecimal recency;

    /** 采购频次归一分 0–1 */
    private BigDecimal frequency;

    /** 采购额归一分 0–1 */
    private BigDecimal monetary;

    /** RFM 分层：champion/loyal/potential/at_risk/dormant */
    private String segment;

    /** 累计贡献额（万元） */
    private BigDecimal contribution;

    /** 贡献占比 0–1 */
    private BigDecimal contributionShare;

    /** 毛利额（万元） */
    private BigDecimal grossProfit;

    /** 毛利率 0–1 */
    private BigDecimal grossMargin;

    /** 关系强度分 0–100 */
    private Integer strength;

    /** 关系强度分档：strong/medium/weak */
    private String strengthLevel;

    /** 风险分 0–100（越高越危险） */
    private Integer risk;

    /** 风险要点（无异常为 ["无异常项"]） */
    private List<String> riskItems;

    /** 绩效加权总分 0–100（无记分卡为 null） */
    private BigDecimal performanceScore;

    /** 财务健康等级（无财务快照为 unknown） */
    private String financeLevel;

    /** 是否为该角色下的集中度风险来源 */
    private Boolean concentrationRisk;
}