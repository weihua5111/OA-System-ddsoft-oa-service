package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.step.StepTimeoutFired;
import org.flowengine.workflow.domain.repository.StepTimeoutFiredRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepTimeoutFiredMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepTimeoutFiredPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 步骤超时触发记录仓储适配器（AD-002 第十二批）。
 * <p>
 * 自定义 SQL（候选扫描与 ON CONFLICT 抢占）原样转交 {@link StepTimeoutFiredMapper}，
 * 六字段逐字段转换，行为与迁移前 application 直连 Mapper 完全一致。
 */
@Component
@RequiredArgsConstructor
public class StepTimeoutFiredRepositoryAdapter implements StepTimeoutFiredRepository {

    private final StepTimeoutFiredMapper stepTimeoutFiredMapper;

    @Override
    public List<StepTimeoutFired> findTimeoutCandidates() {
        List<StepTimeoutFiredPO> rows = stepTimeoutFiredMapper.selectTimeoutCandidates();
        if (rows == null) {
            return List.of();
        }
        return rows.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public int insertIfAbsent(String instId, String stepId) {
        return stepTimeoutFiredMapper.insertIfAbsent(instId, stepId);
    }

    /** PO→领域模型：instId/stepId/stepName/receiveTime/limitTime/firedAt 六字段全量平移。 */
    private StepTimeoutFired toDomain(StepTimeoutFiredPO po) {
        if (po == null) {
            return null;
        }
        StepTimeoutFired fired = new StepTimeoutFired();
        fired.setInstId(po.getInstId());
        fired.setStepId(po.getStepId());
        fired.setStepName(po.getStepName());
        fired.setReceiveTime(po.getReceiveTime());
        fired.setLimitTime(po.getLimitTime());
        fired.setFiredAt(po.getFiredAt());
        return fired;
    }
}
