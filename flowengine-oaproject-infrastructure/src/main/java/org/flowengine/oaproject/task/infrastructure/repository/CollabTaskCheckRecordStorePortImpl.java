package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskCheckRecord;
import org.flowengine.oaproject.task.domain.repository.CollabTaskCheckRecordStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCheckRecordPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskCheckRecordMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskCheckRecord 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskCheckRecordStorePortImpl implements CollabTaskCheckRecordStorePort {

    private final CollabTaskCheckRecordMapper mapper;

    @Override
    public CollabTaskCheckRecord create() {
        return new CollabTaskCheckRecordPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskCheckRecord> selectList(Wrapper<CollabTaskCheckRecord> queryWrapper) {
        return (List<CollabTaskCheckRecord>) (List<?>) mapper.selectList((Wrapper<CollabTaskCheckRecordPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskCheckRecord entity) {
        return mapper.insert((CollabTaskCheckRecordPO) entity);
    }
}
