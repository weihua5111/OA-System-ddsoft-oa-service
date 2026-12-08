package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskLog;
import org.flowengine.oaproject.task.domain.repository.CollabTaskLogStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskLogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskLogMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskLog 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskLogStorePortImpl implements CollabTaskLogStorePort {

    private final CollabTaskLogMapper mapper;

    @Override
    public CollabTaskLog create() {
        return new CollabTaskLogPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskLog> selectList(Wrapper<CollabTaskLog> queryWrapper) {
        return (List<CollabTaskLog>) (List<?>) mapper.selectList((Wrapper<CollabTaskLogPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <E extends IPage<CollabTaskLog>> E selectPage(E page, Wrapper<CollabTaskLog> queryWrapper) {
        return (E) (Object) mapper.selectPage((IPage<CollabTaskLogPO>) (IPage<?>) page, (Wrapper<CollabTaskLogPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskLog entity) {
        return mapper.insert((CollabTaskLogPO) entity);
    }
}
