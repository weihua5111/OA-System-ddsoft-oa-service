package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfUrgeRecordMapper;
import org.springframework.stereotype.Component;

/**
 * {@link WfUrgeRecordRepository} 的 infrastructure 实现（薄委托）。
 *
 * <p>AD-002 第五批（ProcessInstancePurgeService 注入端口化）新增。
 * 通过 {@link WfUrgeRecordMapper} 操作 fe_wf_urge_record 表。
 * 与 InstUrgeRepositoryAdapter（fe_wf_inst_urge 表）刻意分立，两张表不可互换。
 */
@Component
@RequiredArgsConstructor
public class WfUrgeRecordRepositoryAdapter implements WfUrgeRecordRepository {

    private final WfUrgeRecordMapper wfUrgeRecordMapper;

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return wfUrgeRecordMapper.deleteByInstId(instId);
    }
}