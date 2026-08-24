package org.flowengine.workflow.infrastructure.workflow.listener;

import org.flowable.common.engine.api.delegate.event.FlowableEntityEvent;
import org.flowable.common.engine.api.delegate.event.FlowableEvent;
import org.flowable.common.engine.api.delegate.event.FlowableEventListener;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * Flowable 任务事件监听器 - 同步任务数据到 fe_wf_task 表
 *
 * 监听的事件类型：
 * - TASK_CREATED: 任务创建时同步到 fe_wf_task
 * - TASK_ASSIGNED: 任务分配时更新 fe_wf_task
 * - TASK_COMPLETED: 任务完成时更新 fe_wf_task 状态
 * - TASK_DELETED: 任务删除时更新 fe_wf_task 状态
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
public class FlowableTaskEventListener implements FlowableEventListener {

    private static final Logger log = LoggerFactory.getLogger(FlowableTaskEventListener.class);

    private final ProcTaskMapper procTaskMapper;
    private final TaskService taskService;

    public FlowableTaskEventListener(ProcTaskMapper procTaskMapper, @Lazy TaskService taskService) {
        this.procTaskMapper = procTaskMapper;
        this.taskService = taskService;
    }

    @Override
    public void onEvent(FlowableEvent event) {
        if (!(event instanceof FlowableEntityEvent)) {
            return;
        }

        FlowableEntityEvent entityEvent = (FlowableEntityEvent) event;
        Object entity = entityEvent.getEntity();

        if (!(entity instanceof TaskInfo)) {
            return;
        }

        TaskInfo taskInfo = (TaskInfo) entity;
        String eventType = event.getType().name();

        try {
            switch (eventType) {
                case "TASK_CREATED":
                case "TASK_ACTIVATED":
                    handleTaskCreated(taskInfo);
                    break;
                case "TASK_ASSIGNED":
                    handleTaskAssigned(taskInfo);
                    break;
                case "TASK_COMPLETED":
                    handleTaskCompleted(taskInfo);
                    break;
                case "TASK_DELETED":
                    handleTaskDeleted(taskInfo);
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            log.error("处理 Flowable 任务事件失败: eventType={}, taskId={}, error={}",
                    eventType, taskInfo.getId(), e.getMessage(), e);
        }
    }

    /**
     * 处理任务创建
     * <p>
     * 20260723-增强兜底：
     * <ol>
     *   <li>process_instance_id 和 definition_key 是 fe_wf_task 表的 NOT NULL 列，
     *       INSERT 之前必须保证它们非空，否则触发 PSQLException 污染外层事务；
     *   </li>
     *   <li>procInstId 缺失时，先用 executeId 反查 / 解析 / 用 taskId 兜底；
     *       definitionKey 缺失时用 procDefId 的冒号前段兜底，再不济用 taskId 兜底。
     *   </li>
     *   <li>兜底后会写日志标记，方便排障定位"为什么这个任务走到兜底分支"。
     *   </li>
     * </ol>
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleTaskCreated(TaskInfo taskInfo) {
        log.info("任务创建事件: taskId={}, name={}", taskInfo.getId(), taskInfo.getName());

        // 先查询是否存在
        ProcTaskPO existingTask = procTaskMapper.selectByTaskId(taskInfo.getId());

        if (existingTask != null) {
            log.warn("任务已存在，跳过创建: taskId={}", taskInfo.getId());
            return;
        }

        ProcTaskPO taskPO = convertToProcTaskPO(taskInfo);
        taskPO.setStatus(0); // 初始状态：未签收
        taskPO.setDelFlag(0);
        taskPO.setCreateTime(LocalDateTime.now());
        taskPO.setUpdateTime(LocalDateTime.now());

        // 20260723-兜底 1：process_instance_id / proc_instId 缺失时回填
        if (taskPO.getProcessInstanceId() == null || taskPO.getProcessInstanceId().isBlank()) {
            String recovered = resolveProcInstId(taskInfo);
            if (recovered == null || recovered.isBlank()) {
                log.warn("[TASK_CREATED] taskInfo.processInstanceId 缺失且无法回查，taskId={}, executionId={}",
                        taskInfo.getId(), taskInfo.getExecutionId());
                recovered = "UNKNOWN-" + taskInfo.getId();
            } else {
                log.info("[TASK_CREATED] 回查 procInstId 成功: taskId={}, procInstId={}",
                        taskInfo.getId(), recovered);
            }
            // 两列冗余：process_instance_id 和 proc_inst_id 同步写
            taskPO.setProcessInstanceId(recovered);
            taskPO.setProcInstId(recovered);
        } else {
            // 入参 processInstanceId 有值时，把 proc_inst_id 也同步一下，保持两列一致
            taskPO.setProcInstId(taskPO.getProcessInstanceId());
        }

        // 20260723-兜底 2：definition_key 缺失时回填
        if (taskPO.getDefinitionKey() == null || taskPO.getDefinitionKey().isBlank()) {
            String procDefId = taskInfo.getProcessDefinitionId();
            String defKey = null;
            if (procDefId != null && procDefId.contains(":")) {
                defKey = procDefId.split(":")[0];
            } else if (procDefId != null && !procDefId.isBlank()) {
                defKey = procDefId;
            } else {
                defKey = "UNKNOWN-" + taskInfo.getId();
            }
            log.warn("[TASK_CREATED] definition_key 缺失，已回填: taskId={}, definitionKey={}",
                    taskInfo.getId(), defKey);
            taskPO.setDefinitionKey(defKey);
            // proc_def_key 也保持同步
            if (taskPO.getProcDefKey() == null || taskPO.getProcDefKey().isBlank()) {
                taskPO.setProcDefKey(defKey);
            }
        }

        procTaskMapper.insert(taskPO);
        log.info("任务同步到 fe_wf_task 成功: taskId={}", taskInfo.getId());
    }

    /**
     * 20260723-新增：从 taskService 反查 / 解析 executionId 兜底拿到 processInstanceId。
     */
    private String resolveProcInstId(TaskInfo taskInfo) {
        // 兜底 1：通过 TaskService 反查（最权威）
        try {
            org.flowable.task.api.Task persisted =
                    taskService.createTaskQuery().taskId(taskInfo.getId()).singleResult();
            if (persisted != null && persisted.getProcessInstanceId() != null
                    && !persisted.getProcessInstanceId().isBlank()) {
                return persisted.getProcessInstanceId();
            }
        } catch (Exception e) {
            log.warn("通过 TaskService 反查 procInstId 失败: taskId={}, err={}",
                    taskInfo.getId(), e.getMessage());
        }

        // 兜底 2：executionId 形如 "<procInstId>.<activityId>"（Flowable 默认）
        String executionId = taskInfo.getExecutionId();
        if (executionId != null && executionId.contains(".")) {
            String head = executionId.substring(0, executionId.indexOf('.'));
            if (!head.isBlank()) {
                return head;
            }
        }

        // 兜底 3：executionId 没点号时整个 executionId 就是 procInstId
        if (executionId != null && !executionId.isBlank()) {
            return executionId;
        }

        return null;
    }

    /**
     * 处理任务分配
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleTaskAssigned(TaskInfo taskInfo) {
        log.info("任务分配事件: taskId={}, assignee={}", taskInfo.getId(), taskInfo.getAssignee());

        ProcTaskPO existingTask = procTaskMapper.selectByTaskId(taskInfo.getId());

        if (existingTask != null) {
            existingTask.setAssignee(taskInfo.getAssignee());
            existingTask.setStatus(1); // 已签收
            existingTask.setUpdateTime(LocalDateTime.now());
            procTaskMapper.updateById(existingTask);
            log.info("任务分配同步成功: taskId={}, assignee={}", taskInfo.getId(), taskInfo.getAssignee());
        } else {
            handleTaskCreated(taskInfo);
        }
    }

    /**
     * 处理任务完成
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleTaskCompleted(TaskInfo taskInfo) {
        log.info("任务完成事件: taskId={}", taskInfo.getId());

        ProcTaskPO existingTask = procTaskMapper.selectByTaskId(taskInfo.getId());

        if (existingTask != null) {
            existingTask.setStatus(2); // 已完成
            existingTask.setEndTime(LocalDateTime.now());
            existingTask.setUpdateTime(LocalDateTime.now());
            procTaskMapper.updateById(existingTask);
            log.info("任务完成状态同步成功: taskId={}", taskInfo.getId());
        }
    }

    /**
     * 处理任务删除
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleTaskDeleted(TaskInfo taskInfo) {
        log.info("任务删除事件: taskId={}", taskInfo.getId());

        ProcTaskPO existingTask = procTaskMapper.selectByTaskId(taskInfo.getId());

        if (existingTask != null) {
            existingTask.setDelFlag(1); // 逻辑删除
            existingTask.setStatus(3); // 已驳回/删除
            existingTask.setUpdateTime(LocalDateTime.now());
            procTaskMapper.updateById(existingTask);
            log.info("任务删除状态同步成功: taskId={}", taskInfo.getId());
        }
    }

    /**
     * 将 Flowable TaskInfo 转换为 ProcTaskPO
     * <p>
     * 20260723-修复：必须同时给 {@code process_instance_id} 和 {@code definition_key} 赋值。
     * 这两个列是 NOT NULL，但 ProcTaskPO 原本没有这两个字段（PO 是后加的 @TableField 映射），
     * MyBatis-Plus 自动 INSERT 时不会写入它们，会触发 NOT NULL 约束、让流程启动失败。
     * 这里显式计算并 set 进去，保证 INSERT 时一定能写。
     */
    private ProcTaskPO convertToProcTaskPO(TaskInfo taskInfo) {
        ProcTaskPO taskPO = new ProcTaskPO();

        // 基本字段
        taskPO.setTaskId(taskInfo.getId());
        taskPO.setTaskName(taskInfo.getName());
        taskPO.setTaskDefKey(taskInfo.getTaskDefinitionKey());
        taskPO.setProcDefId(taskInfo.getProcessDefinitionId());

        // 提取流程定义Key（如 "model_xxx:2:yyy" → "model_xxx"），同时给 processInstanceId 和 procInstId 两列赋值
        String procDefId = taskInfo.getProcessDefinitionId();
        if (procDefId != null && procDefId.contains(":")) {
            String procDefKey = procDefId.split(":")[0];
            taskPO.setProcDefKey(procDefKey);
            // 20260723-新增：definition_key 列是 NOT NULL，必须显式赋值
            taskPO.setDefinitionKey(procDefKey);
        } else if (procDefId != null && !procDefId.isBlank()) {
            // 没有冒号的情况下整个 procDefId 当成 definition_key 也兜底
            taskPO.setProcDefKey(procDefId);
            taskPO.setDefinitionKey(procDefId);
        }

        // 20260723-新增：process_instance_id 列是 NOT NULL，必须显式赋值。
        // 这里直接用 taskInfo.processInstanceId；如果它本身是 null（比如 Flowable 在某些时机触发 TASK_CREATED
        // 时还没来得及绑定 procInstId），handleTaskCreated 里有兜底逻辑会再回填一次，
        // 但本方法先把能确定的字段都填上，避免后续兜底也走空。
        String instId = taskInfo.getProcessInstanceId();
        taskPO.setProcessInstanceId(instId);
        taskPO.setProcInstId(instId);

        taskPO.setAssignee(taskInfo.getAssignee());
        taskPO.setCreateTime(convertToLocalDateTime(taskInfo.getCreateTime()));
        taskPO.setDueDate(convertToLocalDateTime(taskInfo.getDueDate()));
        // Flowable 8.0 中 getPriority() 返回 int 原始类型
        int priority = taskInfo.getPriority();
        taskPO.setPriority(priority > 0 ? String.valueOf(priority) : "50");
        taskPO.setRemark(taskInfo.getDescription());

        // 租户ID
        String tenantId = taskInfo.getTenantId();
        taskPO.setTenantId(tenantId != null && !tenantId.isEmpty() ? Long.parseLong(tenantId) : 0L);

        // 如果 TaskInfo 是 Task 类型，获取候选用户和候选组
        if (taskInfo instanceof Task) {
            Task task = (Task) taskInfo;

            // 使用 TaskService 获取候选用户
            try {
                List<org.flowable.identitylink.api.IdentityLink> identityLinks =
                        taskService.getIdentityLinksForTask(task.getId());

                StringBuilder candidateUsers = new StringBuilder();
                StringBuilder candidateGroups = new StringBuilder();

                for (org.flowable.identitylink.api.IdentityLink link : identityLinks) {
                    if ("user".equals(link.getType())) {
                        if (candidateUsers.length() > 0) candidateUsers.append(",");
                        candidateUsers.append(link.getUserId());
                    } else if ("group".equals(link.getType())) {
                        if (candidateGroups.length() > 0) candidateGroups.append(",");
                        candidateGroups.append(link.getGroupId());
                    }
                }

                if (candidateUsers.length() > 0) {
                    taskPO.setCandidateUsers(candidateUsers.toString());
                }
                if (candidateGroups.length() > 0) {
                    taskPO.setCandidateGroups(candidateGroups.toString());
                }
            } catch (Exception e) {
                log.warn("获取任务候选用户失败: taskId={}, error={}", task.getId(), e.getMessage());
            }
        }

        return taskPO;
    }

    /**
     * 将 Date 转换为 LocalDateTime
     */
    private LocalDateTime convertToLocalDateTime(Date date) {
        if (date == null) {
            return null;
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    @Override
    public boolean isFailOnException() {
        return false;
    }

    @Override
    public boolean isFireOnTransactionLifecycleEvent() {
        return false;
    }

    @Override
    public String getOnTransaction() {
        return null;
    }
}
