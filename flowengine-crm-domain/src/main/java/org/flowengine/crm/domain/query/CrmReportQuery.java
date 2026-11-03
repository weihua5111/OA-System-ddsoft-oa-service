package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 通用报表的查询条件。
 *
 * <p>20261030-chenweihua：报表域有 39 张报表页（前端 {@code src/views/crms/stat/report/registry.ts}
 * 的 {@code CRM_REPORT_KEYS}），每张页面的筛选位不一样，但落到的**列**只有那么几种
 * （人员 / 部门 / 时间区间 / 年份 / 月份 / 维度）。
 * 拆成 39 个查询类只会得到 39 个只带一两个字段的空壳，所以这里用一个条件对象，
 * 各报表只认自己用得上的那几个字段。
 *
 * <p><b>筛选位落在哪一列上，各报表不同</b>：
 * 线索记录按创建时间过滤，商机报表按创建时间过滤，回款记录按回款日期过滤，
 * 计划回款按计划回款日期过滤 —— 具体落点写在各报表定义的注释里，
 * 避免「传了日期却不知道过滤的是哪一列」。
 */
@Data
@Accessors(chain = true)
public class CrmReportQuery {

    /**
     * 报表 key。
     * 取值范围以各报表定义的登记表为准，取不到时接口返回明确错误而不是空数据。
     */
    private String report;

    /**
     * 指标。
     * 排名类页面靠指标切列（成交额 / 订单数 / 新增客户数）。
     */
    private String metric;

    /**
     * 统计维度。
     * 维度分布类页面靠维度切分组（城市 / 行业 / 状态 / 星级 / 来源）。
     */
    private String dimension;

    /**
     * 起始日期（含）。
     */
    private LocalDate dateStart;

    /**
     * 截止日期（含）。
     */
    private LocalDate dateEnd;

    /**
     * 年份。
     * 目标 / 金额类报表按此过滤（目标表与订单表用同一个年份口径才能对齐）。
     */
    private Integer year;

    /**
     * 月份（1~12）。
     * 销售漏斗 / 销售预测按单个统计期间过滤。
     */
    private Integer month;

    /**
     * 归属人 id（雪花 id）。
     */
    private Long ownerId;

    /**
     * 归属部门 id。
     */
    private Long deptId;

    /**
     * 页码，从 1 开始。
     */
    private Integer pageNum;

    /**
     * 每页条数。
     */
    private Integer pageSize;

    /**
     * 状态筛选。
     * 线索 / 客户 / 订单 / 商机各自的状态码取值域不同，
     * 由报表定义决定这一列落到哪张表的哪一列，取不到就不过滤。
     */
    private String status;

    /**
     * 来源筛选。
     * 线索来源 / 客户来源 / 商机来源共用一个入参，落到哪张表由报表定义决定。
     */
    private String source;

    /**
     * 阶段筛选。
     * 商机阶段。
     */
    private String stage;
}
