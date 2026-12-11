package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.InstHoldUpRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstHoldUpMapper;
import org.springframework.stereotype.Component;

/**
 * {@link InstHoldUpRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link InstHoldUpMapper} 操作 fe_wf_inst_hold_up 表。
 */
@Component
@RequiredArgsConstructor
public class InstHoldUpRepositoryAdapter implements InstHoldUpRepository {

    private final InstHoldUpMapper instHoldUpMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instHoldUpMapper.deleteByInstId(instId);
    }
}