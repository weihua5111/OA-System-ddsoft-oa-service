package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.StepSignVerifyDTO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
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

    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final StepSignUserMapper stepSignUserMapper;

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
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                result.setCanSign(false);
                result.setMessage("流程实例不存在");
                return result;
            }

            // 2. 检查步骤是否存在
            List<InstStepPO> steps = instStepMapper.selectByInstId(instId);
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
            List<StepSignUserPO> signUsers = stepSignUserMapper.selectByInstId(instId);
            boolean isSignUser = signUsers.stream()
                    .anyMatch(su -> userId.equals(su.getUserId()) && stepId.equals(su.getStepid()));

            // 5. 检查用户是否是流程发起人
            boolean isStarter = userId.equals(instInfo.getStarter());

            // 综合判断是否可以加签
            boolean canSign = isCurrentStepHandler || isSignUser || isStarter;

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

        try {
            // 1. 检查是否已存在
            List<StepSignUserPO> existing = stepSignUserMapper.selectByInstId(instId);
            boolean alreadyExists = existing.stream()
                    .anyMatch(su -> targetUserId.equals(su.getUserId()) && stepId.equals(su.getStepid()));

            if (alreadyExists) {
                result.put("success", true);
                result.put("message", "用户已在签收列表中");
                return result;
            }

            // 2. 创建新的签收记录
            StepSignUserPO signUser = new StepSignUserPO();
            signUser.setStepSignUserId(java.util.UUID.randomUUID().toString());
            signUser.setInstid(instId);
            signUser.setStepid(stepId);
            signUser.setUserId(targetUserId);
            signUser.setUserType(1); // 临时签收类型
            signUser.setDelFlag(0);

            stepSignUserMapper.insert(signUser);

            result.put("success", true);
            result.put("message", "添加成功");
            result.put("signUserId", signUser.getId());

            log.info("添加临时签收用户成功: instId={}, targetUserId={}", instId, targetUserId);
        } catch (Exception e) {
            log.error("添加临时签收用户失败: instId={}, error={}", instId, e.getMessage(), e);
            result.put("success", false);
            result.put("message", "添加失败: " + e.getMessage());
        }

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

        try {
            // 1. 检查流程实例是否存在
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                result.put("success", false);
                result.put("message", "流程实例不存在");
                return result;
            }

            // 2. 检查权限（发起人或管理员可修改）
            // 开发时间：2026-09-11 作者：chenweihua
            boolean isStarter = userId != null && userId.equals(instInfo.getStarter());
            boolean isAdmin = isProcessAdmin(userId);

            if (!isStarter && !isAdmin) {
                result.put("success", false);
                result.put("message", "只有流程发起人或管理员可以修改紧急程度");
                return result;
            }

            // 3. 更新紧急程度
            int updated = instInfoMapper.updateUrgency(instId, urgency);
            if (updated > 0) {
                result.put("success", true);
                result.put("message", "修改成功");
                result.put("urgency", urgency);
                log.info("修改紧急程度成功: instId={}, urgency={}", instId, urgency);
            } else {
                result.put("success", false);
                result.put("message", "修改失败");
            }
        } catch (Exception e) {
            log.error("修改紧急程度失败: instId={}, error={}", instId, e.getMessage(), e);
            result.put("success", false);
            result.put("message", "修改失败: " + e.getMessage());
        }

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

        try {
            // 1. 检查流程实例是否存在
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                result.put("success", false);
                result.put("message", "流程实例不存在");
                return result;
            }

            // 2. 检查权限（只有发起人可以修改）
            boolean isStarter = userId != null && userId.equals(instInfo.getStarter());
            if (!isStarter) {
                result.put("success", false);
                result.put("message", "只有流程发起人可以修改工作名称");
                return result;
            }

            // 3. 更新工作名称
            int updated = instInfoMapper.updateWorkName(instId, workName);
            if (updated > 0) {
                result.put("success", true);
                result.put("message", "修改成功");
                result.put("workName", workName);
                log.info("更新工作名称成功: instId={}, workName={}", instId, workName);
            } else {
                result.put("success", false);
                result.put("message", "修改失败");
            }
        } catch (Exception e) {
            log.error("更新工作名称失败: instId={}, error={}", instId, e.getMessage(), e);
            result.put("success", false);
            result.put("message", "修改失败: " + e.getMessage());
        }

        return result;
    }

    /**
     * 判断是否流程管理员（当前登录超管，或传入 userId 为超管账号）
     * 开发时间：2026-09-11
     * 作者：chenweihua
     */
    private boolean isProcessAdmin(String userId) {
        if (org.flowengine.common.security.utils.SecurityUtils.isAdmin()) {
            return true;
        }
        if (userId == null || userId.isBlank()) {
            return false;
        }
        String pure = userId;
        int idx = userId.lastIndexOf(':');
        if (idx >= 0 && idx < userId.length() - 1) {
            pure = userId.substring(idx + 1);
        }
        return "1".equals(pure);
    }
}
