package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskWorklog;
import org.flowengine.oaproject.task.domain.repository.CollabTaskWorklogStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskWorklogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskWorklogMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskWorklog 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskWorklogStorePortImpl implements CollabTaskWorklogStorePort {

    private final CollabTaskWorklogMapper mapper;

    @Override
    public CollabTaskWorklog create() {
        return new CollabTaskWorklogPO();
    }

    @Override
    public CollabTaskWorklog selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskWorklog> selectList(Wrapper<CollabTaskWorklog> queryWrapper) {
        return (List<CollabTaskWorklog>) (List<?>) mapper.selectList((Wrapper<CollabTaskWorklogPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskWorklog entity) {
        return mapper.insert((CollabTaskWorklogPO) entity);
    }

    @Override
    public int updateById(CollabTaskWorklog entity) {
        return mapper.updateById((CollabTaskWorklogPO) entity);
    }
}
