package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.util.List;

/**
 * 回款计划查询条件。
 * 20261026-chenweihua：放 domain 层是因为基础设施层的仓储实现与应用层都要用它，
 * 放上层会形成反向依赖。
 *
 * <p>statuses 是为了逾期清单准备的：逾期 = 计划日期已过 且 状态 ∈ {pending, partial}，
 * 单个 status 字段表达不了「多状态」这一口径，多写两次查询再合并反而更慢。
 */
@Data
@Accessors(chain = true)
public class PaymentPlanQuery {

    /** 关键字：匹配计划单号、客户名称、订单号 */
    private String keyword;

    /** 负责人 id */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 部门 id */
    private Long deptId;

    /** 客户 id */
    private Long customerId;

    /** 订单 id */
    private Long orderId;

    /** 状态（单个） */
    private String status;

    /** 状态集合（多个），与 status 同时给时取并集 */
    private List<String> statuses;

    /** 计划日期起（含） */
    private LocalDate dateStart;

    /** 计划日期止（含） */
    private LocalDate dateEnd;
}
