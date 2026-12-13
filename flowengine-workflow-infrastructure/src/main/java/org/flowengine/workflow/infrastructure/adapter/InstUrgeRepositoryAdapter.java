package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstUrge;
import org.flowengine.workflow.domain.repository.InstUrgeRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程催办仓储适配器。
 *
 * <p> 第 6 批新增：领域模型 {@link InstUrge} 与持久化模型 {@link InstUrgePO}
 * 之间手写逐字段互转，通过 {@link InstUrgeMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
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
     * 按实例查询催办记录。
     * <p>Mapper 侧 {@code selectByInstId} 已带 @TableLogic 逻辑删除条件，此处不做二次过滤。
     */
    @Override
    public List<InstUrge> findByInstId(String instId) {
        List<InstUrgePO> pos = instUrgeMapper.selectByInstId(instId);
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(InstUrgeRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /**
     * 按用户查询催办记录。
     * <p>第十三批：等价替换 ProcessOperationService.getMyUrge 的 selectByUserId 直连。
     * Mapper 侧 {@code selectByUserId} 口径原样转交；null 列表按 {@link #findByInstId} 同口径返回空列表。
     */
    @Override
    public List<InstUrge> findByUserId(String userId) {
        List<InstUrgePO> pos = instUrgeMapper.selectByUserId(userId);
        if (pos == null) {
            return List.of();
        }
        return pos.stream().map(InstUrgeRepositoryAdapter::toDomain).collect(Collectors.toList());
    }

    /** {@inheritDoc} 单参原样转交自定义 SQL，返回值不做加工（第十批新增）。 */
    @Override
    public int countByToUserId(String userId) {
        return instUrgeMapper.countByToUserId(userId);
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

    /**
     * PO 转领域模型（手写逐字段，与 {@link #toPO} 严格对称）。
     */
    private static InstUrge toDomain(InstUrgePO po) {
        if (po == null) {
            return null;
        }
        InstUrge domain = new InstUrge();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setStepId(po.getStepId());
        domain.setStepName(po.getStepName());
        domain.setFromUserId(po.getFromUserId());
        domain.setToUserId(po.getToUserId());
        domain.setUserIds(po.getUserIds());
        domain.setMessage(po.getMessage());
        domain.setOperator(po.getOperator());
        domain.setUrgeTime(po.getUrgeTime());
        domain.setCreateTime(po.getCreateTime());
        domain.setTaskId(po.getTaskId());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }
}
