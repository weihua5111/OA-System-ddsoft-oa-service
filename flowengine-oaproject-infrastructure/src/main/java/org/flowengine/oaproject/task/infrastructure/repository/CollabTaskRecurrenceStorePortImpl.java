package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskRecurrence;
import org.flowengine.oaproject.task.domain.repository.CollabTaskRecurrenceStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRecurrencePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRecurrenceMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskRecurrence 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskRecurrenceStorePortImpl implements CollabTaskRecurrenceStorePort {

    private final CollabTaskRecurrenceMapper mapper;

    @Override
    public CollabTaskRecurrence create() {
        return new CollabTaskRecurrencePO();
    }

    @Override
    public CollabTaskRecurrence selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskRecurrence> selectList(Wrapper<CollabTaskRecurrence> queryWrapper) {
        return (List<CollabTaskRecurrence>) (List<?>) mapper.selectList((Wrapper<CollabTaskRecurrencePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskRecurrence entity) {
        return mapper.insert((CollabTaskRecurrencePO) entity);
    }

    @Override
    public int updateById(CollabTaskRecurrence entity) {
        return mapper.updateById((CollabTaskRecurrencePO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
