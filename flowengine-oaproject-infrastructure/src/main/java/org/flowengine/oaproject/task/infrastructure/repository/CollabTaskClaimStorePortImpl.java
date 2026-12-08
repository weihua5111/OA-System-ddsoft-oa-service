package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskClaim;
import org.flowengine.oaproject.task.domain.repository.CollabTaskClaimStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskClaimPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskClaimMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskClaim 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskClaimStorePortImpl implements CollabTaskClaimStorePort {

    private final CollabTaskClaimMapper mapper;

    @Override
    public CollabTaskClaim create() {
        return new CollabTaskClaimPO();
    }

    @Override
    public CollabTaskClaim selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskClaim> selectList(Wrapper<CollabTaskClaim> queryWrapper) {
        return (List<CollabTaskClaim>) (List<?>) mapper.selectList((Wrapper<CollabTaskClaimPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskClaim entity) {
        return mapper.insert((CollabTaskClaimPO) entity);
    }

    @Override
    public int updateById(CollabTaskClaim entity) {
        return mapper.updateById((CollabTaskClaimPO) entity);
    }
}
