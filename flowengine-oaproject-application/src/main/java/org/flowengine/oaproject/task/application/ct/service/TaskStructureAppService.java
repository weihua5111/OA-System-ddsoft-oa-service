package org.flowengine.oaproject.task.application.ct.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskDependency;
import org.flowengine.oaproject.task.domain.ct.repository.TaskDependencyRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 20261116-chenweihua：任务结构应用服务（ct 重构 T0-05）
 * 子任务层级（防环+深度≤5+子树联动）、依赖（防环）、树构建 O(n) Map 化。
 */
@Service
@RequiredArgsConstructor
public class TaskStructureAppService {

    private final TaskRepository taskRepository;
    private final TaskDependencyRepository dependencyRepository;
    private final CtDataScopeResolver scopeResolver;

    /**
     * 移动任务到新父级（null=升为根）。防环：新父级不得位于本任务子树内。
     */
    @Transactional(rollbackFor = Exception.class)
    public void move(Long taskId, Long newParentId) {
        Task task = requireTask(taskId);
        if (newParentId != null && newParentId.equals(taskId)) {
            throw new ServiceException("不能将任务移动到自身之下");
        }
        int newLevel = 1;
        Long newRootId = null;
        if (newParentId != null) {
            Task parent = requireTask(newParentId);
            assertNotDescendant(taskId, parent);
            newLevel = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
            newRootId = parent.getRootId() != null ? parent.getRootId() : parent.getId();
            if (newLevel > Task.MAX_LEVEL) {
                throw new ServiceException("移动后层级超过上限 " + Task.MAX_LEVEL);
            }
        }
        int delta = newLevel - (task.getLevel() == null ? 1 : task.getLevel());
        Long rootForSubtree = newRootId != null ? newRootId : taskId;
        task.relocate(newParentId, newRootId, newLevel);
        taskRepository.save(task);
        if (delta != 0 || newRootId != null) {
            for (Task desc : subtree(taskId)) {
                int lvl = (desc.getLevel() == null ? 1 : desc.getLevel()) + delta;
                if (lvl > Task.MAX_LEVEL) {
                    throw new ServiceException("子树移动后层级超过上限 " + Task.MAX_LEVEL);
                }
                desc.relocate(desc.getParentId(), rootForSubtree, lvl);
                taskRepository.save(desc);
            }
        }
    }

    /**
     * 新增依赖：taskId 依赖 targetTaskId（target 为前置）。防自依赖/防重/防环。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addDependency(Long taskId, Long targetTaskId, String depType, Integer lagDays) {
        requireTask(taskId);
        requireTask(targetTaskId);
        if (taskId.equals(targetTaskId)) {
            throw new ServiceException("任务不能依赖自身");
        }
        boolean exists = dependencyRepository.findByTaskId(taskId).stream()
                .anyMatch(d -> targetTaskId.equals(d.getTargetTaskId()));
        if (exists) {
            throw new ServiceException("依赖关系已存在");
        }
        if (reachable(targetTaskId, taskId)) {
            throw new ServiceException("依赖将形成环路，禁止添加");
        }
        TaskDependency d = new TaskDependency();
        d.setTaskId(taskId);
        d.setTargetTaskId(targetTaskId);
        d.setDepType(depType == null ? "FS" : depType);
        d.setLagDays(lagDays == null ? 0 : lagDays);
        d.setTenantId(LoginHelper.getTenantId());
        return dependencyRepository.save(d);
    }

    @Transactional(rollbackFor = Exception.class)
    public void removeDependency(Long dependencyId) {
        dependencyRepository.deleteByIds(List.of(dependencyId));
    }

    public List<TaskDependency> predecessors(Long taskId) {
        return dependencyRepository.findByTaskId(taskId);
    }

    public List<TaskDependency> successors(Long taskId) {
        return dependencyRepository.findByTargetId(taskId);
    }

    /**
     * 分层加载：指定父级的直接子任务（null=任务集根层）。禁全量 loadAll。
     */
    public List<Task> layer(Long setId, Long parentId) {
        if (parentId != null) {
            return taskRepository.findChildren(parentId);
        }
        org.flowengine.oaproject.task.domain.ct.repository.TaskQuery q =
                new org.flowengine.oaproject.task.domain.ct.repository.TaskQuery();
        q.setSetId(setId);
        q.setRootOnly(true);
        q.setPageSize(org.flowengine.oaproject.task.domain.ct.repository.TaskQuery.MAX_PAGE_SIZE);
        return taskRepository.page(q, scopeResolver.resolveCurrent()).rows();
    }

    /**
     * 有界列表的树构建：Map 索引一次挂载，O(n)（根治旧 buildTree O(n²)）。
     */
    public List<TreeNode> buildTree(List<Task> tasks) {
        Map<Long, TreeNode> index = new HashMap<>();
        for (Task t : tasks) {
            index.put(t.getId(), new TreeNode(t, new ArrayList<>()));
        }
        List<TreeNode> roots = new ArrayList<>();
        for (Task t : tasks) {
            TreeNode node = index.get(t.getId());
            TreeNode parent = t.getParentId() == null ? null : index.get(t.getParentId());
            if (parent == null) {
                roots.add(node);
            } else {
                parent.children().add(node);
            }
        }
        return roots;
    }

    public record TreeNode(Task task, List<TreeNode> children) {
    }

    /** 新父级是否在本任务子树内（沿祖先链上溯判定） */
    private void assertNotDescendant(Long taskId, Task candidateParent) {
        Task cur = candidateParent;
        Set<Long> visited = new HashSet<>();
        while (cur != null) {
            if (cur.getId().equals(taskId)) {
                throw new ServiceException("不能移动到自身的子任务之下（环路）");
            }
            if (!visited.add(cur.getId())) {
                throw new ServiceException("任务层级数据存在环路，请联系管理员");
            }
            cur = cur.getParentId() == null ? null : taskRepository.findById(cur.getParentId());
        }
    }

    /** BFS 子树（不含自身），深度受 MAX_LEVEL 约束 */
    private List<Task> subtree(Long taskId) {
        List<Task> result = new ArrayList<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(taskId);
        while (!queue.isEmpty()) {
            Long cur = queue.poll();
            for (Task child : taskRepository.findChildren(cur)) {
                result.add(child);
                queue.add(child.getId());
            }
        }
        return result;
    }

    /** 依赖图可达性：from 沿依赖边能否到达 to（DFS， visited 防环） */
    private boolean reachable(Long from, Long to) {
        Deque<Long> stack = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        stack.push(from);
        while (!stack.isEmpty()) {
            Long cur = stack.pop();
            if (cur.equals(to)) {
                return true;
            }
            if (!visited.add(cur)) {
                continue;
            }
            for (TaskDependency d : dependencyRepository.findByTaskId(cur)) {
                stack.push(d.getTargetTaskId());
            }
        }
        return false;
    }

    private Task requireTask(Long id) {
        Task task = taskRepository.findById(id);
        if (task == null) {
            throw new ServiceException("任务不存在: " + id);
        }
        return task;
    }
}