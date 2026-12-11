package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFormStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFormMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskForm 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFormStorePortImpl implements CollabTaskFormStorePort {

    private final CollabTaskFormMapper mapper;

    @Override
    public CollabTaskForm create() {
        return new CollabTaskFormPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTaskForm selectOne(Wrapper<CollabTaskForm> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskFormPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskForm> selectList(Wrapper<CollabTaskForm> queryWrapper) {
        return (List<CollabTaskForm>) (List<?>) mapper.selectList((Wrapper<CollabTaskFormPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskForm entity) {
        if (entity instanceof CollabTaskFormPO po) {
            return mapper.insert(po);
        }
        CollabTaskFormPO po = toPo(entity);
        int rows = mapper.insert(po);
        // IdType.AUTO 自增主键由 MP 回填到落库 PO；回写调用方实例，
        // 保持 saveForm 返回 getId() 的既有语义（api DTO 绑定路径）。
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(CollabTaskForm entity) {
        if (entity instanceof CollabTaskFormPO po) {
            return mapper.updateById(po);
        }
        return mapper.updateById(toPo(entity));
    }

    /** 非 PO 领域实例 → PO 全字段拷贝（字段集与 domain 接口一一对应，无丢字段） */
    private static CollabTaskFormPO toPo(CollabTaskForm e) {
        CollabTaskFormPO po = new CollabTaskFormPO();
        po.setId(e.getId());
        po.setName(e.getName());
        po.setToken(e.getToken());
        po.setProjectId(e.getProjectId());
        po.setEnabled(e.getEnabled());
        po.setFieldMapping(e.getFieldMapping());
        po.setCreateBy(e.getCreateBy());
        po.setCreateTime(e.getCreateTime());
        po.setDelFlag(e.getDelFlag());
        po.setTenantId(e.getTenantId());
        return po;
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
