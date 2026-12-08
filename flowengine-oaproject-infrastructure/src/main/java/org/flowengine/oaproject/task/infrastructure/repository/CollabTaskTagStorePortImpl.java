package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskTag;
import org.flowengine.oaproject.task.domain.repository.CollabTaskTagStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskTagPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskTagMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskTag 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskTagStorePortImpl implements CollabTaskTagStorePort {

    private final CollabTaskTagMapper mapper;

    @Override
    public CollabTaskTag create() {
        return new CollabTaskTagPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskTag> selectList(Wrapper<CollabTaskTag> queryWrapper) {
        return (List<CollabTaskTag>) (List<?>) mapper.selectList((Wrapper<CollabTaskTagPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskTag entity) {
        return mapper.insert((CollabTaskTagPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskTag> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskTagPO>) (Wrapper<?>) queryWrapper);
    }
}
