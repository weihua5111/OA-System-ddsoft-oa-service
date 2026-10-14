package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.workflow.InstinfoUeditor;
import org.flowengine.workflow.domain.repository.InstinfoUeditorRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstinfoUeditorMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstinfoUeditorPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 文档编辑器内容仓储适配器。
 *
 * <p>20261014-A0-2 第 6 批新增：领域模型 {@link InstinfoUeditor} 与持久化模型
 * {@link InstinfoUeditorPO} 之间手写逐字段互转，通过 {@link InstinfoUeditorMapper} 落库。
 * 不使用反射/BeanUtils，不吞异常，不加 {@code @Primary}。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class InstinfoUeditorRepositoryAdapter implements InstinfoUeditorRepository {

    private final InstinfoUeditorMapper instinfoUeditorMapper;

    @Override
    public InstinfoUeditor findLatestByInstId(String instId, String objectId) {
        return toDomain(instinfoUeditorMapper.selectLatestByInstId(instId, objectId));
    }

    @Override
    public List<InstinfoUeditor> findByInstId(String instId, String objectId) {
        List<InstinfoUeditorPO> poList = instinfoUeditorMapper.selectByInstId(instId, objectId);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(InstinfoUeditorRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public int insert(InstinfoUeditor editor) {
        return instinfoUeditorMapper.insert(toPO(editor));
    }

    /**
     * PO 转领域模型（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditor toDomain(InstinfoUeditorPO po) {
        if (po == null) {
            return null;
        }
        InstinfoUeditor domain = new InstinfoUeditor();
        domain.setId(po.getId());
        domain.setInstId(po.getInstId());
        domain.setObjectId(po.getObjectId());
        domain.setMainKeyId(po.getMainKeyId());
        domain.setEditorType(po.getEditorType());
        domain.setContent(po.getContent());
        domain.setVersion(po.getVersion());
        domain.setCreateBy(po.getCreateBy());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateBy(po.getUpdateBy());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    /**
     * 领域模型转 PO（手写逐字段，禁反射/BeanUtils）。
     */
    private static InstinfoUeditorPO toPO(InstinfoUeditor domain) {
        if (domain == null) {
            return null;
        }
        InstinfoUeditorPO po = new InstinfoUeditorPO();
        po.setId(domain.getId());
        po.setInstId(domain.getInstId());
        po.setObjectId(domain.getObjectId());
        po.setMainKeyId(domain.getMainKeyId());
        po.setEditorType(domain.getEditorType());
        po.setContent(domain.getContent());
        po.setVersion(domain.getVersion());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        return po;
    }
}
