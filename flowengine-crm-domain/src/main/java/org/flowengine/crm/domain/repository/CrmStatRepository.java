package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.stat.CrmCustomerGroupStat;
import org.flowengine.crm.domain.stat.CrmDashboardStat;
import org.flowengine.crm.domain.stat.CrmMonthStat;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
import org.flowengine.crm.domain.stat.CrmOwnerTargetStat;
import org.flowengine.crm.domain.stat.CrmStageStat;
import org.flowengine.crm.domain.stat.CrmSummaryStat;

import java.time.LocalDate;
import java.util.List;

/**
 * 统计聚合仓储端口。
 * 20261026-chenweihua：统计类接口跨十几张表聚合，是唯一一组「取数逻辑本身就是业务口径」的查询 ——
 * 所以单独开一个端口，不把聚合方法挂到各实体的仓储上：
 * 挂上去之后，实体仓储既要知道统计口径，又要知道分页口径，职责会糊在一起。
 *
 * <p><b>口径分工</b>：本端口只负责「按什么口径把数取回来」，
 * 转化率 / 完成率 / 占比 / 名次这些派生指标由应用层算 ——
 * 它们依赖多个分组结果之间的比较，放在取数层会让每个方法都要拿到别的分组的数据。
 *
 * <p><b>归属收敛</b>：统计报表是部门（公司）级口径，默认不按归属人收敛（契约 §2.2）；
 * 只有语义上明确是「我的」的计数（待办任务、待审批）才由调用方传入当前登录人过滤。
 */
public interface CrmStatRepository {

    /**
     * 工作台概览取数。
     *
     * @param currentUserId 当前登录人 id，用于「我的待办 / 我的待审批」两项计数；可为 null（按无匹配处理）
     * @return 概览聚合结果
     */
    CrmDashboardStat selectDashboardStat(Long currentUserId);

    /**
     * 按销售阶段分组的漏斗取数。
     * 口径：按商机的创建时间过滤，按阶段分组统计数量与金额。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 阶段分组结果
     */
    List<CrmStageStat> selectStageStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按预计成交月份分组的预测取数。
     * 口径：只统计未删除且填了预计成交日期的商机，按月份分组，
     * 概率金额 = 金额 × 赢率。
     *
     * @param year 年份，为空则不限
     * @return 月份分组结果
     */
    List<CrmMonthStat> selectMonthStats(Integer year);

    /**
     * 按成员分组的目标额取数。
     * 口径：只取「成交金额」指标的目标，按周期过滤后按人汇总。
     *
     * @param year 年份；为空则不限年份
     * @param quarter 季度（1~4），为空则按该年的月目标汇总；两者都为空则不限周期
     * @return 成员目标分组结果
     */
    List<CrmOwnerTargetStat> selectOwnerTargetStats(Integer year, Integer quarter);

    /**
     * 按成员分组的成交取数（已通过审批的订单）。
     * 口径：按订单日期过滤后按人汇总金额与单量。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员成交分组结果
     */
    List<CrmOwnerAmountStat> selectOwnerOrderStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的新增客户取数。
     * 口径：按客户创建时间过滤后按人汇总客户数与成交金额。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员客户分组结果
     */
    List<CrmOwnerAmountStat> selectOwnerCustomerStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 成员与部门的对应关系取数。
     * 口径：商机表与订单表只冗余了部门 id，部门名只有客户表有，所以单独取一次。
     *
     * @return 成员部门关系
     */
    List<CrmOwnerDeptStat> selectOwnerDepts();

    /**
     * 客户分组取数。
     * 口径：按客户创建时间过滤，按指定维度分组，统计客户数、跟进次数与成交金额。
     *
     * @param dimension 维度列，由调用方从白名单中选定
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 分组结果
     */
    List<CrmCustomerGroupStat> selectCustomerGroupStats(String dimension, LocalDate dateStart, LocalDate dateEnd);

    /**
     * 客户总数取数（与客户分组同口径，用于算占比）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 客户总数
     */
    long countCustomers(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 综合数据统计取数。
     * 口径：审批单 / 任务 / 工作报告 / 工单 / 通话记录取条数，
     * 短信与邮件群发取已发送条数（sms_task.sent_count / email_task.sent_count）。
     *
     * @return 综合聚合结果
     */
    CrmSummaryStat selectSummaryStat();
}
