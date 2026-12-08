package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskComment;
import org.flowengine.oaproject.task.domain.repository.CollabTaskCommentStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCommentPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskCommentMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskComment 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskCommentStorePortImpl implements CollabTaskCommentStorePort {

    private final CollabTaskCommentMapper mapper;

    @Override
    public CollabTaskComment create() {
        return new CollabTaskCommentPO();
    }

    @Override
    public CollabTaskComment selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskComment> selectList(Wrapper<CollabTaskComment> queryWrapper) {
        return (List<CollabTaskComment>) (List<?>) mapper.selectList((Wrapper<CollabTaskCommentPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskComment entity) {
        return mapper.insert((CollabTaskCommentPO) entity);
    }

    @Override
    public int updateById(CollabTaskComment entity) {
        return mapper.updateById((CollabTaskCommentPO) entity);
    }

    @Override
    public int deleteById(Serializable id) {
        return mapper.deleteById(id);
    }

    @Override
    public int deleteBatchIds(Collection<?> idList) {
        return mapper.deleteBatchIds(idList);
    }
}
