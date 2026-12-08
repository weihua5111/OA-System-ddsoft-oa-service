package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomationLog;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAutomationLogStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationLogPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationLogMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAutomationLog 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAutomationLogStorePortImpl implements CollabTaskAutomationLogStorePort {

    private final CollabTaskAutomationLogMapper mapper;

    @Override
    public CollabTaskAutomationLog create() {
        return new CollabTaskAutomationLogPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAutomationLog> selectList(Wrapper<CollabTaskAutomationLog> queryWrapper) {
        return (List<CollabTaskAutomationLog>) (List<?>) mapper.selectList((Wrapper<CollabTaskAutomationLogPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAutomationLog entity) {
        return mapper.insert((CollabTaskAutomationLogPO) entity);
    }
}
