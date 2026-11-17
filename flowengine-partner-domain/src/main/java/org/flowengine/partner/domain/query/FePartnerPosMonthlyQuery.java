package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * POS 月度汇总列表查询条件（契约 03 卷 §3.3 pos/list，父伙伴 owner 档）。
 * 20261116-chenweihua：scope=mine|dept|all 经父伙伴归属收敛（POS 表无归属列）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPosMonthlyQuery {

    /** 所属伙伴 id（可选过滤） */
    private Long partnerId;

    /** 月份精确（yyyy-MM） */
    private String month;

    /** 数据范围：mine / dept / all（owner 档）；不传按 mine */
    private String scope;

    /** 排序字段（白名单：month/sellIn/sellOut/returns），非法回退默认序 */
    private String sort;

    /** 排序方向：asc / desc，缺省按 desc */
    private String orderDirection;
}