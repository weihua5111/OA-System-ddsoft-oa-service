package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabCalendarEvent;
import org.flowengine.oaproject.task.domain.repository.CollabCalendarEventStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabCalendarEventPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabCalendarEventMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabCalendarEvent 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabCalendarEventStorePortImpl implements CollabCalendarEventStorePort {

    private final CollabCalendarEventMapper mapper;

    @Override
    public CollabCalendarEvent create() {
        return new CollabCalendarEventPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public CollabCalendarEvent selectOne(Wrapper<CollabCalendarEvent> queryWrapper) {
        return mapper.selectOne((Wrapper<CollabCalendarEventPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabCalendarEvent entity) {
        return mapper.insert((CollabCalendarEventPO) entity);
    }

    @Override
    public int updateById(CollabCalendarEvent entity) {
        return mapper.updateById((CollabCalendarEventPO) entity);
    }
}
