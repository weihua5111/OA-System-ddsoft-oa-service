package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;
import org.flowengine.oaproject.task.domain.repository.CollabTaskViewStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskViewPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskViewMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskView 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskViewStorePortImpl implements CollabTaskViewStorePort {

    private final CollabTaskViewMapper mapper;

    @Override
    public CollabTaskView create() {
        return new CollabTaskViewPO();
    }

    @Override
    public CollabTaskView selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskView> selectList(Wrapper<CollabTaskView> queryWrapper) {
        return (List<CollabTaskView>) (List<?>) mapper.selectList((Wrapper<CollabTaskViewPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskView entity) {
        return mapper.insert((CollabTaskViewPO) entity);
    }

    @Override
    public int updateById(CollabTaskView entity) {
        return mapper.updateById((CollabTaskViewPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
