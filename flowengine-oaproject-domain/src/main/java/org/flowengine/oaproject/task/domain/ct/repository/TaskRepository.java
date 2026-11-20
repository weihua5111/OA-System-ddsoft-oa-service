package org.flowengine.oaproject.task.domain.ct.repository;

import org.flowengine.oaproject.task.domain.ct.model.Task;

import java.util.Collection;
import java.util.List;

/**
 * 20261116-chenweihua：任务仓储接口（ct 重构 T0-02/T0-05）
 * 应用层只依赖本接口；乐观锁冲突由实现抛出，应用层转 ServiceException。
 */
public interface TaskRepository {

    /** 保存：id 空=新增；否则乐观锁更新，冲突抛 IllegalStateException */
    Long save(Task task);

    Task findById(Long id);

    Task findByTaskNo(String taskNo);

    List<Task> findByIds(Collection<Long> ids);

    List<Task> findChildren(Long parentId);

    /** 分页 + 数据范围强制过滤 */
    PageResult page(TaskQuery query, DataScope scope);

    /** 统计（SQL 聚合，禁内存全量） */
    TaskStats statistics(TaskQuery query, DataScope scope);

    int softDelete(Collection<Long> ids, Long operatorId);

    /** 乐观锁冲突异常（应用层捕获转业务提示） */
    class OptimisticConflictException extends RuntimeException {
        public OptimisticConflictException(Long taskId) {
            super("任务 " + taskId + " 已被其他会话修改，请刷新后重试");
        }
    }

    record PageResult(long total, List<Task> rows, int pageNum, int pageSize) {
    }

    record TaskStats(long total, long done, long inProgress, long overdue) {
    }
}