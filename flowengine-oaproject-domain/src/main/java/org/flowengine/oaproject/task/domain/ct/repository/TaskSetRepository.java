package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.TaskSet;

import java.util.List;

/**
 * 20261116-chenweihua：任务集仓储（ct 重构 T0-07）
 */
public interface TaskSetRepository {

    Long save(TaskSet set);

    TaskSet findById(Long id);

    List<TaskSet> findAll(int limit);
}