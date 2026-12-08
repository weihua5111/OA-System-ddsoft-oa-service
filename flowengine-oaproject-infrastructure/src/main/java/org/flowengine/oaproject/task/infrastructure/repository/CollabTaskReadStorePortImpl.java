package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskRead;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReadStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReadPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReadMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskRead 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskReadStorePortImpl implements CollabTaskReadStorePort {

    private final CollabTaskReadMapper mapper;

    @Override
    public CollabTaskRead create() {
        return new CollabTaskReadPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTaskRead selectOne(Wrapper<CollabTaskRead> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskReadPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskRead> selectList(Wrapper<CollabTaskRead> queryWrapper) {
        return (List<CollabTaskRead>) (List<?>) mapper.selectList((Wrapper<CollabTaskReadPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public long selectCount(Wrapper<CollabTaskRead> queryWrapper) {
        return mapper.selectCount((Wrapper<CollabTaskReadPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskRead entity) {
        return mapper.insert((CollabTaskReadPO) entity);
    }

    @Override
    public int updateById(CollabTaskRead entity) {
        return mapper.updateById((CollabTaskReadPO) entity);
    }
}
