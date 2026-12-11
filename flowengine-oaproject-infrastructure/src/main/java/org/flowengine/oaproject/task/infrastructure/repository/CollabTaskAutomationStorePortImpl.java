package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomation;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAutomationStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAutomation 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAutomationStorePortImpl implements CollabTaskAutomationStorePort {

    private final CollabTaskAutomationMapper mapper;

    @Override
    public CollabTaskAutomation create() {
        return new CollabTaskAutomationPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAutomation> selectList(Wrapper<CollabTaskAutomation> queryWrapper) {
        return (List<CollabTaskAutomation>) (List<?>) mapper.selectList((Wrapper<CollabTaskAutomationPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAutomation entity) {
        if (entity instanceof CollabTaskAutomationPO po) {
            return mapper.insert(po);
        }
        CollabTaskAutomationPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 保持 save 返回 getId() 的既有语义（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(CollabTaskAutomation entity) {
        if (entity instanceof CollabTaskAutomationPO po) {
            return mapper.updateById(po);
        }
        return mapper.updateById(toPo(entity));
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskAutomationPO toPo(CollabTaskAutomation e) {
        CollabTaskAutomationPO po = new CollabTaskAutomationPO();
        po.setId(e.getId());
        po.setName(e.getName());
        po.setProjectId(e.getProjectId());
        po.setTriggerType(e.getTriggerType());
        po.setActionType(e.getActionType());
        po.setEnabled(e.getEnabled());
        po.setTriggerConfig(e.getTriggerConfig());
        po.setActionConfig(e.getActionConfig());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        return po;
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
