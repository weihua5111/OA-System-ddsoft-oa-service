package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskSet;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSetStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSetPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSetMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskSet 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskSetStorePortImpl implements CollabTaskSetStorePort {

    private final CollabTaskSetMapper mapper;

    @Override
    public CollabTaskSet create() {
        return new CollabTaskSetPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskSet> selectList(Wrapper<CollabTaskSet> queryWrapper) {
        return (List<CollabTaskSet>) (List<?>) mapper.selectList((Wrapper<CollabTaskSetPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskSet entity) {
        if (entity instanceof CollabTaskSetPO po) {
            return mapper.insert(po);
        }
        CollabTaskSetPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 保持 saveSet 返回 getId() 的既有语义（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(CollabTaskSet entity) {
        if (entity instanceof CollabTaskSetPO po) {
            return mapper.updateById(po);
        }
        return mapper.updateById(toPo(entity));
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskSetPO toPo(CollabTaskSet e) {
        CollabTaskSetPO po = new CollabTaskSetPO();
        po.setId(e.getId());
        po.setProjectId(e.getProjectId());
        po.setName(e.getName());
        po.setSortOrder(e.getSortOrder());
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
