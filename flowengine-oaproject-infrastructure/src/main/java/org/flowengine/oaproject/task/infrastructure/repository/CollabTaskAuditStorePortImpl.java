package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAudit;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAuditStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAuditPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAuditMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAudit 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAuditStorePortImpl implements CollabTaskAuditStorePort {

    private final CollabTaskAuditMapper mapper;

    @Override
    public CollabTaskAudit create() {
        return new CollabTaskAuditPO();
    }

    @Override
    public CollabTaskAudit selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAudit> selectList(Wrapper<CollabTaskAudit> queryWrapper) {
        return (List<CollabTaskAudit>) (List<?>) mapper.selectList((Wrapper<CollabTaskAuditPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAudit entity) {
        return mapper.insert((CollabTaskAuditPO) entity);
    }
}
