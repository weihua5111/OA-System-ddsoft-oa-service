package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.springframework.stereotype.Component;

/**
 * {@link ProcOpinionRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link ProcOpinionMapper} 操作 fe_wf_opinion 表（ProcOpinion 列集）。
 * 与 OpinionRepositoryAdapter（OpinionMapper 列集）刻意分立，两者 SQL 绑定不可互换。
 */
@Component
@RequiredArgsConstructor
public class ProcOpinionRepositoryAdapter implements ProcOpinionRepository {

    private final ProcOpinionMapper procOpinionMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return procOpinionMapper.deleteByInstId(instId);
    }
}