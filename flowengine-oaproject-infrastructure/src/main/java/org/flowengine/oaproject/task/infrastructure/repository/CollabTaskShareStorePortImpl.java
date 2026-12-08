package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskShare;
import org.flowengine.oaproject.task.domain.repository.CollabTaskShareStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSharePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskShareMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskShare 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskShareStorePortImpl implements CollabTaskShareStorePort {

    private final CollabTaskShareMapper mapper;

    @Override
    public CollabTaskShare create() {
        return new CollabTaskSharePO();
    }

    @Override
    public CollabTaskShare selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTaskShare selectOne(Wrapper<CollabTaskShare> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskSharePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskShare> selectList(Wrapper<CollabTaskShare> queryWrapper) {
        return (List<CollabTaskShare>) (List<?>) mapper.selectList((Wrapper<CollabTaskSharePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskShare entity) {
        return mapper.insert((CollabTaskSharePO) entity);
    }

    @Override
    public int updateById(CollabTaskShare entity) {
        return mapper.updateById((CollabTaskSharePO) entity);
    }
}
