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
        return mapper.insert((CollabTaskStatusConfigPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskStatusConfig> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskStatusConfigPO>) (Wrapper<?>) queryWrapper);
    }
}
