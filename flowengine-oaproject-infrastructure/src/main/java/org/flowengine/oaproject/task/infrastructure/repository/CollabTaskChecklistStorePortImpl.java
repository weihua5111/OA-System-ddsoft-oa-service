package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskChecklist;
import org.flowengine.oaproject.task.domain.repository.CollabTaskChecklistStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskChecklistPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskChecklistMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskChecklist 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskChecklistStorePortImpl implements CollabTaskChecklistStorePort {

    private final CollabTaskChecklistMapper mapper;

    @Override
    public CollabTaskChecklist create() {
        return new CollabTaskChecklistPO();
    }

    @Override
    public CollabTaskChecklist selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskChecklist> selectList(Wrapper<CollabTaskChecklist> queryWrapper) {
        return (List<CollabTaskChecklist>) (List<?>) mapper.selectList((Wrapper<CollabTaskChecklistPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskChecklist entity) {
        return mapper.insert((CollabTaskChecklistPO) entity);
    }

    @Override
    public int updateById(CollabTaskChecklist entity) {
        return mapper.updateById((CollabTaskChecklistPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int update(CollabTaskChecklist entity, Wrapper<CollabTaskChecklist> updateWrapper) {
        return mapper.update((CollabTaskChecklistPO) entity, (Wrapper<CollabTaskChecklistPO>) (Wrapper<?>) updateWrapper);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
