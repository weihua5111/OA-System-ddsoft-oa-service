package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.UrgeProcessDTO;
import org.flowengine.workflow.application.workflow.dto.UrgeResultVO;
import org.flowengine.workflow.application.workflow.dto.UrgeTargetVO;
import org.flowengine.workflow.application.workflow.vo.InstUrgeVO;
import org.flowengine.workflow.domain.enums.UrgeTypeEnum;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 流程催办应用服务
 * 提供流程催办功能，支持催促全部待办人和单独催促一人
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class WorkflowUrgeApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowUrgeApplicationService.class);

    private final InstInfoMapper instInfoMapper;
    private final InstUrgeMapper instUrgeMapper;
    private final FlowableEngineService flowableEngineService;
    private final NotificationApplicationService notificationApplicationService;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 催办全部待办人
     * 对应前端 /process/workFlowInstUrge
     *
     * @param dto 催办请求
     * @param operatorId 操作人ID
     * @return 催办结果
     */
    @Transactional(rollbackFor = Exception.class)
    public UrgeResultVO workFlowInstUrge(UrgeProcessDTO dto, String operatorId) {
        log.info("催办全部待办人: instId={}, operatorId={}", dto.getInstId(), operatorId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(dto.getInstId());
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + dto.getInstId());
        }

        // 获取所有待办任务及其办理人
        List<Map<String, Object>> pendingTasks = flowableEngineService.getPendingTasksByInstanceId(dto.getInstId());
        if (pendingTasks == null || pendingTasks.isEmpty()) {
            return new UrgeResultVO(true, 0, "当前没有待办任务", List.of());
        }

        List<UrgeTargetVO> targets = new ArrayList<>();
        int successCount = 0;

        for (Map<String, Object> task : pendingTasks) {
            String taskId = String.valueOf(task.get("taskId"));
            String assignee = String.valueOf(task.get("assignee"));
            String stepName = String.valueOf(task.get("stepName"));

            if (assignee != null && !assignee.isBlank() && !"null".equals(assignee)) {
                // 发送催促通知
                sendUrgeNotification(dto.getInstId(), taskId, assignee, stepName,
                        dto.getMessage() != null ? dto.getMessage() : "您有待办任务需要处理，请及时办理。");

                // 记录催促日志
                saveUrgeRecord(dto.getInstId(), taskId, stepName, operatorId, assignee, dto.getMessage());

                targets.add(new UrgeTargetVO(assignee, null, taskId, stepName));
                successCount++;
            }
        }

        log.info("催办完成: instId={}, successCount={}", dto.getInstId(), successCount);

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        try {
            processOperateLogService.addInstOperateLog(
                    dto.getInstId(), null, null,
                    "URGE",
                    operatorId, operatorId,
                    "催办全部待办人（" + successCount + " 人）",
                    dto.getMessage(),
                    null,
                    null,
                    String.format("{\"urgeCount\":%d,\"targets\":%s}",
                            successCount,
                            targets.stream().map(t -> "\"" + t.getUserId() + "\"").toList()));
        } catch (Exception logErr) {
            log.warn("[催办] 操作日志写入失败（不影响催办）: instId={}, err={}", dto.getInstId(), logErr.getMessage());
        }

        return new UrgeResultVO(true, successCount,
                "催办成功，已通知 " + successCount + " 个待办人", targets);
    }

    /**
     * 单独催办一人
     * 对应前端 /process/workFlowInstSingleUserUrge
     *
     * @param dto 催办请求（包含instId和userId）
     * @param operatorId 操作人ID
     * @return 催办结果
     */
    @Transactional(rollbackFor = Exception.class)
    public UrgeResultVO workFlowSingleUserUrge(UrgeProcessDTO dto, String operatorId) {
        log.info("单独催办一人: instId={}, userId={}, operatorId={}", dto.getInstId(), dto.getUserId(), operatorId);

        if (dto.getUserId() == null || dto.getUserId().isBlank()) {
            throw new WorkflowBusinessException("被催办人ID不能为空");
        }

        InstInfoPO instInfo = instInfoMapper.selectByInstId(dto.getInstId());
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + dto.getInstId());
        }

        // 获取该用户在此实例下的待办任务
        List<Map<String, Object>> userTasks = flowableEngineService.getPendingTasksByInstanceAndUser(dto.getInstId(), dto.getUserId());
        if (userTasks == null || userTasks.isEmpty()) {
            return new UrgeResultVO(true, 0, "该用户没有待办任务", List.of());
        }

        List<UrgeTargetVO> targets = new ArrayList<>();
        int successCount = 0;

        for (Map<String, Object> task : userTasks) {
            String taskId = String.valueOf(task.get("taskId"));
            String stepName = String.valueOf(task.get("stepName"));

            // 发送催促通知
            sendUrgeNotification(dto.getInstId(), taskId, dto.getUserId(), stepName,
                    dto.getMessage() != null ? dto.getMessage() : "您有待办任务需要处理，请及时办理。");

            // 记录催促日志
            saveUrgeRecord(dto.getInstId(), taskId, stepName, operatorId, dto.getUserId(), dto.getMessage());

            targets.add(new UrgeTargetVO(dto.getUserId(), null, taskId, stepName));
            successCount++;
        }

        log.info("单独催办完成: instId={}, userId={}, successCount={}", dto.getInstId(), dto.getUserId(), successCount);

        // 20260729-新增：写操作日志到 fe_wf_operate_log。
        try {
            processOperateLogService.addInstOperateLog(
                    dto.getInstId(), null, null,
                    "URGE_SINGLE",
                    operatorId, operatorId,
                    "单独催办用户：" + dto.getUserId(),
                    dto.getMessage(),
                    null,
                    null,
                    String.format("{\"targetUser\":\"%s\",\"taskCount\":%d}", dto.getUserId(), successCount));
        } catch (Exception logErr) {
            log.warn("[催办] 操作日志写入失败（不影响催办）: instId={}, err={}", dto.getInstId(), logErr.getMessage());
        }

        return new UrgeResultVO(true, successCount,
                "催办成功，已通知用户", targets);
    }

    /**
     * 发送催促通知
     */
    private void sendUrgeNotification(String instId, String taskId, String userId, String stepName, String message) {
        log.debug("发送催促通知: instId={}, taskId={}, userId={}", instId, taskId, userId);
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        String title = "流程催促提醒: " + (instInfo != null ? instInfo.getName() : "流程") + " - " + stepName;
        String content = message;
        notificationApplicationService.sendNotification(userId, title, content, "URGE");
    }

    /**
     * 保存催促记录
     */
    private void saveUrgeRecord(String instId, String taskId, String stepName,
                                 String operatorId, String targetUserId, String message) {
        InstUrgePO urgeRecord = new InstUrgePO();
        urgeRecord.setInstId(instId);
        urgeRecord.setTaskId(taskId);
        urgeRecord.setStepName(stepName);
        urgeRecord.setFromUserId(operatorId);
        urgeRecord.setToUserId(targetUserId);
        urgeRecord.setMessage(message);
        urgeRecord.setOperator(operatorId);
        urgeRecord.setUrgeTime(LocalDateTime.now());
        urgeRecord.setCreateTime(LocalDateTime.now());
        urgeRecord.setDelFlag(0);
        instUrgeMapper.insert(urgeRecord);
    }

    /**
     * 查询催促记录
     */
    public List<InstUrgeVO> getUrgeRecords(String instId) {
        log.info("查询催促记录: instId={}", instId);
        List<InstUrgePO> poList = instUrgeMapper.selectByInstId(instId);
        return WorkflowPOConverter.INSTANCE.toInstUrgeVOList(poList);
    }

    /**
     * 统计用户被催促次数
     */
    public int countUserUrges(String userId) {
        return instUrgeMapper.countByToUserId(userId);
    }
}
