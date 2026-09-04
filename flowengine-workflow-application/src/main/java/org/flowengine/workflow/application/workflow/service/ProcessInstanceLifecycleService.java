package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.event.InstanceStartedEvent;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 流程实例生命周期服务
 * 负责流程实例的启动、挂起、激活、终止等生命周期管理
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceLifecycleService {

    private final ProcessInstanceRepository processInstanceRepository;
    private final FlowableEngineService flowableEngineService;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final WorkflowStartStepApplicationService workflowStartStepApplicationService;
    private final ProcessOperateLogService processOperateLogService;

    /**
     * 启动流程实例
     * 
     * @param dto 启动参数
     * @param userId 发起人
     * @return 流程实例视图
     */
    @Transactional(rollbackFor = Exception.class)
    public ProcessInstanceVO start(ProcessInstanceCreateDTO dto, String userId) {
        log.info("启动流程实例: procKey={}, procId={}, title={}, userId={}", 
                dto.getProcKey(), dto.getProcId(), dto.getTitle(), userId);

        // 创建流程实例
        ProcessInstance instance = ProcessInstance.builder()
                .processDefinitionKey(dto.getProcKey())
                .processDefinitionId(dto.getProcId())
                .businessKey(dto.getBusinessKey())
                .name(dto.getTitle())
                .startUserId(userId)
                .status(ProcessInstance.STATUS_RUNNING)
                .startTime(LocalDateTime.now())
                .build();

        // 保存流程实例
        instance = processInstanceRepository.save(instance);

        // 启动 Flowable 流程实例
        try {
            Map<String, Object> variables = dto.getVariables() != null ? dto.getVariables() : new HashMap<>();
            variables.put("instId", instance.getId());
            variables.put("starter", userId);
            
            flowableEngineService.startProcessInstance(dto.getProcKey(), instance.getId(), variables);
        } catch (Exception e) {
            log.error("Flowable 流程实例启动失败: instId={}, error={}", instance.getId(), e.getMessage(), e);
            // 即使 Flowable 启动失败，业务实例已保存，通过定时任务清理
            throw new WorkflowBusinessException("流程实例启动失败: " + e.getMessage(), e);
        }

        // 初始化第一个步骤
        Set<String> assigneeUsers = new HashSet<>();
        try {
            WorkflowStartStepApplicationService.StartStepInitContext stepCtx = 
                    WorkflowStartStepApplicationService.StartStepInitContext.builder()
                            .instId(instance.getId())
                            .procId(dto.getProcId())
                            .procKey(dto.getProcKey())
                            .starterId(userId)
                            .startMode(StartMode.MANUAL_START)
                            .triggerScene(TriggerScene.FRONTEND_BUTTON)
                            .variables(dto.getVariables())
                            .build();
            
            WorkflowStartStepApplicationService.StartStepResult stepResult = 
                    workflowStartStepApplicationService.initStartStep(stepCtx);
            
            if (stepResult != null && stepResult.getAssigneeUsers() != null) {
                assigneeUsers.addAll(stepResult.getAssigneeUsers());
            }
            
            // 兜底：至少包含发起人
            if (assigneeUsers.isEmpty()) {
                assigneeUsers.add(userId);
            }
        } catch (Exception e) {
            log.warn("初始化第一个步骤失败: instId={}, error={}", instance.getId(), e.getMessage(), e);
            assigneeUsers.add(userId);
        }

        // 发布启动事件
        try {
            InstanceStartedEvent event = InstanceStartedEvent.builder()
                    .instId(instance.getId())
                    .procId(dto.getProcId())
                    .procKey(dto.getProcKey())
                    .starterId(userId)
                    .assigneeUsers(assigneeUsers)
                    .emittedAt(LocalDateTime.now())
                    .build();
            applicationEventPublisher.publishEvent(event);
        } catch (Exception e) {
            log.warn("发布启动事件失败: instId={}, error={}", instance.getId(), e.getMessage());
        }

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instance.getId(), null, null,
                    "START_PROCESS",
                    userId, userId,
                    "发起流程：" + (dto.getTitle() != null ? dto.getTitle() : dto.getProcKey()),
                    null, null, null,
                    String.format("{\"procKey\":\"%s\",\"title\":\"%s\"}", 
                            dto.getProcKey(), dto.getTitle()));
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instance.getId(), e.getMessage());
        }

        log.info("启动流程实例成功: instId={}", instance.getId());

        return new ProcessInstanceVO(
                instance.getId(),
                instance.getName(),
                null, // sn
                instance.getStartUserId(),
                null, // starterName
                instance.getProcessDefinitionId(),
                instance.getProcessDefinitionKey(),
                instance.getName(),
                convertStatus(instance.getStatus()),
                null, // holdUpStatus
                null, // timeOutStatus
                null, // urgency
                instance.getBusinessKey(),
                null, // businessType
                instance.getStartTime(),
                instance.getEndTime(),
                instance.getStartTime()
        );
    }

    /**
     * 挂起流程实例
     * 
     * @param instId 流程实例ID
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void suspend(String instId, String userId) {
        log.info("挂起流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        if (ProcessInstance.STATUS_SUSPENDED.equals(instance.getStatus())) {
            log.warn("流程实例已挂起: instId={}", instId);
            throw new WorkflowBusinessException("流程实例已挂起");
        }

        try {
            flowableEngineService.suspendProcessInstance(instId);
            instance.suspend();
            processInstanceRepository.update(instance);
            log.info("挂起流程实例成功: instId={}", instId);
        } catch (Exception e) {
            log.error("挂起流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException("挂起流程实例失败: " + e.getMessage());
        }
    }

    /**
     * 激活流程实例
     * 
     * @param instId 流程实例ID
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void activate(String instId, String userId) {
        log.info("激活流程实例: instId={}, userId={}", instId, userId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            flowableEngineService.activateProcessInstance(instId);
            instance.activate();
            processInstanceRepository.update(instance);
            log.info("激活流程实例成功: instId={}", instId);
        } catch (Exception e) {
            log.error("激活流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException("激活流程实例失败: " + e.getMessage());
        }
    }

    /**
     * 终止流程实例
     * 
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void terminate(String instId, String stepId) {
        log.info("终止流程实例: instId={}, stepId={}", instId, stepId);
        
        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        
        instance.setStatus(ProcessInstance.STATUS_TERMINATED);
        instance.setEndTime(LocalDateTime.now());
        processInstanceRepository.update(instance);
    }

    /**
     * 取消流程实例
     * 
     * @param instId 流程实例ID
     * @param reason 取消原因
     * @param userId 操作人
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String instId, String reason, String userId) {
        log.info("取消流程实例: instId={}, reason={}, userId={}", instId, reason, userId);

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));

        flowableEngineService.deleteProcessInstance(instId, reason);

        instance.cancel(reason, userId);
        processInstanceRepository.update(instance);

        log.info("取消流程实例成功: instId={}", instId);
    }

    /**
     * 重启流程实例
     * 
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void restart(String instId) {
        log.info("重启流程实例: instId={}", instId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        if (!ProcessInstance.STATUS_TERMINATED.equals(instance.getStatus())) {
            throw new WorkflowBusinessException("当前流程实例状态不是已终止，无法重启");
        }

        instance.activate();
        processInstanceRepository.update(instance);
        log.info("重启流程实例成功: instId={}", instId);
    }

    /**
     * 转换状态为整型
     * 
     * @param status 状态字符串
     * @return 状态整型
     */
    private Integer convertStatus(String status) {
        if (status == null) return null;
        return switch (status) {
            case ProcessInstance.STATUS_RUNNING -> 1;
            case ProcessInstance.STATUS_COMPLETED -> 2;
            case ProcessInstance.STATUS_CANCELLED -> 0;
            case ProcessInstance.STATUS_SUSPENDED -> 3;
            case ProcessInstance.STATUS_TERMINATED -> 9;
            default -> null;
        };
    }

    /**
     * 获取 Flowable 引擎服务（供外部调用）
     * 
     * @return Flowable 引擎服务
     */
    public org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService getFlowableEngineService() {
        return flowableEngineService;
    }

    /**
     * 彻底删除流程实例
     * 
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteLogic(String instId) {
        log.info("彻底删除流程实例: instId={}", instId);
        
        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            instance.setStatus("2"); // 2=彻底删除
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("彻底删除流程实例成功: instId={}, deleteStatus=2", instId);
        } catch (Exception e) {
            log.error("彻底删除流程实例失败: instId={}", instId, e);
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_DELETE_FAIL.getMessage());
        }
    }

    /**
     * 删除流程实例（逻辑删除）
     * 
     * @param instId 流程实例ID
     * @param reason 删除原因
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteProcessInst(String instId, String reason, String operatorId) {
        log.info("删除流程实例（逻辑删除）: instId={}, reason={}, operatorId={}", instId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        try {
            flowableEngineService.deleteProcessInstance(instId, reason);
        } catch (Exception e) {
            log.warn("Flowable引擎删除失败，继续标记逻辑删除: instId={}, error={}", instId, e.getMessage());
        }

        try {
            instance.setDeleteStatus(1); // 1=已删除
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("删除流程实例成功（逻辑删除）: instId={}, deleteStatus=1", instId);
        } catch (Exception e) {
            log.error("标记逻辑删除失败: instId={}", instId, e);
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_DELETE_FAIL.getMessage());
        }
    }

    /**
     * 恢复流程实例
     * 
     * @param instId 流程实例ID
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void restoreProcessInst(String instId, String operatorId) {
        log.info("恢复流程实例: instId={}, operatorId={}", instId, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除"));

        if (instance.getDeleteStatus() == null || !instance.getDeleteStatus().equals(1)) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage() + "或未删除");
        }

        instance.setDeleteStatus(0); // 0=未删除
        instance.setUpdateTime(LocalDateTime.now());
        processInstanceRepository.update(instance);

        try {
            flowableEngineService.activateProcessInstance(instId);
            log.info("Flowable引擎激活成功: instId={}", instId);
        } catch (Exception e) {
            log.warn("Flowable引擎激活失败，本地恢复已完成: instId={}, error={}", instId, e.getMessage());
        }

        log.info("恢复流程实例成功: instId={}, deleteStatus=0", instId);
    }

    /**
     * 停止流程实例
     * 
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param reason 终止原因
     * @param operatorId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void stopProcessInst(String instId, String stepId, String reason, String operatorId) {
        log.info("停止流程: instId={}, stepId={}, reason={}, operatorId={}", instId, stepId, reason, operatorId);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException(WorkflowErrorCode.FLOW_INST_CHANGE_URGENCY_ID_NULL.getMessage());
        }

        ProcessInstance instance = processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException(WorkflowErrorCode.FLOW_INST_NOT_EXIST.getMessage()));

        // 检查 Flowable 引擎中是否存在该实例
        boolean engineHasInstance = false;
        try {
            var runtimeService = flowableEngineService.getProcessEngine().getRuntimeService();
            var engineInst = runtimeService.createProcessInstanceQuery().processInstanceId(instId).singleResult();
            engineHasInstance = (engineInst != null);
        } catch (Exception e) {
            log.warn("检查Flowable引擎实例失败: instId={}, error={}", instId, e.getMessage());
        }

        try {
            if (engineHasInstance) {
                flowableEngineService.stopProcessInstance(instId, reason);
            } else {
                log.warn("流程实例在Flowable引擎中不存在，仅更新本地状态: instId={}", instId);
            }
            instance.setStatus("9"); // 9=已终止
            instance.setUpdateTime(LocalDateTime.now());
            processInstanceRepository.update(instance);
            log.info("停止流程成功: instId={}, status=9, engineExists={}", instId, engineHasInstance);
        } catch (Exception e) {
            log.error("停止流程失败: instId={}", instId, e);
            throw new WorkflowBusinessException("停止流程失败: " + e.getMessage());
        }
    }
}
