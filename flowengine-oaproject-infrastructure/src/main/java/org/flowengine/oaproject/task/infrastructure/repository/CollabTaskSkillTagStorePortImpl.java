package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskSkillTag;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSkillTagStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskSkillTagPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSkillTagMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskSkillTag 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskSkillTagStorePortImpl implements CollabTaskSkillTagStorePort {

    private final CollabTaskSkillTagMapper mapper;

    @Override
    public CollabTaskSkillTag create() {
        return new CollabTaskSkillTagPO();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskSkillTag> selectList(Wrapper<CollabTaskSkillTag> queryWrapper) {
        return (List<CollabTaskSkillTag>) (List<?>) mapper.selectList((Wrapper<CollabTaskSkillTagPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskSkillTag entity) {
        return mapper.insert((CollabTaskSkillTagPO) entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int delete(Wrapper<CollabTaskSkillTag> queryWrapper) {
        return mapper.delete((Wrapper<CollabTaskSkillTagPO>) (Wrapper<?>) queryWrapper);
    }
}
