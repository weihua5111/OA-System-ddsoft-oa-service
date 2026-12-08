package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskBaseline;
import org.flowengine.oaproject.task.domain.repository.CollabTaskBaselineStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskBaselinePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskBaselineMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskBaseline 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskBaselineStorePortImpl implements CollabTaskBaselineStorePort {

    private final CollabTaskBaselineMapper mapper;

    @Override
    public CollabTaskBaseline create() {
        return new CollabTaskBaselinePO();
    }

    @Override
    public CollabTaskBaseline selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskBaseline> selectList(Wrapper<CollabTaskBaseline> queryWrapper) {
        return (List<CollabTaskBaseline>) (List<?>) mapper.selectList((Wrapper<CollabTaskBaselinePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskBaseline entity) {
        return mapper.insert((CollabTaskBaselinePO) entity);
    }

    @Override
    public int updateById(CollabTaskBaseline entity) {
        return mapper.updateById((CollabTaskBaselinePO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
