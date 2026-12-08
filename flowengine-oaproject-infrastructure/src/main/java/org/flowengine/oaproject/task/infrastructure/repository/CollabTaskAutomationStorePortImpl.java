package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomation;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAutomationStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAutomationPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAutomationMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAutomation 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAutomationStorePortImpl implements CollabTaskAutomationStorePort {

    private final CollabTaskAutomationMapper mapper;

    @Override
    public CollabTaskAutomation create() {
        return new CollabTaskAutomationPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAutomation> selectList(Wrapper<CollabTaskAutomation> queryWrapper) {
        return (List<CollabTaskAutomation>) (List<?>) mapper.selectList((Wrapper<CollabTaskAutomationPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAutomation entity) {
        return mapper.insert((CollabTaskAutomationPO) entity);
    }

    @Override
    public int updateById(CollabTaskAutomation entity) {
        return mapper.updateById((CollabTaskAutomationPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
