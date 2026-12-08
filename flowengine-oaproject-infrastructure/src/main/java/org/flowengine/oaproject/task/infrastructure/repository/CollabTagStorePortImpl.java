package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTag;
import org.flowengine.oaproject.task.domain.repository.CollabTagStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTagPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTagMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTag 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTagStorePortImpl implements CollabTagStorePort {

    private final CollabTagMapper mapper;

    @Override
    public CollabTag create() {
        return new CollabTagPO();
    }

    @Override
    public CollabTag selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTag> selectList(Wrapper<CollabTag> queryWrapper) {
        return (List<CollabTag>) (List<?>) mapper.selectList((Wrapper<CollabTagPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTag entity) {
        return mapper.insert((CollabTagPO) entity);
    }

    @Override
    public int updateById(CollabTag entity) {
        return mapper.updateById((CollabTagPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
