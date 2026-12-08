package org.flowengine.oaproject.task.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskAttachment;
import org.flowengine.oaproject.task.domain.repository.CollabTaskAttachmentStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskAttachmentPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskAttachmentMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskAttachment 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskAttachmentStorePortImpl implements CollabTaskAttachmentStorePort {

    private final CollabTaskAttachmentMapper mapper;

    @Override
    public CollabTaskAttachment create() {
        return new CollabTaskAttachmentPO();
    }

    @Override
    public CollabTaskAttachment selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<CollabTaskAttachment> selectList(Wrapper<CollabTaskAttachment> queryWrapper) {
        return (List<CollabTaskAttachment>) (List<?>) mapper.selectList((Wrapper<CollabTaskAttachmentPO>) (Wrapper<?>) queryWrapper);
    }

    @Override
    public int insert(CollabTaskAttachment entity) {
        return mapper.insert((CollabTaskAttachmentPO) entity);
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
