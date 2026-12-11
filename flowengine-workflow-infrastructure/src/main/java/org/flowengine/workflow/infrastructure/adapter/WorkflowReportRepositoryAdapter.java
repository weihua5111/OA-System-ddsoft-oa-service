package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.report.WorkflowReportQuery;
import org.flowengine.workflow.domain.repository.WorkflowReportRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowReportMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link WorkflowReportRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第七批（WorkflowReportApplicationService 注入端口化）新增。
 * 九个聚合查询一律单参原样转交 {@link WorkflowReportMapper}，
 * 查询对象为同一实例直达 MyBatis（无第二份拷贝映射），返回值不做加工。
 * SQL 口径全部由 Mapper XML 承载，本适配器不改任何条件。
 */
@Component
@RequiredArgsConstructor
public class WorkflowReportRepositoryAdapter implements WorkflowReportRepository {

    private final WorkflowReportMapper workflowReportMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> selectSummary(WorkflowReportQuery q) {
        return workflowReportMapper.selectSummary(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long selectBacklog(WorkflowReportQuery q) {
        return workflowReportMapper.selectBacklog(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> selectTrend(WorkflowReportQuery q) {
        return workflowReportMapper.selectTrend(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> selectByCategory(WorkflowReportQuery q) {
        return workflowReportMapper.selectByCategory(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> selectByDept(WorkflowReportQuery q) {
        return workflowReportMapper.selectByDept(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public Map<String, Object> selectDurationDistribution(WorkflowReportQuery q) {
        return workflowReportMapper.selectDurationDistribution(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> selectInstances(WorkflowReportQuery q) {
        return workflowReportMapper.selectInstances(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public long countInstances(WorkflowReportQuery q) {
        return workflowReportMapper.countInstances(q);
    }

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public List<Map<String, Object>> selectForExport(WorkflowReportQuery q) {
        return workflowReportMapper.selectForExport(q);
    }
}