package org.flowengine.oaproject.task.domain.ct.repository;

import java.util.Collection;
import java.util.List;

/**
 * 20261116-chenweihua：任务-标签关联仓储（ct 重构 T0-05，标签单轨）
 */
public interface TagRelRepository {

    void bind(Long taskId, Collection<Long> tagIds);

    List<Long> tagIdsOfTask(Long taskId);

    List<Long> taskIdsOfTag(Long tagId);

    int unbindByTaskId(Long taskId);
}