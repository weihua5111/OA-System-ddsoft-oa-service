package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 订单列表查询条件。
 * 20261026-chenweihua：筛选位放在 domain 层，infrastructure 与 application 都要用；
 * 放在 application 层会让基础设施层反向依赖应用层。
 *
 * <p>keyword / ownerId / deptId / dateStart / dateEnd 是全模块统一筛选位，
 * 各实体只在此基础上追加自己的业务筛选列。
 */
@Data
@Accessors(chain = true)
public class OrderQuery {

    /** 关键字：匹配订单编号 / 订单名称 / 客户名称 */
    private String keyword;

    /** 负责人；为空时由应用层按当前登录人收敛 */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 */
    private Long deptId;

    /** 下单日期起（含） */
    private LocalDate dateStart;

    /** 下单日期止（含） */
    private LocalDate dateEnd;

    /** 订单状态 */
    private String orderStatus;

    /** 付款状态 */
    private String payStatus;

    /**
     * 执行（发货）状态：undelivered / delivering / delivered。
     *
     * <p>20261123-chenweihua：订单列表筛选条「执行状态」发的是 deliveryStatus，
     * 但查询条件里一直没有这个字段 —— Spring 绑定不会因为多一个未知参数报错，
     * 结果是「选了执行状态，列表纹丝不动」，看起来像筛选坏了。
     */
    private String deliveryStatus;

    /**
     * 创建时间起 / 止（含，按天）。
     *
     * <p>20261123-chenweihua：列表页有两个日期筛选位 ——「签单日期」与「创建时间」，
     * 前者是业务日期 order_date，后者是录入时间 create_time。
     * 原先两处都往 dateStart/dateEnd 上塞，后端又只认 order_date，
     * 于是「按创建时间筛」实际筛成了签单日期。这里给创建时间单独一对字段。
     */
    private LocalDate createTimeStart;

    /** 创建时间止（含，按天） */
    private LocalDate createTimeEnd;

    /** 所属客户 */
    private Long customerId;

    /**
     * 来源商机 id。
     * 20261026-chenweihua：商机详情要列「关联订单」，商机删除要判断「是否已转订单」，
     * 两处都得按商机反查订单 —— 没有这个过滤位就只能在前端按当前页筛，
     * 那样翻页漏掉的订单会被算成「没转过」。
     */
    private Long opportunityId;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
