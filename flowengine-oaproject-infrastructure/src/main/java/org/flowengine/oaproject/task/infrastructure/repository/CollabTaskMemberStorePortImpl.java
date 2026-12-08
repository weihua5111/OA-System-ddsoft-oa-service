package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskMember;
import org.flowengine.oaproject.task.domain.repository.CollabTaskMemberStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskMemberPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskMemberMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskMember 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskMemberStorePortImpl implements CollabTaskMemberStorePort {

    private final CollabTaskMemberMapper mapper;

    @Override
    public CollabTaskMember create() {
        return new CollabTaskMemberPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskMember> selectList(Wrapper<CollabTaskMember> queryWrapper) {
        return (List<CollabTaskMember>) (List<?>) mapper.selectList((Wrapper<CollabTaskMemberPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    @SuppressWarnings("unchecked")
    public long selectCount(Wrapper<CollabTaskMember> queryWrapper) {
        return mapper.selectCount((Wrapper<CollabTaskMemberPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskMember entity) {
        return mapper.insert((CollabTaskMemberPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskMember> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskMemberPO>) (Wrapper<?>) queryWrapper);
    }
}
