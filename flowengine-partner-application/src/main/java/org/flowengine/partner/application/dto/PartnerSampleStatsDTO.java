package org.flowengine.partner.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴样品合格率统计（契约 02 卷 §2.5 派生端点 GET /partner/sample/stats/{partnerId}，
 * 真源 demo/sample.ts partnerSampleStats）。
 *
 * <p>供档案 / 准入评分卡 / 绩效取数引用（口径单一来源）。合格率=合格/(合格+不合格)，
 * 0–1 保留 4 位，无已出结论记录为 null；avgScore 为有评分记录的均值（2 位），无评分为 null；
 * latest 为最新一轮送检（轮次最大，其次送检日期最新）。</p>
 *
 * @author flowengine
 */
@Data
@Accessors(chain = true)
public class PartnerSampleStatsDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer total;
    /** 已出结论数 = passed + failed */
    private Integer concluded;
    private Integer passed;
    private Integer failed;
    /** 合格率（0–1），无已出结论记录为 null */
    private BigDecimal passRate;
    /** 有评分记录的平均分（0–100），无评分为 null */
    private BigDecimal avgScore;
    /** 最新一轮送检（轮次最大，其次送检日期最新），无记录为 null */
    private FePartnerSampleCheck latest;
}