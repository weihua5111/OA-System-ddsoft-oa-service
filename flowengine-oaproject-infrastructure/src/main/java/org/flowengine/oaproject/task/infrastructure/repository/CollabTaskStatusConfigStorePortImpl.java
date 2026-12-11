package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStatusConfigStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskStatusConfigPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskStatusConfigMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskStatusConfig 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskStatusConfigStorePortImpl implements CollabTaskStatusConfigStorePort {

    private final CollabTaskStatusConfigMapper mapper;

    @Override
    public CollabTaskStatusConfig create() {
        return new CollabTaskStatusConfigPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskStatusConfig> selectList(Wrapper<CollabTaskStatusConfig> queryWrapper) {
        return (List<CollabTaskStatusConfig>) (List<?>) mapper.selectList((Wrapper<CollabTaskStatusConfigPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskStatusConfig entity) {
        if (entity instanceof CollabTaskStatusConfigPO po) {
            return mapper.insert(po);
        }
        CollabTaskStatusConfigPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 与 PO 直通路径的可观察行为保持一致（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskStatusConfigPO toPo(CollabTaskStatusConfig e) {
        CollabTaskStatusConfigPO po = new CollabTaskStatusConfigPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setStatusCode(e.getStatusCode());
        po.setStatusName(e.getStatusName());
        po.setSortOrder(e.getSortOrder());
        po.setTransitions(e.getTransitions());
        po.setEnabled(e.getEnabled());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setUpdateBy(e.getUpdateBy());
        po.setUpdateTime(e.getUpdateTime());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        return po;
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskStatusConfig> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskStatusConfigPO>) (Wrapper<?>) queryWrapper);
    }
}
