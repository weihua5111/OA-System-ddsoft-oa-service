package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.MonitorStat;
import org.flowengine.workflow.domain.model.value.WorkflowPageResult;
import org.flowengine.workflow.domain.repository.MonitorStatRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.MonitorStatMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.MonitorStatPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程监控统计仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 MonitorStatPO 转换为领域模型 MonitorStat，通过 MonitorStatMapper 操作 fe_wf_monitor_stat 表。
 * Wrapper 构建逐条对应迁移前 ProcessMonitorStatService 各调用点的条件。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class MonitorStatRepositoryAdapter implements MonitorStatRepository {

    private final MonitorStatMapper monitorStatMapper;

    @Override
    public WorkflowPageResult<MonitorStat> queryPage(String procDefKey, String statDate, String startDate,
                                                     String endDate, int pageNum, int pageSize) {
        LambdaQueryWrapper<MonitorStatPO> wrapper = new LambdaQueryWrapper<>();

        if (procDefKey != null && !procDefKey.isBlank()) {
            wrapper.eq(MonitorStatPO::getProcDefKey, procDefKey);
        }
        if (statDate != null && !statDate.isBlank()) {
            wrapper.eq(MonitorStatPO::getStatDate, statDate);
        }
        if (startDate != null && !startDate.isBlank()) {
            wrapper.ge(MonitorStatPO::getStatDate, startDate);
        }
        if (endDate != null && !endDate.isBlank()) {
            wrapper.le(MonitorStatPO::getStatDate, endDate);
        }

        wrapper.orderByDesc(MonitorStatPO::getStatDate);

        Page<MonitorStatPO> page = monitorStatMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return WorkflowPageResult.of(toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<MonitorStat> findByStatDate(String statDate) {
        return toDomainList(monitorStatMapper.selectByStatDate(statDate));
    }

    @Override
    public List<MonitorStat> findByProcDefKey(String procDefKey) {
        return toDomainList(monitorStatMapper.selectByProcDefKey(procDefKey));
    }

    @Override
    public List<MonitorStat> findByDateRange(String startDate, String endDate) {
        return toDomainList(monitorStatMapper.selectByDateRange(startDate, endDate));
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<MonitorStat> toDomainList(List<MonitorStatPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(MonitorStatRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static MonitorStat toDomain(MonitorStatPO po) {
        if (po == null) {
            return null;
        }
        return MonitorStat.builder()
                .id(po.getId())
                .statDate(po.getStatDate())
                .procDefKey(po.getProcDefKey())
                .procDefName(po.getProcDefName())
                .startCount(po.getStartCount())
                .completeCount(po.getCompleteCount())
                .runningCount(po.getRunningCount())
                .rejectCount(po.getRejectCount())
                .cancelCount(po.getCancelCount())
                .avgDuration(po.getAvgDuration())
                .totalDuration(po.getTotalDuration())
                .handleCount(po.getHandleCount())
                .tenantId(po.getTenantId())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }
}
