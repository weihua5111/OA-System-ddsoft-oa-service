package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 统计接口的查询条件。
 * 20261026-chenweihua：七个统计端点共用一个条件对象 ——
 * 每个端点只认自己那几个筛选位，拆成七个类只会得到七个只带一两个字段的空壳。
 * 前端请求层也是按这几个参数名发的（src/service/api/cmrs.ts），改名字就对不上。
 *
 * <p><b>筛选位落在哪一列上，各端点不同</b>：
 * 漏斗与客户分析落在创建时间上，排名落在订单日期上，预测落在预计成交日期上，
 * 业绩完成度落在目标周期与订单日期上。
 * 具体落点写在各端点的口径注释里，避免「传了日期却不知道过滤的是哪一列」。
 */
@Data
@Accessors(chain = true)
public class CrmStatQuery {

    /**
     * 起始日期（含）。
     * 漏斗 / 客户分析按创建时间过滤，排名按订单日期过滤。
     */
    private LocalDate dateStart;

    /**
     * 截止日期（含）。
     */
    private LocalDate dateEnd;

    /**
     * 年份。
     * 销售预测按此过滤预计成交日期落在当年的商机；业绩完成度按此匹配目标周期。
     */
    private Integer year;

    /**
     * 季度（1~4）。
     * 只在业绩完成度里有意义：给了季度就按季目标与该季订单金额对比，
     * 目标表里月目标与季目标是两套并存的口径，混在一起比会重复计数。
     */
    private Integer quarter;

    /**
     * 维度。
     * 销售排名：amount（成交额，默认）/ count（订单数）/ customer（新增客户数）。
     * 客户数据分析：source / status / type / level / industry / city / dept / owner，默认 source。
     */
    private String dimension;
}
