package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CategoryStatisticsApplicationService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * InstInfoRepository/CategoryRepository 端口，断言逐字不动：
 * 柱状图行键名映射（procdefid/procdefname/count → procDefId/procDefName/count）、
 * 空结果与异常都回退三条占位（请选择流程/审批流程/采购流程，count=0）；
 * 饼图状态名映射与 percentage=Math.round(v/total*100*100)/100、空/异常回退三条占位；
 * 表单设计统计 total/published 差值口径与异常时 error=e.getMessage()；
 * 月度工作数据缺省取当前年月、dailyData 逐日三条 0 值、月行不匹配保持 0、avgPerDay 除法口径；
 * 日期解析失败回退默认窗口（近一月起点/当前时刻终点）由 captor 锁 SQL 入参。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CategoryStatisticsApplicationService 行为锁定")
@Tag("dev")
class CategoryStatisticsApplicationServiceBehaviorLockTest {

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    private CategoryStatisticsApplicationService service;

    private CategoryStatisticsApplicationService service() {
        if (service == null) {
            service = new CategoryStatisticsApplicationService(instInfoRepository, categoryRepository, redisTemplate);
        }
        return service;
    }

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    @Test
    @DisplayName("柱状图：行键名逐字映射；limit 固定 20")
    void 柱状图键名映射() {
        when(instInfoRepository.countGroupByProcDefForHistogram(any(), any(), eq(20)))
                .thenReturn(List.of(row("procdefid", "leave:1", "procdefname", "请假", "count", 5L)));

        List<Map<String, Object>> result = service().getHistogramData("u1");

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).containsOnlyKeys("procDefId", "procDefName", "count");
        assertThat(result.get(0).get("procDefId")).isEqualTo("leave:1");
        assertThat(result.get(0).get("count")).isEqualTo(5L);
    }

    @Test
    @DisplayName("柱状图：空结果回退三条占位（procDefId 空串、count=0）")
    void 柱状图空结果回退() {
        when(instInfoRepository.countGroupByProcDefForHistogram(any(), any(), eq(20)))
                .thenReturn(List.of());

        List<Map<String, Object>> result = service().getHistogramData("u1");

        assertThat(result).hasSize(3);
        assertThat(result.get(0).get("procDefName")).isEqualTo("请选择流程");
        assertThat(result.get(1).get("procDefName")).isEqualTo("审批流程");
        assertThat(result.get(2).get("procDefName")).isEqualTo("采购流程");
        assertThat(result.get(0).get("procDefId")).isEqualTo("");
        assertThat(result.get(0).get("count")).isEqualTo(0);
    }

    @Test
    @DisplayName("柱状图：查询异常被吞掉并回退三条占位")
    void 柱状图异常回退() {
        when(instInfoRepository.countGroupByProcDefForHistogram(any(), any(), eq(20)))
                .thenThrow(new RuntimeException("db down"));

        assertThat(service().getHistogramData("u1")).hasSize(3);
    }

    @Test
    @DisplayName("柱状图带日期：非法日期回退默认窗口——起点=上月1日零点、终点=当前时刻附近")
    void 柱状图非法日期回退窗口() {
        when(instInfoRepository.countGroupByProcDefForHistogram(any(), any(), eq(20)))
                .thenReturn(List.of(row("procdefid", "x", "procdefname", "y", "count", 1L)));

        service().getHistogramDataWithDate("u1", "不是日期", "");

        ArgumentCaptor<LocalDateTime> start = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> end = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(instInfoRepository).countGroupByProcDefForHistogram(start.capture(), end.capture(), eq(20));
        // 默认起点 = now 回退一月再归 1 日（时刻保留），允许秒级漂移
        LocalDateTime approx = LocalDateTime.now().minusMonths(1).withDayOfMonth(1);
        assertThat(start.getValue()).isBetween(approx.minusMinutes(5), approx.plusMinutes(5));
        assertThat(end.getValue()).isAfterOrEqualTo(LocalDateTime.now().minusMinutes(1));
    }

    @Test
    @DisplayName("饼图：状态名映射与 percentage 保留两位；总数为 0 时 percentage=0")
    void 饼图口径() {
        when(instInfoRepository.countGroupByStatusForPieChart(any(), any())).thenReturn(List.of(
                row("status", 2, "count", 1L),
                row("status", 3, "count", 2L),
                row("status", 9, "count", 0L)));

        List<Map<String, Object>> result = service().getPieChartData("u1");

        assertThat(result).hasSize(3);
        assertThat(result.get(0)).containsOnlyKeys("status", "name", "value", "percentage");
        assertThat(result.get(0).get("name")).isEqualTo("执行中");
        assertThat(result.get(0).get("percentage")).isEqualTo(33.33);
        assertThat(result.get(1).get("name")).isEqualTo("已办结");
        assertThat(result.get(1).get("percentage")).isEqualTo(66.67);
        assertThat(result.get(2).get("name")).isEqualTo("未知");
        assertThat(result.get(2).get("percentage")).isEqualTo(0.0);
        assertThat(result.get(2).get("value")).isEqualTo(0L);
    }

    @Test
    @DisplayName("饼图：空结果与异常均回退进行中/已完成/已撤回三条占位")
    void 饼图回退占位() {
        when(instInfoRepository.countGroupByStatusForPieChart(any(), any())).thenReturn(List.of());
        assertThat(service().getPieChartData("u1")).hasSize(3);

        when(instInfoRepository.countGroupByStatusForPieChart(any(), any()))
                .thenThrow(new RuntimeException("boom"));
        List<Map<String, Object>> fallback = service().getPieChartData("u1");
        assertThat(fallback.get(0).get("name")).isEqualTo("进行中");
        assertThat(fallback.get(0).get("status")).isEqualTo(0);
        assertThat(fallback.get(0).get("percentage")).isEqualTo(0.0);
    }

    @Test
    @DisplayName("表单设计统计：totalForms/publishedForms/draftForms=差值、totalFields=0、success=true")
    void 表单设计统计() {
        when(categoryRepository.countNotDeleted()).thenReturn(5L);
        when(categoryRepository.countNotDeletedAndPublished()).thenReturn(2L);

        Map<String, Object> result = service().getFormDesignStats();

        assertThat(result).containsEntry("totalForms", 5L)
                .containsEntry("publishedForms", 2L)
                .containsEntry("draftForms", 3L)
                .containsEntry("totalFields", 0)
                .containsEntry("success", true);
        verify(categoryRepository, times(1)).countNotDeleted();
        verify(categoryRepository, times(1)).countNotDeletedAndPublished();
    }

    @Test
    @DisplayName("表单设计统计：异常时全 0 且 success=false、error=异常消息")
    void 表单设计统计异常() {
        when(categoryRepository.countNotDeleted()).thenThrow(new RuntimeException("no table"));

        Map<String, Object> result = service().getFormDesignStats();

        assertThat(result).containsEntry("totalForms", 0)
                .containsEntry("publishedForms", 0)
                .containsEntry("draftForms", 0)
                .containsEntry("success", false)
                .containsEntry("error", "no table");
    }

    @Test
    @DisplayName("月度工作数据：命中当月行取 started/completed，avgPerDay=started/当月天数，dailyData 逐日")
    void 月度数据命中() {
        when(instInfoRepository.countMonthlyWorkData(any(), any()))
                .thenReturn(List.of(row("month", "2026-02", "started", 30L, "completed", 10L)));

        Map<String, Object> result = service().getMonthlyWorkData(2026, 2);

        assertThat(result).containsEntry("totalStarted", 30L)
                .containsEntry("totalCompleted", 10L)
                .containsEntry("year", 2026)
                .containsEntry("month", 2)
                .containsEntry("success", true);
        assertThat((Double) result.get("avgPerDay")).isEqualTo(30 / 28.0);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> daily = (List<Map<String, Object>>) result.get("dailyData");
        assertThat(daily).hasSize(28);
        assertThat(daily.get(0)).containsOnlyKeys("date", "started", "handled", "completed");
        assertThat(daily.get(0).get("date")).isEqualTo("2026-02-01");
    }

    @Test
    @DisplayName("月度工作数据：缺省年月取当前；无命中行保持三项 0")
    void 月度数据缺省与未命中() {
        when(instInfoRepository.countMonthlyWorkData(any(), any())).thenReturn(List.of());

        Map<String, Object> result = service().getMonthlyWorkData(null, null);

        YearMonth now = YearMonth.now();
        assertThat(result).containsEntry("year", now.getYear())
                .containsEntry("month", now.getMonthValue())
                .containsEntry("totalStarted", 0)
                .containsEntry("totalCompleted", 0)
                .containsEntry("avgPerDay", 0.0)
                .containsEntry("success", true);
    }

    @Test
    @DisplayName("月度工作数据：异常回退空 dailyData、success=false、error=异常消息")
    void 月度数据异常回退() {
        when(instInfoRepository.countMonthlyWorkData(any(), any()))
                .thenThrow(new RuntimeException("db err"));

        Map<String, Object> result = service().getMonthlyWorkData(2026, 1);

        assertThat(result).containsEntry("success", false)
                .containsEntry("error", "db err")
                .containsEntry("totalStarted", 0)
                .containsEntry("avgPerDay", 0.0);
        assertThat((List<?>) result.get("dailyData")).isEmpty();
    }
}
