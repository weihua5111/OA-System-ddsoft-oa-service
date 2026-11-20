package org.flowengine.oaproject.task.application.ct.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.repository.DataScope;
import org.flowengine.oaproject.task.domain.ct.repository.TaskMemberRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskQuery;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 20261116-chenweihua：任务查询应用服务（ct 重构 T0-05，多视图同源读路径）
 * 数据范围服务端强制（fail-closed）；分页上限由 TaskQuery/仓储实施；统计走 SQL 聚合。
 */
@Service
@RequiredArgsConstructor
public class TaskQueryAppService {

    private final TaskRepository taskRepository;
    private final TaskMemberRepository memberRepository;
    private final CtDataScopeResolver scopeResolver;

    public TaskRepository.PageResult page(TaskQuery query) {
        DataScope scope = scopeResolver.resolveCurrent();
        return taskRepository.page(query, scope);
    }

    public TaskRepository.TaskStats statistics(TaskQuery query) {
        return taskRepository.statistics(query, scopeResolver.resolveCurrent());
    }

    public Task detail(Long id) {
        Task task = taskRepository.findById(id);
        if (task == null) {
            throw new ServiceException("任务不存在: " + id);
        }
        assertViewAccess(task);
        return task;
    }

    public Task detailByNo(String taskNo) {
        Task task = taskRepository.findByTaskNo(taskNo);
        if (task == null) {
            throw new ServiceException("任务不存在: " + taskNo);
        }
        assertViewAccess(task);
        return task;
    }

    public List<Task> children(Long parentId) {
        Task parent = taskRepository.findById(parentId);
        if (parent == null) {
            throw new ServiceException("任务不存在: " + parentId);
        }
        assertViewAccess(parent);
        return taskRepository.findChildren(parentId);
    }

    /**
     * 行级可见性：全数据范围管理者，或负责人/创建人/成员（含抄送），或部门范围内。
     * 字段脱敏在 M1 VO 转换层统一执行。
     */
    private void assertViewAccess(Task task) {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未登录");
        }
        DataScope scope = scopeResolver.resolveCurrent();
        if (scope.all()) {
            return;
        }
        if (userId.equals(task.getOwnerId()) || userId.equals(task.getCreatorId())) {
            return;
        }
        boolean member = memberRepository.findByTaskId(task.getId()).stream()
                .anyMatch(m -> userId.equals(m.getUserId()));
        if (member) {
            return;
        }
        if (task.getDeptId() != null && scope.deptIds().contains(task.getDeptId())) {
            return;
        }
        throw new ServiceException("无权查看该任务");
    }
}