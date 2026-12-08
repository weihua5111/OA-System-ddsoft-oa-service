package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskSegment;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSegmentStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSegmentPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSegmentMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskSegment 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskSegmentStorePortImpl implements CollabTaskSegmentStorePort {

    private final CollabTaskSegmentMapper mapper;

    @Override
    public CollabTaskSegment create() {
        return new CollabTaskSegmentPO();
    }

    @Override
    public CollabTaskSegment selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskSegment> selectList(Wrapper<CollabTaskSegment> queryWrapper) {
        return (List<CollabTaskSegment>) (List<?>) mapper.selectList((Wrapper<CollabTaskSegmentPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskSegment entity) {
        return mapper.insert((CollabTaskSegmentPO) entity);
    }

    @Override
    public int updateById(CollabTaskSegment entity) {
        return mapper.updateById((CollabTaskSegmentPO) entity);
    }
}
