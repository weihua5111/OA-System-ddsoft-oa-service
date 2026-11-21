package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.service.UserResolveAppService;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.domain.model.user.StepUserType;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.bpmn.model.FlowElement;
import org.flowable.bpmn.model.FlowNode;
import org.flowable.bpmn.model.SequenceFlow;
import org.flowable.engine.RepositoryService;
import org.flowable.task.api.Task;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 提交流程应用服务
 * 对应oa-jees…系统 SubmitProcessComponent 的核心逻辑
 *
 * 功能覆盖:
 * - 获取下一步骤的审批人
 * - 处理提交流程
 * - 处理 handleType (指定人员/退回提交人/自动跳过)
 */
@Service
@RequiredArgsConstructor
public class ProcessSubmitApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessSubmitApplicationService.class);

    // ==================== 依赖注入 ====================

    private final UserResolveAppService userResolveAppService;
    private final FlowableEngineService flowableEngineService;
    private final RepositoryService repositoryService;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final OpinionMapper opinionMapper;
    private final ObjectMapper objectMapper;
    /** PR #3 硬阻塞：legacy 表 step 配置 + 审批人解析 */
    private final StepApproverResolver stepApproverResolver;

    // ==================== 核心方法 ====================

    /**
     * 获取下一步骤的用户列表
     *
     * @param instId    流程实例ID
     * @param stepId    当前步骤ID
     * @param variables  流程变量
     * @return 下一步骤的用户列表
     */
    public List<String> getNextStepUsers(String instId, String stepId, Map<String, Object> variables) throws JsonProcessingException {
        log.info("获取下一步用户: instId={}, stepId={}", instId, stepId);

        // 获取流程实例信息
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            throw WorkflowBusinessException.bpmnStepNotFound("流程实例不存在: " + instId);
        }

        // PR #5 修复：v3 表已废弃（0 行），删 v3 读分支；统一走 legacy 表。
        // 硬阻塞（PR #3）：legacy 仍无配置 → 抛 STEP_HAS_NO_APPROVER（HTTP 400）
        // 20261016-chenweihua：原先把 instInfo.getProcId()（Flowable 流程定义 ID，形如
        // model_xxx:8:15004）整串当作 modelId 传给 loadUserConfigJson，
        // 而 fe_wf_step_setting_legacy.model_id 存的是 fe_wf_model.id 的数字雪花 ID
        // → 实测恒查 0 行 → 必然抛 STEP_HAS_NO_APPROVER，提交链路走不通。
        // 正确取值：modelid 列 + 按实例版本精确读取（不再走 findLatest 跨版本）。
        String modelId = instInfo.getModelid();
        Integer procVersion = ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId());
        if (modelId == null || modelId.isBlank() || procVersion == null) {
            log.error("无法确定实例的配置版本: instId={}, modelid={}, procId={}, procVersion={}",
                    instId, instInfo.getModelid(), instInfo.getProcId(), instInfo.getProcVersion());
            throw WorkflowBusinessException.instanceVersionConfigMissing(
                    instId, modelId, procVersion, "实例既没有 modelid 列也没有可解析的 proc_id");
        }
        com.fasterxml.jackson.databind.JsonNode stepUserNode;
        try {
            String userConfigJson = stepApproverResolver.loadUserConfigJson(modelId, procVersion, stepId);
            stepUserNode = parseJsonNode(userConfigJson);
        } catch (WorkflowBusinessException ex) {
            // 硬阻塞：legacy 无配置 / 配置空 → 抛出
            log.warn("[getNextStepUsers] stepUser 配置缺失，抛 STEP_HAS_NO_APPROVER: instId={}, modelId={}, procVersion={}, stepId={}",
                    instId, modelId, procVersion, stepId);
            throw ex;
        }
        if (stepUserNode.isMissingNode() || stepUserNode.isNull()) {
            log.warn("步骤配置中未包含 userConfig: stepId={}", stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }

        Map<String, Object> stepUserJson = objectMapper.convertValue(stepUserNode,
                new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});

        // 获取主办人
        List<String> sponsorUsers = getSponsorUsers(instInfo, stepId, stepUserJson);

        // 获取经办人
        List<String> participantUsers = getParticipantUsers(instInfo, stepId, stepUserJson);

        // 合并主办人和经办人
        List<String> allUsers = userResolveAppService.mergeParticipantUsers(sponsorUsers, participantUsers);

        log.info("获取下一步用户成功: instId={}, userCount={}", instId, allUsers.size());
        return allUsers;
    }

    /**
     * 获取主办人
     */
    @SuppressWarnings("unchecked")
    private List<String> getSponsorUsers(InstInfoPO instInfo, String stepId, Map<String, Object> stepUserJson) {
        if (!stepUserJson.containsKey("sponsorList")) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> sponsorList = (List<Map<String, Object>>) stepUserJson.get("sponsorList");
        if (sponsorList == null || sponsorList.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> allSponsorUsers = new HashSet<>();

        for (Map<String, Object> sponsorConfig : sponsorList) {
            String userGroup = sponsorConfig.get("sponsorUserGroup") != null ? String.valueOf(sponsorConfig.get("sponsorUserGroup")) : null;

            // 构建解析上下文
            UserResolveContext ctx = buildContext(instInfo, stepId);
            ctx.setUserIds(extractUserIdsFromList((List<Map<String, Object>>) sponsorConfig.get("sponsor")));

            // 处理 partnerUserGroup
            if (sponsorConfig.containsKey("partnerUserGroup")) {
                String partnerUserGroup = String.valueOf(sponsorConfig.get("partnerUserGroup"));
                ctx = enhanceContextWithPartner(ctx, partnerUserGroup, sponsorConfig);
            }

            // 处理 deptType
            if (sponsorConfig.containsKey("deptType")) {
                Object deptType = sponsorConfig.get("deptType");
                if (deptType != null && Integer.valueOf(2).equals(deptType)) {
                    ctx.setDeptIds(extractUserIdsFromList((List<Map<String, Object>>) sponsorConfig.get("sponsor")));
                }
            }

            // 根据用户组类型解析
            List<String> users = userResolveAppService.resolve(userGroup, ctx);
            if (users != null) {
                allSponsorUsers.addAll(users);
            }
        }

        return new ArrayList<>(allSponsorUsers);
    }

    /**
     * 获取经办人
     */
    @SuppressWarnings("unchecked")
    private List<String> getParticipantUsers(InstInfoPO instInfo, String stepId, Map<String, Object> stepUserJson) {
        if (!stepUserJson.containsKey("participantList")) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> participantList = (List<Map<String, Object>>) stepUserJson.get("participantList");
        if (participantList == null || participantList.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> allParticipantUsers = new HashSet<>();

        for (Map<String, Object> participantConfig : participantList) {
            // 唯一契约：partnerUserGroup + participants（与步骤设置页 UserConfigPanel 保存结构一致）
            String userGroup = participantConfig.get("partnerUserGroup") != null ? String.valueOf(participantConfig.get("partnerUserGroup")) : null;

            // 构建解析上下文
            UserResolveContext ctx = buildContext(instInfo, stepId);
            ctx.setUserIds(extractUserIdsFromList((List<Map<String, Object>>) participantConfig.get("participants")));

            // 根据用户组类型解析
            List<String> users = userResolveAppService.resolve(userGroup, ctx);
            if (users != null) {
                allParticipantUsers.addAll(users);
            }
        }

        return new ArrayList<>(allParticipantUsers);
    }

    /**
     * 构建用户解析上下文
     */
    private UserResolveContext buildContext(InstInfoPO instInfo, String stepId) {
        return UserResolveContext.builder()
                .instId(instInfo.getInstId())
                .procId(instInfo.getProcId())
                .stepId(stepId)
                .starterId(instInfo.getStarter())
                .tenantId(instInfo.getTenantId() != null ? String.valueOf(instInfo.getTenantId()) : null)
                .build();
    }

    /**
     * 根据partnerUserGroup增强上下文
     */
    private UserResolveContext enhanceContextWithPartner(UserResolveContext ctx,
                                                         String partnerUserGroup,
                                                         Map<String, Object> config) {
        switch (partnerUserGroup) {
            case "stepformUser":
                // 从表单字段获取用户
                if (config.containsKey("formId") && config.containsKey("formFieldId")) {
                    ctx.setFormId(String.valueOf(config.get("formId")));
                    ctx.setFieldId(String.valueOf(config.get("formFieldId")));
                    if (config.containsKey("formVersion")) {
                        ctx.setFormVersion(String.valueOf(config.get("formVersion")));
                    }
                }
                break;
            case "stepformDept":
                // 从表单字段获取部门，再获取部门负责人
                if (config.containsKey("formId") && config.containsKey("formFieldId")) {
                    ctx.setFormId(String.valueOf(config.get("formId")));
                    ctx.setFieldId(String.valueOf(config.get("formFieldId")));
                    ctx.setDeptIds(Collections.singletonList("fromForm")); // 标记需要从表单获取
                }
                break;
        }
        return ctx;
    }

    /**
     * 从List<Map>提取用户ID列表
     */
    @SuppressWarnings("unchecked")
    private List<String> extractUserIdsFromList(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> userIds = new HashSet<>();
        for (Map<String, Object> item : list) {
            if (item == null) {
                continue;
            }
            // 人员数组元素为 {id, name, ...}，统一取 id
            Object id = item.get("id");
            if (id instanceof String) {
                String idStr = (String) id;
                if (!idStr.isEmpty()) {
                    userIds.add(idStr);
                }
            }
        }
        return new ArrayList<>(userIds);
    }

    // ==================== 处理handleType ====================

    /**
     * 处理当前步骤的handleType
     *
     * <p>对齐旧流程 SubmitProcessComponent.setParUser 的 handleType 处理逻辑：
     * <ul>
     *   <li>1 = 指定人员 —— 用 users 列表覆盖待办人</li>
     *   <li>2 = 退回提交人 —— 待办人改为发起人</li>
     *   <li>3 = 自动跳过 —— 清空待办人</li>
     *   <li>4 = 禁止提交 —— 清空待办人（同3，业务语义不同：3 是"本步骤无意义"，4 是"前端不应允许提交"）</li>
     *   <li>5 = 发给发起人 —— 待办人改为发起人（同2）</li>
     * </ul>
     *
     * @param instId    流程实例ID
     * @param stepId    步骤ID
     * @param handleType 处理类型: 1=指定人员, 2=退回提交人, 3=自动跳过, 4=禁止提交, 5=发给发起人
     * @param users      指定的人员列表（仅handleType=1时使用）
     * @return 处理结果
     */
    public HandleTypeResult handleType(String instId, String stepId, String handleType, List<String> users) {
        log.info("处理handleType: instId={}, stepId={}, handleType={}", instId, stepId, handleType);

        if (handleType == null || handleType.isEmpty()) {
            return HandleTypeResult.skip("handleType为空");
        }

        switch (handleType) {
            case "1":
                // 指定人员
                return handleAssignUsers(instId, stepId, users);
            case "2":
                // 退回提交人：把待办人改成发起人
                return handleBackToSubmitter(instId);
            case "3":
                // 自动跳过
                return HandleTypeResult.skip("自动跳过");
            case "4":
                // 禁止提交：清空待办人（流程走到这一步不写待办）
                log.warn("[handleType=4] 禁止提交，本步骤不写待办: instId={}, stepId={}", instId, stepId);
                return HandleTypeResult.skip("禁止提交");
            case "5":
                // 发给发起人：待办人 = 发起人（与 2 业务含义不同：2 是"退回"，5 是"主动发给"）
                return handleSendToStarter(instId);
            default:
                return HandleTypeResult.skip("未知的handleType: " + handleType);
        }
    }

    /**
     * 处理指定人员
     */
    private HandleTypeResult handleAssignUsers(String instId, String stepId, List<String> users) {
        if (users == null || users.isEmpty()) {
            return HandleTypeResult.skip("指定人员列表为空");
        }

        log.info("处理指定人员: instId={}, userCount={}", instId, users.size());

        // 保存指定的人员到步骤办理人表
        for (String userId : users) {
            StepSignUserPO signUser = new StepSignUserPO();
            signUser.setInstid(instId);
            signUser.setStepid(stepId);
            signUser.setUserId(userId);
            signUser.setUserType(2);
            signUser.setDealStatus(0);
            signUser.setShowStatus(1);
            signUser.setCreateTime(java.time.LocalDateTime.now());
            stepSignUserMapper.insert(signUser);
        }

        return HandleTypeResult.success(users);
    }

    /**
     * 处理退回提交人
     */
    private HandleTypeResult handleBackToSubmitter(String instId) {
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return HandleTypeResult.skip("流程实例不存在");
        }

        String submitterId = instInfo.getStarter();
        log.info("处理退回提交人: instId={}, submitterId={}", instId, submitterId);

        return HandleTypeResult.success(Collections.singletonList(submitterId));
    }

    /**
     * 处理"发给发起人"（handleType=5）
     *
     * <p>与 handleType=2（退回提交人）的业务区别：5 是"主动通知发起人再审"，2 是"驳回让发起人改"。
     * 这里实现统一：待办人都改为发起人。
     */
    private HandleTypeResult handleSendToStarter(String instId) {
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo == null) {
            return HandleTypeResult.skip("流程实例不存在");
        }

        String starterId = instInfo.getStarter();
        log.info("处理发给发起人: instId={}, starterId={}", instId, starterId);

        return HandleTypeResult.success(Collections.singletonList(starterId));
    }

    // ==================== 提交流程 ====================

    /**
     * 提交流程
     *
     * @param instId    流程实例ID
     * @param stepId    当前步骤ID
     * @param opinion   审批意见
     * @param result    审批结果: pass=通过, reject=驳回
     * @param variables 流程变量
     * @param userId    操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public SubmitResult submitProcess(String instId, String stepId, String opinion,
                                      String result, Map<String, Object> variables, String userId) throws JsonProcessingException {
        log.info("提交流程: instId={}, stepId={}, opinion={}, result={}",
                instId, stepId, opinion, result);

        // 获取当前任务
        List<Task> tasks = flowableEngineService.getTasksByAssignee(userId);
        Task currentTask = tasks.stream()
                .filter(t -> t.getProcessInstanceId().equals(instId))
                .filter(t -> t.getTaskDefinitionKey().equals(stepId))
                .findFirst()
                .orElse(null);

        if (currentTask == null) {
            throw WorkflowBusinessException.bpmnStepNotFound("未找到当前任务: instId=" + instId + " stepId=" + stepId);
        }

        // 构建变量
        Map<String, Object> taskVariables = variables != null ? variables : new HashMap<>();
        taskVariables.put("opinion", opinion);
        taskVariables.put("approvalResult", result);
        taskVariables.put("assignee", userId);

        // 记录审批意见
        saveOpinion(instId, stepId, userId, opinion, result);

        // 执行任务提交
        flowableEngineService.completeTask(currentTask.getId(), taskVariables);

        // 获取下一步信息
        List<String> nextUsers = getNextStepUsers(instId, stepId, taskVariables);

        log.info("提交流程成功: instId={}, currentTaskId={}, nextUserCount={}",
                instId, currentTask.getId(), nextUsers.size());

        return SubmitResult.builder()
                .success(true)
                .currentTaskId(currentTask.getId())
                .nextUserCount(nextUsers.size())
                .nextUsers(nextUsers)
                .build();
    }

    /**
     * 保存审批意见
     */
    private void saveOpinion(String instId, String stepId, String userId, String opinion, String result) {
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(instId);
        opinionRecord.setStepId(stepId);
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion);
        opinionRecord.setOpinionTypeStr(result);
        opinionRecord.setApprovalResultStr(result);
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);
    }

    /**
     * PR #3：把 JSON 字符串安全解析为 JsonNode；解析失败抛错（步骤无审批人）。
     */
    private JsonNode parseJsonNode(String json) {
        if (json == null || json.isBlank()) {
            throw WorkflowBusinessException.stepHasNoApprover("userConfig 为空");
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            log.warn("[getNextStepUsers] legacy userConfig 解析失败, 视为无审批人: err={}", e.getMessage());
            throw WorkflowBusinessException.stepHasNoApprover("userConfig 非法");
        }
    }

    // ==================== 内部类/结果类 ====================

    /**
     * handleType处理结果
     */
    @lombok.Data
    @lombok.Builder
    public static class HandleTypeResult {
        private boolean success;
        private boolean skip;
        private List<String> users;
        private String message;

        public static HandleTypeResult success(List<String> users) {
            return HandleTypeResult.builder()
                    .success(true)
                    .skip(false)
                    .users(users)
                    .message("处理成功")
                    .build();
        }

        public static HandleTypeResult skip(String message) {
            return HandleTypeResult.builder()
                    .success(false)
                    .skip(true)
                    .users(Collections.emptyList())
                    .message(message)
                    .build();
        }
    }

    /**
     * 提交结果
     */
    @lombok.Data
    @lombok.Builder
    public static class SubmitResult {
        private boolean success;
        private String currentTaskId;
        private int nextUserCount;
        private List<String> nextUsers;
        private String message;
    }
}
