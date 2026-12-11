package org.flowengine.workflow.infrastructure.workflow.adapter;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.StepInstance;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 步骤实例仓储适配器实现
 * 
 * 开发时间：2026-09-04
 * 更新时间：2026-09-05
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 InstStepMapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class StepInstanceRepositoryAdapter implements StepInstanceRepository {

    private final InstStepMapper instStepMapper;

    @Override
    public StepInstance save(StepInstance stepInstance) {
        InstStepPO po = convertToPO(stepInstance);
        instStepMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public StepInstance update(StepInstance stepInstance) {
        InstStepPO po = convertToPO(stepInstance);
        instStepMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<StepInstance> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        InstStepPO po = instStepMapper.selectById(Long.parseLong(id));
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<StepInstance> findByProcessInstanceId(String processInstanceId) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<InstStepPO> pos = instStepMapper.selectByInstId(processInstanceId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<StepInstance> findByAssignee(String assignee) {
        if (assignee == null || assignee.isBlank()) {
            return List.of();
        }
        List<InstStepPO> pos = instStepMapper.selectList(
                Wrappers.<InstStepPO>lambdaQuery()
                        .eq(InstStepPO::getDealUser, assignee)
        );
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public List<StepInstance> findByProcessInstanceIdAndStatus(String processInstanceId, String status) {
        if (processInstanceId == null || processInstanceId.isBlank()) {
            return List.of();
        }
        List<InstStepPO> pos = instStepMapper.selectByInstId(processInstanceId);
        // 根据 deal_time 是否为空来判断状态
        return pos.stream()
                .filter(po -> {
                    if ("PENDING".equals(status)) {
                        return po.getDealTime() == null;
                    } else if ("COMPLETED".equals(status)) {
                        return po.getDealTime() != null;
                    }
                    return true;
                })
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public void delete(String id) {
        if (id != null && !id.isBlank()) {
            instStepMapper.deleteById(Long.parseLong(id));
        }
    }

    @Override
    public void deleteByProcessInstanceId(String processInstanceId) {
        if (processInstanceId != null && !processInstanceId.isBlank()) {
            instStepMapper.deleteByInstId(processInstanceId);
        }
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第一批：三参原样转交自定义 SQL，返回值不做加工。
     */
    @Override
    public int updatePendingCurhandler(String instId, String stepId, String dealUser) {
        return instStepMapper.updatePendingCurhandler(instId, stepId, dealUser);
    }

    /**
     * {@inheritDoc}
     * <p>AD-002 第二批：三参原样转交自定义 SQL，返回值不做加工。
     */
    @Override
    public int updateDealTime(String instId, String stepId, String dealUser) {
        return instStepMapper.updateDealTime(instId, stepId, dealUser);
    }

    /**
     * PO 转 领域模型
     */
    private StepInstance convertToDomain(InstStepPO po) {
        if (po == null) {
            return null;
        }
        return StepInstance.builder()
                .id(po.getId().toString())
                .processInstanceId(po.getInstId())
                .stepDefinitionId(po.getStepId())
                .stepName(po.getStepName())
                .assignee(po.getDealUser())
                .status(po.getDealTime() == null ? StepInstance.STATUS_PENDING : StepInstance.STATUS_COMPLETED)
                .startTime(po.getReceiveTime())
                .endTime(po.getDealTime())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private InstStepPO convertToPO(StepInstance stepInstance) {
        if (stepInstance == null) {
            return null;
        }
        InstStepPO po = new InstStepPO();
        po.setId(stepInstance.getId() != null ? Long.parseLong(stepInstance.getId()) : null);
        po.setInstId(stepInstance.getProcessInstanceId());
        po.setStepId(stepInstance.getStepDefinitionId());
        po.setStepName(stepInstance.getStepName());
        po.setDealUser(stepInstance.getAssignee());
        po.setReceiveTime(stepInstance.getStartTime());
        po.setDealTime(stepInstance.getEndTime());
        return po;
    }
}
