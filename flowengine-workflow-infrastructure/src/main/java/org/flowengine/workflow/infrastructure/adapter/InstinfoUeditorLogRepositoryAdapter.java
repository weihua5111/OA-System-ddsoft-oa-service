package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.InstinfoUeditorLog;
import org.flowengine.workflow.domain.repository.InstinfoUeditorLogRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorLogPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档编辑器审阅记录仓储适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link InstinfoUeditorLog} 与持久化模型
 * {@link InstinfoUeditorLogPO} 之间手写逐字段互转，通过 {@link InstinfoUeditorLogMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstinfoUeditorLogRepositoryAdapter implements InstinfoUeditorLogRepository {

    private final InstinfoUeditorLogMapper instinfoUeditorLogMapper;

    @Override
    public List<InstinfoUeditorLog> findByInstId(String instId) {
        List<InstinfoUeditorLogPO> poList = instinfoUeditorLogMapper.selectByInstId(instId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstinfoUeditorLogRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int insert(InstinfoUeditorLog logEntry) {
        return instinfoUeditorLogMapper.insert(toPO(logEntry));
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditorLog toDomain(InstinfoUeditorLogPO po) {
        if (po == null) {
            return null;
        }
        InstinfoUeditorLog domain = new InstinfoUeditorLog();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setTemplateId(po.getTemplateId());
        domain.setOperationType(po.getOperationType());
        domain.setOperator(po.getOperator());
        domain.setOperateTime(po.getOperateTime());
        domain.setIpAddress(po.getIpAddress());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditorLogPO toPO(InstinfoUeditorLog domain) {
        if (domain == null) {
            return null;
        }
        InstinfoUeditorLogPO po = new InstinfoUeditorLogPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setTemplateId(domain.getTemplateId());
        po.setOperationType(domain.getOperationType());
        po.setOperator(domain.getOperator());
        po.setOperateTime(domain.getOperateTime());
        po.setIpAddress(domain.getIpAddress());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
