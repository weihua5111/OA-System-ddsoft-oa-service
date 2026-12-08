package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskShareLog;
import org.flowengine.oaproject.task.domain.repository.CollabTaskShareLogStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskShareLogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskShareLogMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskShareLog 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskShareLogStorePortImpl implements CollabTaskShareLogStorePort {

    private final CollabTaskShareLogMapper mapper;

    @Override
    public CollabTaskShareLog create() {
        return new CollabTaskShareLogPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskShareLog> selectList(Wrapper<CollabTaskShareLog> queryWrapper) {
        return (List<CollabTaskShareLog>) (List<?>) mapper.selectList((Wrapper<CollabTaskShareLogPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskShareLog entity) {
        return mapper.insert((CollabTaskShareLogPO) entity);
    }
}
