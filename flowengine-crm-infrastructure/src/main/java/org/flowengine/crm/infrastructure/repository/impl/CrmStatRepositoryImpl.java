package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.CallRecordDirectionEnum;
import org.flowengine.crm.domain.enums.CallRecordStatusEnum;
import org.flowengine.crm.domain.enums.CrmCustomerDimensionEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.InvoiceStatusEnum;
import org.flowengine.crm.domain.enums.LeadStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.enums.PaymentPlanStatusEnum;
import org.flowengine.crm.domain.enums.TargetMetricEnum;
import org.flowengine.crm.domain.enums.TargetPeriodEnum;
import org.flowengine.crm.domain.enums.TargetScopeEnum;
import org.flowengine.crm.domain.enums.TaskStatusEnum;
import org.flowengine.crm.domain.repository.CrmStatRepository;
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
import org.flowengine.crm.infrastructure.attendance.mapper.AttendanceCheckinProfileMapper;
import org.flowengine.crm.infrastructure.attendance.persistence.AttendanceCheckinProfilePO;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmExpenseMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmFollowupMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmInvoiceMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentPlanMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmProductMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatEmailTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmRefundMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatSmsTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmCallRecordPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmExpensePO;
import org.flowengine.crm.infrastructure.persistence.FeCrmFollowupPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmInvoicePO;
import org.flowengine.crm.infrastructure.persistence.FeCrmLeadPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmOpportunityPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPlanPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmRefundPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatCallRecordPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatEmailTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatSmsTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTargetPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkOrderPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;
import org.flowengine.crm.infrastructure.sys.mapper.SysDeptProfileMapper;
import org.flowengine.crm.infrastructure.sys.mapper.SysUserProfileMapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * CRM 统计聚合仓储实现。
 *
 * <p><b>依赖</b>：领域层的聚合端口与聚合结果对象；基础设施层各业务表的持久化接口。
 * <p><b>被依赖</b>：应用层的统计应用服务。
 * <p><b>约束</b>：零 XML、零裸 SQL —— 全部用条件构造器拼装；每个查询都必须带行数上限。
 *
 * <p><b>为什么聚合单独写一个仓储实现</b>：统计是唯一一组「取数逻辑本身就是业务口径」的查询
 * （成交额只算已通过审批的订单、漏斗按阶段分组、排名按人分组），
 * 混进各实体的仓储会让那些仓储同时背上分页口径与统计口径。
 *
 * <p><b>每个查询都带 LIMIT</b>：聚合查询没有分页参数兜底，
 * 一旦某次误改了分组列或漏了聚合函数，明细行会整片回到内存里。
 * 上限取值见各个常量 —— 标量聚合固定 1 行，分组聚合按「分组基数」给出上限。
 *
 * <p><b>分组列一律来自白名单</b>：客户分析的维度由前端传参，
 * 直接把参数拼进 GROUP BY 等于把拼接 SQL 的入口对外敞开，
 * 所以维度先在代码里映射成固定列名，映射不到时回落到默认维度。
 */
@Repository
@RequiredArgsConstructor
public class CrmStatRepositoryImpl implements CrmStatRepository {

    private final FeCrmCustomerMapper customerMapper;
    private final FeCrmLeadMapper leadMapper;
    private final FeCrmOpportunityMapper opportunityMapper;
    private final FeCrmOrderMapper orderMapper;
    private final FeCrmPaymentMapper paymentMapper;
    private final FeCrmTaskMapper taskMapper;
    private final FeCrmApprovalMapper approvalMapper;
    private final FeCrmWorkReportMapper workReportMapper;
    private final FeCrmWorkOrderMapper workOrderMapper;
    private final FeCrmTargetMapper targetMapper;
    private final FeCrmStatSmsTaskMapper statSmsTaskMapper;
    private final FeCrmStatEmailTaskMapper statEmailTaskMapper;
    private final FeCrmStatCallRecordMapper statCallRecordMapper;
    private final FeCrmCallRecordMapper callRecordMapper;
    private final FeCrmExpenseMapper expenseMapper;
    private final FeCrmInvoiceMapper invoiceMapper;
    private final FeCrmFollowupMapper followupMapper;
    private final FeCrmPaymentPlanMapper paymentPlanMapper;
    private final FeCrmRefundMapper refundMapper;
    private final FeCrmProductMapper productMapper;
    /** 员工档案（BP-05a-2）：提成规则要按入职年限算，入职日期只在员工档案里 */
    private final SysUserProfileMapper userProfileMapper;
    /** 部门档案（BP-05a-2）：员工所属部门的名称 */
    private final SysDeptProfileMapper deptProfileMapper;
    /** 打卡记录（BP-05 收尾）：综合统计的「考勤数」，事实源在宿主 attendance 模块 */
    private final AttendanceCheckinProfileMapper attendanceCheckinMapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    /** 计数表达式的别名 */
    private static final String COUNT_ONE = "COUNT(1) AS cnt";

    /** 标量聚合的行数上限：聚合结果恒为一行，写死 1 是为了在漏写聚合函数时也能兜住 */
    private static final int SINGLE_ROW_LIMIT = 1;

    /**
     * 漏斗分组上限。
     * 销售阶段是枚举（当前 6 个），上限取 20 = 枚举个数的三倍余量：
     * 枚举扩容到 12 个阶段也不至于被截断，同时挡住脏数据里冒出来的未知阶段撑爆分组。
     */
    private static final int STAGE_LIMIT = 20;

    /**
     * 预测分组上限。
     * 按月分组，一 12 个月，上限取 24 覆盖跨年的查询窗口（前端允许只给年份，
     * 跨年时多出来的月份也不会被截断）。
     */
    private static final int MONTH_LIMIT = 24;

    /**
     * 按人分组的通用上限。
     * 业绩完成度与排名都按人分组，一家公司超过 200 人时后面的名次已无参考价值，
     * 取 200 与列表接口的分页上限一致。
     */
    private static final int OWNER_LIMIT = 200;

    /**
     * 排名行数上限。
     * 排名页只看前 100 名，取 100 让「名次」这个字段在前端有明确上界。
     */
    private static final int RANK_LIMIT = 100;

    /**
     * 客户分组上限。
     * 按行业 / 城市 / 归属人分组时基数不可预知，取 200 与列表接口的分页上限一致，
     * 超出的分组按新增数倒序被截掉（截掉的是尾部小分组，不会掩盖头部占比）。
     */
    private static final int GROUP_LIMIT = 200;

    /**
     * 订单事实行的行数上限。
     * 成交率与销售成本都要逐单判断，取数时把订单整行拉回来在应用层算；
     * 一家公司超过 5000 笔订单时后面的判断已无参考价值，取 500 也不够 ——
     * 这里给 5000，超出部分按订单日期升序被截掉（截掉的是尾部老单）。
     */
    private static final int ORDER_FACT_LIMIT = 5000;

    /** 产品主数据的行数上限：产品目录条数有限 */
    private static final int PRODUCT_LIMIT = 2000;

    /**
     * 「人 × 月」分组的行数上限（BP-05a-2 业绩提成）。
     *
     * <p>分组基数 = 人数 × 月份数，比按人分组大一个量级。
     * 一家公司 200 人、统计 12 个月就是 2400 组，取 2000 让常见的
     * 「一年全员」口径不被截断，同时挡住不限区间查询把整个历史拖进内存。
     */
    private static final int OWNER_MONTH_LIMIT = 2000;

    /**
     * 员工档案的行数上限（BP-05a-2 业绩提成）。
     *
     * <p>档案是全员表，比按人分组的统计基数大得多 —— 统计只涉及有业绩的人，
     * 档案涉及所有人。取 5000：一家公司 5000 人以内不会被截断。
     */
    private static final int EMPLOYEE_LIMIT = 5000;

    /** 入职基准日期的来源：员工档案里填的入职日期 */
    private static final String ENTRY_DATE_SOURCE_ENTRY = "entry_date";

    /** 入职基准日期的来源：入职日期没填，退回账号创建时间 */
    private static final String ENTRY_DATE_SOURCE_CREATE = "create_time";

    /** 群发任务「已发送」状态 */
    private static final String MASS_SEND_SENT = "sent";

    /**
     * 跟进的「到访」类型。
     * 跟进类型没有枚举（类型会随业务增长变多，硬编码成枚举就得跟着改代码），
     * 这里只把排行榜要用到的「到访」拎成一个常量，避免它在 SQL 片段里裸奔。
     */
    private static final String FOLLOWUP_TYPE_VISIT = "visit";

    /** 取不到登录人时的兜底归属人：恒不匹配任何真实用户 */
    private static final long UNKNOWN_OWNER_ID = -1L;

    /**
     * 待办任务的状态集合：未开始 / 进行中 / 已超时 / 未完成。
     * 已完成与已取消是终态，不算待办。
     */
    private static final List<String> PENDING_TASK_STATUSES = List.of(
            TaskStatusEnum.NOT_STARTED.getCode(),
            TaskStatusEnum.DOING.getCode(),
            TaskStatusEnum.TIMEOUT.getCode(),
            TaskStatusEnum.UNFINISHED.getCode());

    @Override
    public CrmDashboardStat selectDashboardStat(Long currentUserId) {
        long ownerId = currentUserId == null ? UNKNOWN_OWNER_ID : currentUserId;
        CrmDashboardStat stat = new CrmDashboardStat();

        QueryWrapper<FeCrmCustomerPO> customerWrapper = new QueryWrapper<>();
        customerWrapper.select(COUNT_ONE);
        customerWrapper.eq("del_flag", NOT_DELETED);
        customerWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setCustomerCount(countOf(customerMapper, customerWrapper));

        QueryWrapper<FeCrmLeadPO> leadWrapper = new QueryWrapper<>();
        leadWrapper.select(COUNT_ONE);
        leadWrapper.eq("del_flag", NOT_DELETED);
        leadWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setLeadCount(countOf(leadMapper, leadWrapper));

        QueryWrapper<FeCrmOpportunityPO> opportunityWrapper = new QueryWrapper<>();
        opportunityWrapper.select(COUNT_ONE);
        opportunityWrapper.eq("del_flag", NOT_DELETED);
        opportunityWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setOpportunityCount(countOf(opportunityMapper, opportunityWrapper));

        QueryWrapper<FeCrmOrderPO> orderCountWrapper = new QueryWrapper<>();
        orderCountWrapper.select(COUNT_ONE);
        orderCountWrapper.eq("del_flag", NOT_DELETED);
        orderCountWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setOrderCount(countOf(orderMapper, orderCountWrapper));

        // 成交额只算已通过审批的订单：未提交 / 审批中 / 被否决的订单还没成交，
        // 算进去会让看板上的成交额比财务口径大一大截
        QueryWrapper<FeCrmOrderPO> dealWrapper = new QueryWrapper<>();
        dealWrapper.select("COALESCE(SUM(amount), 0) AS deal_amount");
        dealWrapper.eq("del_flag", NOT_DELETED);
        dealWrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
        dealWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setDealAmount(sumOf(orderMapper, dealWrapper, "deal_amount"));

        // 回款额只算已通过审批的回款单，与订单成交口径保持一致
        QueryWrapper<FeCrmPaymentPO> receivedWrapper = new QueryWrapper<>();
        receivedWrapper.select("COALESCE(SUM(amount), 0) AS received_amount");
        receivedWrapper.eq("del_flag", NOT_DELETED);
        receivedWrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        receivedWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setReceivedAmount(sumOf(paymentMapper, receivedWrapper, "received_amount"));

        // 待办与待审批是「我的」语义，只统计当前登录人名下的记录
        // 20261206-chenweihua：CRM 任务已并入 collab_task，状态/删除标记/来源都要按 crm_ 口径取
        QueryWrapper<FeCrmTaskPO> taskWrapper = new QueryWrapper<>();
        taskWrapper.select(COUNT_ONE);
        taskWrapper.eq("source", "CRM");
        taskWrapper.eq("crm_del_flag", NOT_DELETED);
        taskWrapper.eq("del_flag", 0);
        taskWrapper.in("crm_status", PENDING_TASK_STATUSES);
        taskWrapper.eq("owner_id", ownerId);
        taskWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setPendingTaskCount(countOf(taskMapper, taskWrapper));

        QueryWrapper<FeCrmApprovalPO> approvalWrapper = new QueryWrapper<>();
        approvalWrapper.select(COUNT_ONE);
        approvalWrapper.eq("del_flag", NOT_DELETED);
        approvalWrapper.eq("status", ApprovalStatusEnum.APPROVING.getCode());
        approvalWrapper.eq("current_approver_id", ownerId);
        approvalWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setPendingApprovalCount(countOf(approvalMapper, approvalWrapper));

        return stat;
    }

    @Override
    public List<CrmStageStat> selectStageStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmOpportunityPO> wrapper = new QueryWrapper<>();
        // 概率金额与销售预测同一口径：金额按赢率加权，两者对不上会被当成两套算法
        wrapper.select("stage", COUNT_ONE, "COALESCE(SUM(amount), 0) AS stage_amount",
                "COALESCE(SUM(amount * probability / 100), 0) AS probability_amount");
        wrapper.eq("del_flag", NOT_DELETED);
        // 漏斗看的是「这段时间新建的商机走到哪一步」，所以过滤落在创建时间上
        applyTimestampRange(wrapper, "create_time", dateStart, dateEnd);
        wrapper.groupBy("stage");
        wrapper.last(limitOf(STAGE_LIMIT));

        List<CrmStageStat> rows = new ArrayList<>();
        for (Map<String, Object> row : opportunityMapper.selectMaps(wrapper)) {
            CrmStageStat item = new CrmStageStat();
            item.setStage(asString(row.get("stage")));
            item.setCount(toLong(row.get("cnt")));
            item.setAmount(toDecimal(row.get("stage_amount")));
            item.setProbabilityAmount(toDecimal(row.get("probability_amount")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmMonthStat> selectMonthStats(Integer year) {
        QueryWrapper<FeCrmOpportunityPO> wrapper = new QueryWrapper<>();
        // 按预计成交月份分组：月份在库里折一次，前端直接拿 yyyy-MM 当轴标签
        wrapper.select("TO_CHAR(expected_close_date, 'YYYY-MM') AS stat_month",
                COUNT_ONE,
                "COALESCE(SUM(amount), 0) AS forecast_amount",
                "COALESCE(SUM(amount * probability / 100), 0) AS probability_amount");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.isNotNull("expected_close_date");
        if (year != null) {
            // 用日期区间而不是 EXTRACT(YEAR FROM ...) 过滤：区间条件能走索引，
            // 函数包在列上会让这张表退化成全表扫
            wrapper.ge("expected_close_date", LocalDate.of(year, 1, 1));
            wrapper.le("expected_close_date", LocalDate.of(year, 12, 31));
        }
        wrapper.groupBy("TO_CHAR(expected_close_date, 'YYYY-MM')");
        wrapper.orderByAsc("stat_month");
        wrapper.last(limitOf(MONTH_LIMIT));

        List<CrmMonthStat> rows = new ArrayList<>();
        for (Map<String, Object> row : opportunityMapper.selectMaps(wrapper)) {
            CrmMonthStat item = new CrmMonthStat();
            item.setMonth(asString(row.get("stat_month")));
            item.setCount(toLong(row.get("cnt")));
            item.setForecastAmount(toDecimal(row.get("forecast_amount")));
            item.setProbabilityAmount(toDecimal(row.get("probability_amount")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerTargetStat> selectOwnerTargetStats(Integer year, Integer quarter) {
        QueryWrapper<FeCrmTargetPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(target_amount), 0) AS target_amount");
        wrapper.eq("del_flag", NOT_DELETED);
        // 只取成交金额指标：目标表里还有新增客户 / 新增商机 / 跟进次数三种指标，
        // 混进来会把不同单位的数加到一起
        wrapper.eq("metric", TargetMetricEnum.AMOUNT.getCode());
        if (quarter != null) {
            // 给了季度就只取季目标：月目标与季目标是两套并存的口径，
            // 一起加会把同一个人同一段时间的目标算两遍
            wrapper.eq("period", TargetPeriodEnum.QUARTER.getCode());
            wrapper.eq("quarter", quarter);
            if (year != null) {
                wrapper.eq("year", year);
            }
        } else if (year != null) {
            wrapper.eq("period", TargetPeriodEnum.MONTH.getCode());
            wrapper.eq("year", year);
        }
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("target_amount");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerTargetStat> rows = new ArrayList<>();
        for (Map<String, Object> row : targetMapper.selectMaps(wrapper)) {
            CrmOwnerTargetStat item = new CrmOwnerTargetStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setTargetAmount(toDecimal(row.get("target_amount")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerTargetStat> selectMemberTargetStats(Integer year, Integer quarter) {
        QueryWrapper<FeCrmTargetPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(target_amount), 0) AS target_amount");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.eq("metric", TargetMetricEnum.AMOUNT.getCode());
        // 只取成员口径：部门目标与公司目标都不是「某个人的目标」
        wrapper.eq("scope", TargetScopeEnum.MEMBER.getCode());
        if (quarter != null) {
            wrapper.eq("period", TargetPeriodEnum.QUARTER.getCode());
            wrapper.eq("quarter", quarter);
            if (year != null) {
                wrapper.eq("year", year);
            }
        } else if (year != null) {
            wrapper.eq("period", TargetPeriodEnum.MONTH.getCode());
            wrapper.eq("year", year);
        }
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("target_amount");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerTargetStat> rows = new ArrayList<>();
        for (Map<String, Object> row : targetMapper.selectMaps(wrapper)) {
            CrmOwnerTargetStat item = new CrmOwnerTargetStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setTargetAmount(toDecimal(row.get("target_amount")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerOrderStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmOrderPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "order_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("amount");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerAmountStat> rows = new ArrayList<>();
        for (Map<String, Object> row : orderMapper.selectMaps(wrapper)) {
            CrmOwnerAmountStat item = new CrmOwnerAmountStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerCustomerStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmCustomerPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(total_amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "create_time", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("cnt");
        wrapper.last(limitOf(RANK_LIMIT));

        List<CrmOwnerAmountStat> rows = new ArrayList<>();
        for (Map<String, Object> row : customerMapper.selectMaps(wrapper)) {
            CrmOwnerAmountStat item = new CrmOwnerAmountStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerDeptStat> selectOwnerDepts() {
        // 商机表与订单表只冗余了部门 id，部门名只有客户表有，所以单独取一次
        QueryWrapper<FeCrmCustomerPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(dept_id) AS dept_id", "MAX(dept_name) AS dept_name");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.isNotNull("dept_name");
        wrapper.groupBy("owner_id");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerDeptStat> rows = new ArrayList<>();
        for (Map<String, Object> row : customerMapper.selectMaps(wrapper)) {
            CrmOwnerDeptStat item = new CrmOwnerDeptStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setDeptId(toLong(row.get("dept_id")));
            item.setDeptName(asString(row.get("dept_name")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerMonthlyStat> selectOwnerMonthlyOrderStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmOrderPO> wrapper = new QueryWrapper<>();
        // 月份在库里折一次，前端直接拿 yyyy-MM 当「时间」列的值
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "TO_CHAR(order_date, 'YYYY-MM') AS stat_period",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 只算已审批通过的订单：没批的单子还没成交，算进去会让「成交金额」虚高
        wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "order_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id", "TO_CHAR(order_date, 'YYYY-MM')");
        wrapper.orderByDesc("stat_period");
        wrapper.last(limitOf(OWNER_MONTH_LIMIT));

        List<CrmOwnerMonthlyStat> rows = new ArrayList<>();
        for (Map<String, Object> row : orderMapper.selectMaps(wrapper)) {
            CrmOwnerMonthlyStat item = new CrmOwnerMonthlyStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setPeriod(asString(row.get("stat_period")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerMonthlyStat> selectOwnerMonthlyPaymentStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmPaymentPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "TO_CHAR(payment_date, 'YYYY-MM') AS stat_period",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 只算已审批通过的回款：没批的单子还不是回款，统计进去会让「回款金额」虚高
        wrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "payment_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id", "TO_CHAR(payment_date, 'YYYY-MM')");
        wrapper.orderByDesc("stat_period");
        wrapper.last(limitOf(OWNER_MONTH_LIMIT));

        List<CrmOwnerMonthlyStat> rows = new ArrayList<>();
        for (Map<String, Object> row : paymentMapper.selectMaps(wrapper)) {
            CrmOwnerMonthlyStat item = new CrmOwnerMonthlyStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setPeriod(asString(row.get("stat_period")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmEmployeeProfileStat> selectEmployeeProfiles() {
        // 部门一次性取回在内存里按 id 映射，避免每个员工查一次部门（N+1）
        Map<Long, String> deptNames = new HashMap<>();
        LambdaQueryWrapper<SysDeptProfilePO> deptWrapper = new LambdaQueryWrapper<>();
        deptWrapper.select(SysDeptProfilePO::getDeptId, SysDeptProfilePO::getDeptName);
        deptWrapper.eq(SysDeptProfilePO::getDelFlag, NOT_DELETED);
        for (SysDeptProfilePO dept : deptProfileMapper.selectList(deptWrapper)) {
            deptNames.put(dept.getDeptId(), dept.getDeptName());
        }

        LambdaQueryWrapper<SysUserProfilePO> userWrapper = new LambdaQueryWrapper<>();
        userWrapper.select(SysUserProfilePO::getUserId, SysUserProfilePO::getNickName,
                SysUserProfilePO::getDeptId, SysUserProfilePO::getEntryDate,
                SysUserProfilePO::getCreateTime, SysUserProfilePO::getDelFlag);
        userWrapper.eq(SysUserProfilePO::getDelFlag, NOT_DELETED);
        userWrapper.last(limitOf(EMPLOYEE_LIMIT));

        List<CrmEmployeeProfileStat> rows = new ArrayList<>();
        for (SysUserProfilePO user : userProfileMapper.selectList(userWrapper)) {
            CrmEmployeeProfileStat item = new CrmEmployeeProfileStat();
            item.setOwnerId(user.getUserId());
            item.setOwnerName(user.getNickName());
            item.setDeptId(user.getDeptId());
            item.setDeptName(user.getDeptId() == null ? null : deptNames.get(user.getDeptId()));
            applyEntryDate(item, user);
            rows.add(item);
        }
        return rows;
    }

    /**
     * 取入职基准日期。
     *
     * <p>：提成规则的时间档（第1年内 / 第2年内 /
     * 第3年内及以上）按入职年限算，而入职日期在实际数据里<b>整列都是空的</b> ——
     * 员工档案里的 {@code entry_date} 没人填，严格只用它的话，
     * 「时间规则」这一整条规则永远算不出结果，等于白实现。
     * 所以这里退回账号创建时间，并在返回值里带上来源标记（{@code entryDateSource}），
     * 让调用方与页面都知道用的是哪一个日期，而不是把兜底当成入职日期蒙混过去。
     *
     * <p>两个日期都没有时返回 null：时间规则用不了就只用金额规则，
     * 不用别的日期编一个出来。
     */
    private void applyEntryDate(CrmEmployeeProfileStat item, SysUserProfilePO user) {
        if (user.getEntryDate() != null) {
            item.setEntryDate(user.getEntryDate());
            item.setEntryDateSource(ENTRY_DATE_SOURCE_ENTRY);
            return;
        }
        if (user.getCreateTime() != null) {
            item.setEntryDate(user.getCreateTime().toLocalDate());
            item.setEntryDateSource(ENTRY_DATE_SOURCE_CREATE);
            return;
        }
        item.setEntryDate(null);
        item.setEntryDateSource(null);
    }

    @Override
    public List<CrmOwnerBizCountStat> selectOwnerBizCounts(LocalDate dateStart, LocalDate dateEnd) {
        Map<Long, CrmOwnerBizCountStat> merged = new LinkedHashMap<>();

        QueryWrapper<FeCrmLeadPO> leadWrapper = new QueryWrapper<>();
        leadWrapper.select("owner_id", "MAX(owner_name) AS owner_name", COUNT_ONE);
        leadWrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(leadWrapper, "create_time", dateStart, dateEnd);
        leadWrapper.groupBy("owner_id");
        leadWrapper.last(limitOf(OWNER_LIMIT));
        for (Map<String, Object> row : leadMapper.selectMaps(leadWrapper)) {
            CrmOwnerBizCountStat item = bizCountItem(merged, row);
            if (item != null) {
                item.setLeadCount(toLong(row.get("cnt")));
            }
        }

        QueryWrapper<FeCrmOpportunityPO> opportunityWrapper = new QueryWrapper<>();
        opportunityWrapper.select("owner_id", "MAX(owner_name) AS owner_name", COUNT_ONE);
        opportunityWrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(opportunityWrapper, "create_time", dateStart, dateEnd);
        opportunityWrapper.groupBy("owner_id");
        opportunityWrapper.last(limitOf(OWNER_LIMIT));
        for (Map<String, Object> row : opportunityMapper.selectMaps(opportunityWrapper)) {
            CrmOwnerBizCountStat item = bizCountItem(merged, row);
            if (item != null) {
                item.setOpportunityCount(toLong(row.get("cnt")));
            }
        }

        QueryWrapper<FeCrmCustomerPO> customerWrapper = new QueryWrapper<>();
        customerWrapper.select("owner_id", "MAX(owner_name) AS owner_name", COUNT_ONE);
        customerWrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(customerWrapper, "create_time", dateStart, dateEnd);
        customerWrapper.groupBy("owner_id");
        customerWrapper.last(limitOf(OWNER_LIMIT));
        for (Map<String, Object> row : customerMapper.selectMaps(customerWrapper)) {
            CrmOwnerBizCountStat item = bizCountItem(merged, row);
            if (item != null) {
                item.setCustomerCount(toLong(row.get("cnt")));
            }
        }

        QueryWrapper<FeCrmOrderPO> orderWrapper = new QueryWrapper<>();
        orderWrapper.select("owner_id", "MAX(owner_name) AS owner_name", COUNT_ONE);
        orderWrapper.eq("del_flag", NOT_DELETED);
        applyDateRange(orderWrapper, "order_date", dateStart, dateEnd);
        orderWrapper.groupBy("owner_id");
        orderWrapper.last(limitOf(OWNER_LIMIT));
        for (Map<String, Object> row : orderMapper.selectMaps(orderWrapper)) {
            CrmOwnerBizCountStat item = bizCountItem(merged, row);
            if (item != null) {
                item.setOrderCount(toLong(row.get("cnt")));
            }
        }

        return new ArrayList<>(merged.values());
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerPaymentStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmPaymentPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 只算已审批通过的回款：没批的单子还不是回款，统计进去会让「回款金额」虚高
        wrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "payment_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("amount");
        wrapper.last(limitOf(OWNER_LIMIT));
        return amountRows(paymentMapper, wrapper);
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerInvoiceStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmInvoicePO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 作废的发票不算开票金额
        wrapper.eq("status", InvoiceStatusEnum.ISSUED.getCode());
        applyDateRange(wrapper, "invoice_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("amount");
        wrapper.last(limitOf(OWNER_LIMIT));
        return amountRows(invoiceMapper, wrapper);
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerExpenseStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmExpensePO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 费用不论有没有报销都算费用：费用已经发生，报销只是走不走流程
        applyDateRange(wrapper, "expense_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("amount");
        wrapper.last(limitOf(OWNER_LIMIT));
        return amountRows(expenseMapper, wrapper);
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerRefundStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmRefundPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM(amount), 0) AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        // 只算已审批通过的退款：没批的退款还不是退款，统计进去会让「退款金额」虚高
        wrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "refund_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("amount");
        wrapper.last(limitOf(OWNER_LIMIT));
        return amountRows(refundMapper, wrapper);
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerOverdueCounts(LocalDate dateStart, LocalDate dateEnd) {
        // 逾期期次：计划回款日期已过且未收齐
        QueryWrapper<FeCrmPaymentPlanPO> planWrapper = new QueryWrapper<>();
        planWrapper.select("order_id", COUNT_ONE);
        planWrapper.eq("del_flag", NOT_DELETED);
        planWrapper.isNotNull("order_id");
        planWrapper.lt("plan_date", LocalDate.now());
        planWrapper.ne("status", PaymentPlanStatusEnum.RECEIVED.getCode());
        planWrapper.groupBy("order_id");
        planWrapper.last(limitOf(OWNER_LIMIT));

        // 订单主键是 bigint：这里必须用 Long 做键，
        // 换成字符串会让 IN 变成 bigint = character varying，SQL 直接报类型不匹配
        Map<Long, Long> plansByOrder = new LinkedHashMap<>();
        for (Map<String, Object> row : paymentPlanMapper.selectMaps(planWrapper)) {
            if (row.get("order_id") == null) {
                continue;
            }
            plansByOrder.merge(toLong(row.get("order_id")), toLong(row.get("cnt")), Long::sum);
        }
        if (plansByOrder.isEmpty()) {
            return new ArrayList<>();
        }

        // 回款计划本身没有负责人，归属人取该计划所属订单的负责人
        // 这里按主键取具体订单，不做聚合 —— 加了 MAX() 就必须再写 GROUP BY
        QueryWrapper<FeCrmOrderPO> orderWrapper = new QueryWrapper<>();
        orderWrapper.select("id", "owner_id", "owner_name");
        orderWrapper.eq("del_flag", NOT_DELETED);
        orderWrapper.in("id", plansByOrder.keySet());
        orderWrapper.last(limitOf(OWNER_LIMIT));

        Map<Long, CrmOwnerAmountStat> merged = new LinkedHashMap<>();
        for (Map<String, Object> row : orderMapper.selectMaps(orderWrapper)) {
            if (row.get("owner_id") == null) {
                continue;
            }
            Long ownerId = toLong(row.get("owner_id"));
            CrmOwnerAmountStat item = merged.get(ownerId);
            if (item == null) {
                item = new CrmOwnerAmountStat();
                item.setOwnerId(ownerId);
                item.setOwnerName(asString(row.get("owner_name")));
                item.setAmount(BigDecimal.ZERO);
                item.setCount(0L);
                merged.put(ownerId, item);
            }
            Long planCount = plansByOrder.get(toLong(row.get("id")));
            if (planCount != null) {
                item.setCount(item.getCount() + planCount);
            }
        }
        return new ArrayList<>(merged.values());
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerProductCounts(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmOrderPO> wrapper = new QueryWrapper<>();
        // 成交产品数量 = 订单 products（jsonb 数组）里各条目的 quantity 之和
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name",
                "COALESCE(SUM((SELECT COALESCE(SUM((elem.value->>'quantity')::numeric), 0)"
                        + " FROM jsonb_array_elements(products) AS elem)), 0) AS product_qty");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
        applyDateRange(wrapper, "order_date", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.orderByDesc("product_qty");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerAmountStat> rows = new ArrayList<>();
        for (Map<String, Object> row : orderMapper.selectMaps(wrapper)) {
            CrmOwnerAmountStat item = new CrmOwnerAmountStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setAmount(BigDecimal.ZERO);
            item.setCount(toLong(row.get("product_qty")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerLeadFunnelStat> selectOwnerLeadFunnelStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmLeadPO> wrapper = new QueryWrapper<>();
        wrapper.select("owner_id", "MAX(owner_name) AS owner_name", COUNT_ONE,
                "SUM(CASE WHEN status = '" + LeadStatusEnum.CONVERTED.getCode() + "' THEN 1 ELSE 0 END) AS converted_cnt");
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "create_time", dateStart, dateEnd);
        wrapper.groupBy("owner_id");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerLeadFunnelStat> rows = new ArrayList<>();
        for (Map<String, Object> row : leadMapper.selectMaps(wrapper)) {
            CrmOwnerLeadFunnelStat item = new CrmOwnerLeadFunnelStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setNewLeadCount(toLong(row.get("cnt")));
            item.setConvertedCount(toLong(row.get("converted_cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerFollowupStat> selectOwnerFollowupStats(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmFollowupPO> wrapper = new QueryWrapper<>();
        wrapper.select("creator_id", COUNT_ONE,
                "SUM(CASE WHEN follow_type = '" + FOLLOWUP_TYPE_VISIT + "' THEN 1 ELSE 0 END) AS visit_cnt");
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "follow_time", dateStart, dateEnd);
        wrapper.groupBy("creator_id");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerFollowupStat> rows = new ArrayList<>();
        for (Map<String, Object> row : followupMapper.selectMaps(wrapper)) {
            CrmOwnerFollowupStat item = new CrmOwnerFollowupStat();
            item.setOwnerId(toLong(row.get("creator_id")));
            item.setOwnerName(null);
            item.setFollowupCount(toLong(row.get("cnt")));
            item.setVisitCount(toLong(row.get("visit_cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerAmountStat> selectOwnerCheckinCounts(LocalDate dateStart, LocalDate dateEnd) {
        // 打卡记录的事实源在宿主 attendance 模块，CRM 域不建第二套打卡表。
        // 只选 COUNT(1) 与 user_id，不列其它列：这条 SQL 同样会被租户拦截器用 jsqlparser 解析，
        // 列清单里若出现保留字（如同模块 daily_summary 的 absent）整条 SQL 会解析失败。
        QueryWrapper<AttendanceCheckinProfilePO> wrapper = new QueryWrapper<>();
        wrapper.select("user_id AS owner_id", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        applyTextDateRange(wrapper, "check_in_date", dateStart, dateEnd);
        wrapper.groupBy("user_id");
        wrapper.orderByDesc("cnt");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerAmountStat> rows = new ArrayList<>();
        for (Map<String, Object> row : attendanceCheckinMapper.selectMaps(wrapper)) {
            CrmOwnerAmountStat item = new CrmOwnerAmountStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            // 打卡表里的 user_name 是冗余文本（可能过期），姓名以员工档案为准，这里不回填
            item.setOwnerName(null);
            item.setAmount(BigDecimal.ZERO);
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmOwnerCallStat> selectOwnerCallStats(LocalDate dateStart, LocalDate dateEnd) {
        String out = CallRecordDirectionEnum.OUT.getCode();
        String in = CallRecordDirectionEnum.IN.getCode();
        String connected = CallRecordStatusEnum.CONNECTED.getCode();
        QueryWrapper<FeCrmCallRecordPO> wrapper = new QueryWrapper<>();
        wrapper.select("caller_id", "MAX(caller_name) AS owner_name",
                "SUM(CASE WHEN direction = '" + out + "' THEN 1 ELSE 0 END) AS out_cnt",
                "SUM(CASE WHEN direction = '" + out + "' AND status = '" + connected + "' THEN 1 ELSE 0 END) AS valid_out_cnt",
                "SUM(CASE WHEN direction = '" + in + "' THEN 1 ELSE 0 END) AS in_cnt",
                "COALESCE(SUM(CASE WHEN direction = '" + in + "' THEN COALESCE(duration, 0) ELSE 0 END), 0) AS in_duration",
                "COALESCE(SUM(CASE WHEN direction = '" + out + "' AND status = '" + connected
                        + "' THEN COALESCE(duration, 0) ELSE 0 END), 0) AS valid_duration");
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "call_time", dateStart, dateEnd);
        wrapper.groupBy("caller_id");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerCallStat> rows = new ArrayList<>();
        for (Map<String, Object> row : callRecordMapper.selectMaps(wrapper)) {
            CrmOwnerCallStat item = new CrmOwnerCallStat();
            item.setOwnerId(toLong(row.get("caller_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setOutCount(toLong(row.get("out_cnt")));
            item.setValidOutCount(toLong(row.get("valid_out_cnt")));
            item.setInCount(toLong(row.get("in_cnt")));
            item.setInDuration(toLong(row.get("in_duration")));
            item.setValidDuration(toLong(row.get("valid_duration")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public List<CrmCustomerGroupStat> selectCustomerGroupStats(String dimension, LocalDate dateStart, LocalDate dateEnd) {
        String column = resolveDimensionColumn(dimension);
        QueryWrapper<FeCrmCustomerPO> wrapper = new QueryWrapper<>();
        wrapper.select(column + " AS group_value", COUNT_ONE,
                "COALESCE(SUM(followup_count), 0) AS followup_cnt",
                "COALESCE(SUM(total_amount), 0) AS deal_amount");
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "create_time", dateStart, dateEnd);
        wrapper.groupBy(column);
        wrapper.orderByDesc("cnt");
        wrapper.last(limitOf(GROUP_LIMIT));

        List<CrmCustomerGroupStat> rows = new ArrayList<>();
        for (Map<String, Object> row : customerMapper.selectMaps(wrapper)) {
            CrmCustomerGroupStat item = new CrmCustomerGroupStat();
            item.setGroupValue(asString(row.get("group_value")));
            item.setNewCount(toLong(row.get("cnt")));
            item.setFollowupCount(toLong(row.get("followup_cnt")));
            item.setDealAmount(toDecimal(row.get("deal_amount")));
            rows.add(item);
        }
        return rows;
    }

    @Override
    public long countCustomers(LocalDate dateStart, LocalDate dateEnd) {
        QueryWrapper<FeCrmCustomerPO> wrapper = new QueryWrapper<>();
        wrapper.select(COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        applyTimestampRange(wrapper, "create_time", dateStart, dateEnd);
        wrapper.last(limitOf(SINGLE_ROW_LIMIT));
        return countOf(customerMapper, wrapper);
    }

    @Override
    public CrmSummaryStat selectSummaryStat() {
        CrmSummaryStat stat = new CrmSummaryStat();

        QueryWrapper<FeCrmApprovalPO> approvalWrapper = new QueryWrapper<>();
        approvalWrapper.select(COUNT_ONE);
        approvalWrapper.eq("del_flag", NOT_DELETED);
        approvalWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setApprovalCount(countOf(approvalMapper, approvalWrapper));

        QueryWrapper<FeCrmTaskPO> taskWrapper = new QueryWrapper<>();
        taskWrapper.select(COUNT_ONE);
        // 20261206-chenweihua：总表里还有项目任务/任务中心任务，这里只数 CRM 来源
        taskWrapper.eq("source", "CRM");
        taskWrapper.eq("crm_del_flag", NOT_DELETED);
        taskWrapper.eq("del_flag", 0);
        taskWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setTaskCount(countOf(taskMapper, taskWrapper));

        QueryWrapper<FeCrmWorkReportPO> reportWrapper = new QueryWrapper<>();
        reportWrapper.select(COUNT_ONE);
        reportWrapper.eq("del_flag", NOT_DELETED);
        reportWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setWorkReportCount(countOf(workReportMapper, reportWrapper));

        // 考勤数 = 打卡记录条数（事实源在宿主 attendance 模块，CRM 域不重复建表）。
        // 只选 COUNT(1)、不列具体列名：这条 SQL 同样会被租户拦截器用 jsqlparser 解析，
        // 列清单里若出现保留字（如同模块 daily_summary 的 absent）整条 SQL 会解析失败。
        QueryWrapper<AttendanceCheckinProfilePO> attendanceWrapper = new QueryWrapper<>();
        attendanceWrapper.select(COUNT_ONE);
        attendanceWrapper.eq("del_flag", NOT_DELETED);
        attendanceWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setAttendanceCount(countOf(attendanceCheckinMapper, attendanceWrapper));

        QueryWrapper<FeCrmWorkOrderPO> workOrderWrapper = new QueryWrapper<>();
        workOrderWrapper.select(COUNT_ONE);
        workOrderWrapper.eq("del_flag", NOT_DELETED);
        workOrderWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setWorkOrderCount(countOf(workOrderMapper, workOrderWrapper));

        QueryWrapper<FeCrmStatCallRecordPO> callWrapper = new QueryWrapper<>();
        callWrapper.select(COUNT_ONE);
        callWrapper.eq("del_flag", NOT_DELETED);
        callWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setCallCount(countOf(statCallRecordMapper, callWrapper));

        // 群发统计的是「发出去多少条」，所以取已发送状态任务的 sent_count 合计，
        // 而不是任务条数：一个任务一次群发几百条
        QueryWrapper<FeCrmStatSmsTaskPO> smsWrapper = new QueryWrapper<>();
        smsWrapper.select("COALESCE(SUM(sent_count), 0) AS sent_cnt");
        smsWrapper.eq("del_flag", NOT_DELETED);
        smsWrapper.eq("status", MASS_SEND_SENT);
        smsWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setSmsSentCount(toLong(sumOf(statSmsTaskMapper, smsWrapper, "sent_cnt")));

        QueryWrapper<FeCrmStatEmailTaskPO> emailWrapper = new QueryWrapper<>();
        emailWrapper.select("COALESCE(SUM(sent_count), 0) AS sent_cnt");
        emailWrapper.eq("del_flag", NOT_DELETED);
        emailWrapper.eq("status", MASS_SEND_SENT);
        emailWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setEmailSentCount(toLong(sumOf(statEmailTaskMapper, emailWrapper, "sent_cnt")));

        return stat;
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(customerMapper, new MonthQuery("create_time", true, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthLostCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(customerMapper, new MonthQuery("lost_time", true, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
            // lost_time 为空的历史客户不计入任何月份 —— 不知道什么时候流失的就不算流失事件
            wrapper.isNotNull("lost_time");
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthFollowupCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(followupMapper, new MonthQuery("follow_time", true, null, null, "creator_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthFollowupCustomerCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(followupMapper, new MonthQuery("follow_time", true, null, "biz_id", "creator_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
            // 只数跟进了客户的跟进（biz_type = customer），否则会把跟单子的跟进也算进来
            wrapper.eq("biz_type", "customer");
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthLeadCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(leadMapper, new MonthQuery("create_time", true, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthOpportunityCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(opportunityMapper, new MonthQuery("create_time", true, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthReceivedStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(paymentMapper, new MonthQuery("payment_date", false, "amount", null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
            // 只算已审批通过的回款：没批的单子还不是回款
            wrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthRefundStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(refundMapper, new MonthQuery("refund_date", false, "amount", null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
            wrapper.eq("status", FinanceApprovalStatusEnum.APPROVED.getCode());
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthExpenseStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(expenseMapper, new MonthQuery("expense_date", false, "amount", null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthOrderCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(orderMapper, new MonthQuery("order_date", false, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
        });
    }

    @Override
    public List<CrmOrderFact> selectApprovedOrderFacts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        LambdaQueryWrapper<FeCrmOrderPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeCrmOrderPO::getDelFlag, NOT_DELETED)
                .eq(FeCrmOrderPO::getOrderStatus, OrderStatusEnum.APPROVED.getCode())
                .ge(dateStart != null, FeCrmOrderPO::getOrderDate, dateStart)
                .le(dateEnd != null, FeCrmOrderPO::getOrderDate, dateEnd)
                .eq(deptId != null, FeCrmOrderPO::getDeptId, deptId)
                .eq(ownerId != null, FeCrmOrderPO::getOwnerId, ownerId)
                .orderByAsc(FeCrmOrderPO::getOrderDate)
                .last(limitOf(ORDER_FACT_LIMIT));
        List<CrmOrderFact> facts = new ArrayList<>();
        for (FeCrmOrderPO po : orderMapper.selectList(wrapper)) {
            CrmOrderFact fact = new CrmOrderFact();
            fact.setCustomerId(po.getCustomerId());
            fact.setOrderId(po.getId());
            fact.setOwnerId(po.getOwnerId());
            fact.setOwnerName(po.getOwnerName());
            fact.setOrderDate(po.getOrderDate());
            fact.setAmount(po.getAmount());
            fact.setProducts(po.getProducts());
            facts.add(fact);
        }
        return facts;
    }

    @Override
    public Map<String, BigDecimal> selectProductCostPrices() {
        LambdaQueryWrapper<FeCrmProductPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(FeCrmProductPO::getProductNo, FeCrmProductPO::getCostPrice)
                .eq(FeCrmProductPO::getDelFlag, NOT_DELETED)
                .last(limitOf(PRODUCT_LIMIT));
        Map<String, BigDecimal> costByNo = new LinkedHashMap<>();
        for (FeCrmProductPO po : productMapper.selectList(wrapper)) {
            if (po.getProductNo() != null) {
                costByNo.put(po.getProductNo(), po.getCostPrice());
            }
        }
        return costByNo;
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthDealOrderCounts(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAggregate(orderMapper, new MonthQuery("order_date", false, null, null, "owner_id",
                dateStart, dateEnd, deptId, ownerId), wrapper -> {
            // 只算已审批通过的订单：没批的单子还不是成交
            wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
        });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthDealAmountStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        return monthlyAmountAggregate(orderMapper, "order_date", false, "COALESCE(SUM(amount), 0)",
                dateStart, dateEnd, deptId, ownerId, wrapper -> {
                    wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
                });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthProductCountStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        // 成交产品数量 = Σ(订单 products 数组里各条目的 quantity)
        String expression = "COALESCE(SUM((SELECT COALESCE(SUM((elem.value->>'quantity')::numeric), 0)"
                + " FROM jsonb_array_elements(products) AS elem)), 0)";
        return monthlyAmountAggregate(orderMapper, "order_date", false, expression,
                dateStart, dateEnd, deptId, ownerId, wrapper -> {
                    wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
                });
    }

    @Override
    public List<CrmMonthMetricStat> selectMonthCostStats(LocalDate dateStart, LocalDate dateEnd, Long deptId, Long ownerId) {
        // 销售成本 = Σ(产品成本单价 × 数量)：成本单价在产品主数据里，订单快照只有售价
        String expression = "COALESCE(SUM((SELECT COALESCE(SUM((elem.value->>'quantity')::numeric"
                + " * COALESCE(p.cost_price, 0)), 0) FROM jsonb_array_elements(products) AS elem"
                + " LEFT JOIN fe_crm_product p ON p.product_no = elem.value->>'productId' AND p.del_flag = '0')), 0)";
        return monthlyAmountAggregate(orderMapper, "order_date", false, expression,
                dateStart, dateEnd, deptId, ownerId, wrapper -> {
                    wrapper.eq("order_status", OrderStatusEnum.APPROVED.getCode());
                });
    }

    /**
     * 按月聚合的通用取数（金额口径是一个完整的聚合表达式）。
     *
     * <p>与 {@link #monthlyAggregate} 的区别：这里的金额不是一列，
     * 而是一段聚合表达式（如「Σ(成本单价 × 数量)」）——
     * 业务综合统计的「销售成本 / 成交产品总数」要用它。
     */
    private <T> List<CrmMonthMetricStat> monthlyAmountAggregate(BaseMapper<T> mapper,
                                                               String dateColumn,
                                                               boolean timestampColumn,
                                                               String amountExpression,
                                                               LocalDate dateStart,
                                                               LocalDate dateEnd,
                                                               Long deptId,
                                                               Long ownerId,
                                                               Consumer<QueryWrapper<T>> extraFilters) {
        QueryWrapper<T> wrapper = new QueryWrapper<>();
        String monthExpr = "TO_CHAR(" + dateColumn + ", 'YYYY-MM')";
        wrapper.select(monthExpr + " AS stat_month", amountExpression + " AS amount", COUNT_ONE);
        wrapper.eq("del_flag", NOT_DELETED);
        if (timestampColumn) {
            applyTimestampRange(wrapper, dateColumn, dateStart, dateEnd);
        } else {
            applyDateRange(wrapper, dateColumn, dateStart, dateEnd);
        }
        if (deptId != null) {
            wrapper.eq("dept_id", deptId);
        }
        if (ownerId != null) {
            wrapper.eq("owner_id", ownerId);
        }
        if (extraFilters != null) {
            extraFilters.accept(wrapper);
        }
        wrapper.groupBy(monthExpr);
        wrapper.orderByAsc("stat_month");
        wrapper.last(limitOf(MONTH_LIMIT));

        List<CrmMonthMetricStat> rows = new ArrayList<>();
        for (Map<String, Object> row : mapper.selectMaps(wrapper)) {
            CrmMonthMetricStat item = new CrmMonthMetricStat();
            item.setMonth(asString(row.get("stat_month")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    /**
     * 按月聚合的取数参数。
     *
     * <p>：BP-13 的三个聚合端点（客户成交率分析 / 业务综合统计 /
     * 业务增长统计）全是「按月 + 按指标」，指标之间只差「取哪张表的哪一列」，
     * 所以把差异收进这个记录里，取数层只留一个通用入口。
     *
     * @param dateColumn          时间列
     * @param timestampColumn     时间列是时间戳（true）还是日期（false）
     * @param amountColumn        金额列（为 null 表示该指标只计数）
     * @param distinctCountColumn 去重计数列（为 null 表示直接 COUNT(1)）
     * @param ownerColumn         归属人列（跟进表是 creator_id，其余是 owner_id）
     * @param dateStart           起始日期（含）
     * @param dateEnd             截止日期（含）
     * @param deptId              部门过滤
     * @param ownerId             归属人过滤
     */
    private record MonthQuery(String dateColumn, boolean timestampColumn, String amountColumn,
                               String distinctCountColumn, String ownerColumn, LocalDate dateStart,
                               LocalDate dateEnd, Long deptId, Long ownerId) {
    }

    /**
     * 按月聚合的通用取数。
     *
     * <p>各指标只声明自己的时间列、金额列、去重列与额外条件，
     * 「按月分组」这一步在这里统一做。
     */
    private <T> List<CrmMonthMetricStat> monthlyAggregate(BaseMapper<T> mapper,
                                                           MonthQuery query,
                                                           Consumer<QueryWrapper<T>> extraFilters) {
        QueryWrapper<T> wrapper = new QueryWrapper<>();
        String monthExpr = "TO_CHAR(" + query.dateColumn() + ", 'YYYY-MM')";
        // 选列必须一次给全。
        // MyBatis-Plus 的 select() 是「覆盖」语义（sqlSelect.setStringValue(String.join(",", columns))），
        // 不是「追加」—— 连续调三次只有最后一次生效，之前两次的列被整段丢掉。
        // 丢掉 stat_month 之后，下面 ORDER BY stat_month 用的别名就不存在了，
        // PostgreSQL 直接报 column "stat_month" does not exist，
        // 三个聚合端点（成交率 / 业务综合 / 业务增长）全军覆没。
        List<String> selectColumns = new ArrayList<>();
        selectColumns.add(monthExpr + " AS stat_month");
        if (query.amountColumn() != null) {
            selectColumns.add("COALESCE(SUM(" + query.amountColumn() + "), 0) AS amount");
        }
        if (query.distinctCountColumn() != null) {
            selectColumns.add("COUNT(DISTINCT " + query.distinctCountColumn() + ") AS cnt");
        } else {
            selectColumns.add(COUNT_ONE);
        }
        wrapper.select(selectColumns.toArray(new String[0]));
        wrapper.eq("del_flag", NOT_DELETED);
        if (query.timestampColumn()) {
            applyTimestampRange(wrapper, query.dateColumn(), query.dateStart(), query.dateEnd());
        } else {
            applyDateRange(wrapper, query.dateColumn(), query.dateStart(), query.dateEnd());
        }
        if (query.deptId() != null) {
            wrapper.eq("dept_id", query.deptId());
        }
        if (query.ownerId() != null && query.ownerColumn() != null) {
            wrapper.eq(query.ownerColumn(), query.ownerId());
        }
        if (extraFilters != null) {
            extraFilters.accept(wrapper);
        }
        wrapper.groupBy(monthExpr);
        wrapper.orderByAsc("stat_month");
        wrapper.last(limitOf(MONTH_LIMIT));

        List<CrmMonthMetricStat> rows = new ArrayList<>();
        for (Map<String, Object> row : mapper.selectMaps(wrapper)) {
            CrmMonthMetricStat item = new CrmMonthMetricStat();
            item.setMonth(asString(row.get("stat_month")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    /**
     * 客户分析维度 → 分组列。
     * 维度由前端传参，分组列必须从白名单里取 ——
     * 把参数直接拼进 GROUP BY 等于对外开了一个拼接 SQL 的口子。
     * 维度取值由领域层的枚举封闭（{@link CrmCustomerDimensionEnum}），
     * 这里只负责把它翻译成列名，翻译不出来就回落到默认维度。
     */
    private String resolveDimensionColumn(String dimension) {
        CrmCustomerDimensionEnum target = CrmCustomerDimensionEnum.ofCode(dimension);
        if (target == null) {
            return CrmCustomerDimensionEnum.SOURCE.getCode();
        }
        return switch (target) {
            case SOURCE -> "source";
            case STATUS -> "status";
            case TYPE -> "customer_type";
            case LEVEL -> "level";
            case INDUSTRY -> "industry";
            case CITY -> "city";
            case PROVINCE -> "province";
            case DEPT -> "dept_name";
            case OWNER -> "owner_name";
        };
    }

    /** 时间戳列的日期区间过滤 */
    private <T> void applyTimestampRange(QueryWrapper<T> wrapper, String column, LocalDate dateStart, LocalDate dateEnd) {
        if (dateStart != null) {
            wrapper.ge(column, dateStart.atStartOfDay());
        }
        if (dateEnd != null) {
            wrapper.le(column, LocalDateTime.of(dateEnd, LocalTime.MAX));
        }
    }

    /** 日期列的日期区间过滤 */
    private <T> void applyDateRange(QueryWrapper<T> wrapper, String column, LocalDate dateStart, LocalDate dateEnd) {
        if (dateStart != null) {
            wrapper.ge(column, dateStart);
        }
        if (dateEnd != null) {
            wrapper.le(column, dateEnd);
        }
    }

    /**
     * 字符串日期列（yyyy-MM-dd）的日期区间过滤。
     *
     * <p>宿主 attendance 的 check_in_date 是 varchar(10)，不是 date 类型 ——
     * 拿 LocalDate 参数去跟它比，PostgreSQL 会报「operator does not exist: character varying = date」。
     * yyyy-MM-dd 的字典序与时间序一致，所以直接比字符串。
     */
    private <T> void applyTextDateRange(QueryWrapper<T> wrapper, String column, LocalDate dateStart, LocalDate dateEnd) {
        if (dateStart != null) {
            wrapper.ge(column, dateStart.toString());
        }
        if (dateEnd != null) {
            wrapper.le(column, dateEnd.toString());
        }
    }

    /** 行数上限：统一在这里拼，避免各处手写 LIMIT 时漏写 */
    private String limitOf(int limit) {
        return "LIMIT " + limit;
    }

    /**
     * 把一行聚合结果并进「成员 → 业务数量」的表里。
     * 四个数量分四次查询取回，在应用层之前先按人合并，
     * 免得应用层要做四轮拼表。
     *
     * @return 该成员的行；这一行没有归属人时返回 null（没有归属人的记录不进个人排名）
     */
    private CrmOwnerBizCountStat bizCountItem(Map<Long, CrmOwnerBizCountStat> merged, Map<String, Object> row) {
        if (row.get("owner_id") == null) {
            return null;
        }
        Long ownerId = toLong(row.get("owner_id"));
        CrmOwnerBizCountStat item = merged.get(ownerId);
        if (item == null) {
            item = new CrmOwnerBizCountStat();
            item.setOwnerId(ownerId);
            merged.put(ownerId, item);
        }
        if (item.getOwnerName() == null) {
            item.setOwnerName(asString(row.get("owner_name")));
        }
        return item;
    }

    /** 通用：把「按人分组 + 金额合计 + 计数」的聚合结果转成领域行 */
    private <T> List<CrmOwnerAmountStat> amountRows(BaseMapper<T> mapper, QueryWrapper<T> wrapper) {
        List<CrmOwnerAmountStat> rows = new ArrayList<>();
        for (Map<String, Object> row : mapper.selectMaps(wrapper)) {
            CrmOwnerAmountStat item = new CrmOwnerAmountStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setOwnerName(asString(row.get("owner_name")));
            item.setAmount(toDecimal(row.get("amount")));
            item.setCount(toLong(row.get("cnt")));
            rows.add(item);
        }
        return rows;
    }

    /** 取聚合结果的第一行计数 */
    private <T> long countOf(BaseMapper<T> mapper, QueryWrapper<T> wrapper) {        List<Map<String, Object>> rows = mapper.selectMaps(wrapper);
        if (rows.isEmpty()) {
            return 0L;
        }
        return toLong(rows.get(0).get("cnt"));
    }

    /** 取聚合结果的第一行金额合计 */
    private <T> BigDecimal sumOf(BaseMapper<T> mapper, QueryWrapper<T> wrapper, String column) {
        List<Map<String, Object>> rows = mapper.selectMaps(wrapper);
        if (rows.isEmpty()) {
            return BigDecimal.ZERO;
        }
        return toDecimal(rows.get(0).get(column));
    }

    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.parseLong(value.toString());
    }

    private BigDecimal toDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            // 走字符串构造而不是 doubleValue：double 只有 53 位尾数，金额过亿后末位会被抹掉
            return new BigDecimal(number.toString());
        }
        return new BigDecimal(value.toString());
    }

    private String asString(Object value) {
        return value == null ? null : value.toString();
    }
}
