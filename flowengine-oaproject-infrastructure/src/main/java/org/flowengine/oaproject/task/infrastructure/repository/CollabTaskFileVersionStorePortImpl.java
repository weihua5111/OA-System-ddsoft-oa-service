package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskFileVersion;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFileVersionStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFileVersionPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFileVersionMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskFileVersion 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFileVersionStorePortImpl implements CollabTaskFileVersionStorePort {

    private final CollabTaskFileVersionMapper mapper;

    @Override
    public CollabTaskFileVersion create() {
        return new CollabTaskFileVersionPO();
    }

    @Override
    public CollabTaskFileVersion selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskFileVersion> selectList(Wrapper<CollabTaskFileVersion> queryWrapper) {
        return (List<CollabTaskFileVersion>) (List<?>) mapper.selectList((Wrapper<CollabTaskFileVersionPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskFileVersion entity) {
        return mapper.insert((CollabTaskFileVersionPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
