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
 * 伙伴健康度行（契约 01 卷 §1.4 GET /partner/info/health，demo HealthRow 逐字 15 字段）。
 * 20261116-chenweihua：行以 scope 内 engagementMetric 记录为键，id=参与度指标 id；
 * level=数据层参与度等级（活跃轴），quadrant=四象限健康等级（治理健康轴合成），
 * 两者均取 excellent/good/watch/risk（v1.1 勘误）。issues 由后端算好返回，前端只展示。
 */
@Data
@Accessors(chain = true)
public class PartnerHealthRowDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 参与度指标 id（行键） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 伙伴简称，无则回退 partnerId 字符串（demo shortName ?? partnerId 逐字） */
    private String partnerName;

    /** 统计期间 */
    private String period;

    private Integer loginDays;

    private BigDecimal profileCompleteness;

    private BigDecimal trainingCompletion;

    private Integer assetDownload;

    private BigDecimal responseHours;

    private BigDecimal activeScore;

    /** 数据层参与度等级（活跃轴判定） */
    private String level;

    /** 四象限健康等级（看板与指标卡口径） */
    private String quadrant;

    /** 治理健康分 0~100（0.5×绩效 + 0.5×合规 − 风险，四舍五入 clamp） */
    private Integer healthScore;

    /** 绩效等级 A~E（无伙伴为 —） */
    private String perfGrade;

    /** 风险结论文案（合规 issues + 风险 issues，逐字 demo） */
    private List<String> issues;
}