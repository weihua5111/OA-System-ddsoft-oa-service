package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 一笔已成交订单的事实行。
 *
 * <p>20261031-chenweihua：客户成交率分析要区分「首次成交」与「续约」，
 * 业务综合统计要「成交产品总数 / 销售成本」——
 * 这两件事都得看订单本身：
 * 首次成交是客户的第一笔已审批订单，续约是它的第二笔及以后；
 * 销售成本 = Σ(产品成本单价 × 数量)，产品明细在订单的 products jsonb 里。
 *
 * <p>所以这里把订单的关键字段原样取回，判定与汇总在应用层做 ——
 * 「哪个订单是某客户的第一笔」这种跨行判断，放进 SQL 要写嵌套子查询，
 * 放应用层只是一次排序。
 */
@Data
public class CrmOrderFact implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 客户 id */
    private Long customerId;

    /** 订单 id */
    private Long orderId;

    /** 归属人 id */
    private Long ownerId;

    /** 归属人姓名 */
    private String ownerName;

    /** 订单日期 */
    private java.time.LocalDate orderDate;

    /** 订单金额 */
    private BigDecimal amount;

    /** 产品明细 jsonb 原文（应用层解析出数量与产品编号） */
    private String products;
}
