package org.flowengine.workflow.application.workflow.service;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.RejectRequest;
import org.flowengine.workflow.application.workflow.dto.RejectResponse;
import org.flowengine.workflow.application.workflow.vo.BackHistoryVO;
import org.flowengine.workflow.application.workflow.vo.BackableStepVO;
import org.flowengine.workflow.domain.model.instance.InstBack;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackValidationResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackableStep;
import org.flowengine.workflow.domain.service.ProcessRejectRules;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Process reject application service - responsible for reject business orchestration
 *
 * <p>AD-002 第二批（注入端口化）：InstBackMapper / StepSignUserMapper / InstCCMapper
 * 直连已换成 domain 端口（InstBackRepository / StepSignUserRepository / InstCcRepository）。
 * 本次只做类型替换，事务边界、异常顺序与文案、调用顺序逐字不变。</p>
 */
@Service
@RequiredArgsConstructor
public class ProcessRejectApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ProcessRejectApplicationService.class);

    private final IProcessRejectDomainService processRejectDomainService;
    private final InstBackRepository instBackRepository;
    private final ProcessOperateLogService processOperateLogService;
    private final StepSignUserRepository stepSignUserRepository;
    private final InstCcRepository instCcRepository;

    @Transactional(rollbackFor = Exception.class)
    public RejectResponse reject(String instId, RejectRequest request) {
        log.info("Process reject request: instId={}, userId={}, rejectType={}",
                instId, request.userId(), request.rejectType());

        BackResult result;
        switch (ProcessRejectRules.resolveRejectType(request.rejectType())) {
            case "to_starter" -> result = processRejectDomainService.rejectToStarter(
                    instId, request.stepId(), request.userId(), request.userId(), request.opinion());
            case "to_step" -> {
                if (request.targetStepId() == null || request.targetStepId().isBlank()) {
                    throw new WorkflowBusinessException("Target step ID cannot be empty when rejecting to a specific step");
                }
                result = processRejectDomainService.rejectToStep(
                        instId, request.stepId(), request.targetStepId(),
                        request.userId(), request.userId(), request.opinion());
            }
            default -> result = processRejectDomainService.rejectToPrevStep(
                    instId, request.stepId(), request.userId(), request.userId(), request.opinion());
        }

        // 写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        // 构建详细 extraData，包含：退回前后步骤的主办人/经办人/抄送人、退回意见等。
        try {
            String extraData = buildRejectExtraData(instId, result, request);
            processOperateLogService.addInstOperateLog(
                    instId, request.stepId(), null,
                    "REJECT",
                    request.userId(), null,
                    ProcessRejectRules.rejectLogContent(result, request.opinion()),
                    request.opinion(),
                    null,
                    null,
                    extraData
            );
        } catch (Exception logErr) {
            log.warn("[退回] 操作日志写入失败（不影响退回）: instId={}, err={}", instId, logErr.getMessage());
        }

        return new RejectResponse(
                result.success(),
                ProcessRejectRules.backTypeName(result.backType()),
                result.fromStepId(),
                result.fromStepName(),
                result.toStepId(),
                result.toStepName(),
                result.toUserId(),
                result.toUserName(),
                java.time.LocalDateTime.now(),
                result.message()
        );
    }

    /**
     * 构建退回日志的 extraData（JSON），包含退回前后步骤的主办人/经办人/抄送人详情
     */
    private String buildRejectExtraData(String instId, BackResult result, RejectRequest request) {
        Map<String, Object> extraData = new LinkedHashMap<>();

        // 退回基本信息
        Map<String, Object> baseInfo = new LinkedHashMap<>();
        baseInfo.put("backType", result.backType());
        baseInfo.put("backTypeName", ProcessRejectRules.backTypeNameCN(result.backType()));
        baseInfo.put("fromStepId", result.fromStepId() != null ? result.fromStepId() : "");
        baseInfo.put("fromStepName", result.fromStepName() != null ? result.fromStepName() : "");
        baseInfo.put("toStepId", result.toStepId() != null ? result.toStepId() : "");
        baseInfo.put("toStepName", result.toStepName() != null ? result.toStepName() : "");
        baseInfo.put("toUserId", result.toUserId() != null ? result.toUserId() : "");
        baseInfo.put("toUserName", result.toUserName() != null ? result.toUserName() : "");
        baseInfo.put("opinion", request.opinion() != null ? request.opinion() : "");
        extraData.put("baseInfo", baseInfo);

        // 被退回步骤的主办人/经办人/抄送人（fromStep）
        if (result.fromStepId() != null) {
            Map<String, Object> fromStepUsers = new LinkedHashMap<>();

            // 查询被退回步骤的待办人
            List<StepSignUser> fromStepTasks = stepSignUserRepository.listByInstIdAndStepId(instId, result.fromStepId());
            // userType=1 为主办人，其他为经办人
            List<String> fromSponsors = fromStepTasks.stream()
                    .filter(t -> t.getUserType() != null && t.getUserType() == 1)
                    .map(StepSignUser::getUserId)
                    .collect(Collectors.toList());
            List<String> fromParticipants = fromStepTasks.stream()
                    .filter(t -> t.getUserType() != null && t.getUserType() != 1)
                    .map(StepSignUser::getUserId)
                    .collect(Collectors.toList());

            fromStepUsers.put("sponsorUserIds", fromSponsors);
            fromStepUsers.put("participantUserIds", fromParticipants);

            // 查询被退回步骤的抄送人
            List<InstCc> allCC = instCcRepository.findByInstId(instId);
            // ccUserId 是被抄送人ID（cc_to_user_id）
            List<String> fromCCUserIds = allCC.stream()
                    .map(InstCc::getCcToUserId)
                    .collect(Collectors.toList());

            fromStepUsers.put("ccUserIds", fromCCUserIds);
            extraData.put("fromStepUsers", fromStepUsers);
        }

        // 当前操作人信息
        Map<String, Object> operatorInfo = new LinkedHashMap<>();
        operatorInfo.put("operatorId", request.userId() != null ? request.userId() : "");
        operatorInfo.put("operatorOpinion", request.opinion() != null ? request.opinion() : "");
        extraData.put("operator", operatorInfo);

        return JSON.toJSONString(extraData);
    }

    public RejectResponse rejectToStarter(String instId, String stepId, String userId, String opinion) {
        BackValidationResult validation = processRejectDomainService.validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        BackResult result = processRejectDomainService.rejectToStarter(instId, stepId, userId, userId, opinion);

        return new RejectResponse(
                result.success(),
                ProcessRejectRules.backTypeName(result.backType()),
                result.fromStepId(),
                result.fromStepName(),
                result.toStepId(),
                result.toStepName(),
                result.toUserId(),
                result.toUserName(),
                java.time.LocalDateTime.now(),
                result.message()
        );
    }

    public RejectResponse rejectToPrevStep(String instId, String stepId, String userId, String opinion) {
        BackValidationResult validation = processRejectDomainService.validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        BackResult result = processRejectDomainService.rejectToPrevStep(instId, stepId, userId, userId, opinion);

        return new RejectResponse(
                result.success(),
                ProcessRejectRules.backTypeName(result.backType()),
                result.fromStepId(),
                result.fromStepName(),
                result.toStepId(),
                result.toStepName(),
                result.toUserId(),
                result.toUserName(),
                java.time.LocalDateTime.now(),
                result.message()
        );
    }

    public RejectResponse rejectToStep(String instId, String stepId, String targetStepId, String userId, String opinion) {
        BackValidationResult validation = processRejectDomainService.validateBackPermission(instId, stepId, userId);
        if (!validation.valid()) {
            throw new WorkflowBusinessException(validation.message());
        }

        BackResult result = processRejectDomainService.rejectToStep(instId, stepId, targetStepId, userId, userId, opinion);

        return new RejectResponse(
                result.success(),
                ProcessRejectRules.backTypeName(result.backType()),
                result.fromStepId(),
                result.fromStepName(),
                result.toStepId(),
                result.toStepName(),
                result.toUserId(),
                result.toUserName(),
                java.time.LocalDateTime.now(),
                result.message()
        );
    }

    public List<BackHistoryVO> getBackHistory(String instId) {
        List<InstBack> records = instBackRepository.findByInstId(instId);
        return records.stream()
                .map(this::toBackHistoryVO)
                .toList();
    }

    public List<BackableStepVO> getBackableSteps(String instId, String stepId) {
        List<BackableStep> steps = processRejectDomainService.getBackableSteps(instId, stepId);
        return steps.stream()
                .map(s -> new BackableStepVO(
                        s.stepId(),
                        s.stepName(),
                        s.userId(),
                        s.userName(),
                        s.backTime(),
                        s.stepOrder()
                ))
                .toList();
    }

    private BackHistoryVO toBackHistoryVO(InstBack po) {
        return new BackHistoryVO(
                po.getId(),
                po.getFromStepName(),
                po.getFromUserId(),
                po.getFromUserName(),
                po.getToStepName(),
                po.getToUserId(),
                po.getToUserName(),
                po.getBackTime(),
                po.getBackType(),
                po.getOpinion()
        );
    }
}
