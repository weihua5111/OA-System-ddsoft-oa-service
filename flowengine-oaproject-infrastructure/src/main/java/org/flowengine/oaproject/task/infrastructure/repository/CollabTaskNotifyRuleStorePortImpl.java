package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskNotifyRule;
import org.flowengine.oaproject.task.domain.repository.CollabTaskNotifyRuleStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskNotifyRulePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskNotifyRuleMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskNotifyRule 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskNotifyRuleStorePortImpl implements CollabTaskNotifyRuleStorePort {

    private final CollabTaskNotifyRuleMapper mapper;

    @Override
    public CollabTaskNotifyRule create() {
        return new CollabTaskNotifyRulePO();
    }

    @Override
    public CollabTaskNotifyRule selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskNotifyRule> selectList(Wrapper<CollabTaskNotifyRule> queryWrapper) {
        return (List<CollabTaskNotifyRule>) (List<?>) mapper.selectList((Wrapper<CollabTaskNotifyRulePO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskNotifyRule entity) {
        return mapper.insert((CollabTaskNotifyRulePO) entity);
    }

    @Override
    public int updateById(CollabTaskNotifyRule entity) {
        return mapper.updateById((CollabTaskNotifyRulePO) entity);
    }
}
