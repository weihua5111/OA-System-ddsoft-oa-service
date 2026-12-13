package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 流程退回记录仓储适配器（AD-002 第二批，ProcessRejectApplicationService 注入端口化）。
 *
 * <p>领域模型 {@link InstBack} 与持久化模型 {@link InstBackPO} 之间手写逐字段互转，
 * 通过 {@link InstBackMapper} 取数。不使用反射/BeanUtils，不吞异常，
 * 取数口径由 Mapper 既有方法逐字承载。
 *
 * <p>薄委托约束：不判空兜底（null 列表原样返回 null）、不追加过滤条件、不改排序。
 */
@Component
@RequiredArgsConstructor
public class InstBackRepositoryAdapter implements InstBackRepository {

    private final InstBackMapper instBackMapper;

    @Override
    public List<InstBack> findByInstId(String instId) {
        List<InstBackPO> pos = instBackMapper.selectByInstId(instId);
        if (pos == null) {
            return null;
        }
        return pos.stream().map(InstBackRepositoryAdapter::convertToDomain).collect(Collectors.toList());
    }

    private static InstBack convertToDomain(InstBackPO po) {
        if (po == null) {
            return null;
        }
        InstBack domain = new InstBack();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setFromStepId(po.getFromStepId());
        domain.setFromStepName(po.getFromStepName());
        domain.setFromUserId(po.getFromUserId());
        domain.setToStepId(po.getToStepId());
        domain.setToStepName(po.getToStepName());
        domain.setToUserId(po.getToUserId());
        domain.setBackTime(po.getBackTime());
        domain.setToTaskId(po.getToTaskId());
        domain.setOpinion(po.getOpinion());
        domain.setBackType(po.getBackType());
        domain.setFromUserName(po.getFromUserName());
        domain.setToUserName(po.getToUserName());
        domain.setCreateTime(po.getCreateTime());
        return domain;
    }

    // ==================== AD-002 第五批新增（ProcessInstancePurgeService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工。 */
    @Override
    public int deleteByInstId(String instId) {
        return instBackMapper.deleteByInstId(instId);
    }

    // ==================== AD-002 第十三批新增（ProcessOperationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 领域模型逐字段转 PO 后原样转交 BaseMapper insert，返回行数不加工。 */
    @Override
    public int insert(InstBack back) {
        return instBackMapper.insert(toPO(back));
    }

    /**
     * 领域模型转 PO（手写逐字段，与 {@link #convertToDomain} 严格对称，禁反射/BeanUtils）。
     */
    private static InstBackPO toPO(InstBack domain) {
        if (domain == null) {
            return null;
        }
        InstBackPO po = new InstBackPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setFromStepId(domain.getFromStepId());
        po.setFromStepName(domain.getFromStepName());
        po.setFromUserId(domain.getFromUserId());
        po.setToStepId(domain.getToStepId());
        po.setToStepName(domain.getToStepName());
        po.setToUserId(domain.getToUserId());
        po.setBackTime(domain.getBackTime());
        po.setToTaskId(domain.getToTaskId());
        po.setOpinion(domain.getOpinion());
        po.setBackType(domain.getBackType());
        po.setFromUserName(domain.getFromUserName());
        po.setToUserName(domain.getToUserName());
        po.setCreateTime(domain.getCreateTime());
        return po;
    }
}