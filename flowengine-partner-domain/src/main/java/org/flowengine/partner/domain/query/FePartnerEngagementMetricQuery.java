package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 伙伴参与度指标列表查询条件（契约 01 卷资源 engagementMetric，owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（子资源表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerEngagementMetricQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 统计期间过滤（如 2026-Q3，精确） */
    private String period;

    /** 健康度等级过滤：excellent / good / watch / risk */
    private String level;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：activeScore/loginDays/createTime），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 asc */
    private String orderDirection;
}
