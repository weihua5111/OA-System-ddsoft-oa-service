package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.crm.attendance.infrastructure.mapper.AttendanceDailySummaryMapper;
import org.flowengine.crm.domain.query.CrmReportQuery;
import org.flowengine.crm.domain.report.CrmReportData;
import org.flowengine.crm.domain.report.CrmReportSummary;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCallRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmEmailTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmFollowupMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmInvoiceMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmLeadMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentPlanMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsRecordMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CrmReportRepositoryImpl} 通用报表取数引擎口径锁定。
 *
 * <p>钉死：未知报表抛 ServiceException、明细报表三段查询（行 LIMIT+OFFSET /
 * COUNT 总数 / 摘要 LIMIT 1）、别名前缀 g_/v_/s_ 还原为字段 key、
 * 页量上限 200 与页码下限 1、年份+月份窗口补 23:59:59、
 * 分组报表的占比/名次派生、BY_GROUP 多段合并与比率/差值派生、异常不吞；
 * #33② 新增：ATTENDANCE 取数源接线、check_date 文本日期按字符串绑定、
 * 异常考勤 SQL 必须过 jsqlparser（absent 保留字带引号）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CrmReportRepositoryImpl 报表引擎契约")
@Tag("dev")
@Tag("local")
class CrmReportRepositoryImplTest {

    @Mock private FeCrmApprovalMapper approvalMapper;
    @Mock private AttendanceDailySummaryMapper attendanceMapper;
    @Mock private FeCrmCallRecordMapper callRecordMapper;
    @Mock private FeCrmCustomerMapper customerMapper;
    @Mock private FeCrmEmailTaskMapper emailTaskMapper;
    @Mock private FeCrmFollowupMapper followupMapper;
    @Mock private FeCrmInvoiceMapper invoiceMapper;
    @Mock private FeCrmLeadMapper leadMapper;
    @Mock private FeCrmOpportunityMapper opportunityMapper;
    @Mock private FeCrmOrderMapper orderMapper;
    @Mock private FeCrmPaymentMapper paymentMapper;
    @Mock private FeCrmPaymentPlanMapper paymentPlanMapper;
    @Mock private FeCrmSmsRecordMapper smsRecordMapper;
    @Mock private FeCrmSmsTaskMapper smsTaskMapper;
    @Mock private FeCrmTargetMapper targetMapper;
    @Mock private FeCrmTaskMapper taskMapper;
    @Mock private FeCrmWorkOrderMapper workOrderMapper;
    @Mock private FeCrmWorkReportMapper workReportMapper;

    @InjectMocks
    private CrmReportRepositoryImpl repository;

    @Test
    @DisplayName("未知报表 / null query：抛 ServiceException「报表不存在」，不触库")
    void 未知报表报错() {
        CrmReportQuery query = new CrmReportQuery();
        query.setReport("no-such-report");
        assertThatThrownBy(() -> repository.selectReport(query))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("报表不存在：no-such-report");

        assertThatThrownBy(() -> repository.selectReport(null))
                .isInstanceOf(ServiceException.class)
                .hasMessageContaining("报表不存在");
    }

    @Test
    @DisplayName("明细报表（lead-record）：行查询 LIMIT+OFFSET、COUNT 总数、摘要 LIMIT 1；v_ 别名还原为字段 key")
    @SuppressWarnings("unchecked")
    void 明细报表三段查询() {
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("v_customer_name", "张三", "v_contact_name", "李四",
                        "v_status", "new", "v_owner_name", "赵六")),
                List.of(Map.of("cnt", 42L)),
                List.of(Map.of("s_cnt", 42L)));

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("lead-record");
        query.setPageNum(2);
        query.setPageSize(5);
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        CrmReportData data = repository.selectReport(query);

        assertThat(data.getColumns()).isNotEmpty();
        assertThat(data.getColumns()).extracting("key").contains("customerName", "contactName", "status");
        assertThat(data.getRows()).hasSize(1);
        assertThat(data.getRows().get(0).get("customerName")).isEqualTo("张三");
        assertThat(data.getRows().get(0).get("contactName")).isEqualTo("李四");
        assertThat(data.getTotal()).isEqualTo(42L);
        assertThat(data.getSummary()).hasSize(1);
        assertThat(data.getSummary().get(0).getLabel()).isEqualTo("线索记录");
        assertThat((BigDecimal) data.getSummary().get(0).getValue()).isEqualByComparingTo("42");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(leadMapper, times(3)).selectMaps(captor.capture());
        QueryWrapper rowsWrapper = captor.getAllValues().get(0);
        assertThat(rowsWrapper.getSqlSelect()).contains("customer_name AS v_customer_name")
                .contains("contact_name AS v_contact_name");
        String rowsSql = rowsWrapper.getSqlSegment();
        assertThat(rowsSql).contains("del_flag =").contains("create_time >=").contains("create_time <=")
                .contains("LIMIT 5 OFFSET 5");
        assertThat(rowsWrapper.getParamNameValuePairs().values()).contains("0",
                LocalDate.of(2026, 12, 1).atStartOfDay(), LocalDate.of(2026, 12, 12).atTime(23, 59, 59));

        QueryWrapper countWrapper = captor.getAllValues().get(1);
        assertThat(countWrapper.getSqlSelect()).contains("COUNT(1) AS cnt");
        assertThat(countWrapper.getSqlSegment()).contains("del_flag =").contains("LIMIT 1");

        QueryWrapper summaryWrapper = captor.getAllValues().get(2);
        assertThat(summaryWrapper.getSqlSelect()).contains("AS s_cnt");
        assertThat(summaryWrapper.getSqlSegment()).contains("LIMIT 1");
    }

    @Test
    @DisplayName("分页口径：pageSize 超 200 收敛到 200，pageNum 小于 1 收敛到 1（无 OFFSET）；缺省 1/10")
    @SuppressWarnings("unchecked")
    void 分页收敛口径() {
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(), List.of(Map.of("cnt", 0L)), List.of(Map.of("s_cnt", 0L)));

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("lead-record");
        query.setPageNum(0);
        query.setPageSize(999);
        repository.selectReport(query);

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(leadMapper, times(3)).selectMaps(captor.capture());
        assertThat(captor.getAllValues().get(0).getSqlSegment()).contains("LIMIT 200").doesNotContain("OFFSET");

        CrmReportQuery defaults = new CrmReportQuery();
        defaults.setReport("lead-record");
        repository.selectReport(defaults);
        ArgumentCaptor<QueryWrapper> defaultCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(leadMapper, times(6)).selectMaps(defaultCaptor.capture());
        assertThat(defaultCaptor.getAllValues().get(3).getSqlSegment()).contains("LIMIT 10").doesNotContain("OFFSET");
    }

    @Test
    @DisplayName("时间窗口：只给年取整年；年+月取整月（上界补 23:59:59）；给了起止日期则优先")
    @SuppressWarnings("unchecked")
    void 时间窗口口径() {
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(), List.of(Map.of("cnt", 0L)), List.of(Map.of("s_cnt", 0L)));

        CrmReportQuery yearMonth = new CrmReportQuery();
        yearMonth.setReport("lead-record");
        yearMonth.setYear(2026);
        yearMonth.setMonth(12);
        repository.selectReport(yearMonth);

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(leadMapper, times(3)).selectMaps(captor.capture());
        QueryWrapper wrapper = captor.getAllValues().get(0);
        assertThat(wrapper.getSqlSegment()).contains("create_time >=").contains("create_time <=");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(
                LocalDate.of(2026, 12, 1).atStartOfDay(), LocalDate.of(2026, 12, 31).atTime(23, 59, 59));
    }

    @Test
    @DisplayName("分组报表（group-province）：g_ 别名分组 + LIMIT 500，占比/名次派生列按现状计算")
    @SuppressWarnings("unchecked")
    void 分组派生口径() {
        when(customerMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("g_name", "浙江", "v_new_customer", 30L),
                Map.of("g_name", "江苏", "v_new_customer", 10L)));

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("group-province");
        CrmReportData data = repository.selectReport(query);

        assertThat(data.getRows()).hasSize(2);
        assertThat(data.getTotal()).isEqualTo(2L);
        Map<String, Object> zhejiang = data.getRows().get(0);
        assertThat(zhejiang.get("name")).isEqualTo("浙江");
        assertThat((BigDecimal) zhejiang.get("newRatio")).isEqualByComparingTo("75.00");
        assertThat((BigDecimal) zhejiang.get("rank")).isEqualByComparingTo("1");
        Map<String, Object> jiangsu = data.getRows().get(1);
        assertThat((BigDecimal) jiangsu.get("newRatio")).isEqualByComparingTo("25.00");
        assertThat((BigDecimal) jiangsu.get("rank")).isEqualByComparingTo("2");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(customerMapper).selectMaps(captor.capture());
        QueryWrapper wrapper = captor.getValue();
        assertThat(wrapper.getSqlSelect()).contains("province AS g_name").contains("COUNT(1) AS v_new_customer");
        assertThat(wrapper.getSqlSegment()).contains("del_flag =")
                .contains("GROUP BY province").contains("g_name ASC").contains("LIMIT 500");
    }

    @Test
    @DisplayName("BY_GROUP 合并（group-payment-plan）：两段按 time 并成一行，比率/差值派生 + 派生摘要项")
    @SuppressWarnings("unchecked")
    void 多段合并与派生摘要() {
        when(paymentPlanMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_time", "2026-12", "v_target_amount", new BigDecimal("1000"),
                        "v_received_amount", new BigDecimal("400"))),
                List.of(Map.of("s_plan_amount", new BigDecimal("1000"),
                        "s_received_amount", new BigDecimal("400"))));
        when(invoiceMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_time", "2026-12", "v_invoiced_amount", new BigDecimal("300"))),
                List.of(Map.of("s_invoiced_amount", new BigDecimal("300"))));

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("group-payment-plan");
        CrmReportData data = repository.selectReport(query);

        assertThat(data.getRows()).hasSize(1);
        Map<String, Object> row = data.getRows().get(0);
        assertThat(row.get("time")).isEqualTo("2026-12");
        assertThat((BigDecimal) row.get("targetAmount")).isEqualByComparingTo("1000");
        assertThat((BigDecimal) row.get("receivedAmount")).isEqualByComparingTo("400");
        assertThat((BigDecimal) row.get("invoicedAmount")).isEqualByComparingTo("300");
        assertThat((BigDecimal) row.get("finishRate")).isEqualByComparingTo("40.00");
        assertThat((BigDecimal) row.get("unfinishedAmount")).isEqualByComparingTo("600");

        assertThat(data.getSummary()).extracting(CrmReportSummary::getLabel)
                .contains("计划回款金额", "已完成金额", "完成率", "未成交金额", "已开票金额");
        CrmReportSummary rate = data.getSummary().stream()
                .filter(s -> "完成率".equals(s.getLabel())).findFirst().orElseThrow();
        assertThat((BigDecimal) rate.getValue()).isEqualByComparingTo("40.00");
        CrmReportSummary unfinished = data.getSummary().stream()
                .filter(s -> "未成交金额".equals(s.getLabel())).findFirst().orElseThrow();
        assertThat((BigDecimal) unfinished.getValue()).isEqualByComparingTo("600");
    }

    @Test
    @DisplayName("办公数据统计（domain-office）：mapperOf 接 ATTENDANCE，异常考勤列/摘要取真实统计；check_date 文本日期按字符串绑定，其余段仍绑 LocalDateTime")
    @SuppressWarnings("unchecked")
    void 办公统计异常考勤取数() {
        when(approvalMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_employee_name", "张三", "v_approval_count", new BigDecimal("2"))),
                List.of(Map.of("s_c", 5L)));
        when(taskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_employee_name", "张三", "v_task_count", new BigDecimal("3"))),
                List.of(Map.of("s_task_count", 6L)));
        when(workReportMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_employee_name", "张三", "v_work_report_count", new BigDecimal("1"))),
                List.of(Map.of("s_c", 1L)));
        when(attendanceMapper.selectMaps(any(QueryWrapper.class))).thenReturn(
                List.of(Map.of("g_employee_name", "张三", "v_abnormal_attendance", new BigDecimal("4"))),
                List.of(Map.of("s_abnormal_attendance", 4L)));

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("domain-office");
        query.setYear(2026);
        query.setMonth(12);
        query.setOwnerId(7L);
        query.setDeptId(9L);
        CrmReportData data = repository.selectReport(query);

        assertThat(data.getRows()).hasSize(1);
        Map<String, Object> row = data.getRows().get(0);
        assertThat(row.get("employeeName")).isEqualTo("张三");
        assertThat((BigDecimal) row.get("approvalCount")).isEqualByComparingTo("2");
        assertThat((BigDecimal) row.get("taskCount")).isEqualByComparingTo("3");
        assertThat((BigDecimal) row.get("workReportCount")).isEqualByComparingTo("1");
        assertThat((BigDecimal) row.get("abnormalAttendance")).isEqualByComparingTo("4");
        assertThat(data.getSummary()).extracting(CrmReportSummary::getLabel)
                .containsExactly("审批处理", "完成任务", "工作报告", "异常考勤");
        CrmReportSummary abnormal = data.getSummary().get(3);
        assertThat((BigDecimal) abnormal.getValue()).isEqualByComparingTo("4");

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(attendanceMapper, times(2)).selectMaps(captor.capture());
        QueryWrapper rowsWrapper = captor.getAllValues().get(0);
        assertThat(rowsWrapper.getSqlSelect())
                .contains("attendance_daily_summary.user_id")
                .contains("AS g_employee_name")
                .contains("\"absent\"")
                .contains("AS v_abnormal_attendance");
        assertThat(rowsWrapper.getSqlSegment())
                .contains("check_date >=").contains("check_date <=")
                .contains("user_id =").contains("GROUP BY user_id").contains("LIMIT 500")
                // 考勤表没有 dept_id 列，部门筛选必须被置空跳过
                .doesNotContain("dept_id");
        // varchar 日期按 yyyy-MM-dd 字符串绑定（字典序=时间序），不绑 LocalDateTime
        assertThat(rowsWrapper.getParamNameValuePairs().values())
                .contains("2026-12-01", "2026-12-31", 7L)
                .noneMatch(LocalDateTime.class::isInstance);

        QueryWrapper summaryWrapper = captor.getAllValues().get(1);
        assertThat(summaryWrapper.getSqlSelect()).contains("AS s_abnormal_attendance");
        assertThat(summaryWrapper.getSqlSegment())
                .contains("check_date >=").contains("check_date <=").contains("LIMIT 1");
        assertThat(summaryWrapper.getParamNameValuePairs().values())
                .contains("2026-12-01", "2026-12-31")
                .noneMatch(LocalDateTime.class::isInstance);

        // 其余段的时间过滤口径不变：apply_time 仍绑 LocalDateTime
        ArgumentCaptor<QueryWrapper> approvalCaptor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(approvalMapper, times(2)).selectMaps(approvalCaptor.capture());
        QueryWrapper approvalRows = approvalCaptor.getAllValues().get(0);
        assertThat(approvalRows.getSqlSegment()).contains("apply_time >=").contains("apply_time <=");
        assertThat(approvalRows.getParamNameValuePairs().values())
                .contains(LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 31).atTime(23, 59, 59));
    }

    @Test
    @DisplayName("异常考勤 SQL 过 jsqlparser（租户拦截器逐条解析）：absent 带引号可解析，裸列名解析即失败")
    @SuppressWarnings("unchecked")
    void 异常考勤SQL过jsqlparser() {
        when(approvalMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(), List.of());
        when(taskMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(), List.of());
        when(workReportMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(), List.of());
        when(attendanceMapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(), List.of());

        CrmReportQuery query = new CrmReportQuery();
        query.setReport("domain-office");
        query.setYear(2026);
        repository.selectReport(query);

        ArgumentCaptor<QueryWrapper> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(attendanceMapper, times(2)).selectMaps(captor.capture());
        for (QueryWrapper wrapper : captor.getAllValues()) {
            String sql = plainSql(wrapper);
            assertThatCode(() -> CCJSqlParserUtil.parse(sql))
                    .as("租户拦截器要能解析: " + sql).doesNotThrowAnyException();
            // 钉死引号的必要性：absent 是 jsqlparser 5.2 保留字，去掉引号就是接口 500 的根因
            assertThatThrownBy(() -> CCJSqlParserUtil.parse(sql.replace("\"absent\"", "absent")))
                    .as("裸 absent 必须解析失败（保留字）").isInstanceOf(Exception.class);
        }
    }

    /** 把条件构造器的产出还原成可解析 SQL（#{ew...} 占位还原成 JDBC ?） */
    private static String plainSql(QueryWrapper<?> wrapper) {
        return "SELECT " + wrapper.getSqlSelect() + " FROM attendance_daily_summary WHERE "
                + wrapper.getSqlSegment().replaceAll("#\\{[^}]+}", "?");
    }

    @Test
    @DisplayName("异常原样上抛：取数 Mapper 抛错不吞不降级")
    void 异常不吞() {
        when(leadMapper.selectMaps(any(QueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        CrmReportQuery query = new CrmReportQuery();
        query.setReport("lead-record");
        assertThatThrownBy(() -> repository.selectReport(query))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}