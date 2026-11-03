package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商机列表查询条件。
 * 20261026-chenweihua：筛选位放在 domain 层，infrastructure 与 application 都要用；
 * 放在 application 层会让基础设施层反向依赖应用层。
 *
 * <p>keyword / ownerId / deptId 是全模块统一筛选位，各实体只在此基础上追加自己的业务筛选列。
 *
 * <p><b>20261030-chenweihua（BP-09）：日期区间的口径拆开</b>。
 * 原型把两个日期位放在了一起，但它们落在**不同的列**上：
 * 「获取日期」= 商机进来的时间（create_time），
 * 「预计签单日期」= 预计成交的时间（expected_close_date）。
 * 此前只有一对 dateStart/dateEnd 且落在 expected_close_date 上，
 * 前端把「获取日期」发给 dateStart 就筛错了列 ——
 * 表现为「按获取日期筛出来的全是预计本月签单的老商机」。
 * 现在两对字段各落各的列。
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

    /**
     * 获取日期下界（含），落在 create_time 上。
     * 20261030-chenweihua（BP-09）：口径从 expected_close_date 改为 create_time，与原型「获取日期」一致。
     */
    private LocalDate dateStart;

    /** 获取日期上界（含），落在 create_time 上 */
    private LocalDate dateEnd;

    /** 预计签单日期下界（含），落在 expected_close_date 上 */
    private LocalDate expectedCloseStart;

    /** 预计签单日期上界（含），落在 expected_close_date 上 */
    private LocalDate expectedCloseEnd;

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

    /**
     * 商机来源。
     * 20261030-chenweihua（BP-09）：visit / phone / online / referral / exhibition / other，
     * 与线索 / 客户来源同一套口径。
     */
    private String source;

    /**
     * 商机分类。
     * 20261030-chenweihua（BP-09）：new_customer / old_customer / channel / inquiry。
     */
    private String category;

    /**
     * 商机类型。
     * 20261030-chenweihua（BP-09）：product / service / renew。
     */
    private String oppType;

    /** 成交机率下界（含，0~100） */
    private Integer probabilityMin;

    /** 成交机率上界（含，0~100） */
    private Integer probabilityMax;

    /** 最后跟进时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupStart;

    /** 最后跟进时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastFollowupEnd;

    /** 下次跟进时间下界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowupStart;

    /** 下次跟进时间上界（含） */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime nextFollowupEnd;

    /**
     * 排序字段（BP-02）。
     * 传的是「列引用白名单」里的 key，白名单外的字段会被忽略并回落到默认排序。
     */
    private String orderBy;

    /** 排序方向：asc / desc，缺省按 asc 处理 */
    private String orderDirection;
}
