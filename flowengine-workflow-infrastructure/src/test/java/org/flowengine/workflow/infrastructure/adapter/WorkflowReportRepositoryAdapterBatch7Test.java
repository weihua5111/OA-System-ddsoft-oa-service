package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowReportMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowReportRepositoryAdapter} 委托契约测试
 * （AD-002 第七批，WorkflowReportApplicationService 注入端口化）。
 *
 * <p>钉死：九个聚合查询一律同一查询对象实例原样转交 Mapper（无第二份拷贝映射），
 * 返回值原样透传（含 null），不追加任何条件。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("WorkflowReportRepositoryAdapter 委托契约（第七批）")
@Tag("dev")
class WorkflowReportRepositoryAdapterBatch7Test {

    @Mock
    private WorkflowReportMapper workflowReportMapper;

    @InjectMocks
    private WorkflowReportRepositoryAdapter adapter;

    @Test
    @DisplayName("selectSummary/selectBacklog：同一查询对象原样转交，返回值不做加工")
    void summary与backlog薄委托() {
        WorkflowReportQuery q = new WorkflowReportQuery();
        Map<String, Object> row = Map.of("startedCount", 3L);
        when(workflowReportMapper.selectSummary(q)).thenReturn(row);
        when(workflowReportMapper.selectBacklog(q)).thenReturn(9L);

        assertThat(adapter.selectSummary(q)).isSameAs(row);
        assertThat(adapter.selectBacklog(q)).isEqualTo(9L);
        verify(workflowReportMapper).selectSummary(q);
        verify(workflowReportMapper).selectBacklog(q);
        verifyNoMoreInteractions(workflowReportMapper);
    }

    @Test
    @DisplayName("selectSummary：Mapper 返回 null 时原样透传（空行补零由应用层承载）")
    void summary_null透传() {
        WorkflowReportQuery q = new WorkflowReportQuery();
        when(workflowReportMapper.selectSummary(q)).thenReturn(null);

        assertThat(adapter.selectSummary(q)).isNull();
    }

    @Test
    @DisplayName("selectTrend/selectByCategory/selectByDept：同一查询对象原样转交")
    void 趋势与分组薄委托() {
        WorkflowReportQuery q = new WorkflowReportQuery();
        List<Map<String, Object>> trend = List.of(Map.of("date", "2026-12-01"));
        List<Map<String, Object>> byCategory = List.of(Map.of("procKey", "leaveProcess"));
        List<Map<String, Object>> byDept = List.of(Map.of("deptId", 100L));
        when(workflowReportMapper.selectTrend(q)).thenReturn(trend);
        when(workflowReportMapper.selectByCategory(q)).thenReturn(byCategory);
        when(workflowReportMapper.selectByDept(q)).thenReturn(byDept);

        assertThat(adapter.selectTrend(q)).isSameAs(trend);
        assertThat(adapter.selectByCategory(q)).isSameAs(byCategory);
        assertThat(adapter.selectByDept(q)).isSameAs(byDept);
        verify(workflowReportMapper).selectTrend(q);
        verify(workflowReportMapper).selectByCategory(q);
        verify(workflowReportMapper).selectByDept(q);
        verifyNoMoreInteractions(workflowReportMapper);
    }

    @Test
    @DisplayName("selectDurationDistribution/selectInstances/countInstances/selectForExport：薄委托")
    void 分布与明细薄委托() {
        WorkflowReportQuery q = new WorkflowReportQuery();
        Map<String, Object> buckets = Map.of("lt2h", 4L);
        List<Map<String, Object>> rows = List.of(Map.of("instId", "i-1"));
        List<Map<String, Object>> export = List.of(Map.of("instId", "i-2"));
        when(workflowReportMapper.selectDurationDistribution(q)).thenReturn(buckets);
        when(workflowReportMapper.selectInstances(q)).thenReturn(rows);
        when(workflowReportMapper.countInstances(q)).thenReturn(5L);
        when(workflowReportMapper.selectForExport(q)).thenReturn(export);

        assertThat(adapter.selectDurationDistribution(q)).isSameAs(buckets);
        assertThat(adapter.selectInstances(q)).isSameAs(rows);
        assertThat(adapter.countInstances(q)).isEqualTo(5L);
        assertThat(adapter.selectForExport(q)).isSameAs(export);
        verify(workflowReportMapper).selectDurationDistribution(q);
        verify(workflowReportMapper).selectInstances(q);
        verify(workflowReportMapper).countInstances(q);
        verify(workflowReportMapper).selectForExport(q);
        verifyNoMoreInteractions(workflowReportMapper);
    }
}