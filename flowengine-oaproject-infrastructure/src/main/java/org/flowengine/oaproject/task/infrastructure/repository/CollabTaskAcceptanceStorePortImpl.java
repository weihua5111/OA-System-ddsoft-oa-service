package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAcceptance;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAcceptanceStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAcceptancePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAcceptanceMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAcceptance 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAcceptanceStorePortImpl implements CollabTaskAcceptanceStorePort {

    private final CollabTaskAcceptanceMapper mapper;

    @Override
    public CollabTaskAcceptance create() {
        return new CollabTaskAcceptancePO();
    }

    @Override
    public CollabTaskAcceptance selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAcceptance> selectList(Wrapper<CollabTaskAcceptance> queryWrapper) {
        return (List<CollabTaskAcceptance>) (List<?>) mapper.selectList((Wrapper<CollabTaskAcceptancePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAcceptance entity) {
        return mapper.insert((CollabTaskAcceptancePO) entity);
    }

    @Override
    public int updateById(CollabTaskAcceptance entity) {
        return mapper.updateById((CollabTaskAcceptancePO) entity);
    }
}
