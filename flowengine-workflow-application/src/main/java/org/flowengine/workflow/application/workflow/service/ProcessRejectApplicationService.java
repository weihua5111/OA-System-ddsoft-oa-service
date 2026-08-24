package org.flowengine.workflow.application.workflow.service;

import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.RejectRequest;
import org.flowengine.workflow.application.workflow.dto.RejectResponse;
import org.flowengine.workflow.application.workflow.vo.BackHistoryVO;
import org.flowengine.workflow.application.workflow.vo.BackableStepVO;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackValidationResult;
import org.flowengine.workflow.domain.service.IProcessRejectDomainService.BackableStep;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstBackMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstCCMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstBackPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstCCPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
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
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessRejectApplicationService {

    private static final Logger log = LoggerFactory.getLogger(ProcessRejectApplicationService.class);

    private final IProcessRejectDomainService processRejectDomainService;
    private final InstBackMapper instBackMapper;
    private final ProcessOperateLogService processOperateLogService;
    private final StepSignUserMapper stepSignUserMapper;
    private final InstCCMapper instCCMapper;

    @Transactional(rollbackFor = Exception.class)
    public RejectResponse reject(String instId, RejectRequest request) {
        log.info("Process reject request: instId={}, userId={}, rejectType={}",
                instId, request.userId(), request.rejectType());

        BackResult result;
        switch (request.rejectType() != null ? request.rejectType().toLowerCase() : "to_prev") {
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

        // 20260729-新增：写操作日志到 fe_wf_operate_log，供前端日志面板展示。
        // 构建详细 extraData，包含：退回前后步骤的主办人/经办人/抄送人、退回意见等。
        try {
            String extraData = buildRejectExtraData(instId, result, request);
            processOperateLogService.addInstOperateLog(
                    instId, request.stepId(), null,
                    "REJECT",
                    request.userId(), null,
                    buildRejectContent(result, request),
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
                getBackTypeName(result.backType()),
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
     * 构建退回日志的操作内容（comment 字段）
     * 20260801-修复：所有可能为 null 的字段必须用空串兜底，否则字符串拼接会变成
     * "从【null】退至【XXX】"，前端日志面板会显示生硬的"null"文本。
     */
    private String buildRejectContent(BackResult result, RejectRequest request) {
        String typeName = getBackTypeNameCN(result.backType());
        String content = "退回：" + typeName;
        if (result.toStepName() != null) {
            String fromName = result.fromStepName() != null ? result.fromStepName() : "";
            String toName = result.toStepName() != null ? result.toStepName() : "";
            content += "，从【" + fromName + "】退至【" + toName + "】";
        }
        if (result.toUserName() != null) {
            content += "（目标：" + result.toUserName() + "）";
        }
        if (request.opinion() != null && !request.opinion().isBlank()) {
            content += "，意见：" + request.opinion();
        }
        return content;
    }

    /**
     * 构建退回日志的 extraData（JSON），包含退回前后步骤的主办人/经办人/抄送人详情
     */
    private String buildRejectExtraData(String instId, BackResult result, RejectRequest request) {
        Map<String, Object> extraData = new LinkedHashMap<>();

        // 退回基本信息
        Map<String, Object> baseInfo = new LinkedHashMap<>();
        baseInfo.put("backType", result.backType());
        baseInfo.put("backTypeName", getBackTypeNameCN(result.backType()));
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
            List<StepSignUserPO> fromStepTasks = stepSignUserMapper.selectByInstIdAndStepId(instId, result.fromStepId());
            // userType=1 为主办人，其他为经办人
            List<String> fromSponsors = fromStepTasks.stream()
                    .filter(t -> t.getUserType() != null && t.getUserType() == 1)
                    .map(StepSignUserPO::getUserId)
                    .collect(Collectors.toList());
            List<String> fromParticipants = fromStepTasks.stream()
                    .filter(t -> t.getUserType() != null && t.getUserType() != 1)
                    .map(StepSignUserPO::getUserId)
                    .collect(Collectors.toList());

            fromStepUsers.put("sponsorUserIds", fromSponsors);
            fromStepUsers.put("participantUserIds", fromParticipants);

            // 查询被退回步骤的抄送人
            List<InstCCPO> allCC = instCCMapper.selectByInstId(instId);
            // ccUserId 是被抄送人ID（cc_to_user_id）
            List<String> fromCCUserIds = allCC.stream()
                    .map(InstCCPO::getCcToUserId)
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
                getBackTypeName(result.backType()),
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
                getBackTypeName(result.backType()),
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
                getBackTypeName(result.backType()),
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
        List<InstBackPO> records = instBackMapper.selectByInstId(instId);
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

    private BackHistoryVO toBackHistoryVO(InstBackPO po) {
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

    private String getBackTypeName(int backType) {
        return switch (backType) {
            case 1 -> "to_starter";
            case 2 -> "to_prev";
            case 3 -> "to_step";
            default -> "unknown";
        };
    }

    private String getBackTypeNameCN(int backType) {
        return switch (backType) {
            case 1 -> "退回发起人";
            case 2 -> "退回上一步";
            case 3 -> "退回指定步骤";
            default -> "未知退回";
        };
    }
}
