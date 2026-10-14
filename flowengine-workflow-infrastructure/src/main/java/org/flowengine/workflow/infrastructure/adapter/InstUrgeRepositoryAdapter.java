package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.springframework.stereotype.Component;

/**
 * 流程催办仓储适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link InstUrge} 与持久化模型 {@link InstUrgePO}
 * 之间手写逐字段互转，通过 {@link InstUrgeMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstUrgeRepositoryAdapter implements InstUrgeRepository {

    private final InstUrgeMapper instUrgeMapper;

    @Override
    public int insert(InstUrge urge) {
        return instUrgeMapper.insert(toPO(urge));
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstUrgePO toPO(InstUrge domain) {
        if (domain == null) {
            return null;
        }
        InstUrgePO po = new InstUrgePO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setStepId(domain.getStepId());
        po.setStepName(domain.getStepName());
        po.setFromUserId(domain.getFromUserId());
        po.setToUserId(domain.getToUserId());
        po.setUserIds(domain.getUserIds());
        po.setMessage(domain.getMessage());
        po.setOperator(domain.getOperator());
        po.setUrgeTime(domain.getUrgeTime());
        po.setCreateTime(domain.getCreateTime());
        po.setTaskId(domain.getTaskId());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
