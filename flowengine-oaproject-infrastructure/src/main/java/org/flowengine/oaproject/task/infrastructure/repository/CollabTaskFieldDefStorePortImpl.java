package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFieldDefStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFieldDefMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskFieldDef 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskFieldDefStorePortImpl implements CollabTaskFieldDefStorePort {

    private final CollabTaskFieldDefMapper mapper;

    @Override
    public CollabTaskFieldDef create() {
        return new CollabTaskFieldDefPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskFieldDef> selectList(Wrapper<CollabTaskFieldDef> queryWrapper) {
        return (List<CollabTaskFieldDef>) (List<?>) mapper.selectList((Wrapper<CollabTaskFieldDefPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskFieldDef entity) {
        return mapper.insert((CollabTaskFieldDefPO) entity);
    }

    @Override
    public int updateById(CollabTaskFieldDef entity) {
        return mapper.updateById((CollabTaskFieldDefPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }
}
