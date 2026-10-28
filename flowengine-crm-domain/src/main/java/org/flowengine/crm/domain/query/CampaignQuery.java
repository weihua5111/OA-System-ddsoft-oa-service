package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 营销活动查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p>dateStart / dateEnd 落在活动开始时间上：活动没有创建期与投放期的区分，
 * 列表按时间排序与按时间筛选都以开始时间为口径，筛到别的列上会让用户以为漏了数据。
 */
@Data
@Accessors(chain = true)
public class CampaignQuery {

    /** 关键字：匹配活动编号 / 活动名称 */
    private String keyword;

    /** 负责人；为空时由应用层按当前登录人收敛 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 活动开始时间起（含） */
    private LocalDate dateStart;

    /** 活动开始时间止（含） */
    private LocalDate dateEnd;

    /** 活动状态：not_started / doing / finished / locked / void */
    private String status;

    /** 活动类型 */
    private String campaignType;
}
