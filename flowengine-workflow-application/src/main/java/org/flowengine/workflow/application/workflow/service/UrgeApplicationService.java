package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.UrgeRequest;
import org.flowengine.workflow.application.workflow.dto.UrgeResult;
import org.flowengine.workflow.application.workflow.dto.UrgeSingleRequest;
import org.flowengine.workflow.application.workflow.vo.UrgeRecordVO;
import org.flowengine.workflow.domain.enums.UrgeResultEnum;
import org.flowengine.workflow.infrastructure.service.UrgeInfraService;
import org.flowengine.workflow.infrastructure.service.UrgeInfraService.UrgeRecord;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfUrgeRecordPO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.task.api.Task;
import org.flowable.task.api.TaskQuery;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 催办应用服务 - 负责催办业务流程编排
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class UrgeApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UrgeApplicationService.class);

    private final UrgeInfraService urgeInfraService;
    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final StepSignUserMapper stepSignUserMapper;
    private final StringRedisTemplate redisTemplate;
    private final NotificationApplicationService notificationApplicationService;

    public UrgeApplicationService(
            UrgeInfraService urgeInfraService,
            InstInfoMapper instInfoMapper,
            FlowableEngineService flowableEngineService,
            RuntimeService runtimeService,
            TaskService taskService,
            StepSignUserMapper stepSignUserMapper,
            NotificationApplicationService notificationApplicationService,
            @Qualifier("workflowStringRedisTemplate") @Lazy StringRedisTemplate redisTemplate) {
        this.urgeInfraService = urgeInfraService;
        this.instInfoMapper = instInfoMapper;
        this.flowableEngineService = flowableEngineService;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.stepSignUserMapper = stepSignUserMapper;
        this.notificationApplicationService = notificationApplicationService;
        this.redisTemplate = redisTemplate;
    }

    private static final String URGE_LIMIT_KEY_PREFIX = "workflow:urge:limit:";
    private static final int URGE_INTERVAL_MINUTES = 60;

    /**
     * 催办全部待办人- 兼容旧接口/process/workFlowInstUrge
     *
     * @param request 催办请求
     * @param urgeUserId 催办人ID
     * @param urgeUserName 催办人昵称
     * @return 催办结果
     */
    @Transactional(rollbackFor = Exception.class)
    public UrgeResult urgeAllUsers(UrgeRequest request, String urgeUserId, String urgeUserName) {
        log.info("催办全部待办人: instId={}, urgeUserId={}", request.getInstId(), urgeUserId);

        // 1. 获取流程实例信息
        InstInfoPO instInfo = instInfoMapper.selectByInstId(request.getInstId());
        if (instInfo == null) {
            throw new ServiceException("流程实例不存在: " + request.getInstId());
        }

        // 2. 检查流程是否已结束
        if (instInfo.getStatus() != null && instInfo.getStatus() == 3) {
            return new UrgeResult(false, "流程已结束，无法催办", 0, new ArrayList<>());
        }

        // 3. 获取当前节点的所有待办人
        List<String> targetUserIds = new ArrayList<>();
        List<String> targetUserNames = new ArrayList<>();
        String currentStepId = null;
        String currentStepName = null;
        String currentTaskId = null;

        // 查询当前活动的任务
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(request.getInstId())
                .active()
                .list();

        if (tasks != null && !tasks.isEmpty()) {
            for (Task task : tasks) {
                String assignee = task.getAssignee();
                if (assignee != null && !assignee.isBlank() && !targetUserIds.contains(assignee)) {
                    targetUserIds.add(assignee);
                    // 尝试从变量中获取用户名称
                    String userName = getUserNameFromVariables(request.getInstId(), assignee);
                    targetUserNames.add(userName != null ? userName : assignee);
                }
                // 设置当前步骤信息（取第一个任务的信息）
                if (currentStepId == null) {
                    currentStepId = task.getTaskDefinitionKey();
                    currentStepName = task.getName();
                    currentTaskId = task.getId();
                }
            }
        }

        // 如果没有找到待办人，返回失败
        if (targetUserIds.isEmpty()) {
            return new UrgeResult(false, "当前没有待办人", 0, new ArrayList<>());
        }

        // 4. 调用领域服务进行催办
        List<UrgeRecord> records = urgeInfraService.urgeAllUsers(
                request.getInstId(),
                instInfo.getProcId(),
                instInfo.getProcKey(),
                currentStepId,
                currentStepName,
                currentTaskId,
                urgeUserId,
                urgeUserName,
                targetUserIds,
                targetUserNames
        );

        // 5. 发送催办通知并更新催办次数
        int successCount = 0;
        for (UrgeRecord record : records) {
            if (record.result() == UrgeResultEnum.SUCCESS) {
                sendUrgeNotification(record.targetUserId(), instInfo, urgeUserName);
                stepSignUserMapper.incrementUrgeNum(request.getInstId(), record.targetUserId());
                successCount++;
            }
        }

        // 6. 构建返回结果
        List<UrgeResult.UrgeDetail> details = records.stream()
                .map(r -> new UrgeResult.UrgeDetail(
                        r.targetUserId(),
                        r.targetUserName(),
                        r.result().getCode(),
                        r.result().getDescription(),
                        r.message()
                ))
                .toList();

        return new UrgeResult(true, "催办完成，成功" + successCount + "人，失败" + (records.size() - successCount) + "人",
                successCount, details);
    }

    /**
     * 单独催办一人- 兼容旧接口/process/workFlowInstSingleUserUrge
     *
     * @param request 单独催办请求
     * @param urgeUserId 催办人ID
     * @param urgeUserName 催办人昵称
     * @return 催办结果
     */
    @Transactional(rollbackFor = Exception.class)
    public UrgeResult urgeSingleUser(UrgeSingleRequest request, String urgeUserId, String urgeUserName) {
        log.info("单独催办: instId={}, targetUserId={}, urgeUserId={}",
                request.getInstId(), request.getTargetUserId(), urgeUserId);

        // 1. 获取流程实例信息
        InstInfoPO instInfo = instInfoMapper.selectByInstId(request.getInstId());
        if (instInfo == null) {
            throw new ServiceException("流程实例不存在: " + request.getInstId());
        }

        // 2. 检查流程是否已结束
        if (instInfo.getStatus() != null && instInfo.getStatus() == 3) {
            return new UrgeResult(false, "流程已结束，无法催办", 0, new ArrayList<>());
        }

        // 3. 获取当前任务信息
        TaskQuery taskQuery = taskService.createTaskQuery()
                .processInstanceId(request.getInstId())
                .taskAssignee(request.getTargetUserId())
                .active();

        Task task = taskQuery.singleResult();

        String currentStepId = null;
        String currentStepName = null;
        String currentTaskId = null;

        if (task != null) {
            currentStepId = task.getTaskDefinitionKey();
            currentStepName = task.getName();
            currentTaskId = task.getId();
        }

        // 4. 调用领域服务进行催办
        UrgeRecord record = urgeInfraService.urgeSingleUser(
                request.getInstId(),
                instInfo.getProcId(),
                instInfo.getProcKey(),
                currentStepId,
                currentStepName,
                currentTaskId,
                urgeUserId,
                urgeUserName,
                request.getTargetUserId(),
                request.getTargetUserName(),
                request.getRemark()
        );

        // 5. 发送催办通知
        if (record.result() == UrgeResultEnum.SUCCESS) {
            sendUrgeNotification(record.targetUserId(), instInfo, urgeUserName);
        }

        // 6. 构建返回结果
        List<UrgeResult.UrgeDetail> details = List.of(
                new UrgeResult.UrgeDetail(
                        record.targetUserId(),
                        record.targetUserName(),
                        record.result().getCode(),
                        record.result().getDescription(),
                        record.message()
                )
        );

        return new UrgeResult(
                record.result() == UrgeResultEnum.SUCCESS,
                record.message(),
                record.result() == UrgeResultEnum.SUCCESS ? 1 : 0,
                details
        );
    }

    /**
     * 获取流程实例的催办记录
     */
    public List<UrgeRecordVO> getUrgeRecords(String instId) {
        List<WfUrgeRecordPO> poList = urgeInfraService.getUrgeRecords(instId);
        return WorkflowPOConverter.INSTANCE.toUrgeRecordVOList(poList);
    }

    public List<UrgeRecordVO> getRecentUrgeRecords(String instId, int limit) {
        List<WfUrgeRecordPO> poList = urgeInfraService.getRecentUrgeRecords(instId, limit);
        return WorkflowPOConverter.INSTANCE.toUrgeRecordVOList(poList);
    }

    /**
     * 获取催办状态
     *
     * @param instId 流程实例ID
     * @param userId 当前用户ID（催办人）
     * @return 催办状态
     */
    public UrgeStatusResult getUrgeStatus(String instId, String userId) {
        List<WfUrgeRecordPO> records = urgeInfraService.getUrgeRecords(instId);

        LocalDateTime lastUrgeTime = null;
        int totalUrgeCount = 0;

        if (records != null && !records.isEmpty()) {
            lastUrgeTime = records.stream()
                    .filter(r -> userId.equals(r.getUrgeUserId()))
                    .map(WfUrgeRecordPO::getUrgeTime)
                    .filter(java.util.Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            totalUrgeCount = (int) records.stream()
                    .filter(r -> userId.equals(r.getUrgeUserId()))
                    .count();
        }

        boolean canUrge = !isUrgeLimited(instId, userId);

        return new UrgeStatusResult(
                lastUrgeTime,
                totalUrgeCount,
                canUrge,
                canUrge ? null : lastUrgeTime.plusMinutes(URGE_INTERVAL_MINUTES)
        );
    }

    /**
     * 检查催办是否被限制
     */
    private boolean isUrgeLimited(String instId, String userId) {
        String key = URGE_LIMIT_KEY_PREFIX + "global:" + instId + ":" + userId;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    /**
     * 获取催办历史（按被催办人聚合）
     *
     * @param instId 流程实例ID
     * @return 催办历史列表
     */
    public List<UrgeHistoryResult> getUrgeHistory(String instId) {
        List<WfUrgeRecordPO> records = urgeInfraService.getUrgeRecords(instId);

        if (records == null || records.isEmpty()) {
            return List.of();
        }

        return records.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        r -> r.getUrgeUserId() + "-" + r.getTargetUserId()
                ))
                .values()
                .stream()
                .map(group -> {
                    WfUrgeRecordPO first = group.get(0);
                    return new UrgeHistoryResult(
                            first.getUrgeUserId(),
                            first.getUrgeUserName(),
                            first.getTargetUserId(),
                            first.getTargetUserName(),
                            group.size(),
                            group.stream()
                                    .map(WfUrgeRecordPO::getUrgeTime)
                                    .filter(java.util.Objects::nonNull)
                                    .max(LocalDateTime::compareTo)
                                    .orElse(null)
                    );
                })
                .sorted((a, b) -> {
                    if (a.lastUrgeTime() == null && b.lastUrgeTime() == null) return 0;
                    if (a.lastUrgeTime() == null) return 1;
                    if (b.lastUrgeTime() == null) return -1;
                    return b.lastUrgeTime().compareTo(a.lastUrgeTime());
                })
                .toList();
    }

    /**
     * 催办状态结果
     */
    public record UrgeStatusResult(
            LocalDateTime lastUrgeTime,
            int totalUrgeCount,
            boolean canUrge,
            LocalDateTime nextUrgeTime
    ) {}

    /**
     * 催办历史结果
     */
    public record UrgeHistoryResult(
            String fromUserId,
            String fromUserName,
            String toUserId,
            String toUserName,
            int urgeCount,
            LocalDateTime lastUrgeTime
    ) {}

    /**
     * 从流程变量中获取用户名称
     */
    private String getUserNameFromVariables(String instId, String userId) {
        try {
            Map<String, Object> variables = runtimeService.getVariables(instId);
            if (variables != null && variables.containsKey("user_" + userId + "_name")) {
                return (String) variables.get("user_" + userId + "_name");
            }
        } catch (Exception e) {
            log.debug("获取用户名称失败: instId={}, userId={}", instId, userId);
        }
        return userId;
    }

    /**
     * 发送催办通知
     */
    private void sendUrgeNotification(String targetUserId, InstInfoPO instInfo, String urgeUserName) {
        try {
            Map<String, Object> notifyVars = new HashMap<>();
            notifyVars.put("type", "URGE");
            notifyVars.put("instId", instInfo.getInstId());
            notifyVars.put("instName", instInfo.getName());
            notifyVars.put("procName", instInfo.getProcessName());
            notifyVars.put("urgency", instInfo.getUrgency());
            notifyVars.put("urgencyName", getUrgencyName(instInfo.getUrgency()));
            notifyVars.put("urgeUserName", urgeUserName);
            notifyVars.put("urgeTime", LocalDateTime.now().toString());

            // 迁移收口：催办动作必须落真实通知记录，避免“日志显示成功但消息中心无数据”的假可用。
            notificationApplicationService.sendUrgeNotification(
                    targetUserId,
                    instInfo.getInstId(),
                    null,
                    "催办提醒",
                    "您有待办流程需要处理：" + (instInfo.getName() != null ? instInfo.getName() : instInfo.getProcessName())
            );

            log.info("催办通知已发送: targetUserId={}, instId={}", targetUserId, instInfo.getInstId());
        } catch (Exception e) {
            log.error("发送催办通知失败: targetUserId={}, instId={}", targetUserId, instInfo.getInstId(), e);
        }
    }

    /**
     * 获取紧急程度名称
     */
    private String getUrgencyName(String urgency) {
        if (urgency == null) return "普通";
        return switch (urgency.toLowerCase()) {
            case "urgent" -> "紧急";
            case "very_urgent" -> "非常紧急";
            default -> "普通";
        };
    }
}
