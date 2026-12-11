package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.WorkflowReportRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowReportApplicationService} 行为锁定测试（AD-002 第七批端口化先行）。
 *
 * <p>端口化前锁住现状：参数归一化（默认 30 天窗口、四种时间格式、结束日 +1 天、
 * 非法区间兜底 1 天、procKeys 拆分去重限 200、粒度自动选择）、数据权限
 * （self/dept/显式 deptId 优先级、部门子树 BFS 含环守卫、未登录跳过）、
 * 短缓存（命中回源/读写失败降级）、KPI 百分比与空行补零、限额归一、
 * 明细分页钳制与排序白名单、total=0 短路、导出上限。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第七批端口化后：mock 类型已换为 domain 端口，WorkflowReportQuery 已迁 domain，断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("WorkflowReportApplicationService 行为锁定")
@Tag("dev")
class WorkflowReportApplicationServiceBehaviorLockTest {

    @Mock
    private WorkflowReportRepository reportRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private SysDeptRepository sysDeptRepository;

    @InjectMocks
    private WorkflowReportApplicationService service;

    private static SysDept dept(Long id, Long parentId) {
        SysDept po = new SysDept();
        po.setDeptId(id);
        po.setParentId(parentId);
        return po;
    }

    // ==================== prepare ====================

    @Test
    @DisplayName("prepare：默认窗口为明天零点往前 30 天，粒度自动 day")
    void prepare默认窗口() {
        WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);

        LocalDateTime end = LocalDate.now().plusDays(1).atStartOfDay();
        assertThat(q.getEnd()).isEqualTo(end);
        assertThat(q.getStart()).isEqualTo(end.minusDays(30));
        assertThat(q.getGranularity()).isEqualTo("day");
        assertThat(q.getProcKeys()).isNull();
        assertThat(q.getCategoryId()).isNull();
        assertThat(q.getStarter()).isNull();
        assertThat(q.getDeptIds()).isNull();
    }

    @Test
    @DisplayName("prepare：四种时间格式解析，结束日期 +1 天（左闭右开）")
    void prepare时间格式解析() {
        WorkflowReportQuery q = service.prepare("2026-12-01", "2026-12-01", null, null, null, null, null);
        assertThat(q.getStart()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(q.getEnd()).isEqualTo(LocalDateTime.of(2026, 12, 2, 0, 0));

        WorkflowReportQuery minute = service.prepare("2026-12-01 08:30", "2026-12-01 09:45", null, null, null, null, null);
        assertThat(minute.getStart()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 30));
        assertThat(minute.getEnd()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 45));

        WorkflowReportQuery second = service.prepare("2026-12-01 08:30:15", "2026-12-01 09:45:30", null, null, null, null, null);
        assertThat(second.getStart()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 30, 15));
        assertThat(second.getEnd()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 45, 30));

        WorkflowReportQuery iso = service.prepare("2026-12-01T08:30:15", "2026-12-02T09:45:30", null, null, null, null, null);
        assertThat(iso.getStart()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 30, 15));
        assertThat(iso.getEnd()).isEqualTo(LocalDateTime.of(2026, 12, 2, 9, 45, 30));
    }

    @Test
    @DisplayName("prepare：非法时间按默认窗口、非法区间兜底 1 天")
    void prepare非法区间兜底() {
        WorkflowReportQuery bad = service.prepare("not-a-date", null, null, null, null, null, null);
        LocalDateTime end = LocalDate.now().plusDays(1).atStartOfDay();
        assertThat(bad.getStart()).isEqualTo(end.minusDays(30));

        WorkflowReportQuery reversed = service.prepare("2026-12-05", "2026-12-01", null, null, null, null, null);
        assertThat(reversed.getEnd()).isEqualTo(LocalDateTime.of(2026, 12, 2, 0, 0));
        assertThat(reversed.getStart()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
    }

    @Test
    @DisplayName("prepare：procKeys 拆分去空白去重限 200，categoryId trim")
    void prepare流程key拆分() {
        WorkflowReportQuery q = service.prepare(null, null, " a , b ,, a , c ", " cat-1 ", null, null, null);
        assertThat(q.getProcKeys()).containsExactly("a", "b", "c");
        assertThat(q.getCategoryId()).isEqualTo("cat-1");

        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 300; i++) {
            many.append("k").append(i).append(',');
        }
        WorkflowReportQuery capped = service.prepare(null, null, many.toString(), null, null, null, null);
        assertThat(capped.getProcKeys()).hasSize(200);

        WorkflowReportQuery empty = service.prepare(null, null, " , ", null, null, null, null);
        assertThat(empty.getProcKeys()).isNull();
    }

    @Test
    @DisplayName("prepare：粒度显式优先（大小写归一），未传按区间长度自动选择")
    void prepare粒度选择() {
        assertThat(service.prepare(null, null, null, null, null, null, "WEEK").getGranularity()).isEqualTo("week");
        assertThat(service.prepare(null, null, null, null, null, null, "Month").getGranularity()).isEqualTo("month");
        assertThat(service.prepare(null, null, null, null, null, null, "bogus").getGranularity()).isEqualTo("day");

        // 60 天 → week；200 天 → month
        WorkflowReportQuery week = service.prepare("2026-10-01", "2026-11-30", null, null, null, null, null);
        assertThat(week.getGranularity()).isEqualTo("week");
        WorkflowReportQuery month = service.prepare("2026-01-01", "2026-11-30", null, null, null, null, null);
        assertThat(month.getGranularity()).isEqualTo("month");
    }

    @Test
    @DisplayName("prepare：scope=self 填当前用户为发起人")
    void prepare_scope_self() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1001L);

            WorkflowReportQuery q = service.prepare(null, null, null, null, null, "self", null);

            assertThat(q.getStarter()).isEqualTo("1001");
            assertThat(q.getDeptIds()).isNull();
        }
    }

    @Test
    @DisplayName("prepare：scope=dept 展开用户部门子树（含自身、环守卫）")
    void prepare_scope_dept子树() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenReturn(1001L);
            SysUser user = new SysUser();
            user.setUserId(1001L);
            user.setDeptId(100L);
            when(sysUserRepository.findByUserId(1001L)).thenReturn(user);
            when(sysDeptRepository.findAllDepts()).thenReturn(List.of(
                    dept(100L, 0L), dept(101L, 100L), dept(102L, 101L),
                    dept(101L, 101L), dept(200L, 0L)));

            WorkflowReportQuery q = service.prepare(null, null, null, null, null, "dept", null);

            assertThat(q.getDeptIds()).containsExactly(100L, 101L, 102L);
            assertThat(q.getStarter()).isNull();
        }
    }

    @Test
    @DisplayName("prepare：显式 deptId 优先于 scope，部门为空不填条件")
    void prepare显式deptId优先() {
        when(sysDeptRepository.findAllDepts()).thenReturn(List.of(dept(300L, 0L), dept(301L, 300L)));

        WorkflowReportQuery q = service.prepare(null, null, null, null, "300", "self", null);

        assertThat(q.getDeptIds()).containsExactly(300L, 301L);

        when(sysDeptRepository.findAllDepts()).thenReturn(List.of());
        WorkflowReportQuery none = service.prepare(null, null, null, null, null, "dept", null);
        assertThat(none.getDeptIds()).isNull();
    }

    @Test
    @DisplayName("prepare：未登录（取用户异常）跳过用户维度过滤")
    void prepare未登录跳过过滤() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class)) {
            login.when(LoginHelper::getUserId).thenThrow(new RuntimeException("not logged in"));

            WorkflowReportQuery q = service.prepare(null, null, null, null, null, "dept", null);

            assertThat(q.getStarter()).isNull();
            assertThat(q.getDeptIds()).isNull();
        }
    }

    // ==================== summary ====================

    @Test
    @DisplayName("summary：KPI 计算、百分比两位小数、积压单独查询、空行补零")
    void summary计算与空行补零() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);
            WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("startedCount", 3L);
            row.put("completedCount", 2L);
            row.put("timeoutCompleted", 1L);
            row.put("avgHours", 12.5);
            when(reportRepository.selectSummary(q)).thenReturn(row);
            when(reportRepository.selectBacklog(q)).thenReturn(9L);

            Map<String, Object> result = service.summary(q);

            assertThat(result.get("startedCount")).isEqualTo(3L);
            assertThat(result.get("completedCount")).isEqualTo(2L);
            assertThat(result.get("completionRate")).isEqualTo(66.67);
            assertThat(result.get("avgHours")).isEqualTo(12.5);
            assertThat(result.get("timeoutRate")).isEqualTo(50.0);
            assertThat(result.get("backlogCount")).isEqualTo(9L);

            when(reportRepository.selectSummary(q)).thenReturn(null);
            Map<String, Object> zero = service.summary(q);
            assertThat(zero.get("startedCount")).isEqualTo(0L);
            assertThat(zero.get("completionRate")).isEqualTo(0D);
            assertThat(zero.get("avgHours")).isEqualTo(0);
            assertThat(zero.get("timeoutRate")).isEqualTo(0D);
        }
    }

    @Test
    @DisplayName("summary：缓存命中直接返回不回源")
    void summary缓存命中不回源() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
            Map<String, Object> cached = Map.of("startedCount", 77L);
            redis.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(cached);

            assertThat(service.summary(q)).isSameAs(cached);
            verify(reportRepository, never()).selectSummary(any());
        }
    }

    @Test
    @DisplayName("trend：缓存读写失败均降级回源，结果照常返回")
    void trend缓存故障降级() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(anyString())).thenThrow(new RuntimeException("redis down"));
            redis.when(() -> RedisUtils.setCacheObject(anyString(), any(), any(Duration.class)))
                    .thenThrow(new RuntimeException("redis down"));
            WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
            List<Map<String, Object>> rows = List.of(Map.of("date", "2026-12-01"));
            when(reportRepository.selectTrend(q)).thenReturn(rows);

            assertThat(service.trend(q)).isSameAs(rows);
        }
    }

    // ==================== byCategory / byDept ====================

    @Test
    @DisplayName("byCategory/byDept：limit 归一（null/非正→10，超 50→50）并写回查询对象")
    void 分组限额归一() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);
            WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
            when(reportRepository.selectByCategory(q)).thenReturn(List.of());
            when(reportRepository.selectByDept(q)).thenReturn(List.of());

            service.byCategory(q);
            assertThat(q.getLimit()).isEqualTo(10);

            q.setLimit(0);
            service.byDept(q);
            assertThat(q.getLimit()).isEqualTo(10);

            q.setLimit(999);
            service.byCategory(q);
            assertThat(q.getLimit()).isEqualTo(50);

            q.setLimit(7);
            service.byDept(q);
            assertThat(q.getLimit()).isEqualTo(7);
        }
    }

    // ==================== durationDistribution ====================

    @Test
    @DisplayName("durationDistribution：固定 5 桶、空桶补 0、标签逐字")
    void 时长分布固定5桶() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            redis.when(() -> RedisUtils.getCacheObject(anyString())).thenReturn(null);
            WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
            when(reportRepository.selectDurationDistribution(q)).thenReturn(Map.of("lt2h", 4L, "gt3d", 2L));

            List<Map<String, Object>> list = service.durationDistribution(q);

            assertThat(list).hasSize(5);
            assertThat(list.get(0)).containsEntry("bucket", "lt2h").containsEntry("label", "2小时以内").containsEntry("count", 4L);
            assertThat(list.get(1)).containsEntry("bucket", "h2to8").containsEntry("label", "2-8小时").containsEntry("count", 0L);
            assertThat(list.get(2)).containsEntry("bucket", "h8to24").containsEntry("label", "8-24小时").containsEntry("count", 0L);
            assertThat(list.get(3)).containsEntry("bucket", "d1to3").containsEntry("label", "1-3天").containsEntry("count", 0L);
            assertThat(list.get(4)).containsEntry("bucket", "gt3d").containsEntry("label", "3天以上").containsEntry("count", 2L);
        }
    }

    // ==================== instances / exportRows ====================

    @Test
    @DisplayName("instances：分页钳制、排序白名单、total=0 短路不查明细")
    void instances分页钳制与短路() {
        WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
        when(reportRepository.countInstances(q)).thenReturn(0L);

        Map<String, Object> result = service.instances(q, 0, 999, "bogus", "ASC");

        assertThat(result.get("total")).isEqualTo(0L);
        assertThat(result.get("page")).isEqualTo(1);
        assertThat(result.get("size")).isEqualTo(200);
        assertThat((List<?>) result.get("rows")).isEmpty();
        assertThat(q.getOffset()).isZero();
        assertThat(q.getSortField()).isEqualTo("startTime");
        assertThat(q.getSortOrder()).isEqualTo("asc");
        verify(reportRepository, never()).selectInstances(any());

        when(reportRepository.countInstances(q)).thenReturn(5L);
        List<Map<String, Object>> rows = List.of(Map.of("instId", "i-1"));
        when(reportRepository.selectInstances(q)).thenReturn(rows);

        Map<String, Object> paged = service.instances(q, 2, 10, "durationHours", "desc");

        assertThat(paged.get("page")).isEqualTo(2);
        assertThat(paged.get("size")).isEqualTo(10);
        assertThat(paged.get("rows")).isSameAs(rows);
        assertThat(q.getOffset()).isEqualTo(10);
        assertThat(q.getSortField()).isEqualTo("durationHours");
        assertThat(q.getSortOrder()).isEqualTo("desc");
    }

    @Test
    @DisplayName("instances：size 下限 1、默认 20，排序方向默认 desc")
    void instances下限与默认() {
        WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
        when(reportRepository.countInstances(q)).thenReturn(1L);
        when(reportRepository.selectInstances(q)).thenReturn(List.of());

        Map<String, Object> result = service.instances(q, null, null, null, null);

        assertThat(result.get("page")).isEqualTo(1);
        assertThat(result.get("size")).isEqualTo(20);
        assertThat(q.getSortField()).isEqualTo("startTime");
        assertThat(q.getSortOrder()).isEqualTo("desc");

        service.instances(q, 1, -5, null, null);
        assertThat(q.getSize()).isEqualTo(1);
    }

    @Test
    @DisplayName("exportRows：limit 固定 50000 且不走缓存")
    void exportRows上限() {
        WorkflowReportQuery q = service.prepare(null, null, null, null, null, null, null);
        List<Map<String, Object>> rows = List.of(Map.of("instId", "i-1"));
        when(reportRepository.selectForExport(q)).thenReturn(rows);

        assertThat(service.exportRows(q)).isSameAs(rows);
        assertThat(q.getLimit()).isEqualTo(50000);
    }

    // ==================== fingerprint ====================

    @Test
    @DisplayName("fingerprint：含筛选字段不含分页，缓存 key 前缀口径")
    void fingerprint口径() {
        WorkflowReportQuery q = service.prepare("2026-12-01", "2026-12-02", "a,b", "cat", null, null, "day");
        String fp = q.fingerprint();
        assertThat(fp).contains("2026-12-01T00:00").contains("2026-12-03T00:00")
                .contains("a,b").contains("cat").contains("day");

        q.setOffset(100);
        q.setSize(50);
        assertThat(q.fingerprint()).isEqualTo(fp);
    }
}