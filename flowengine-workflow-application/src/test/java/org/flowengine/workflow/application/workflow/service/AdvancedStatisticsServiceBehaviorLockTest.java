package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link AdvancedStatisticsService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * WorkflowModelRepository/InstInfoRepository/StepSignUserRepository 端口，断言逐字不动：
 * countByProcess 的模型空短路、procKey 批量批处理口径（Redis 两批 + 已办总数一次）、
 * 六键输出与 startCount 的字符串化取值（非 Number 计 0、procId null 跳过）；
 * countByDept 的固定「默认部门」占位与三计数；countByStatus 的 2/3/4 状态码与
 * completionRate=completed/total*100（total=0 → 0）；topStatistics 按 startCount 降序截断；
 * comprehensiveReport 五键 basic（myCollect 恒 0L）+ efficiency/status/topProcesses 组装；
 * trendAnalysis 逐日四键占位。另锁定 opinionMapper/instCCMapper 在本服务零调用（死注入删除依据）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AdvancedStatisticsService 行为锁定")
@Tag("dev")
class AdvancedStatisticsServiceBehaviorLockTest {

    private static final String USER = "1001";

    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private StepSignUserMapper stepSignUserMapper;
    @Mock
    private OpinionMapper opinionMapper;
    @Mock
    private InstCCMapper instCCMapper;
    @Mock
    private WorkflowModelMapper workflowModelMapper;
    @Mock
    private WorkflowStatsCounterService statsCounterService;

    private AdvancedStatisticsService service;

    private AdvancedStatisticsService service() {
        if (service == null) {
            service = new AdvancedStatisticsService(instInfoMapper, stepSignUserMapper,
                    opinionMapper, instCCMapper, workflowModelMapper, statsCounterService);
        }
        return service;
    }

    private static WorkflowModelPO model(String key, String name) {
        WorkflowModelPO po = new WorkflowModelPO();
        po.setModelKey(key);
        po.setModelName(name);
        return po;
    }

    @Test
    @DisplayName("countByProcess：模型为空列表/null 直接空结果，不查计数")
    void 按流程统计空模型短路() {
        when(workflowModelMapper.selectAllModels()).thenReturn(null);
        assertThat(service().countByProcess(USER)).isEmpty();

        when(workflowModelMapper.selectAllModels()).thenReturn(List.of());
        assertThat(service().countByProcess(USER)).isEmpty();
        verify(instInfoMapper, never()).countGroupByProcId();
    }

    @Test
    @DisplayName("countByProcess：六键逐字；startCount 键字符串化、非 Number 计 0、procId null 跳过")
    void 按流程统计口径() {
        when(workflowModelMapper.selectAllModels())
                .thenReturn(List.of(model("leave", "请假"), model("buy", "采购")));
        Map<String, Object> r1 = new HashMap<>();
        r1.put("procId", 123);
        r1.put("count", 7);
        Map<String, Object> r2 = new HashMap<>();
        r2.put("procId", "leave");
        r2.put("count", "not-a-number");
        Map<String, Object> r3 = new HashMap<>();
        r3.put("procId", null);
        r3.put("count", 9);
        when(instInfoMapper.countGroupByProcId()).thenReturn(List.of(r1, r2, r3));
        when(statsCounterService.getTodoCountByProcs(eq(USER), anyList()))
                .thenReturn(Map.of("leave", 3L));
        when(statsCounterService.getTotalTodoCountByProcs(anyList())).thenReturn(Map.of("buy", 2L));
        when(statsCounterService.getDoneCount(USER)).thenReturn(11L);

        List<Map<String, Object>> result = service().countByProcess(USER);

        assertThat(result).hasSize(2);
        Map<String, Object> leave = result.get(0);
        assertThat(leave).containsOnlyKeys("procKey", "procName", "todoCount",
                "totalTodoCount", "startCount", "doneCount");
        assertThat(leave.get("procKey")).isEqualTo("leave");
        assertThat(leave.get("procName")).isEqualTo("请假");
        assertThat(leave.get("todoCount")).isEqualTo(3L);
        assertThat(leave.get("totalTodoCount")).isEqualTo(0L);
        assertThat(leave.get("startCount")).isEqualTo(0L); // 非 Number → 0
        assertThat(leave.get("doneCount")).isEqualTo(11L);
        // 数字 procId 123 与模型 key 无交集；procId null 行被跳过
        verify(instInfoMapper).countGroupByProcId();
    }

    @Test
    @DisplayName("countByProcess：procId 字符串键命中时按分组聚合取数")
    void 按流程统计字符串命中() {
        when(workflowModelMapper.selectAllModels()).thenReturn(List.of(model("leave", "请假")));
        Map<String, Object> r = new HashMap<>();
        r.put("procId", "leave");
        r.put("count", 6L);
        when(instInfoMapper.countGroupByProcId()).thenReturn(List.of(r));
        when(statsCounterService.getTodoCountByProcs(anyString(), anyList())).thenReturn(Map.of());
        when(statsCounterService.getTotalTodoCountByProcs(anyList())).thenReturn(Map.of());
        when(statsCounterService.getDoneCount(anyString())).thenReturn(0L);

        List<Map<String, Object>> result = service().countByProcess(USER);

        assertThat(result.get(0).get("startCount")).isEqualTo(6L);
    }

    @Test
    @DisplayName("countByDept：固定 deptId=0/deptName=默认部门，三项计数逐字")
    void 按部门统计占位() {
        when(instInfoMapper.countByStarter(USER)).thenReturn(4L);
        when(stepSignUserMapper.countTodoByUserId(USER)).thenReturn(2L);
        when(stepSignUserMapper.countDoneByUserId(USER)).thenReturn(1L);

        List<Map<String, Object>> result = service().countByDept(USER);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsEntry("deptId", 0)
                .containsEntry("deptName", "默认部门")
                .containsEntry("startCount", 4L)
                .containsEntry("todoCount", 2L)
                .containsEntry("doneCount", 1L);
    }

    @Test
    @DisplayName("countByStatus：状态码 2/3/4 与 total；completionRate=completed/total*100，total=0 → 0")
    void 按状态统计() {
        when(instInfoMapper.countByStarterAndStatus(USER, 2)).thenReturn(3L);
        when(instInfoMapper.countByStarterAndStatus(USER, 3)).thenReturn(6L);
        when(instInfoMapper.countByStarterAndStatus(USER, 4)).thenReturn(1L);
        when(instInfoMapper.countByStarter(USER)).thenReturn(10L);

        Map<String, Object> result = service().countByStatus(USER);

        assertThat(result).containsEntry("running", 3L)
                .containsEntry("completed", 6L)
                .containsEntry("cancelled", 1L)
                .containsEntry("total", 10L);
        assertThat((Double) result.get("completionRate"))
                .isCloseTo(60.0, org.assertj.core.data.Offset.offset(0.0001));

        when(instInfoMapper.countByStarter(USER)).thenReturn(0L);
        assertThat(service().countByStatus(USER).get("completionRate")).isEqualTo(0.0);
    }

    @Test
    @DisplayName("countByTimeRange：组装 byProcess/byDept/byStatus 与 groupType 缺省 day")
    void 时间范围组装() {
        when(workflowModelMapper.selectAllModels()).thenReturn(List.of());
        when(instInfoMapper.countByStarter(USER)).thenReturn(0L);
        when(stepSignUserMapper.countTodoByUserId(USER)).thenReturn(0L);
        when(stepSignUserMapper.countDoneByUserId(USER)).thenReturn(0L);
        when(instInfoMapper.countByStarterAndStatus(eq(USER), anyIntStub())).thenReturn(0L);

        Map<String, Object> result = service().countByTimeRange(USER, "2026-01-01", "2026-02-01", null);

        assertThat(result).containsOnlyKeys("byProcess", "byDept", "byStatus", "groupType");
        assertThat(result.get("groupType")).isEqualTo("day");
        // opinionMapper/instCCMapper 全链路零调用（死注入删除依据）
        verifyNoInteractions2();
    }

    private static Integer anyIntStub() {
        return org.mockito.ArgumentMatchers.anyInt();
    }

    private void verifyNoInteractions2() {
        org.mockito.Mockito.verifyNoInteractions(opinionMapper, instCCMapper);
    }

    @Test
    @DisplayName("topStatistics：按 startCount 降序截断 limit；topType 缺省 process")
    void TOP统计排序截断() {
        when(workflowModelMapper.selectAllModels()).thenReturn(List.of(
                model("a", "A"), model("b", "B"), model("c", "C")));
        when(statsCounterService.getTodoCountByProcs(anyString(), anyList())).thenReturn(Map.of());
        when(statsCounterService.getTotalTodoCountByProcs(anyList())).thenReturn(Map.of());
        when(statsCounterService.getDoneCount(anyString())).thenReturn(0L);
        when(instInfoMapper.countGroupByProcId()).thenReturn(List.of(
                procRow("a", 1L), procRow("b", 9L), procRow("c", 5L)));

        Map<String, Object> result = service().topStatistics(USER, 2, null);

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> top = (List<Map<String, Object>>) result.get("topProcesses");
        assertThat(top).hasSize(2);
        assertThat(top.get(0).get("procKey")).isEqualTo("b");
        assertThat(top.get(1).get("procKey")).isEqualTo("c");
        assertThat(result.get("topType")).isEqualTo("process");
        assertThat(result.get("limit")).isEqualTo(2);
    }

    private static Map<String, Object> procRow(String procId, long count) {
        Map<String, Object> r = new HashMap<>();
        r.put("procId", procId);
        r.put("count", count);
        return r;
    }

    @Test
    @DisplayName("comprehensiveReport：basic 五键（myCollect 恒 0L）+ efficiency/status/topProcesses")
    void 综合报表组装() {
        when(statsCounterService.getApplyCount(USER)).thenReturn(1L);
        when(statsCounterService.getTodoCount(USER)).thenReturn(2L);
        when(statsCounterService.getDoneCount(USER)).thenReturn(3L);
        when(statsCounterService.getCcCount(USER)).thenReturn(4L);
        when(workflowModelMapper.selectAllModels()).thenReturn(List.of());
        when(instInfoMapper.countByStarterAndStatus(eq(USER), anyIntStub())).thenReturn(0L);
        when(instInfoMapper.countByStarter(USER)).thenReturn(0L);

        Map<String, Object> report = service().comprehensiveReport(USER, "s", "e");

        assertThat(report).containsOnlyKeys("basic", "efficiency", "status", "topProcesses");
        @SuppressWarnings("unchecked")
        Map<String, Object> basic = (Map<String, Object>) report.get("basic");
        assertThat(basic).containsEntry("myApply", 1L)
                .containsEntry("myTodo", 2L)
                .containsEntry("myDone", 3L)
                .containsEntry("myCc", 4L)
                .containsEntry("myCollect", 0L);
        @SuppressWarnings("unchecked")
        Map<String, Object> efficiency = (Map<String, Object>) report.get("efficiency");
        assertThat(efficiency).containsEntry("avgWaitTimeHours", 0.0)
                .containsEntry("avgProcessTimeHours", 0.0)
                .containsEntry("timeoutCount", 0L)
                .containsEntry("onTimeRate", 100.0);
    }

    @Test
    @DisplayName("trendAnalysis：逐日四点占位，trendType 缺省 daily")
    void 趋势分析占位() {
        Map<String, Object> result = service().trendAnalysis(USER, 3, null);

        assertThat(result.get("trendType")).isEqualTo("daily");
        assertThat(result.get("days")).isEqualTo(3);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> data = (List<Map<String, Object>>) result.get("data");
        assertThat(data).hasSize(3);
        assertThat(data.get(0)).containsOnlyKeys("date", "applyCount", "completeCount", "pendingCount");
        assertThat(data.get(0).get("applyCount")).isEqualTo(0L);
    }
}
