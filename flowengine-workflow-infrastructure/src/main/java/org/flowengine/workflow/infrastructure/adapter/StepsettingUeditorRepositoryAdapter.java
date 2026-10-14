package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.StepsettingUeditor;
import org.flowengine.workflow.domain.repository.StepsettingUeditorRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepsettingUeditorMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepsettingUeditorPO;
import org.springframework.stereotype.Component;

/**
 * 编辑器组建设置仓储适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link StepsettingUeditor} 与持久化模型
 * {@link StepsettingUeditorPO} 之间手写逐字段互转，通过 {@link StepsettingUeditorMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class StepsettingUeditorRepositoryAdapter implements StepsettingUeditorRepository {

    private final StepsettingUeditorMapper stepsettingUeditorMapper;

    @Override
    public StepsettingUeditor findByProcIdAndStepId(String procId, String stepId, String formEditorId) {
        return toDomain(stepsettingUeditorMapper.selectByProcIdAndStepId(procId, stepId, formEditorId));
    }

    @Override
    public int insert(StepsettingUeditor setting) {
        return stepsettingUeditorMapper.insert(toPO(setting));
    }

    @Override
    public int updateById(StepsettingUeditor setting) {
        return stepsettingUeditorMapper.updateById(toPO(setting));
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static StepsettingUeditor toDomain(StepsettingUeditorPO po) {
        if (po == null) {
            return null;
        }
        StepsettingUeditor domain = new StepsettingUeditor();
        domain.setId(po.getId());
        domain.setProcId(po.getProcId());
        domain.setStepId(po.getStepId());
        domain.setFormEditorId(po.getFormEditorId());
        domain.setEditorType(po.getEditorType());
        domain.setRequired(po.getRequired());
        domain.setSort(po.getSort());
        domain.setCreateTime(po.getCreateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static StepsettingUeditorPO toPO(StepsettingUeditor domain) {
        if (domain == null) {
            return null;
        }
        StepsettingUeditorPO po = new StepsettingUeditorPO();
        po.setId(domain.getId());
        po.setProcId(domain.getProcId());
        po.setStepId(domain.getStepId());
        po.setFormEditorId(domain.getFormEditorId());
        po.setEditorType(domain.getEditorType());
        po.setRequired(domain.getRequired());
        po.setSort(domain.getSort());
        po.setCreateTime(domain.getCreateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
