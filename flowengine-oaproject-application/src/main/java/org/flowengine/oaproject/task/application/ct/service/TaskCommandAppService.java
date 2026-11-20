package org.flowengine.oaproject.task.application.ct.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.ct.dto.TaskCreateCmd;
import org.flowengine.oaproject.task.application.ct.dto.TaskUpdateCmd;
import org.flowengine.oaproject.task.domain.ct.model.ProgressMode;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskActivity;
import org.flowengine.oaproject.task.domain.ct.model.TaskMember;
import org.flowengine.oaproject.task.domain.ct.repository.TagRelRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskActivityRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskMemberRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 20261116-chenweihua：任务命令应用服务（ct 重构 T0-05）
 *
 * <p>职责：创建/更新/删除/复制/转派/进度/阻塞。状态变更不在本服务——
 * 唯一入口是 TaskStateAppService（旁路封堵）。审计操作人一律服务端登录态。
 */
@Service
@RequiredArgsConstructor
public class TaskCommandAppService {

    private final TaskRepository taskRepository;
    private final TaskMemberRepository memberRepository;
    private final TagRelRepository tagRelRepository;
    private final TaskActivityRepository activityRepository;

    @Transactional(rollbackFor = Exception.class)
    public Long create(TaskCreateCmd cmd) {
        Long operatorId = requireLogin();
        if (cmd.getTitle() == null || cmd.getTitle().isBlank()) {
            throw new ServiceException("任务标题不能为空");
        }
        Task task = Task.create(cmd.getTitle(), cmd.getTypeCode(), operatorId, LoginHelper.getTenantId());
        task.setTaskNo("CT" + IdWorker.getId());
        task.setDescription(cmd.getDescription());
        if (cmd.getPriority() != null) {
            task.setPriority(cmd.getPriority());
        }
        if (cmd.getOwnerId() != null) {
            task.setOwnerId(cmd.getOwnerId());
        }
        task.setSetId(cmd.getSetId());
        task.setProjectId(cmd.getProjectId());
        task.setPlanStart(cmd.getPlanStart());
        task.setPlanEnd(cmd.getPlanEnd());
        task.setDueDate(cmd.getDueDate());
        if (cmd.getEstHours() != null) {
            task.setEstHours(cmd.getEstHours());
        }
        if (cmd.getWeight() != null) {
            task.setWeight(cmd.getWeight());
        }
        if (cmd.getProgressMode() != null) {
            task.setProgressMode(ProgressMode.of(cmd.getProgressMode()));
        }
        task.setCustomFields(cmd.getCustomFields());
        task.setDeptId(LoginHelper.getLoginUser() == null ? null : LoginHelper.getLoginUser().getDeptId());
        if (cmd.getParentId() != null) {
            attachToParent(task, cmd.getParentId());
        }
        taskRepository.save(task);
        addMember(task.getId(), task.getOwnerId(), "OWNER");
        if (cmd.getParticipantIds() != null) {
            for (Long uid : cmd.getParticipantIds().stream().distinct().toList()) {
                addMember(task.getId(), uid, "PARTICIPANT");
            }
        }
        if (cmd.getCcIds() != null) {
            for (Long uid : cmd.getCcIds().stream().distinct().toList()) {
                addMember(task.getId(), uid, "CC");
            }
        }
        tagRelRepository.bind(task.getId(), cmd.getTagIds());
        appendActivity(task.getId(), "create", null, null, task.getTitle(), operatorId);
        return task.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(TaskUpdateCmd cmd) {
        Long operatorId = requireLogin();
        Task task = requireTask(cmd.getId());
        assertManageable(task, operatorId);
        if (cmd.getVersion() != null && !cmd.getVersion().equals(task.getVersion().intValue())) {
            throw new ServiceException("任务已被其他会话修改，请刷新后重试");
        }
        if (cmd.getTitle() != null && !cmd.getTitle().isBlank()) {
            diffAndSet(task.getId(), "title", task.getTitle(), cmd.getTitle(), operatorId);
            task.setTitle(cmd.getTitle().trim());
        }
        if (cmd.getDescription() != null) {
            diffAndSet(task.getId(), "description", task.getDescription(), cmd.getDescription(), operatorId);
            task.setDescription(cmd.getDescription());
        }
        if (cmd.getPriority() != null) {
            diffAndSet(task.getId(), "priority", str(task.getPriority()), str(cmd.getPriority()), operatorId);
            task.setPriority(cmd.getPriority());
        }
        if (cmd.getSetId() != null) {
            task.setSetId(cmd.getSetId());
        }
        if (cmd.getProjectId() != null) {
            task.setProjectId(cmd.getProjectId());
        }
        if (cmd.getPlanStart() != null) {
            diffAndSet(task.getId(), "plan_start", str(task.getPlanStart()), str(cmd.getPlanStart()), operatorId);
            task.setPlanStart(cmd.getPlanStart());
        }
        if (cmd.getPlanEnd() != null) {
            diffAndSet(task.getId(), "plan_end", str(task.getPlanEnd()), str(cmd.getPlanEnd()), operatorId);
            task.setPlanEnd(cmd.getPlanEnd());
        }
        if (cmd.getDueDate() != null) {
            diffAndSet(task.getId(), "due_date", str(task.getDueDate()), str(cmd.getDueDate()), operatorId);
            task.setDueDate(cmd.getDueDate());
        }
        if (cmd.getEstHours() != null) {
            task.setEstHours(cmd.getEstHours());
        }
        if (cmd.getWeight() != null) {
            task.setWeight(cmd.getWeight());
        }
        if (cmd.getProgressMode() != null) {
            task.setProgressMode(ProgressMode.of(cmd.getProgressMode()));
        }
        if (cmd.getCustomFields() != null) {
            task.setCustomFields(cmd.getCustomFields());
        }
        if (cmd.getSortOrder() != null) {
            task.setSortOrder(cmd.getSortOrder());
        }
        saveWithConflictTranslation(task);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        Long operatorId = requireLogin();
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (Task task : taskRepository.findByIds(ids)) {
            assertManageable(task, operatorId);
        }
        taskRepository.softDelete(ids, operatorId);
        for (Long id : ids) {
            appendActivity(id, "delete", null, null, null, operatorId);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Long copy(Long sourceId) {
        Long operatorId = requireLogin();
        Task source = requireTask(sourceId);
        Task copy = Task.create(source.getTitle() + "（副本）", source.getTypeCode(), operatorId, LoginHelper.getTenantId());
        copy.setTaskNo("CT" + IdWorker.getId());
        copy.setDescription(source.getDescription());
        copy.setPriority(source.getPriority());
        copy.setSetId(source.getSetId());
        copy.setProjectId(source.getProjectId());
        copy.setDeptId(source.getDeptId());
        copy.setPlanStart(source.getPlanStart());
        copy.setPlanEnd(source.getPlanEnd());
        copy.setDueDate(source.getDueDate());
        copy.setEstHours(source.getEstHours());
        copy.setWeight(source.getWeight());
        copy.setProgressMode(source.getProgressMode());
        copy.setCustomFields(source.getCustomFields());
        taskRepository.save(copy);
        addMember(copy.getId(), operatorId, "OWNER");
        tagRelRepository.bind(copy.getId(), tagRelRepository.tagIdsOfTask(sourceId));
        appendActivity(copy.getId(), "copy", null, str(sourceId), copy.getTitle(), operatorId);
        return copy.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void assign(Long taskId, Long newOwnerId) {
        Long operatorId = requireLogin();
        Task task = requireTask(taskId);
        assertManageable(task, operatorId);
        Long previous = task.getOwnerId();
        task.assign(newOwnerId, operatorId);
        saveWithConflictTranslation(task);
        addMember(taskId, newOwnerId, "OWNER");
        appendActivity(taskId, "assign", "owner_id", str(previous), str(newOwnerId), operatorId);
        // 转派事件的通知监听在 M1 接入；此处清理聚合事件缓冲
        task.markEventsAsCommitted();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateProgress(Long taskId, int value) {
        Long operatorId = requireLogin();
        Task task = requireTask(taskId);
        try {
            task.updateProgress(value, operatorId);
        } catch (IllegalArgumentException e) {
            throw new ServiceException(e.getMessage());
        }
        saveWithConflictTranslation(task);
        appendActivity(taskId, "progress", "progress", null, String.valueOf(value), operatorId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markBlocked(Long taskId, String reason) {
        Long operatorId = requireLogin();
        Task task = requireTask(taskId);
        task.markBlocked(reason);
        saveWithConflictTranslation(task);
        appendActivity(taskId, "block", "block_reason", null, reason, operatorId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void clearBlocked(Long taskId) {
        Long operatorId = requireLogin();
        Task task = requireTask(taskId);
        task.clearBlocked();
        saveWithConflictTranslation(task);
        appendActivity(taskId, "unblock", "block_reason", null, null, operatorId);
    }

    private void attachToParent(Task task, Long parentId) {
        Task parent = requireTask(parentId);
        int level = (parent.getLevel() == null ? 1 : parent.getLevel()) + 1;
        Long rootId = parent.getRootId() != null ? parent.getRootId() : parent.getId();
        try {
            task.relocate(parentId, rootId, level);
        } catch (IllegalArgumentException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    private void addMember(Long taskId, Long userId, String role) {
        if (userId == null) {
            return;
        }
        TaskMember m = new TaskMember();
        m.setTaskId(taskId);
        m.setUserId(userId);
        m.setRole(role);
        m.setTenantId(LoginHelper.getTenantId());
        memberRepository.save(m);
    }

    private void saveWithConflictTranslation(Task task) {
        try {
            taskRepository.save(task);
        } catch (TaskRepository.OptimisticConflictException e) {
            throw new ServiceException(e.getMessage());
        }
    }

    private Long requireLogin() {
        Long userId = LoginHelper.getUserId();
        if (userId == null) {
            throw new ServiceException("未登录");
        }
        return userId;
    }

    private Task requireTask(Long id) {
        Task task = taskRepository.findById(id);
        if (task == null) {
            throw new ServiceException("任务不存在: " + id);
        }
        return task;
    }

    /** M0 管理权=负责人/创建人/超管；项目内角色（PM）在 T1-09 接入后扩展 */
    private void assertManageable(Task task, Long operatorId) {
        if (LoginHelper.isSuperAdmin(operatorId)
                || operatorId.equals(task.getOwnerId())
                || operatorId.equals(task.getCreatorId())) {
            return;
        }
        throw new ServiceException("无权操作该任务");
    }

    private void diffAndSet(Long taskId, String field, String before, String after, Long operatorId) {
        if (Objects.equals(before, after)) {
            return;
        }
        appendActivity(taskId, "update", field, before, after, operatorId);
    }

    private void appendActivity(Long taskId, String action, String field, String before, String after, Long operatorId) {
        TaskActivity a = new TaskActivity();
        a.setTaskId(taskId);
        a.setActionType(action);
        a.setFieldName(field);
        a.setBeforeValue(before);
        a.setAfterValue(after);
        a.setOperatorId(operatorId);
        a.setTenantId(LoginHelper.getTenantId());
        activityRepository.save(a);
    }

    private String str(Object o) {
        return o == null ? null : String.valueOf(o);
    }
}