package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;
import org.flowengine.oaproject.task.domain.repository.CollabTaskViewStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskViewMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskView 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskViewStorePortImpl implements CollabTaskViewStorePort {

    private final CollabTaskViewMapper mapper;

    @Override
    public CollabTaskView create() {
        return new CollabTaskViewPO();
    }

    @Override
    public CollabTaskView selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskView> selectList(Wrapper<CollabTaskView> queryWrapper) {
        return (List<CollabTaskView>) (List<?>) mapper.selectList((Wrapper<CollabTaskViewPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskView entity) {
        if (entity instanceof CollabTaskViewPO po) {
            return mapper.insert(po);
        }
        CollabTaskViewPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 保持 saveView 返回 getId() 的既有语义（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(CollabTaskView entity) {
        if (entity instanceof CollabTaskViewPO po) {
            return mapper.updateById(po);
        }
        return mapper.updateById(toPo(entity));
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskViewPO toPo(CollabTaskView e) {
        CollabTaskViewPO po = new CollabTaskViewPO();
        po.setId(e.getId());
        po.setUserId(e.getUserId());
        po.setName(e.getName());
        po.setQuery(e.getQuery());
        po.setCreateTime(e.getCreateTime());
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
