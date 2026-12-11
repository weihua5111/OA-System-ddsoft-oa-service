package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.StepSignVerifyDTO;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程高级操作服务
 * 实现加签验证、临时签收用户、紧急程度、工作名称等高级功能
 */
@Service
@RequiredArgsConstructor
public class ProcessAdvancedService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessAdvancedService.class);

    private final InstInfoRepository instInfoRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final StepSignUserRepository stepSignUserRepository;

    /**
     * 加签意见验证
     * 验证当前用户是否可以在指定步骤加签
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param userId 用户ID
     * @return 验证结果
     */
    public StepSignVerifyDTO verifyStepSign(String instId, String stepId, String userId) {
        log.info("加签意见验证: instId={}, stepId={}, userId={}", instId, stepId, userId);

        StepSignVerifyDTO result = new StepSignVerifyDTO();
        result.setInstId(instId);
        result.setStepId(stepId);
        result.setUserId(userId);

        try {
            // 1. 检查流程实例是否存在
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo == null) {
                result.setCanSign(false);
                result.setMessage("流程实例不存在");
                return result;
            }

            // 2. 检查步骤是否存在
            List<InstStep> steps = instStepQueryRepository.findStepsByInstId(instId);
            if (steps == null || steps.isEmpty()) {
                result.setCanSign(false);
                result.setMessage("流程步骤不存在");
                return result;
            }

            // 3. 检查用户是否是当前步骤的办理人
            boolean isCurrentStepHandler = steps.stream()
                    .anyMatch(step -> stepId.equals(step.getStepId())
                            && userId.equals(step.getDealUser()));

            // 4. 检查用户是否是加签人
            List<StepSignUser> signUsers = stepSignUserRepository.listByInstId(instId);
            boolean isSignUser = signUsers.stream()
                    .anyMatch(su -> userId.equals(su.getUserId()) && stepId.equals(su.getStepid()));

            // 5. 检查用户是否是流程发起人
            boolean isStarter = userId.equals(instInfo.getStarter());

            // 综合判断是否可以加签
            boolean canSign = isCurrentStepHandler || isSignUser || isStarter || isProcessAdmin(userId);

            result.setCanSign(canSign);
            result.setCurrentStepHandler(isCurrentStepHandler);
            result.setSignUser(isSignUser);
            result.setStarter(isStarter);
            result.setMessage(canSign ? "可以加签" : "无权在此步骤加签");

            log.info("加签验证结果: canSign={}, instId={}, userId={}", canSign, instId, userId);
        } catch (Exception e) {
            log.error("加签验证异常: instId={}, error={}", instId, e.getMessage(), e);
            result.setCanSign(false);
            result.setMessage("验证失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 添加临时签收用户
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param targetUserId 目标用户ID
     * @param userId 当前用户ID
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> addTempSignUser(String instId, String stepId, String targetUserId, String userId) {
        log.info("添加临时签收用户: instId={}, stepId={}, targetUserId={}, userId={}",
                instId, stepId, targetUserId, userId);

        Map<String, Object> result = new HashMap<>();

        // 开发时间：2026-09-11 — 权限校验，禁止任意用户加签收
        StepSignVerifyDTO verify = verifyStepSign(instId, stepId, userId);
        if (!Boolean.TRUE.equals(verify.getCanSign())) {
            throw new WorkflowBusinessException(
                    verify.getMessage() != null ? verify.getMessage() : "无权添加临时签收用户");
        }

        // 1. 检查是否已存在
        List<StepSignUser> existing = stepSignUserRepository.listByInstId(instId);
        boolean alreadyExists = existing.stream()
                .anyMatch(su -> targetUserId.equals(su.getUserId()) && stepId.equals(su.getStepid()));

        if (alreadyExists) {
            result.put("success", true);
            result.put("message", "用户已在签收列表中");
            return result;
        }

        // 2. 创建新的签收记录
        StepSignUser signUser = new StepSignUser();
        signUser.setStepSignUserId(java.util.UUID.randomUUID().toString());
        signUser.setInstid(instId);
        signUser.setStepid(stepId);
        signUser.setUserId(targetUserId);
        signUser.setUserType(1); // 临时签收类型
        signUser.setDelFlag(0);

        stepSignUserRepository.insert(signUser);

        result.put("success", true);
        result.put("message", "添加成功");
        result.put("signUserId", signUser.getId());

        log.info("添加临时签收用户成功: instId={}, targetUserId={}", instId, targetUserId);
        return result;
    }

    /**
     * 修改紧急程度
     *
     * @param instId 流程实例ID
     * @param urgency 紧急程度
     * @param userId 用户ID
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> changeUrgency(String instId, String urgency, String userId) {
        log.info("修改紧急程度: instId={}, urgency={}, userId={}", instId, urgency, userId);

        Map<String, Object> result = new HashMap<>();

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        boolean isStarter = userId != null && userId.equals(instInfo.getStarter());
        boolean isAdmin = isProcessAdmin(userId);

        if (!isStarter && !isAdmin) {
            throw new WorkflowBusinessException("只有流程发起人或管理员可以修改紧急程度");
        }

        int updated = instInfoRepository.updateUrgency(instId, urgency);
        if (updated <= 0) {
            throw new WorkflowBusinessException("修改紧急程度失败");
        }
        result.put("success", true);
        result.put("message", "修改成功");
        result.put("urgency", urgency);
        log.info("修改紧急程度成功: instId={}, urgency={}", instId, urgency);
        return result;
    }

    /**
     * 更新工作名称
     *
     * @param instId 流程实例ID
     * @param workName 工作名称
     * @param userId 用户ID
     * @return 操作结果
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> updateWorkName(String instId, String workName, String userId) {
        log.info("更新工作名称: instId={}, workName={}, userId={}", instId, workName, userId);

        Map<String, Object> result = new HashMap<>();

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }

        boolean isStarter = userId != null && userId.equals(instInfo.getStarter());
        if (!isStarter && !isProcessAdmin(userId)) {
            throw new WorkflowBusinessException("只有流程发起人可以修改工作名称");
        }

        int updated = instInfoRepository.updateWorkName(instId, workName);
        if (updated <= 0) {
            throw new WorkflowBusinessException("修改工作名称失败");
        }
        result.put("success", true);
        result.put("message", "修改成功");
        result.put("workName", workName);
        log.info("更新工作名称成功: instId={}, workName={}", instId, workName);
        return result;
    }

    /**
     * 判断是否流程管理员（登录态超管/角色，不再硬编码 userId=1 字符串）
     * 开发时间：2026-09-11
     */
    private boolean isProcessAdmin(String userId) {
        return org.flowengine.common.security.utils.SecurityUtils.isAdmin();
    }
}
