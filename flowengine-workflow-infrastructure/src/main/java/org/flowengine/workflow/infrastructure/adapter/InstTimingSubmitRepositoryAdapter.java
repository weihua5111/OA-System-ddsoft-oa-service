package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstTimingSubmit;
import org.flowengine.workflow.domain.repository.InstTimingSubmitRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程实例定时提交仓储适配器（DDD Infrastructure 层）
 * <p>
 * 将 InstTimingSubmitPO 转换为领域模型 InstTimingSubmit，
 * 通过 InstTimingSubmitMapper 操作 fe_wf_timing_submit 表。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstTimingSubmitRepositoryAdapter implements InstTimingSubmitRepository {

    private final InstTimingSubmitMapper instTimingSubmitMapper;

    @Override
    public List<InstTimingSubmit> findByInstId(String instId) {
        return toDomainList(instTimingSubmitMapper.selectByInstId(instId));
    }

    @Override
    public int deleteByInstId(String instId) {
        return instTimingSubmitMapper.deleteByInstId(instId);
    }

    @Override
    public int cancelByInstId(String instId) {
        return instTimingSubmitMapper.cancelByInstId(instId);
    }

    @Override
    public List<InstTimingSubmit> findPendingSubmit() {
        return toDomainList(instTimingSubmitMapper.selectPendingSubmit());
    }

    /**
     * PO 列表转领域模型列表。
     */
    private List<InstTimingSubmit> toDomainList(List<InstTimingSubmitPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstTimingSubmitRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型（逐字段，禁反射/BeanUtils）。
     */
    private static InstTimingSubmit toDomain(InstTimingSubmitPO po) {
        if (po == null) {
            return null;
        }
        return InstTimingSubmit.builder()
                .id(po.getId())
                .instId(po.getInstId())
                .procId(po.getProcId())
                .stepId(po.getStepId())
                .stepInstanceId(po.getStepInstanceId())
                .submitTime(po.getSubmitTime())
                .taskId(po.getTaskId())
                .submitUser(po.getSubmitUser())
                .status(po.getStatus())
                .formData(po.getFormData())
                .remark(po.getRemark())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }
}
