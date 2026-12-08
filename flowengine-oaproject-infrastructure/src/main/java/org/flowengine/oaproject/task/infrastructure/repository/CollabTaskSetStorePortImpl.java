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
        return mapper.insert((CollabTaskSetPO) entity);
    }

    @Override
    public int updateById(CollabTaskSet entity) {
        return mapper.updateById((CollabTaskSetPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
