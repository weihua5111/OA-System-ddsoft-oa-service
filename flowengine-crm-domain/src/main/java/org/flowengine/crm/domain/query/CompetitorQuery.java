package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 竞争对手查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p>dateStart / dateEnd 落在创建时间上：竞争对手档案没有业务日期列，
 * 只有录入时间这一个时间维度。
 */
@Data
@Accessors(chain = true)
public class CompetitorQuery {

    /** 关键字：匹配竞争对手编号 / 名称 / 行业 / 城市 */
    private String keyword;

    /** 负责人 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /** 所属行业 */
    private String industry;

    /** 企业规模 */
    private String scale;

    /** 省份 */
    private String province;

    /** 城市 */
    private String city;
}
