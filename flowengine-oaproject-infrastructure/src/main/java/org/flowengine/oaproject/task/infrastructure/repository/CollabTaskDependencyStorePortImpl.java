package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskDependency;
import org.flowengine.oaproject.task.domain.repository.CollabTaskDependencyStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskDependencyPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskDependencyMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskDependency 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskDependencyStorePortImpl implements CollabTaskDependencyStorePort {

    private final CollabTaskDependencyMapper mapper;

    @Override
    public CollabTaskDependency create() {
        return new CollabTaskDependencyPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskDependency> selectList(Wrapper<CollabTaskDependency> queryWrapper) {
        return (List<CollabTaskDependency>) (List<?>) mapper.selectList((Wrapper<CollabTaskDependencyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public long selectCount(Wrapper<CollabTaskDependency> queryWrapper) {
        return mapper.selectCount((Wrapper<CollabTaskDependencyPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskDependency entity) {
        return mapper.insert((CollabTaskDependencyPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskDependency> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskDependencyPO>) (Wrapper<?>) queryWrapper);
    }
}
