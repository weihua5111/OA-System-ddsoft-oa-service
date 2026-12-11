package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.springframework.stereotype.Component;

/**
 * {@link WfSubscribeRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link WfSubscribeMapper} 操作 fe_wf_subscribe 表。
 * 与 InstSubscribeRepositoryAdapter（fe_wf_inst_subscribe 表）刻意分立，两张表不可互换。
 */
@Component
@RequiredArgsConstructor
public class WfSubscribeRepositoryAdapter implements WfSubscribeRepository {

    private final WfSubscribeMapper wfSubscribeMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return wfSubscribeMapper.deleteByInstId(instId);
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcKey(String procKey) {
        return wfSubscribeMapper.deleteByProcKey(procKey);
    }
}
