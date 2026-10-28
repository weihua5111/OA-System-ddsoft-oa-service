package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.enums.ApprovalStatusEnum;
import org.flowengine.crm.domain.enums.CrmCustomerDimensionEnum;
import org.flowengine.crm.domain.enums.FinanceApprovalStatusEnum;
import org.flowengine.crm.domain.enums.OrderStatusEnum;
import org.flowengine.crm.domain.enums.TargetMetricEnum;
import org.flowengine.crm.domain.enums.TargetPeriodEnum;
import org.flowengine.crm.domain.enums.TaskStatusEnum;
import org.flowengine.crm.domain.repository.CrmStatRepository;
import org.flowengine.crm.domain.stat.CrmCustomerGroupStat;
import org.flowengine.crm.domain.stat.CrmDashboardStat;
import org.flowengine.crm.domain.stat.CrmMonthStat;
import org.flowengine.crm.domain.stat.CrmOwnerAmountStat;
import org.flowengine.crm.domain.stat.CrmOwnerDeptStat;
import org.flowengine.crm.domain.stat.CrmOwnerTargetStat;
import org.flowengine.crm.domain.stat.CrmStageStat;
import org.flowengine.crm.domain.stat.CrmSummaryStat;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatEmailTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatSmsTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmLeadPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmOpportunityPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatCallRecordPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatEmailTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmStatSmsTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTargetPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkOrderPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20261026-chenweihua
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

    /** 群发任务「已发送」状态 */
    private static final String MASS_SEND_SENT = "sent";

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
        QueryWrapper<FeCrmTaskPO> taskWrapper = new QueryWrapper<>();
        taskWrapper.select(COUNT_ONE);
        taskWrapper.eq("del_flag", NOT_DELETED);
        taskWrapper.in("status", PENDING_TASK_STATUSES);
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
        wrapper.select("owner_id", "MAX(dept_name) AS dept_name");
        wrapper.eq("del_flag", NOT_DELETED);
        wrapper.isNotNull("dept_name");
        wrapper.groupBy("owner_id");
        wrapper.last(limitOf(OWNER_LIMIT));

        List<CrmOwnerDeptStat> rows = new ArrayList<>();
        for (Map<String, Object> row : customerMapper.selectMaps(wrapper)) {
            CrmOwnerDeptStat item = new CrmOwnerDeptStat();
            item.setOwnerId(toLong(row.get("owner_id")));
            item.setDeptName(asString(row.get("dept_name")));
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
        taskWrapper.eq("del_flag", NOT_DELETED);
        taskWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setTaskCount(countOf(taskMapper, taskWrapper));

        QueryWrapper<FeCrmWorkReportPO> reportWrapper = new QueryWrapper<>();
        reportWrapper.select(COUNT_ONE);
        reportWrapper.eq("del_flag", NOT_DELETED);
        reportWrapper.last(limitOf(SINGLE_ROW_LIMIT));
        stat.setWorkReportCount(countOf(workReportMapper, reportWrapper));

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

    /**
     * 客户分析维度 → 分组列。
     * 20261026-chenweihua：维度由前端传参，分组列必须从白名单里取 ——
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

    /** 行数上限：统一在这里拼，避免各处手写 LIMIT 时漏写 */
    private String limitOf(int limit) {
        return "LIMIT " + limit;
    }

    /** 取聚合结果的第一行计数 */
    private <T> long countOf(BaseMapper<T> mapper, QueryWrapper<T> wrapper) {
        List<Map<String, Object>> rows = mapper.selectMaps(wrapper);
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
