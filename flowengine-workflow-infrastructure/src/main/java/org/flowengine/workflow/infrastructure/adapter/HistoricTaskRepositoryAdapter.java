package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.HistoricTaskRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.HistoricTaskMapper;
import org.springframework.stereotype.Component;

/**
 * {@link HistoricTaskRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link HistoricTaskMapper} 操作 fe_wf_historic_task 表。
 */
@Component
@RequiredArgsConstructor
public class HistoricTaskRepositoryAdapter implements HistoricTaskRepository {

    private final HistoricTaskMapper historicTaskMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return historicTaskMapper.deleteByInstId(instId);
    }
}