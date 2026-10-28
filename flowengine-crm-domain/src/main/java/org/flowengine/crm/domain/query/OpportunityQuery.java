package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 商机列表查询条件。
 * 20261026-chenweihua：筛选位放在 domain 层，infrastructure 与 application 都要用；
 * 放在 application 层会让基础设施层反向依赖应用层。
 *
 * <p>keyword / ownerId / deptId / dateStart / dateEnd 是全模块统一筛选位，
 * 各实体只在此基础上追加自己的业务筛选列。
 */
@Data
@Accessors(chain = true)
public class OpportunityQuery {

    /** 关键字：匹配商机编号 / 商机名称 / 客户名称 */
    private String keyword;

    /** 负责人；为空时由应用层按当前登录人收敛 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 预计成交日期起（含） */
    private LocalDate dateStart;

    /** 预计成交日期止（含） */
    private LocalDate dateEnd;

    /** 销售阶段 */
    private String stage;

    /** 商机状态 */
    private String status;

    /** 所属客户 */
    private Long customerId;

    /**
     * 预计金额下界（含）。
     * 20261026-chenweihua：金额区间是商机列表的必备筛选位，
     * 没有这两个字段时前端只能在当前页里过滤 —— 看着筛了，
     * 实际「共 120 条」和筛出来的 8 条对不上，用户会以为后端没筛。
     */
    private BigDecimal amountMin;

    /** 预计金额上界（含） */
    private BigDecimal amountMax;
}
