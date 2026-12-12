package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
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
import org.flowengine.crm.infrastructure.mapper.FeCrmRefundMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatEmailTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmStatSmsTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductPO;
import org.flowengine.crm.infrastructure.sys.mapper.SysDeptProfileMapper;
import org.flowengine.crm.infrastructure.sys.mapper.SysUserProfileMapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link CrmStatRepositoryImpl} 统计聚合口径锁定。
 *
 * <p>钉死：看板「我的」语义（null 登录人兜底 -1）、成交额/回款额只算已审批、
 * 每个聚合查询都带 LIMIT（标量 1 / 漏斗 20 / 月 24 / 按人 200 / 排名 100 /
 * 人月 2000 / 订单事实 5000 / 产品 2000 / 员工 5000）、
 * 时间戳列与日期列与文本日期列三种区间口径、客户维度白名单回落、
 * 入职日期 entry_date→create_time 兜底并带来源标记、逾期期次按订单归属人合并。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CrmStatRepositoryImpl 统计聚合契约")
@Tag("dev")
@Tag("local")
class CrmStatRepositoryImplTest {

    @Mock private FeCrmCustomerMapper customerMapper;
    @Mock private FeCrmLeadMapper leadMapper;
    @Mock private FeCrmOpportunityMapper opportunityMapper;
    @Mock private FeCrmOrderMapper orderMapper;
    @Mock private FeCrmPaymentMapper paymentMapper;
    @Mock private FeCrmTaskMapper taskMapper;
    @Mock private FeCrmApprovalMapper approvalMapper;
    @Mock private FeCrmWorkReportMapper workReportMapper;
    @Mock private FeCrmWorkOrderMapper workOrderMapper;
    @Mock private FeCrmTargetMapper targetMapper;
    @Mock private FeCrmStatSmsTaskMapper statSmsTaskMapper;
    @Mock private FeCrmStatEmailTaskMapper statEmailTaskMapper;
    @Mock private FeCrmStatCallRecordMapper statCallRecordMapper;
    @Mock private FeCrmCallRecordMapper callRecordMapper;
    @Mock private FeCrmExpenseMapper expenseMapper;
    @Mock private FeCrmInvoiceMapper invoiceMapper;
    @Mock private FeCrmFollowupMapper followupMapper;
    @Mock private FeCrmPaymentPlanMapper paymentPlanMapper;
    @Mock private FeCrmRefundMapper refundMapper;
    @Mock private FeCrmProductMapper productMapper;
    @Mock private SysUserProfileMapper userProfileMapper;
    @Mock private SysDeptProfileMapper deptProfileMapper;
    @Mock private AttendanceCheckinProfileMapper attendanceCheckinMapper;

    @InjectMocks
    private CrmStatRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(SysUserProfilePO.class, SysDeptProfilePO.class,
                FeCrmOrderPO.class, FeCrmProductPO.class);
    }

    private static Map<String, Object> cnt(long value) {
        return Map.of("cnt", value);
    }

    @Test
    @DisplayName("看板：八项计数各带 LIMIT 1，成交额/回款额只算 approved，待办/待审批按当前登录人")
    @SuppressWarnings("unchecked")
    void 看板口径() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(10)));
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(20)));
        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(30)));
        when(orderMapper.selectMaps(any(QueryWrapper.class)))
                .thenReturn(List.of(cnt(40)), List.of(Map.of("deal_amount", new BigDecimal("1000"))));
        when(paymentMapper.selectMaps(any(QueryWrapper.class)))
                .thenReturn(List.of(Map.of("received_amount", new BigDecimal("500"))));
        when(taskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(5)));
        when(approvalMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(6)));

        CrmDashboardStat stat = repository.selectDashboardStat(1001L);

        assertThat(stat.getCustomerCount()).isEqualTo(10L);
        assertThat(stat.getLeadCount()).isEqualTo(20L);
        assertThat(stat.getOpportunityCount()).isEqualTo(30L);
        assertThat(stat.getOrderCount()).isEqualTo(40L);
        assertThat(stat.getDealAmount()).isEqualByComparingTo("1000");
        assertThat(stat.getReceivedAmount()).isEqualByComparingTo("500");
        assertThat(stat.getPendingTaskCount()).isEqualTo(5L);
        assertThat(stat.getPendingApprovalCount()).isEqualTo(6L);

        ArgumentCaptor<QueryWrapper<FeCrmOrderPO>> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper, times(2)).selectMaps(orderCaptor.capture());
        QueryWrapper<FeCrmOrderPO> dealWrapper = orderCaptor.getAllValues().get(1);
        assertThat(dealWrapper.getSqlSelect()).contains("COALESCE(SUM(amount), 0) AS deal_amount");
        assertThat(dealWrapper.getSqlSegment()).contains("del_flag =").contains("order_status =");
        assertThat(dealWrapper.getParamNameValuePairs().values()).contains("0", "approved");
        assertThat(dealWrapper.getSqlSegment()).contains("LIMIT 1");

        ArgumentCaptor<QueryWrapper> taskCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(taskMapper).selectMaps(taskCaptor.capture());
        String taskSql = taskCaptor.getValue().getSqlSegment();
        assertThat(taskSql).contains("source =").contains("crm_del_flag =").contains("del_flag =")
                .contains("crm_status IN").contains("owner_id =").contains("LIMIT 1");
        assertThat(taskCaptor.getValue().getParamNameValuePairs().values())
                .contains("CRM", "0", 0, 1001L, "not_started", "doing", "timeout", "unfinished");

        ArgumentCaptor<QueryWrapper> approvalCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(approvalMapper).selectMaps(approvalCaptor.capture());
        assertThat(approvalCaptor.getValue().getSqlSegment())
                .contains("status =").contains("current_approver_id =");
        assertThat(approvalCaptor.getValue().getParamNameValuePairs().values()).contains("approving", 1001L);
    }

    @Test
    @DisplayName("看板：登录人为 null 时待办/待审批按 -1 兜底（恒不匹配），不抛错")
    @SuppressWarnings("unchecked")
    void 看板空登录人兜底() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(paymentMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(taskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        when(approvalMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());

        CrmDashboardStat stat = repository.selectDashboardStat(null);

        assertThat(stat.getCustomerCount()).isZero();
        assertThat(stat.getDealAmount()).isEqualByComparingTo("0");
        ArgumentCaptor<QueryWrapper> taskCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(taskMapper).selectMaps(taskCaptor.capture());
        // MP 的参数绑定是惰性的：先渲染 SQL 片段再断言参数
        assertThat(taskCaptor.getValue().getSqlSegment()).contains("owner_id =");
        assertThat(taskCaptor.getValue().getParamNameValuePairs().values()).contains(-1L);
    }

    @Test
    @DisplayName("漏斗：按 stage 分组 + 概率金额加权 + LIMIT 20，时间区间落 create_time（end 补 LocalTime.MAX）")
    @SuppressWarnings("unchecked")
    void 漏斗分组口径() {
        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stage", "initial", "cnt", 3L,
                        "stage_amount", new BigDecimal("100"), "probability_amount", new BigDecimal("10"))));

        List<CrmStageStat> rows = repository.selectStageStats(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12));

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStage()).isEqualTo("initial");
        assertThat(rows.get(0).getCount()).isEqualTo(3L);
        assertThat(rows.get(0).getAmount()).isEqualByComparingTo("100");
        assertThat(rows.get(0).getProbabilityAmount()).isEqualByComparingTo("10");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(opportunityMapper).selectMaps(captor.capture());
        QueryWrapper wrapper = captor.getValue();
        assertThat(wrapper.getSqlSelect()).contains("stage").contains("COUNT(1) AS cnt")
                .contains("COALESCE(SUM(amount), 0) AS stage_amount")
                .contains("COALESCE(SUM(amount * probability / 100), 0) AS probability_amount");
        assertThat(wrapper.getSqlSegment()).contains("del_flag =")
                .contains("create_time >=").contains("create_time <=")
                .contains("GROUP BY stage").contains("LIMIT 20");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(
                LocalDate.of(2026, 12, 1).atStartOfDay(),
                LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));
    }

    @Test
    @DisplayName("销售预测：按预计成交月 TO_CHAR 分组 + LIMIT 24；年份转日期区间（不走 EXTRACT）；null 年不追加")
    @SuppressWarnings("unchecked")
    void 预测按月分组() {
        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "cnt", 2L,
                        "forecast_amount", new BigDecimal("200"), "probability_amount", new BigDecimal("50"))));

        List<CrmMonthStat> rows = repository.selectMonthStats(2026);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getMonth()).isEqualTo("2026-12");
        assertThat(rows.get(0).getForecastAmount()).isEqualByComparingTo("200");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(opportunityMapper).selectMaps(captor.capture());
        QueryWrapper wrapper = captor.getValue();
        assertThat(wrapper.getSqlSelect()).contains("TO_CHAR(expected_close_date, 'YYYY-MM') AS stat_month");
        assertThat(wrapper.getSqlSegment()).contains("expected_close_date IS NOT NULL")
                .contains("expected_close_date >=").contains("expected_close_date <=")
                .contains("GROUP BY TO_CHAR(expected_close_date, 'YYYY-MM')")
                .contains("stat_month ASC").contains("LIMIT 24");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));

        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        repository.selectMonthStats(null);
        ArgumentCaptor<QueryWrapper> nullCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(opportunityMapper, times(2)).selectMaps(nullCaptor.capture());
        assertThat(nullCaptor.getAllValues().get(1).getSqlSegment())
                .doesNotContain("expected_close_date >=").doesNotContain("expected_close_date <=");
    }

    @Test
    @DisplayName("目标汇总：只取 amount 指标；给季度取季目标，只给年取月目标；按人分组 LIMIT 200 金额倒序")
    @SuppressWarnings("unchecked")
    void 目标月季口径() {
        when(targetMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "target_amount", new BigDecimal("800"))));

        List<CrmOwnerTargetStat> rows = repository.selectOwnerTargetStats(2026, 4);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getOwnerId()).isEqualTo(1001L);
        assertThat(rows.get(0).getOwnerName()).isEqualTo("张三");
        assertThat(rows.get(0).getTargetAmount()).isEqualByComparingTo("800");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(targetMapper).selectMaps(captor.capture());
        QueryWrapper quarterWrapper = captor.getValue();
        assertThat(quarterWrapper.getSqlSegment()).contains("metric =").contains("period =")
                .contains("quarter =").contains("year =")
                .contains("GROUP BY owner_id").contains("target_amount DESC").contains("LIMIT 200");
        assertThat(quarterWrapper.getParamNameValuePairs().values()).contains("amount", "quarter", 4, 2026);

        when(targetMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        repository.selectOwnerTargetStats(2026, null);
        ArgumentCaptor<QueryWrapper> yearCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(targetMapper, times(2)).selectMaps(yearCaptor.capture());
        QueryWrapper yearWrapper = yearCaptor.getAllValues().get(1);
        assertThat(yearWrapper.getSqlSegment()).contains("period =");
        assertThat(yearWrapper.getParamNameValuePairs().values())
                .contains("month", 2026).doesNotContain("quarter");
    }

    @Test
    @DisplayName("成员目标：额外限定 scope=member（部门/公司目标不算个人目标）")
    @SuppressWarnings("unchecked")
    void 成员目标scope() {
        when(targetMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        repository.selectMemberTargetStats(2026, null);
        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(targetMapper).selectMaps(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("scope =").contains("metric =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("member", "amount", "month");
    }

    @Test
    @DisplayName("按人订单/客户排名：订单只算 approved 按金额倒序 LIMIT 200；客户按新增数倒序 LIMIT 100")
    @SuppressWarnings("unchecked")
    void 按人排名口径() {
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "amount", new BigDecimal("900"), "cnt", 3L)));
        List<CrmOwnerAmountStat> orderRows = repository.selectOwnerOrderStats(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12));
        assertThat(orderRows).hasSize(1);
        assertThat(orderRows.get(0).getAmount()).isEqualByComparingTo("900");
        assertThat(orderRows.get(0).getCount()).isEqualTo(3L);
        ArgumentCaptor<QueryWrapper> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getSqlSegment()).contains("order_status =")
                .contains("order_date >=").contains("order_date <=")
                .contains("amount DESC").contains("LIMIT 200");
        assertThat(orderCaptor.getValue().getParamNameValuePairs().values())
                .contains("approved", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12));

        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1002L, "owner_name", "李四", "amount", new BigDecimal("10"), "cnt", 7L)));
        List<CrmOwnerAmountStat> customerRows = repository.selectOwnerCustomerStats(null, null);
        assertThat(customerRows.get(0).getCount()).isEqualTo(7L);
        ArgumentCaptor<QueryWrapper> customerCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper).selectMaps(customerCaptor.capture());
        assertThat(customerCaptor.getValue().getSqlSelect()).contains("COALESCE(SUM(total_amount), 0) AS amount");
        assertThat(customerCaptor.getValue().getSqlSegment()).contains("cnt DESC").contains("LIMIT 100");
    }

    @Test
    @DisplayName("归属人部门：只从客户表取 MAX(dept_id)/MAX(dept_name)，dept_name 非空 + LIMIT 200")
    @SuppressWarnings("unchecked")
    void 归属人部门口径() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "dept_id", 10L, "dept_name", "销售部")));
        List<CrmOwnerDeptStat> rows = repository.selectOwnerDepts();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getDeptId()).isEqualTo(10L);
        assertThat(rows.get(0).getDeptName()).isEqualTo("销售部");
        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper).selectMaps(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).contains("MAX(dept_id) AS dept_id").contains("MAX(dept_name) AS dept_name");
        assertThat(captor.getValue().getSqlSegment()).contains("dept_name IS NOT NULL")
                .contains("GROUP BY owner_id").contains("LIMIT 200");
    }

    @Test
    @DisplayName("人月订单/回款：TO_CHAR 月分组 + 只算 approved + LIMIT 2000 + 月份倒序")
    @SuppressWarnings("unchecked")
    void 人月聚合口径() {
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "stat_period", "2026-12",
                        "amount", new BigDecimal("300"), "cnt", 2L)));
        List<CrmOwnerMonthlyStat> orderRows = repository.selectOwnerMonthlyOrderStats(null, null);
        assertThat(orderRows).hasSize(1);
        assertThat(orderRows.get(0).getPeriod()).isEqualTo("2026-12");
        ArgumentCaptor<QueryWrapper> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getSqlSelect()).contains("TO_CHAR(order_date, 'YYYY-MM') AS stat_period");
        assertThat(orderCaptor.getValue().getSqlSegment()).contains("order_status =")
                .contains("GROUP BY owner_id,TO_CHAR(order_date, 'YYYY-MM')")
                .contains("stat_period DESC").contains("LIMIT 2000");

        when(paymentMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "stat_period", "2026-12",
                        "amount", new BigDecimal("200"), "cnt", 1L)));
        List<CrmOwnerMonthlyStat> paymentRows = repository.selectOwnerMonthlyPaymentStats(null, null);
        assertThat(paymentRows.get(0).getAmount()).isEqualByComparingTo("200");
        ArgumentCaptor<QueryWrapper> paymentCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(paymentMapper).selectMaps(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue().getSqlSegment()).contains("status =")
                .contains("TO_CHAR(payment_date, 'YYYY-MM')").contains("LIMIT 2000");
        assertThat(paymentCaptor.getValue().getParamNameValuePairs().values()).contains("approved");
    }

    @Test
    @DisplayName("员工档案：部门名内存映射防 N+1；入职日期 entry_date 优先，缺失退 create_time 并带来源标记，双空返回 null")
    @SuppressWarnings("unchecked")
    void 员工档案入职兜底() {
        SysDeptProfilePO dept = new SysDeptProfilePO();
        dept.setDeptId(10L);
        dept.setDeptName("销售部");
        when(deptProfileMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(dept));

        SysUserProfilePO withEntry = new SysUserProfilePO();
        withEntry.setUserId(1001L);
        withEntry.setNickName("张三");
        withEntry.setDeptId(10L);
        withEntry.setEntryDate(LocalDate.of(2024, 5, 1));
        SysUserProfilePO withCreate = new SysUserProfilePO();
        withCreate.setUserId(1002L);
        withCreate.setNickName("李四");
        withCreate.setDeptId(99L);
        withCreate.setCreateTime(LocalDateTime.of(2025, 6, 15, 10, 0));
        SysUserProfilePO withNeither = new SysUserProfilePO();
        withNeither.setUserId(1003L);
        withNeither.setNickName("王五");
        when(userProfileMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(withEntry, withCreate, withNeither));

        List<CrmEmployeeProfileStat> rows = repository.selectEmployeeProfiles();

        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).getDeptName()).isEqualTo("销售部");
        assertThat(rows.get(0).getEntryDate()).isEqualTo(LocalDate.of(2024, 5, 1));
        assertThat(rows.get(0).getEntryDateSource()).isEqualTo("entry_date");
        // 部门 id 映射不到时部门名为 null（不编造）
        assertThat(rows.get(1).getDeptName()).isNull();
        assertThat(rows.get(1).getEntryDate()).isEqualTo(LocalDate.of(2025, 6, 15));
        assertThat(rows.get(1).getEntryDateSource()).isEqualTo("create_time");
        assertThat(rows.get(2).getEntryDate()).isNull();
        assertThat(rows.get(2).getEntryDateSource()).isNull();

        ArgumentCaptor<LambdaQueryWrapper<SysUserProfilePO>> userCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(userProfileMapper).selectList(userCaptor.capture());
        assertThat(userCaptor.getValue().getSqlSegment()).contains("del_flag =").contains("LIMIT 5000");
        ArgumentCaptor<LambdaQueryWrapper<SysDeptProfilePO>> deptCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(deptProfileMapper).selectList(deptCaptor.capture());
        assertThat(deptCaptor.getValue().getSqlSelect()).contains("dept_id").contains("dept_name");
        assertThat(deptCaptor.getValue().getSqlSegment()).contains("del_flag =").doesNotContain("LIMIT");
    }

    @Test
    @DisplayName("业务数量：四表按人合并，无归属人的行不进排名；姓名取先到的非空值")
    @SuppressWarnings("unchecked")
    void 业务数量合并() {
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "cnt", 1L),
                Map.of("owner_name", "无主", "cnt", 9L)));
        when(opportunityMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "cnt", 2L)));
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1002L, "owner_name", "李四", "cnt", 3L)));
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "cnt", 4L)));

        List<CrmOwnerBizCountStat> rows = repository.selectOwnerBizCounts(null, null);

        assertThat(rows).hasSize(2);
        CrmOwnerBizCountStat zhang = rows.get(0);
        assertThat(zhang.getOwnerId()).isEqualTo(1001L);
        assertThat(zhang.getLeadCount()).isEqualTo(1L);
        assertThat(zhang.getOpportunityCount()).isEqualTo(2L);
        assertThat(zhang.getOrderCount()).isEqualTo(4L);
        assertThat(rows.get(1).getOwnerId()).isEqualTo(1002L);
        assertThat(rows.get(1).getCustomerCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("按人回款/开票/费用/退款：状态口径各不同（approved/issued/无状态/approved），日期轴各落各列")
    @SuppressWarnings("unchecked")
    void 按人金额四表口径() {
        Map<String, Object> row = Map.of("owner_id", 1001L, "owner_name", "张三",
                "amount", new BigDecimal("100"), "cnt", 1L);
        when(paymentMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(row));
        when(invoiceMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(row));
        when(expenseMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(row));
        when(refundMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(row));

        assertThat(repository.selectOwnerPaymentStats(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12))).hasSize(1);
        assertThat(repository.selectOwnerInvoiceStats(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12))).hasSize(1);
        assertThat(repository.selectOwnerExpenseStats(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12))).hasSize(1);
        assertThat(repository.selectOwnerRefundStats(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12))).hasSize(1);

        ArgumentCaptor<QueryWrapper> paymentCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(paymentMapper).selectMaps(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue().getSqlSegment()).contains("status =").contains("payment_date")
                .contains("LIMIT 200");
        assertThat(paymentCaptor.getValue().getParamNameValuePairs().values()).contains("approved");

        ArgumentCaptor<QueryWrapper> invoiceCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(invoiceMapper).selectMaps(invoiceCaptor.capture());
        // MP 的参数绑定是惰性的：先渲染 SQL 片段再断言参数
        assertThat(invoiceCaptor.getValue().getSqlSegment()).contains("invoice_date");
        assertThat(invoiceCaptor.getValue().getParamNameValuePairs().values()).contains("issued");

        ArgumentCaptor<QueryWrapper> expenseCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(expenseMapper).selectMaps(expenseCaptor.capture());
        // 费用不论报销与否都算：无状态条件
        assertThat(expenseCaptor.getValue().getSqlSegment()).doesNotContain("status =");
        assertThat(expenseCaptor.getValue().getSqlSegment()).contains("expense_date");

        ArgumentCaptor<QueryWrapper> refundCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(refundMapper).selectMaps(refundCaptor.capture());
        assertThat(refundCaptor.getValue().getSqlSegment()).contains("refund_date");
        assertThat(refundCaptor.getValue().getParamNameValuePairs().values()).contains("approved");
    }

    @Test
    @DisplayName("逾期期次：无逾期计划直接返回空集不查订单；有计划按订单归属人合并计数，无归属人订单跳过")
    @SuppressWarnings("unchecked")
    void 逾期合并口径() {
        when(paymentPlanMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectOwnerOverdueCounts(null, null)).isEmpty();
        verifyNoInteractions(orderMapper);

        when(paymentPlanMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("order_id", 5L, "cnt", 2L),
                Map.of("order_id", 6L, "cnt", 1L),
                Map.of("cnt", 9L)));
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("id", 5L, "owner_id", 1001L, "owner_name", "张三"),
                Map.of("id", 6L, "owner_id", 1001L, "owner_name", "张三"),
                Map.of("id", 7L, "owner_name", "无主")));

        List<CrmOwnerAmountStat> rows = repository.selectOwnerOverdueCounts(null, null);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getOwnerId()).isEqualTo(1001L);
        assertThat(rows.get(0).getCount()).isEqualTo(3L);
        assertThat(rows.get(0).getAmount()).isEqualByComparingTo("0");

        ArgumentCaptor<QueryWrapper> planCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(paymentPlanMapper, times(2)).selectMaps(planCaptor.capture());
        QueryWrapper planWrapper = planCaptor.getAllValues().get(1);
        assertThat(planWrapper.getSqlSegment()).contains("order_id IS NOT NULL")
                .contains("plan_date <").contains("status <>").contains("GROUP BY order_id").contains("LIMIT 200");
        assertThat(planWrapper.getParamNameValuePairs().values()).contains(LocalDate.now(), "received");

        ArgumentCaptor<QueryWrapper> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getSqlSelect()).contains("id", "owner_id", "owner_name");
        assertThat(orderCaptor.getValue().getSqlSegment()).contains("id IN");
        assertThat(orderCaptor.getValue().getParamNameValuePairs().values()).contains(5L, 6L);
    }

    @Test
    @DisplayName("产品数量/线索漏斗/跟进/通话/打卡：分组列与 CASE 口径、打卡文本日期按字符串比较")
    @SuppressWarnings("unchecked")
    void 五个专项聚合() {
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "product_qty", 12L)));
        List<CrmOwnerAmountStat> productRows = repository.selectOwnerProductCounts(null, null);
        assertThat(productRows.get(0).getCount()).isEqualTo(12L);
        assertThat(productRows.get(0).getAmount()).isEqualByComparingTo("0");
        ArgumentCaptor<QueryWrapper> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getSqlSelect()).contains("jsonb_array_elements(products)");
        assertThat(orderCaptor.getValue().getSqlSegment()).contains("order_status =").contains("product_qty DESC");

        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "owner_name", "张三", "cnt", 5L, "converted_cnt", 2L)));
        List<CrmOwnerLeadFunnelStat> funnel = repository.selectOwnerLeadFunnelStats(null, null);
        assertThat(funnel.get(0).getNewLeadCount()).isEqualTo(5L);
        assertThat(funnel.get(0).getConvertedCount()).isEqualTo(2L);
        ArgumentCaptor<QueryWrapper> leadCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(leadMapper).selectMaps(leadCaptor.capture());
        assertThat(leadCaptor.getValue().getSqlSelect()).contains("status = 'converted'");

        when(followupMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("creator_id", 1001L, "cnt", 8L, "visit_cnt", 3L)));
        List<CrmOwnerFollowupStat> followups = repository.selectOwnerFollowupStats(null, null);
        assertThat(followups.get(0).getOwnerId()).isEqualTo(1001L);
        assertThat(followups.get(0).getOwnerName()).isNull();
        assertThat(followups.get(0).getVisitCount()).isEqualTo(3L);
        ArgumentCaptor<QueryWrapper> followupCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(followupMapper).selectMaps(followupCaptor.capture());
        assertThat(followupCaptor.getValue().getSqlSegment()).contains("GROUP BY creator_id");
        assertThat(followupCaptor.getValue().getSqlSelect()).contains("follow_type = 'visit'");

        when(callRecordMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("caller_id", 1001L, "owner_name", "张三", "out_cnt", 4L, "valid_out_cnt", 3L,
                        "in_cnt", 2L, "in_duration", 100L, "valid_duration", 200L)));
        List<CrmOwnerCallStat> calls = repository.selectOwnerCallStats(null, null);
        assertThat(calls.get(0).getOutCount()).isEqualTo(4L);
        assertThat(calls.get(0).getValidOutCount()).isEqualTo(3L);
        assertThat(calls.get(0).getInDuration()).isEqualTo(100L);
        ArgumentCaptor<QueryWrapper> callCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(callRecordMapper).selectMaps(callCaptor.capture());
        assertThat(callCaptor.getValue().getSqlSelect()).contains("direction = 'out'").contains("status = 'connected'");
        assertThat(callCaptor.getValue().getSqlSegment()).contains("GROUP BY caller_id");

        when(attendanceCheckinMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("owner_id", 1001L, "cnt", 20L)));
        List<CrmOwnerAmountStat> checkins = repository.selectOwnerCheckinCounts(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12));
        assertThat(checkins.get(0).getCount()).isEqualTo(20L);
        assertThat(checkins.get(0).getOwnerName()).isNull();
        ArgumentCaptor<QueryWrapper<AttendanceCheckinProfilePO>> checkinCaptor =
                ArgumentCaptor.forClass(QueryWrapper.class);
        verify(attendanceCheckinMapper).selectMaps(checkinCaptor.capture());
        assertThat(checkinCaptor.getValue().getSqlSelect()).contains("user_id AS owner_id");
        assertThat(checkinCaptor.getValue().getSqlSegment()).contains("check_in_date >=").contains("check_in_date <=");
        // check_in_date 是 varchar(10)：参数必须是字符串而不是 LocalDate
        assertThat(checkinCaptor.getValue().getParamNameValuePairs().values()).contains("2026-12-01", "2026-12-12");
    }

    @Test
    @DisplayName("客户维度分组：白名单翻译（dept→dept_name / owner→owner_name），未知维度回落 source，LIMIT 200")
    @SuppressWarnings("unchecked")
    void 维度白名单() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("group_value", "web", "cnt", 3L, "followup_cnt", 5L, "deal_amount", new BigDecimal("60"))));

        List<CrmCustomerGroupStat> rows = repository.selectCustomerGroupStats("industry", null, null);
        assertThat(rows.get(0).getGroupValue()).isEqualTo("web");
        assertThat(rows.get(0).getNewCount()).isEqualTo(3L);
        assertThat(rows.get(0).getDealAmount()).isEqualByComparingTo("60");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper).selectMaps(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).contains("industry AS group_value");
        assertThat(captor.getValue().getSqlSegment()).contains("GROUP BY industry").contains("cnt DESC").contains("LIMIT 200");

        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        repository.selectCustomerGroupStats("dept", null, null);
        repository.selectCustomerGroupStats("owner", null, null);
        repository.selectCustomerGroupStats("notAWhitelistDimension", null, null);
        ArgumentCaptor<QueryWrapper> multiCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper, times(4)).selectMaps(multiCaptor.capture());
        assertThat(multiCaptor.getAllValues().get(1).getSqlSelect()).contains("dept_name AS group_value");
        assertThat(multiCaptor.getAllValues().get(2).getSqlSelect()).contains("owner_name AS group_value");
        assertThat(multiCaptor.getAllValues().get(3).getSqlSelect()).contains("source AS group_value");
    }

    @Test
    @DisplayName("客户计数与综合统计：空结果计 0；群发取 sent_count 合计且只算 sent 状态；任务只数 CRM 来源")
    @SuppressWarnings("unchecked")
    void 计数与综合统计() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.countCustomers(null, null)).isZero();

        when(approvalMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(1)));
        when(taskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(2)));
        when(workReportMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(3)));
        when(attendanceCheckinMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(4)));
        when(workOrderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(5)));
        when(statCallRecordMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(cnt(6)));
        when(statSmsTaskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(Map.of("sent_cnt", 70L)));
        when(statEmailTaskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(Map.of("sent_cnt", 80L)));

        CrmSummaryStat stat = repository.selectSummaryStat();

        assertThat(stat.getApprovalCount()).isEqualTo(1L);
        assertThat(stat.getTaskCount()).isEqualTo(2L);
        assertThat(stat.getWorkReportCount()).isEqualTo(3L);
        assertThat(stat.getAttendanceCount()).isEqualTo(4L);
        assertThat(stat.getWorkOrderCount()).isEqualTo(5L);
        assertThat(stat.getCallCount()).isEqualTo(6L);
        assertThat(stat.getSmsSentCount()).isEqualTo(70L);
        assertThat(stat.getEmailSentCount()).isEqualTo(80L);

        ArgumentCaptor<QueryWrapper> smsCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(statSmsTaskMapper).selectMaps(smsCaptor.capture());
        assertThat(smsCaptor.getValue().getSqlSelect()).contains("COALESCE(SUM(sent_count), 0) AS sent_cnt");
        assertThat(smsCaptor.getValue().getSqlSegment()).contains("status =");
        assertThat(smsCaptor.getValue().getParamNameValuePairs().values()).contains("sent");

        ArgumentCaptor<QueryWrapper> taskCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(taskMapper).selectMaps(taskCaptor.capture());
        assertThat(taskCaptor.getValue().getSqlSegment()).contains("source =").contains("crm_del_flag =").contains("del_flag =");
    }

    @Test
    @DisplayName("按月客户/流失：TO_CHAR 分组 + LIMIT 24 + 时间戳区间；流失必须 lost_time 非空")
    @SuppressWarnings("unchecked")
    void 按月客户与流失() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "cnt", 3L)));

        List<CrmMonthMetricStat> rows = repository.selectMonthCustomerCounts(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), 10L, 1001L);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getMonth()).isEqualTo("2026-12");
        assertThat(rows.get(0).getCount()).isEqualTo(3L);
        assertThat(rows.get(0).getAmount()).isEqualByComparingTo("0");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper).selectMaps(captor.capture());
        QueryWrapper wrapper = captor.getValue();
        assertThat(wrapper.getSqlSelect()).contains("TO_CHAR(create_time, 'YYYY-MM') AS stat_month")
                .contains("COUNT(1) AS cnt").doesNotContain("AS amount");
        assertThat(wrapper.getSqlSegment()).contains("create_time >=").contains("create_time <=")
                .contains("dept_id =").contains("owner_id =")
                .contains("GROUP BY TO_CHAR(create_time, 'YYYY-MM')").contains("stat_month ASC").contains("LIMIT 24");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(10L, 1001L,
                LocalDate.of(2026, 12, 1).atStartOfDay(),
                LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));

        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of());
        repository.selectMonthLostCustomerCounts(null, null, null, null);
        ArgumentCaptor<QueryWrapper> lostCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper, times(2)).selectMaps(lostCaptor.capture());
        assertThat(lostCaptor.getAllValues().get(1).getSqlSelect()).contains("TO_CHAR(lost_time, 'YYYY-MM')");
        assertThat(lostCaptor.getAllValues().get(1).getSqlSegment()).contains("lost_time IS NOT NULL");
    }

    @Test
    @DisplayName("按月跟进客户：COUNT(DISTINCT biz_id) + biz_type=customer + 归属人落 creator_id")
    @SuppressWarnings("unchecked")
    void 按月跟进客户去重() {
        when(followupMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "cnt", 4L)));

        repository.selectMonthFollowupCustomerCounts(null, null, null, 1001L);

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(followupMapper).selectMaps(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).contains("COUNT(DISTINCT biz_id) AS cnt");
        assertThat(captor.getValue().getSqlSegment()).contains("biz_type =").contains("creator_id =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("customer", 1001L);
    }

    @Test
    @DisplayName("按月回款/退款/成交：金额 SUM + 状态 approved；日期列走 LocalDate 直传（不是时间戳）")
    @SuppressWarnings("unchecked")
    void 按月金额口径() {
        when(paymentMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "amount", new BigDecimal("100"), "cnt", 1L)));
        List<CrmMonthMetricStat> rows = repository.selectMonthReceivedStats(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), null, null);
        assertThat(rows.get(0).getAmount()).isEqualByComparingTo("100");
        ArgumentCaptor<QueryWrapper> paymentCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(paymentMapper).selectMaps(paymentCaptor.capture());
        assertThat(paymentCaptor.getValue().getSqlSelect()).contains("COALESCE(SUM(amount), 0) AS amount");
        assertThat(paymentCaptor.getValue().getSqlSegment()).contains("status =").contains("payment_date >=");
        assertThat(paymentCaptor.getValue().getParamNameValuePairs().values())
                .contains("approved", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12));

        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "cnt", 2L)));
        repository.selectMonthDealOrderCounts(null, null, null, null);
        ArgumentCaptor<QueryWrapper> orderCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper).selectMaps(orderCaptor.capture());
        assertThat(orderCaptor.getValue().getSqlSegment()).contains("order_status =");
        assertThat(orderCaptor.getValue().getParamNameValuePairs().values()).contains("approved");
    }

    @Test
    @DisplayName("按月成交金额/产品数/成本：完整聚合表达式 + approved；成本关联产品主数据 del_flag='0'")
    @SuppressWarnings("unchecked")
    void 按月金额表达式() {
        when(orderMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("stat_month", "2026-12", "amount", new BigDecimal("100"), "cnt", 1L)));

        repository.selectMonthDealAmountStats(null, null, null, null);
        repository.selectMonthProductCountStats(null, null, null, null);
        repository.selectMonthCostStats(null, null, null, null);

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(orderMapper, times(3)).selectMaps(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSelect()).contains("COALESCE(SUM(amount), 0) AS amount");
        assertThat(captor.getAllValues().get(1).getSqlSelect()).contains("jsonb_array_elements(products)").contains("quantity");
        assertThat(captor.getAllValues().get(2).getSqlSelect())
                .contains("LEFT JOIN fe_crm_product p ON p.product_no = elem.value->>'productId' AND p.del_flag = '0'")
                .contains("cost_price");
        for (QueryWrapper wrapper : captor.getAllValues()) {
            assertThat(wrapper.getSqlSegment()).contains("order_status =").contains("LIMIT 24");
            assertThat(wrapper.getParamNameValuePairs().values()).contains("approved");
        }
    }

    @Test
    @DisplayName("订单事实：approved + 日期/部门/归属人条件 + order_date 升序 + LIMIT 5000，七字段转事实行")
    @SuppressWarnings("unchecked")
    void 订单事实口径() {
        FeCrmOrderPO po = new FeCrmOrderPO();
        po.setId(5L);
        po.setCustomerId(3L);
        po.setOwnerId(1001L);
        po.setOwnerName("张三");
        po.setOrderDate(LocalDate.of(2026, 12, 5));
        po.setAmount(new BigDecimal("88"));
        po.setProducts("[{\"productId\":\"P-1\"}]");
        when(orderMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po));

        List<CrmOrderFact> facts = repository.selectApprovedOrderFacts(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), 10L, 1001L);

        assertThat(facts).hasSize(1);
        CrmOrderFact fact = facts.get(0);
        assertThat(fact.getOrderId()).isEqualTo(5L);
        assertThat(fact.getCustomerId()).isEqualTo(3L);
        assertThat(fact.getOwnerId()).isEqualTo(1001L);
        assertThat(fact.getOwnerName()).isEqualTo("张三");
        assertThat(fact.getOrderDate()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(fact.getAmount()).isEqualByComparingTo("88");
        assertThat(fact.getProducts()).isEqualTo("[{\"productId\":\"P-1\"}]");

        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(orderMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("order_status =")
                .contains("order_date >=").contains("order_date <=")
                .contains("dept_id =").contains("owner_id =")
                .contains("order_date ASC").contains("LIMIT 5000");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "approved", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), 10L, 1001L);
    }

    @Test
    @DisplayName("产品成本价：只选 product_no/cost_price + LIMIT 2000；product_no 为 null 的行跳过")
    @SuppressWarnings("unchecked")
    void 产品成本价口径() {
        FeCrmProductPO withNo = new FeCrmProductPO();
        withNo.setProductNo("P-1");
        withNo.setCostPrice(new BigDecimal("10"));
        FeCrmProductPO withoutNo = new FeCrmProductPO();
        withoutNo.setCostPrice(new BigDecimal("99"));
        when(productMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(withNo, withoutNo));

        Map<String, BigDecimal> prices = repository.selectProductCostPrices();

        assertThat(prices).containsExactly(org.assertj.core.api.Assertions.entry("P-1", new BigDecimal("10")));
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(productMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).contains("product_no").contains("cost_price");
        assertThat(captor.getValue().getSqlSegment()).contains("del_flag =").contains("LIMIT 2000");
    }

    @Test
    @DisplayName("异常原样上抛：聚合查询抛错不吞不降级")
    void 异常不吞() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.countCustomers(null, null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}