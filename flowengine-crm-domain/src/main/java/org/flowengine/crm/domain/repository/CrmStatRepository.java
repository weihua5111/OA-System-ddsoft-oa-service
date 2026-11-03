package org.flowengine.crm.domain.repository;

import org.flowengine.crm.domain.stat.CrmCustomerGroupStat;
import org.flowengine.crm.domain.stat.CrmDashboardStat;
import org.flowengine.crm.domain.stat.CrmEmployeeProfileStat;
import org.flowengine.crm.domain.stat.CrmMonthMetricStat;
import org.flowengine.crm.domain.stat.CrmMonthStat;
import org.flowengine.crm.domain.stat.CrmOrderFact;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerBizCountStat;
import org.flowengine.crm.domain.stat.CrmOwnerCallStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
import org.flowengine.crm.domain.stat.CrmOwnerFollowupStat;
import org.flowengine.crm.domain.stat.CrmOwnerLeadFunnelStat;
import org.flowengine.crm.domain.stat.CrmOwnerMonthlyStat;
import org.flowengine.crm.domain.stat.CrmOwnerTargetStat;
import org.flowengine.crm.domain.stat.CrmStageStat;
import org.flowengine.crm.domain.stat.CrmSummaryStat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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
     * 按成员分组的**成员口径**目标取数。
     *
     * <p>20261031-chenweihua：目标表里三种 scope 混在一张表 ——
     * member（某人的目标）/ dept（某部门的目标）/ company（公司总目标）。
     * 排行榜要的是「每个人的目标」，所以只取 member：
     * 把 dept 的目标按 owner_id 摊到人头上，会让某个人凭空背上一个部门的目标。
     *
     * @param year 年份；为空则不限年份
     * @param quarter 季度（1~4），为空则按该年的月目标汇总；两者都为空则不限周期
     * @return 成员目标分组结果
     */
    List<CrmOwnerTargetStat> selectMemberTargetStats(Integer year, Integer quarter);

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
     * 按「人 × 月」分组的成交订单取数（BP-05a-2 业绩提成）。
     * 口径：只算已审批通过的订单，按订单日期过滤后按人与月份汇总金额与笔数。
     *
     * <p>与 {@link #selectOwnerOrderStats} 的差别是多了月份维度 ——
     * 提成是「某个人某一个月的提成」，光按人汇总会把几个月的回款并成一行，
     * 算出来的比例就落在了错误的档位上。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 人月成交分组结果（period 格式 yyyy-MM）
     */
    List<CrmOwnerMonthlyStat> selectOwnerMonthlyOrderStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按「人 × 月」分组的回款取数（BP-05a-2 业绩提成）。
     * 口径：只算已审批通过的回款单，按回款日期过滤后按人与月份汇总金额与笔数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 人月回款分组结果（period 格式 yyyy-MM）
     */
    List<CrmOwnerMonthlyStat> selectOwnerMonthlyPaymentStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 员工档案取数（BP-05a-2 业绩提成）。
     *
     * <p>提成规则的「时间档」（第1年内 / 第2年内 / 第3年内及以上）要按入职年限算，
     * 而入职日期只在员工档案里有 —— 业务单据上没有这个信息。
     *
     * @return 员工档案（含姓名、所属部门、入职基准日期）
     */
    List<CrmEmployeeProfileStat> selectEmployeeProfiles();

    /**
     * 按成员分组的业务数量取数（线索 / 商机 / 客户 / 订单四个数量）。
     * 口径：按各自的时间列过滤（线索与商机按创建时间、客户按创建时间、订单按订单日期），
     * 只数未删除的记录 —— 这里数的是「有多少条」，不是「成交了多少」。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员业务数量分组结果
     */
    List<CrmOwnerBizCountStat> selectOwnerBizCounts(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的回款取数。
     * 口径：只算已审批通过的回款单，按回款日期过滤后按人汇总金额与笔数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员回款分组结果（amount = 回款金额，count = 回款笔数）
     */
    List<CrmOwnerAmountStat> selectOwnerPaymentStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的开票取数。
     * 口径：只算已开出的发票，按开票日期过滤后按人汇总金额与张数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员开票分组结果（amount = 开票金额，count = 发票张数）
     */
    List<CrmOwnerAmountStat> selectOwnerInvoiceStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的费用取数。
     * 口径：费用单不论报销状态都算费用（费用已经发生，报销只是走不走流程），
     * 按费用日期过滤后按人汇总金额与笔数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员费用分组结果（amount = 费用金额，count = 费用笔数）
     */
    List<CrmOwnerAmountStat> selectOwnerExpenseStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的退款取数。
     * 口径：只算已审批通过的退款单 —— 没批的退款还不是退款，统计进去会让「退款金额」虚高。
     *
     * <p>20261031-chenweihua（BP-05）：员工绩效页的 20 列里有「退款金额」一列，
     * 此前只有按月的退款取数（{@link #selectMonthRefundStats}），
     * 拿不到「按人」的退款合计，这里补一个。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员退款分组结果（amount = 退款金额，count = 退款笔数）
     */
    List<CrmOwnerAmountStat> selectOwnerRefundStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的逾期回款计划取数。
     * 口径：回款计划里「计划回款日期已过且未收齐」的期次算逾期；
     * 归属人取该计划所属订单的负责人（回款计划本身只冗余了订单号，没有负责人）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员逾期分组结果（count = 逾期期次数，amount 恒为 0）
     */
    List<CrmOwnerAmountStat> selectOwnerOverdueCounts(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的成交产品数量取数。
     * 口径：已审批订单的 products（jsonb 数组）里各条目的 quantity 之和。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员产品数量分组结果（count = 成交产品数量，amount 恒为 0）
     */
    List<CrmOwnerAmountStat> selectOwnerProductCounts(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的线索漏斗取数。
     * 口径：按线索创建时间过滤；新增线索 = 全部未删除线索，
     * 已转客户 = 状态为「已转客户」的线索。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员线索漏斗分组结果
     */
    List<CrmOwnerLeadFunnelStat> selectOwnerLeadFunnelStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的跟进取数。
     * 口径：按跟进时间过滤后按人汇总跟进条数与其中的「到访」条数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员跟进分组结果
     */
    List<CrmOwnerFollowupStat> selectOwnerFollowupStats(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的打卡次数取数（排行页「跟进次数」指标集的第三根统计条：签到次数）。
     *
     * <p>20261031-chenweihua（BP-05 收尾）：打卡记录的事实源在宿主
     * {@code flowengine-attendance} 模块的 {@code attendance_checkin_record} 表，
     * CRM 域不重复建表（造第二份同义表就是造第二个事实源）。
     *
     * <p>口径：按打卡日期过滤后按打卡人汇总打卡条数；
     * 打卡表里的 {@code user_id} 与 CRM 的归属人 {@code owner_id} 是同一套员工 id。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员打卡分组结果（count = 打卡条数，amount 恒为 0，ownerName 不回填 ——
     *         打卡表里的 user_name 是冗余文本，姓名以员工档案为准）
     */
    List<CrmOwnerAmountStat> selectOwnerCheckinCounts(LocalDate dateStart, LocalDate dateEnd);

    /**
     * 按成员分组的通话取数。
     * 口径：按通话时间过滤后按发起人汇总呼出 / 有效呼出 / 呼入次数与时长。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @return 成员通话分组结果
     */
    List<CrmOwnerCallStat> selectOwnerCallStats(LocalDate dateStart, LocalDate dateEnd);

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

    /**
     * 按月的新增客户数。
     * 口径：按客户创建时间分月计数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的流失客户数。
     * 口径：按客户**流失时间**分月计数（lost_time 为空的历史客户不计入任何月份）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthLostCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的跟进次数。
     * 口径：按跟进时间分月计数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthFollowupCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的跟进客户数。
     * 口径：按跟进时间分月，对「跟进的客户」去重计数（biz_type = customer 的 biz_id）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthFollowupCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的新增线索数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthLeadCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的新增商机数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthOpportunityCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的回款金额与笔数。
     * 口径：只算已审批通过的回款单。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthReceivedStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的退款金额与笔数。
     * 口径：只算已审批通过的退款单。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthRefundStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的费用金额与笔数。
     * 口径：费用不论有没有报销都算（费用已经发生，报销只是走不走流程）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthExpenseStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的订单笔数（全部状态的订单，新增订单口径用）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthOrderCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 已审批通过的订单事实行。
     * 口径：客户成交率（首次成交 / 续约）与销售成本都要看订单本身，
     * 所以把关键字段原样取回，判定在应用层做。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 订单事实行
     */
    List<CrmOrderFact> selectApprovedOrderFacts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 产品成本单价表。
     * 口径：产品编号 → 成本单价。销售成本 = Σ(成本单价 × 数量)。
     *
     * @return 产品编号与成本单价的对应关系
     */
    Map<String, BigDecimal> selectProductCostPrices();

    /**
     * 按月的已审批订单笔数。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthDealOrderCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的成交金额（已审批订单金额合计）。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果
     */
    List<CrmMonthMetricStat> selectMonthDealAmountStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的成交产品总数。
     * 口径：已审批订单的 products（jsonb 数组）里各条目的 quantity 之和。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果（count = 成交产品数量）
     */
    List<CrmMonthMetricStat> selectMonthProductCountStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);

    /**
     * 按月的销售成本。
     * 口径：Σ(产品成本单价 × 数量)；产品明细取自订单的 products（jsonb 数组），
     * 成本单价取自产品主数据（fe_crm_product.cost_price）——
     * 订单快照里只有售价没有成本，不做这个换算就拿不到成本。
     *
     * @param dateStart 起始日期（含），为空则不限
     * @param dateEnd 截止日期（含），为空则不限
     * @param deptId 部门过滤，为空则不过滤
     * @param ownerId 归属人过滤，为空则不过滤
     * @return 按月分组结果（amount = 销售成本）
     */
    List<CrmMonthMetricStat> selectMonthCostStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId);
}
