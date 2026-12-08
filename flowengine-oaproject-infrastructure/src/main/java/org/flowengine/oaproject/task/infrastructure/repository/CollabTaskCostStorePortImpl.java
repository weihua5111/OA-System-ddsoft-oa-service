package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskCost;
import org.flowengine.oaproject.task.domain.repository.CollabTaskCostStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCostPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskCostMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskCost 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskCostStorePortImpl implements CollabTaskCostStorePort {

    private final CollabTaskCostMapper mapper;

    @Override
    public CollabTaskCost create() {
        return new CollabTaskCostPO();
    }

    @Override
    public CollabTaskCost selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskCost> selectList(Wrapper<CollabTaskCost> queryWrapper) {
        return (List<CollabTaskCost>) (List<?>) mapper.selectList((Wrapper<CollabTaskCostPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskCost entity) {
        return mapper.insert((CollabTaskCostPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
