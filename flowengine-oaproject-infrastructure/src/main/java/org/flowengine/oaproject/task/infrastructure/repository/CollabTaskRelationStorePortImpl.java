package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskRelation;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRelationStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRelationPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRelationMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskRelation 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskRelationStorePortImpl implements CollabTaskRelationStorePort {

    private final CollabTaskRelationMapper mapper;

    @Override
    public CollabTaskRelation create() {
        return new CollabTaskRelationPO();
    }

    @Override
    public CollabTaskRelation selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskRelation> selectList(Wrapper<CollabTaskRelation> queryWrapper) {
        return (List<CollabTaskRelation>) (List<?>) mapper.selectList((Wrapper<CollabTaskRelationPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskRelation entity) {
        return mapper.insert((CollabTaskRelationPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
