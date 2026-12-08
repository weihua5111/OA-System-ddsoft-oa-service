package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskForm;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFormStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFormPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFormMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskForm 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFormStorePortImpl implements CollabTaskFormStorePort {

    private final CollabTaskFormMapper mapper;

    @Override
    public CollabTaskForm create() {
        return new CollabTaskFormPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabTaskForm selectOne(Wrapper<CollabTaskForm> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabTaskFormPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskForm> selectList(Wrapper<CollabTaskForm> queryWrapper) {
        return (List<CollabTaskForm>) (List<?>) mapper.selectList((Wrapper<CollabTaskFormPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskForm entity) {
        return mapper.insert((CollabTaskFormPO) entity);
    }

    @Override
    public int updateById(CollabTaskForm entity) {
        return mapper.updateById((CollabTaskFormPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
