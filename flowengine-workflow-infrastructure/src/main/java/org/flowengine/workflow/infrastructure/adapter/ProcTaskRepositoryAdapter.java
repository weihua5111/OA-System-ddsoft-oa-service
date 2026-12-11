package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.ProcTaskRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.springframework.stereotype.Component;

/**
 * 流程任务清理仓储适配器（AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>薄委托：自定义 SQL 原样转交 {@link ProcTaskMapper}，不判空、不吞异常、不改返回值语义。
 * 与 TaskRepositoryImpl（落 TaskMapper/TaskPO 列集）刻意分立，见端口 javadoc。
 */
@Component
@RequiredArgsConstructor
public class ProcTaskRepositoryAdapter implements ProcTaskRepository {

    private final ProcTaskMapper procTaskMapper;

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return procTaskMapper.deleteByProcKey(procKey);
    }
}