package org.flowengine.workflow.infrastructure.service;

import org.flowengine.workflow.domain.service.IProcessInstanceManagementDomainService;
import org.flowengine.workflow.domain.service.ProcessInstanceManagementDomainService;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstHoldUpPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 流程实例管理基础设施服务
 * 实现 IProcessInstanceManagementDomainService 接口
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class ProcessInstanceManagementInfraService
        implements IProcessInstanceManagementDomainService, ProcessInstanceManagementDomainService {

    private static final Logger log = LoggerFactory.getLogger(ProcessInstanceManagementInfraService.class);

    public static final int STATUS_APPLY = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_COMPLETED = 3;
    public static final int STATUS_WITHDRAWN = 0;
    public static final int STATUS_TERMINATED = 9;
    public static final int DELETE_STATUS_NORMAL = 0;
    public static final int DELETE_STATUS_DELETED = 1;
    public static final int DELETE_STATUS_LOGIC = 2;

    public static final int HOLD_UP_STATUS_NORMAL = 0;
    public static final int HOLD_UP_STATUS_SUSPENDED = 1;

    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;
    private final InstHoldUpInfraService instHoldUpInfraService;

    public ProcessInstanceManagementInfraService(InstInfoMapper instInfoMapper,
                                                FlowableEngineService flowableEngineService,
                                                InstHoldUpInfraService instHoldUpInfraService) {
        this.instInfoMapper = instInfoMapper;
        this.flowableEngineService = flowableEngineService;
        this.instHoldUpInfraService = instHoldUpInfraService;
    }

    @Override
    public boolean executePhysicalDeletion(String instId) {
        log.info("物理删除流程实例: instId={}", instId);
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        try {
            flowableEngineService.deleteProcessInstance(instId, "管理员删除");
        } catch (Exception e) {
            log.warn("删除Flowable流程实例失败: instId={}", instId, e);
        }
        int deleted = instInfoMapper.delete(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>()
                        .eq(InstInfoPO::getInstId, instId)
        );
        log.info("物理删除完成: instId={}, rowsAffected={}", instId, deleted);
        return deleted > 0;
    }

    @Override
    public boolean executeLogicalDeletion(String instId, int deleteStatus) {
        log.info("逻辑删除流程实例: instId={}, deleteStatus={}", instId, deleteStatus);
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        po.setDeleteStatus(deleteStatus);
        po.setUpdateTime(LocalDateTime.now());
        int updated = instInfoMapper.updateById(po);
        log.info("逻辑删除完成: instId={}, rowsAffected={}", instId, updated);
        return updated > 0;
    }

    @Override
    public boolean executeRestoration(String instId) {
        log.info("恢复流程实例: instId={}", instId);
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        if (po.getDeleteStatus() == DELETE_STATUS_NORMAL) {
            log.info("流程实例未删除，无需恢复: instId={}", instId);
            return true;
        }
        po.setDeleteStatus(DELETE_STATUS_NORMAL);
        po.setUpdateTime(LocalDateTime.now());
        int updated = instInfoMapper.updateById(po);
        log.info("恢复完成: instId={}, rowsAffected={}", instId, updated);
        return updated > 0;
    }

    @Override
    public boolean executeTermination(String instId, String reason) {
        log.info("终止流程实例: instId={}, reason={}", instId, reason);
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        if (po.getStatus() != STATUS_RUNNING && po.getStatus() != STATUS_APPLY) {
            log.warn("流程实例状态不允许终止: instId={}, status={}", instId, po.getStatus());
            return false;
        }
        try {
            flowableEngineService.deleteProcessInstance(instId, reason != null ? reason : "管理员终止");
        } catch (Exception e) {
            log.warn("终止Flowable流程实例失败: instId={}", instId, e);
        }
        po.setStatus(STATUS_TERMINATED);
        po.setUpdateTime(LocalDateTime.now());
        int updated = instInfoMapper.updateById(po);
        log.info("终止完成: instId={}, rowsAffected={}", instId, updated);
        return updated > 0;
    }

    @Override
    public boolean updateWorkName(String instId, String workName) {
        log.info("更新工作名称: instId={}, workName={}", instId, workName);
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        po.setName(workName);
        po.setUpdateTime(LocalDateTime.now());
        int updated = instInfoMapper.updateById(po);
        log.info("更新工作名称完成: instId={}, rowsAffected={}", instId, updated);
        return updated > 0;
    }

    @Override
    public Map<String, Object> getProfileSummary(String procId, String instId, String stepId, String taskId) {
        log.info("获取Profile: procId={}, instId={}, stepId={}, taskId={}", procId, instId, stepId, taskId);
        Map<String, Object> profile = new HashMap<>();
        profile.put("timestamp", System.currentTimeMillis());
        if (instId != null && !instId.isBlank()) {
            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po != null) {
                profile.put("instId", po.getInstId());
                profile.put("name", po.getName());
                profile.put("sn", po.getSn());
                profile.put("status", po.getStatus());
                profile.put("statusName", getStatusName(po.getStatus()));
                profile.put("urgency", po.getUrgency());
                profile.put("urgencyName", getUrgencyName(po.getUrgency()));
                profile.put("starter", po.getStarter());
                profile.put("startTime", po.getStartime());
                profile.put("currentStepId", po.getCurrentStepId());
                profile.put("currentStepName", po.getCurrentStepName());
                profile.put("procKey", po.getProcKey());
                profile.put("procId", po.getProcId());
                profile.put("businessKey", po.getBusinessKey());
                profile.put("businessType", po.getBusinessType());
            }
        }
        if (procId != null && !procId.isBlank()) {
            profile.put("procId", procId);
        }
        if (stepId != null && !stepId.isBlank()) {
            profile.put("stepId", stepId);
        }
        if (taskId != null && !taskId.isBlank()) {
            profile.put("taskId", taskId);
            try {
                Map<String, Object> variables = flowableEngineService.getTaskVariables(taskId);
                profile.put("variables", variables);
            } catch (Exception e) {
                log.warn("获取任务变量失败: taskId={}", taskId, e);
                profile.put("variables", new HashMap<>());
            }
        }
        return profile;
    }

    @Override
    public ValidationResult validateOperation(String instId, int... requiredStatus) {
        InstInfoPO po = instInfoMapper.selectByInstId(instId);
        if (po == null) {
            return new ValidationResult(false, "流程实例不存在");
        }
        if (po.getDeleteStatus() != DELETE_STATUS_NORMAL) {
            return new ValidationResult(false, "流程实例已删除");
        }
        if (requiredStatus.length > 0) {
            boolean statusMatch = false;
            for (int status : requiredStatus) {
                if (po.getStatus() == status) {
                    statusMatch = true;
                    break;
                }
            }
            if (!statusMatch) {
                return new ValidationResult(false, "流程实例状态不允许此操作，当前状态：" + getStatusName(po.getStatus()));
            }
        }
        return new ValidationResult(true, null);
    }

    @Override
    public List<String> getMyRelatedInstanceIds(String userId, String keyword, String relateType, int page, int size) {
        log.info("获取我的相关实例ID: userId={}, keyword={}, relateType={}", userId, keyword, relateType);
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<InstInfoPO>();
        wrapper.eq(InstInfoPO::getDeleteStatus, DELETE_STATUS_NORMAL);
        if (relateType != null && !relateType.isBlank()) {
            switch (relateType.toLowerCase()) {
                case "launch" -> wrapper.eq(InstInfoPO::getStarter, userId);
                case "handle" -> wrapper.and(w -> w.eq(InstInfoPO::getStarter, userId));
                case "cc" -> wrapper.like(InstInfoPO::getStarter, userId);
                default -> wrapper.eq(InstInfoPO::getStarter, userId);
            }
        } else {
            wrapper.eq(InstInfoPO::getStarter, userId);
        }
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(InstInfoPO::getName, keyword)
                    .or()
                    .like(InstInfoPO::getSn, keyword));
        }
        wrapper.orderByDesc(InstInfoPO::getStartime);
        return instInfoMapper.selectPage(
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(page, size),
                wrapper
        ).getRecords().stream()
                .map(InstInfoPO::getInstId)
                .collect(Collectors.toList());
    }

    private String getStatusName(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case STATUS_APPLY -> "申请";
            case STATUS_RUNNING -> "执行中";
            case STATUS_COMPLETED -> "已办结";
            case STATUS_WITHDRAWN -> "已撤回";
            case STATUS_TERMINATED -> "已终止";
            default -> "未知";
        };
    }

    private String getUrgencyName(String urgency) {
        if (urgency == null) return "普通";
        return switch (urgency.toLowerCase()) {
            case "urgent", "紧急" -> "紧急";
            case "very_urgent", "非常紧急", "加急" -> "非常紧急";
            default -> "普通";
        };
    }

    // ==================== 挂起/恢复功能实现 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SuspendResult suspendProcessInstance(String instId, Long userId, String userName, String reason) {
        log.info("挂起流程实例: instId={}, userId={}, userName={}, reason={}",
                instId, userId, userName, reason);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return new SuspendResult(false, "流程实例不存在", null);
        }
        if (instInfo.getDeleteStatus() != DELETE_STATUS_NORMAL) {
            return new SuspendResult(false, "流程实例已删除", null);
        }
        if (instInfo.getStatus() != STATUS_RUNNING && instInfo.getStatus() != STATUS_APPLY) {
            return new SuspendResult(false, "流程实例状态不允许挂起，当前状态：" + getStatusName(instInfo.getStatus()), null);
        }
        if (instHoldUpInfraService.isSuspended(instId)) {
            return new SuspendResult(false, "流程实例已处于挂起状态", null);
        }
        if (!instInfo.getStarter().equals(String.valueOf(userId))) {
            return new SuspendResult(false, "只有流程发起人可以挂起流程", null);
        }

        LocalDateTime suspendTime = LocalDateTime.now();
        instHoldUpInfraService.createHoldUpRecord(instId, userId, userName, reason);
        instHoldUpInfraService.updateInstHoldUpStatus(instId, HOLD_UP_STATUS_SUSPENDED);

        log.info("挂起流程实例成功: instId={}, suspendTime={}", instId, suspendTime);
        return new SuspendResult(true, "挂起成功", suspendTime);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean activateProcessInstance(String instId, Long userId, String userName, String reason) {
        log.info("恢复流程实例: instId={}, userId={}, userName={}, reason={}",
                instId, userId, userName, reason);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            log.warn("流程实例不存在: instId={}", instId);
            return false;
        }
        if (!instHoldUpInfraService.isSuspended(instId)) {
            log.warn("流程实例未挂起: instId={}", instId);
            return false;
        }

        InstHoldUpPO holdUpRecord = instHoldUpInfraService.getHoldUpRecord(instId);
        if (holdUpRecord == null || !holdUpRecord.getHoldUpUserId().equals(userId)) {
            log.warn("只有挂起人可以恢复流程: instId={}, holdUpUserId={}, userId={}",
                    instId, holdUpRecord != null ? holdUpRecord.getHoldUpUserId() : null, userId);
            return false;
        }

        instHoldUpInfraService.activateRecord(instId, userId, userName, reason);
        instHoldUpInfraService.updateInstHoldUpStatus(instId, HOLD_UP_STATUS_NORMAL);

        log.info("恢复流程实例成功: instId={}", instId);
        return true;
    }

    @Override
    public SuspendStatus getSuspendStatus(String instId) {
        log.debug("获取挂起状态: instId={}", instId);

        InstHoldUpPO record = instHoldUpInfraService.getHoldUpRecord(instId);
        if (record == null) {
            return new SuspendStatus(false, null, null, null, null, false);
        }

        boolean isSuspended = record.getActivateTime() == null;
        boolean canActivate = isSuspended && record.getHoldUpUserId() != null;

        return new SuspendStatus(
                isSuspended,
                record.getHoldUpUserId(),
                record.getHoldUpUserName(),
                record.getHoldUpTime(),
                record.getHoldUpReason(),
                canActivate
        );
    }

    @Override
    public ValidationResult validateSuspendPermission(String instId, Long userId) {
        log.debug("验证挂起权限: instId={}, userId={}", instId, userId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return new ValidationResult(false, "流程实例不存在");
        }
        if (instInfo.getDeleteStatus() != DELETE_STATUS_NORMAL) {
            return new ValidationResult(false, "流程实例已删除");
        }
        if (instInfo.getStatus() != STATUS_RUNNING && instInfo.getStatus() != STATUS_APPLY) {
            return new ValidationResult(false, "流程实例状态不允许挂起");
        }
        if (instHoldUpInfraService.isSuspended(instId)) {
            return new ValidationResult(false, "流程实例已处于挂起状态");
        }
        if (!instInfo.getStarter().equals(String.valueOf(userId))) {
            return new ValidationResult(false, "只有流程发起人可以挂起流程");
        }

        return new ValidationResult(true, null);
    }

    @Override
    public ValidationResult validateActivatePermission(String instId, Long userId) {
        log.debug("验证恢复权限: instId={}, userId={}", instId, userId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return new ValidationResult(false, "流程实例不存在");
        }
        if (!instHoldUpInfraService.isSuspended(instId)) {
            return new ValidationResult(false, "流程实例未挂起");
        }

        InstHoldUpPO record = instHoldUpInfraService.getHoldUpRecord(instId);
        if (record == null) {
            return new ValidationResult(false, "挂起记录不存在");
        }
        if (!record.getHoldUpUserId().equals(userId)) {
            return new ValidationResult(false, "只有挂起人可以恢复流程");
        }

        return new ValidationResult(true, null);
    }
}
