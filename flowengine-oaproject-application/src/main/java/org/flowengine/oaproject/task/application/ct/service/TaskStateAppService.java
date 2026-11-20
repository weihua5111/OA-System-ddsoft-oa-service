package org.flowengine.oaproject.task.application.ct.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.domain.event.DomainEventPublisher;
import org.flowengine.oaproject.task.domain.ct.model.Task;
import org.flowengine.oaproject.task.domain.ct.model.TaskActivity;
import org.flowengine.oaproject.task.domain.ct.repository.AcceptanceRepository;
import org.flowengine.oaproject.task.domain.ct.repository.ProgressRepository;
import org.flowengine.oaproject.task.domain.ct.repository.StatusSchemeRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskActivityRepository;
import org.flowengine.oaproject.task.domain.ct.repository.TaskRepository;
import org.flowengine.oaproject.task.domain.ct.statemachine.GuardContext;
import org.flowengine.oaproject.task.domain.ct.statemachine.StateMachine;
import org.flowengine.oaproject.task.domain.ct.statemachine.StatusScheme;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 20261116-chenweihua：任务状态应用服务（ct 重构 T0-04，唯一写状态入口）
 *
 * <p>一切状态变更（含结项/验收完成/重开/作废）必须经此入口：
 * 方案解析（项目覆盖 > 类型覆盖 > 全局默认）→ 守卫上下文服务端装配 →
 * 状态机判定 → 聚合应用 → 乐观锁持久化 → 活动留痕 + 领域事件。
 * 旧系统「结项直写 COMPLETED」旁路在本架构下无路径可走。
 */
@Service
@RequiredArgsConstructor
public class TaskStateAppService {

    private final TaskRepository taskRepository;
    private final StatusSchemeRepository schemeRepository;
    private final AcceptanceRepository acceptanceRepository;
    private final ProgressRepository progressRepository;
    private final TaskActivityRepository activityRepository;
    private final DomainEventPublisher eventPublisher;

    @Transactional(rollbackFor = Exception.class)
    public void transit(Long taskId, String toCode) {
        Long operatorId = LoginHelper.getUserId();
        if (operatorId == null) {
            throw new ServiceException("未登录，禁止状态流转");
        }
        Task task = taskRepository.findById(taskId);
        if (task == null) {
            throw new ServiceException("任务不存在: " + taskId);
        }
        StatusScheme scheme = resolveScheme(task);
        StateMachine machine = new StateMachine(scheme);
        GuardContext ctx = buildContext(task, operatorId, toCode);
        StateMachine.Decision decision = machine.canTransit(task.getStatusCode(), toCode, ctx);
        if (!decision.allowed()) {
            throw new ServiceException(String.join("；", decision.violations()));
        }
        String fromCode = task.getStatusCode();
        task.applyStatus(toCode, scheme.isDoneCategory(toCode), operatorId);
        try {
            taskRepository.save(task);
        } catch (TaskRepository.OptimisticConflictException e) {
            throw new ServiceException(e.getMessage());
        }
        appendActivity(taskId, fromCode, toCode, operatorId);
        task.forEachUncommittedEvent(eventPublisher::publish);
        task.markEventsAsCommitted();
    }

    /**
     * 方案优先级：项目覆盖 > 类型覆盖 > 全局默认；均无则 fail-closed。
     */
    private StatusScheme resolveScheme(Task task) {
        StatusScheme scheme = null;
        if (task.getProjectId() != null) {
            scheme = schemeRepository.loadByProject(task.getProjectId());
        }
        if (scheme == null && task.getTypeCode() != null) {
            scheme = schemeRepository.loadByType(task.getTypeCode());
        }
        if (scheme == null) {
            scheme = schemeRepository.loadDefault();
        }
        if (scheme == null) {
            throw new ServiceException("未找到可用状态方案，禁止流转");
        }
        return scheme;
    }

    /**
     * 守卫上下文全部服务端装配：角色按任务关系+超管判定（项目内角色 M1 接入后扩展），
     * 验收/进展评价结论查真实数据，客户端不可注入。
     */
    private GuardContext buildContext(Task task, Long operatorId, String toCode) {
        Set<String> roles = new HashSet<>();
        if (LoginHelper.isSuperAdmin(operatorId)) {
            roles.add("SYSTEM");
        }
        if (operatorId.equals(task.getOwnerId())) {
            roles.add("OWNER");
        }
        if (operatorId.equals(task.getCreatorId())) {
            roles.add("CREATOR");
        }
        if (roles.isEmpty()) {
            roles.add("MEMBER");
        }
        Map<String, Object> fields = new HashMap<>();
        fields.put("title", task.getTitle());
        fields.put("description", task.getDescription());
        fields.put("dueDate", task.getDueDate());
        fields.put("planStart", task.getPlanStart());
        fields.put("planEnd", task.getPlanEnd());
        fields.put("acceptanceCriteria", task.getCustomFields());
        boolean acceptancePassed = acceptanceRepository.existsPassed(task.getId());
        boolean progressReviewed = progressRepository.countUnreviewed(task.getId()) == 0;
        return new GuardContext(operatorId, roles, fields, acceptancePassed, progressReviewed);
    }

    private void appendActivity(Long taskId, String fromCode, String toCode, Long operatorId) {
        TaskActivity activity = new TaskActivity();
        activity.setTaskId(taskId);
        activity.setActionType("status_change");
        activity.setFieldName("status_code");
        activity.setBeforeValue(fromCode);
        activity.setAfterValue(toCode);
        activity.setOperatorId(operatorId);
        activity.setTenantId(LoginHelper.getTenantId());
        activityRepository.save(activity);
    }
}