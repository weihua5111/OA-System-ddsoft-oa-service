package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.InstinfoUeditorStamp;
import org.flowengine.workflow.domain.repository.InstinfoUeditorStampRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorStampMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorStampPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档编辑器印章仓储适配器。
 *
 * <p> 第 6 批新增：领域模型 {@link InstinfoUeditorStamp} 与持久化模型
 * {@link InstinfoUeditorStampPO} 之间手写逐字段互转，通过
 * {@link InstinfoUeditorStampMapper} 落库。不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 */
@Component
@RequiredArgsConstructor
public class InstinfoUeditorStampRepositoryAdapter implements InstinfoUeditorStampRepository {

    private final InstinfoUeditorStampMapper instinfoUeditorStampMapper;

    @Override
    public List<InstinfoUeditorStamp> findByInstId(String instId) {
        List<InstinfoUeditorStampPO> poList = instinfoUeditorStampMapper.selectByInstId(instId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstinfoUeditorStampRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<InstinfoUeditorStamp> findByInstIdAndStepId(String instId, String stepId) {
        List<InstinfoUeditorStampPO> poList = instinfoUeditorStampMapper.selectByInstIdAndStepId(instId, stepId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstinfoUeditorStampRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int insert(InstinfoUeditorStamp stamp) {
        return instinfoUeditorStampMapper.insert(toPO(stamp));
    }

    @Override
    public int deleteByStampId(Long id) {
        return instinfoUeditorStampMapper.deleteById(id);
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditorStamp toDomain(InstinfoUeditorStampPO po) {
        if (po == null) {
            return null;
        }
        InstinfoUeditorStamp domain = new InstinfoUeditorStamp();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setStepId(po.getStepId());
        domain.setObjectId(po.getObjectId());
        domain.setMainKeyId(po.getMainKeyId());
        domain.setStampType(po.getStampType());
        domain.setStampUrl(po.getStampUrl());
        domain.setPositionX(po.getPositionX());
        domain.setPositionY(po.getPositionY());
        domain.setWidth(po.getWidth());
        domain.setHeight(po.getHeight());
        domain.setRotation(po.getRotation());
        domain.setSigner(po.getSigner());
        domain.setSignTime(po.getSignTime());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditorStampPO toPO(InstinfoUeditorStamp domain) {
        if (domain == null) {
            return null;
        }
        InstinfoUeditorStampPO po = new InstinfoUeditorStampPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setStepId(domain.getStepId());
        po.setObjectId(domain.getObjectId());
        po.setMainKeyId(domain.getMainKeyId());
        po.setStampType(domain.getStampType());
        po.setStampUrl(domain.getStampUrl());
        po.setPositionX(domain.getPositionX());
        po.setPositionY(domain.getPositionY());
        po.setWidth(domain.getWidth());
        po.setHeight(domain.getHeight());
        po.setRotation(domain.getRotation());
        po.setSigner(domain.getSigner());
        po.setSignTime(domain.getSignTime());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instinfoUeditorStampMapper.deleteByInstId(instId);
    }
}
