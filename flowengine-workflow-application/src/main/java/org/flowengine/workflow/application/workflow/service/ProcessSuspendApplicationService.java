package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.service.IProcessInstanceManagementDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 流程实例挂起应用服务
 * 负责挂起/恢复操作的用例编排和事务控制
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessSuspendApplicationService {

    private static final org.slf4j.Logger operationLog =
            org.slf4j.LoggerFactory.getLogger("WorkflowOperation");

    private final IProcessInstanceManagementDomainService managementDomainService;
    private final ProcessOperateLogRepository processOperateLogRepository;

    /**
     * 挂起流程实例
     *
     * @param instId 流程实例ID
     * @param request 挂起请求
     * @return 挂起响应
     */
    @Transactional(rollbackFor = Exception.class)
    public SuspendResponse suspendProcessInstance(String instId, SuspendRequest request) {
        log.info("应用服务-挂起流程实例: instId={}, userId={}", instId, request.userId());

        var validation = managementDomainService.validateSuspendPermission(instId, request.userId());
        if (!validation.valid()) {
            log.warn("挂起权限校验失败: instId={}, message={}", instId, validation.message());
            return SuspendResponse.failure(validation.message());
        }

        var result = managementDomainService.suspendProcessInstance(
                instId, request.userId(), request.userName(), request.reason());

        if (result.success()) {
            recordOperation(instId, request.userId(), request.userName(), "挂起", request.reason());
            invalidateCache(instId);
            operationLog.info("流程实例已挂起: instId={}, userId={}", instId, request.userId());
        }

        return result.success()
                ? SuspendResponse.success(result.suspendTime())
                : SuspendResponse.failure(result.message());
    }

    /**
     * 恢复流程实例
     *
     * @param instId 流程实例ID
     * @param request 恢复请求
     * @return 恢复响应
     */
    @Transactional(rollbackFor = Exception.class)
    public ActivateResponse activateProcessInstance(String instId, ActivateRequest request) {
        log.info("应用服务-恢复流程实例: instId={}, userId={}", instId, request.userId());

        var validation = managementDomainService.validateActivatePermission(instId, request.userId());
        if (!validation.valid()) {
            log.warn("恢复权限校验失败: instId={}, message={}", instId, validation.message());
            return ActivateResponse.failure(validation.message());
        }

        boolean success = managementDomainService.activateProcessInstance(
                instId, request.userId(), request.userName(), request.reason());

        if (success) {
            recordOperation(instId, request.userId(), request.userName(), "恢复", request.reason());
            invalidateCache(instId);
            operationLog.info("流程实例已恢复: instId={}, userId={}", instId, request.userId());
        }

        return success
                ? ActivateResponse.successResult()
                : ActivateResponse.failure("恢复失败");
    }

    /**
     * 获取挂起状态
     *
     * @param instId 流程实例ID
     * @return 挂起状态响应
     */
    public SuspendStatusResponse getSuspendStatus(String instId) {
        log.debug("应用服务-获取挂起状态: instId={}", instId);

        var status = managementDomainService.getSuspendStatus(instId);

        return new SuspendStatusResponse(
                status.isSuspended(),
                status.suspendUserId(),
                status.suspendUserName(),
                status.suspendTime(),
                status.suspendReason(),
                status.canActivate()
        );
    }

    private void recordOperation(String instId, Long userId, String userName, String operation, String reason) {
        try {
            ProcessOperateLog logPO = ProcessOperateLog.builder()
                    .processInstanceId(instId)
                    .operateType(operation)
                    .operator(userName != null ? userName : String.valueOf(userId))
                    .operateTime(LocalDateTime.now())
                    .comment(reason)
                    .delFlag(0)
                    .build();
            processOperateLogRepository.insert(logPO);
        } catch (Exception e) {
            log.error("记录操作日志失败: instId={}, operation={}", instId, operation, e);
        }
    }

    private void invalidateCache(String instId) {
        log.debug("清除缓存: instId={}", instId);
    }
}
