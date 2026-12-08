package org.flowengine.oaproject.task.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.model.CollabTaskReviewAction;
import org.flowengine.oaproject.task.domain.repository.CollabTaskReviewActionStorePort;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskReviewActionPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskReviewActionMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabTaskReviewAction 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabTaskReviewActionStorePortImpl implements CollabTaskReviewActionStorePort {

    private final CollabTaskReviewActionMapper mapper;

    @Override
    public CollabTaskReviewAction create() {
        return new CollabTaskReviewActionPO();
    }

    @Override
    public int insert(CollabTaskReviewAction entity) {
        return mapper.insert((CollabTaskReviewActionPO) entity);
    }
}
