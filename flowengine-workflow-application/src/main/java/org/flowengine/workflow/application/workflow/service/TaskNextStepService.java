package org.flowengine.workflow.application.workflow.service;

import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;

/**
 * 下一步与可提交步骤计算：解析 BPMN 候选人、步骤用户配置、办公组映射。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 *
 * <p>调用约束：事务边界与对 Controller 的暴露面由 {@link TaskApplicationService} 统一收口，
 * 外部一律通过它进入，不要直接注入本类。绕过门面调用虽然当前也能工作，
 * 但会跳过门面上标注的 {@code @Transactional}，事务边界就与经门面进来不一致了。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskNextStepService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskNextStepService.class);

    private final FlowableEngineService flowableEngineService;
    private final InstInfoMapper instInfoMapper;
    private final NextStepUserService nextStepUserService;
    private final ObjectMapper objectMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final TaskSupportService taskSupportService;
    // 20261121-chenweihua：D3 会签（协同工作）运行时门槛
    private final CollaborationGateService collaborationGateService;
    // 20261121-chenweihua：D2 自动化条件运行时路由
    private final AutomationRouteService automationRouteService;

    /**
     * 获取下一节点信息（含用户选择数据）
     * 对应 flowsvc 的 /process/getNextSteps
     * 前端 StepSelector 组件需要 sponsorsOffice/participantsOffice/copyUserOffice 数据
     */
    public List<NextStepVO> getNextSteps(String taskId, Map<String, Object> variables) {
        log.info("获取下一节点（含用户数据）: taskId={}", taskId);

        // 20260731-修复：必须先走 resolveRealTaskId，把虚拟 taskId 纠错为真实 Flowable taskId，
        // 否则 step_sign_user 里只有 instId 而没有虚拟 taskId 时会返回空。
        String realTaskId = taskSupportService.resolveRealTaskId(taskId, null);
        log.info("getNextSteps 纠错后: raw={}, real={}", taskId, realTaskId);

        // 1. 获取任务信息（用纠错后的真实 taskId）
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(realTaskId);
        String procKey = null;
        String instId = null;
        if (task != null) {
            procKey = task.getProcKey();
            instId = task.getInstid();
        } else {
            // 20260802-修复：step_sign_user.task_id 历史上写的是虚拟格式 stepId_UUID16
            //    （早期 initStartStep 还没学会拿真实 taskId 时写的）。当用户用真实 taskId
            //    来查时，selectByTaskId 会查不到 —— 此时改用 "按 guessedStepId 反查" 兜底：
            //    - 解析 taskId 头的 BPMN activityId（Activity_xxx / Task_xxx）
            //    - 拿 history task.getTaskDefinitionKey() 匹配
            //    - 都失败了再走 Flowable 直接查
            String guessedStepId = taskSupportService.guessStepIdFromTaskId(realTaskId);

            log.warn("[getNextSteps] step_sign_user 找不到 taskId={}（real={}），guessedStepId={}，尝试按 stepId 反查 step_sign_user",
                    taskId, realTaskId, guessedStepId);
            if (guessedStepId != null) {
                try {
                    List<StepSignUserPO> rows = stepSignUserMapper.selectByStepId(guessedStepId);
                    if (rows != null && !rows.isEmpty()) {
                        // 优先选 deal_status=0/pending 还在跑的，否则取最新一条
                        StepSignUserPO picked = null;
                        for (StepSignUserPO r : rows) {
                            if (r.getDealStatus() == null || r.getDealStatus() == 0) {
                                picked = r;
                                break;
                            }
                        }
                        if (picked == null) picked = rows.get(0);
                        task = picked;
                        procKey = picked.getProcKey();
                        instId = picked.getInstid();
                        log.info("[getNextSteps] 按 guessedStepId={} 命中 step_sign_user，instId={}, task.id={}",
                                guessedStepId, instId, picked.getId());
                        // 顺手把 step_sign_user.task_id 回填为真实 taskId（兼容后续查询）
                        try {
                            picked.setTaskId(realTaskId);
                            stepSignUserMapper.updateById(picked);
                            log.info("[getNextSteps] 已回填 step_sign_user.task_id: id={} → realTaskId={}", picked.getId(), realTaskId);
                        } catch (Exception ue) {
                            log.warn("[getNextSteps] 回填 step_sign_user.task_id 失败: {}", ue.getMessage());
                        }
                    }
                } catch (Exception e) {
                    log.warn("[getNextSteps] selectByStepId({}) 异常: {}", guessedStepId, e.getMessage());
                }
            }

            if (task == null) {
                log.warn("[getNextSteps] step_sign_user 还是找不到，尝试直接从 Flowable 引擎查 task", taskId, realTaskId);
                // step_sign_user 彻底没记录 → 走 Flowable 直接查 + procInstId → businessKey 反查
                try {
                    org.flowable.task.api.Task fbTask = flowableEngineService.getTaskById(realTaskId);
                    if (fbTask != null) {
                        String fbProcInstId = fbTask.getProcessInstanceId();
                        // 20260802-修复：fbTask.getProcessInstanceId() 是 procInstId（数字），
                        //   但 fe_wf_inst_info.inst_id 是 businessKey（UUID）。必须用
                        //   findProcInstIdByBusinessKey 把 procInstId 反查回 businessKey，
                        //   否则后续查 inst_info 会查不到，ctx.instId 也会带错值。
                        String bizInstId = flowableEngineService.findInstIdByProcInstId(fbProcInstId);
                        instId = bizInstId != null ? bizInstId : fbProcInstId;
                        log.info("[getNextSteps] 从 Flowable 运行时表找到 task: taskId={}, fbProcInstId={}, bizInstId={}",
                                realTaskId, fbProcInstId, instId);
                    } else {
                        org.flowable.task.api.history.HistoricTaskInstance histTask =
                                flowableEngineService.getHistoricTaskById(realTaskId);
                        if (histTask != null) {
                            String fbProcInstId = histTask.getProcessInstanceId();
                            String bizInstId = flowableEngineService.findInstIdByProcInstId(fbProcInstId);
                            instId = bizInstId != null ? bizInstId : fbProcInstId;
                            log.info("[getNextSteps] 从 Flowable 历史表找到 task（流程已结束）: taskId={}, fbProcInstId={}, bizInstId={}",
                                    realTaskId, fbProcInstId, instId);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[getNextSteps] flowableEngineService.getTaskById 异常: {}", e.getMessage());
                }
                if (instId == null) {
                    log.warn("[getNextSteps] 无法找到任何任务信息: taskId={} (real={})", taskId, realTaskId);
                    return Collections.emptyList();
                }
            }
        }

        // 拿 procKey（task 里可能有，fallback 也可从 Flowable 推）
        if (procKey == null || procKey.isBlank()) {
            try {
                org.flowable.task.api.Task fbTask = flowableEngineService.getTaskById(realTaskId);
                if (fbTask != null) {
                    // 推 procKey：先按 definitionKey 查部署
                    String procDefId = fbTask.getProcessDefinitionId();
                    org.flowable.engine.repository.ProcessDefinition pd =
                            flowableEngineService.getProcessDefinition(procDefId);
                    if (pd != null) {
                        procKey = pd.getKey();
                        log.info("[getNextSteps] 从 Flowable 补齐 procKey={}", procKey);
                    }
                }
            } catch (Exception e) {
                log.warn("[getNextSteps] 补齐 procKey 失败: {}", e.getMessage());
            }
        }

        // 3. 从 Flowable 引擎沿 BPMN 出线推导下一批节点（用纠错后的真实 taskId）
        //    20261110-chenweihua：原实现调 getNextStepInfos(taskId, variables)，而该方法的
        //    入参是 processDefinitionId —— 拿 taskId 去查流程定义必然为 null，导致恒返回空列表，
        //    前端据此误判"流程已结束"。改为按任务真正沿 BPMN 出线推导。
        List<Map<String, Object>> baseStepInfos = flowableEngineService.getNextStepInfosByTaskId(realTaskId, variables);
        if (baseStepInfos == null || baseStepInfos.isEmpty()) {
            log.info("无下一节点: taskId={}", taskId);
            return Collections.emptyList();
        }

        // 20261121-chenweihua：D2 自动化条件 —— best-effort 按条件决策过滤下一步列表，
        // 让提交弹框只展示条件命中的目标步骤。此时表单数据可能尚未暂存完整，
        // 提交时 completeTask 会再权威求值一次；本处求值失败不影响下一步列表返回。
        if (instId != null && task != null) {
            try {
                AutomationRouteService.RouteDecision route =
                        automationRouteService.decide(instId, task.getStepid());
                if (route != null && route.nextStepId != null) {
                    List<Map<String, Object>> filtered = new ArrayList<>();
                    for (Map<String, Object> si : baseStepInfos) {
                        if (route.nextStepId.equals(si.get("stepId"))) {
                            filtered.add(si);
                        }
                    }
                    if (filtered.isEmpty()) {
                        // 目标步骤不在默认出线上（跨分支跳转）：合成单条目，
                        // 步骤名暂以 stepId 兜底（前端可用流程节点数据补名称）
                        Map<String, Object> synth = new HashMap<>();
                        synth.put("stepId", route.nextStepId);
                        synth.put("stepName", route.nextStepId);
                        synth.put("stepType", "userTask");
                        filtered.add(synth);
                    }
                    baseStepInfos = filtered;
                }
            } catch (Exception e) {
                log.warn("[getNextSteps] 自动化条件过滤失败，返回默认下一步: taskId={}, err={}",
                        realTaskId, e.getMessage());
            }
        }

        // 3. 获取用户解析服务（fe_wf_step_config 已废弃，无需再查 StepConfigService）
        //     步骤人员配置唯一数据源 = fe_wf_step_setting.user_config JSON
        UserResolveAppService userResolveService = null;
        try {
            userResolveService = SpringUtil.getBean(UserResolveAppService.class);
        } catch (Exception e) {
            log.debug("UserResolveAppService 不可用");
        }

        // 5. 构建用户解析上下文（使用builder模式）
        UserResolveContext ctx = UserResolveContext.builder()
            .instId(instId)
            .stepId(task != null ? task.getStepid() : null)
            .build();

        // 6. 获取发起人信息（用于流程发起人类型的用户解析）
        InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
        if (instInfo != null && instInfo.getStarter() != null) {
            ctx = UserResolveContext.builder()
                .instId(instId)
                .stepId(task != null ? task.getStepid() : null)
                .starterId(instInfo.getStarter())
                .build();
        }

        // 6.5 读 stepSetting：唯一数据源 = inst_info.snapshot_step_settings（启动时刻冻结的 stepSetting JSONB 快照）
        Map<String, JsonNode> stepSettingDocMap = new HashMap<>();
        if (instInfo != null && instInfo.getSnapshotStepSettings() != null) {
            try {
                JsonNode snapshot = objectMapper.readTree(instInfo.getSnapshotStepSettings());
                if (snapshot != null && snapshot.isArray()) {
                    for (JsonNode stepDoc : snapshot) {
                        String sid = stepDoc.path("stepId").asText(null);
                        if (sid != null && !stepSettingDocMap.containsKey(sid)) {
                            stepSettingDocMap.put(sid, stepDoc.path("doc"));
                        }
                    }
                } else if (snapshot != null && snapshot.isObject()) {
                    String sid = snapshot.path("stepId").asText(null);
                    if (sid != null) {
                        stepSettingDocMap.put(sid, snapshot.path("doc"));
                    }
                }
            } catch (Exception ex) {
                log.debug("[getNextSteps] 解析 instInfo.snapshot_step_settings 失败: {}", ex.getMessage());
            }
        }

        // 7. 遍历每个下一节点，构建完整的 NextStepVO（数据源唯一 = inst_info.snapshot_step_settings）
        // BPMN 兜底候选用户先按流程定义一次性取回，循环内只查内存索引
        Map<String, List<String>> bpmnCandidates = loadBpmnCandidates(baseStepInfos, procKey);
        List<NextStepVO> result = new ArrayList<>();
        for (Map<String, Object> stepInfo : baseStepInfos) {
            String stepId = (String) stepInfo.get("stepId");
            String stepName = (String) stepInfo.get("stepName");
            String stepType = (String) stepInfo.get("stepType");

            JsonNode stepDoc = stepSettingDocMap.get(stepId);
            Map<String, Object> stepUserFlags;
            if (stepDoc != null) {
                stepUserFlags = extractStepUserFlagsFromJson(stepDoc.path("userConfig"));
            } else {
                // Collections.emptyMap() 推断为 Map<Object, Object>，与 Map<String, Object> 不兼容，
                // 必须显式 new 一个。
                stepUserFlags = new HashMap<>();
            }

            // 【20260802-产品规则】allowSelectUser 即使后端返回 true，只要默认人员为空，
            // 前端 StepSelector.vue 会强制视为"不允许自选"（见 isAddAllowed 注释）。
            NextStepVO vo = NextStepVO.builder()
                .stepId(stepId)
                .stepName(stepName != null ? stepName : stepId)
                .stepType(stepType)
                .defaultStep(false)
                .showSponsor(getBoolOrDefault(stepUserFlags, "showSponsor", true))
                .showParticipant(getBoolOrDefault(stepUserFlags, "showParticipant", true))
                // 20260802-调整：抄送人产品规则"始终显示"——后端默认改为 true（前端也会兜底为 true）
                .showCopyUser(getBoolOrDefault(stepUserFlags, "showCopyUser", true))
                // allowSelectUser: 控制是否可增删人员，缺省 true
                .allowSelectUser(getBoolOrDefault(stepUserFlags, "allowSelectUser", true))
                // noDialog: 审批不弹窗（免选步骤），缺省 false
                .noDialog(getBoolOrDefault(stepUserFlags, "noDialog", false))
                // autoNextStep: 自动下一步（步骤跳过），缺省 false
                .autoNextStep(getBoolOrDefault(stepUserFlags, "autoNextStep", false))
                // noParticipantStrategy: 找不到经办人处理策略
                .noParticipantStrategy(getStringOrDefault(stepUserFlags, "noParticipantStrategy", "alert"))
                .sponsorsOffice(new ArrayList<>())
                .participantsOffice(new ArrayList<>())
                .copyUserOffice(new ArrayList<>())
                .sponsorUserIds(new ArrayList<>())
                .participantUserIds(new ArrayList<>())
                .copyUserIds(new ArrayList<>())
                .totalCandidateCount(0)
                .build();

            // 解析用户：唯一数据源 = inst_info.snapshot_step_settings.doc.userConfig
            if (stepDoc != null && userResolveService != null) {
                JsonNode userConfig = stepDoc.path("userConfig");
                Map<String, List<String>> resolved = resolveUserGroupsFromStepSettingJson(
                        userConfig, ctx, userResolveService);
                List<String> sponsorUserIds = resolved.get("sponsor");
                if (sponsorUserIds != null && !sponsorUserIds.isEmpty()) {
                    vo.setSponsorsOffice(buildOfficeGroupsByUsers(sponsorUserIds));
                    vo.setSponsorUserIds(sponsorUserIds);
                }
                List<String> participantUserIds = resolved.get("participant");
                if (participantUserIds != null && !participantUserIds.isEmpty()) {
                    vo.setParticipantsOffice(buildOfficeGroupsByUsers(participantUserIds));
                    vo.setParticipantUserIds(participantUserIds);
                }
                List<String> copyUserIds = resolved.get("copy");
                if (copyUserIds != null && !copyUserIds.isEmpty()) {
                    vo.setCopyUserOffice(buildOfficeGroupsByUsers(copyUserIds));
                    vo.setCopyUserIds(copyUserIds);
                }
                int total = vo.getSponsorUserIds().size() + vo.getParticipantUserIds().size() + vo.getCopyUserIds().size();
                vo.setTotalCandidateCount(total);
            }

            // 兜底：以上都没拿到，从 BPMN 节点获取候选用户
            if (vo.getSponsorsOffice().isEmpty() && vo.getParticipantsOffice().isEmpty() && procKey != null) {
                List<String> bpmnUsers = bpmnCandidates.get(stepId);
                if (bpmnUsers != null && !bpmnUsers.isEmpty()) {
                    vo.setSponsorsOffice(buildOfficeGroupsByUsers(bpmnUsers));
                    vo.setSponsorUserIds(bpmnUsers);
                    vo.setTotalCandidateCount(bpmnUsers.size());
                }
            }

            result.add(vo);
        }

        // 20261121-chenweihua：D3 标记"本次提交仅记录会签意见"——
        // 有主办人时的经办人 / 无主办人时未轮到推进的经办人，前端据此跳过下一步人员选择直接提交。
        boolean recordOnly = collaborationGateService.willRecordOnly(realTaskId, taskSupportService.resolveLoginUserId());
        for (NextStepVO vo : result) {
            vo.setRecordOnly(recordOnly);
        }

        log.info("获取下一节点完成: taskId={}, count={}", taskId, result.size());
        return result;
    }

    /**
     * 兼容层：下一环节（无流程变量）
     */
    public List<Map<String, Object>> getNextSteps(String taskId, Long userId) {
        return getNextStepsAsMap(taskId, Map.of());
    }

    /**
     * 兼容旧方法 - 返回 Map 结构
     */
    public List<Map<String, Object>> getNextStepsAsMap(String taskId, Map<String, Object> variables) {
        List<NextStepVO> vos = getNextSteps(taskId, variables);
        return vos.stream().map(this::nextStepVOToMap).toList();
    }

    /**
     * NextStepVO 转 Map
     */
    private Map<String, Object> nextStepVOToMap(NextStepVO vo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("stepId", vo.getStepId());
        map.put("stepName", vo.getStepName());
        map.put("stepType", vo.getStepType());
        map.put("defaultStep", vo.getDefaultStep());
        map.put("showSponsor", vo.getShowSponsor());
        map.put("showParticipant", vo.getShowParticipant());
        map.put("showCopyUser", vo.getShowCopyUser());
        map.put("allowSelectUser", vo.getAllowSelectUser());
        // noDialog: 审批不弹窗（免选步骤）
        map.put("noDialog", vo.getNoDialog());
        // autoNextStep: 自动下一步（步骤跳过）
        map.put("autoNextStep", vo.getAutoNextStep());
        // noParticipantStrategy: 找不到经办人处理策略
        map.put("noParticipantStrategy", vo.getNoParticipantStrategy());
        map.put("sponsorsOffice", vo.getSponsorsOffice());
        map.put("participantsOffice", vo.getParticipantsOffice());
        map.put("copyUserOffice", vo.getCopyUserOffice());
        map.put("sponsorUserIds", vo.getSponsorUserIds());
        map.put("participantUserIds", vo.getParticipantUserIds());
        map.put("copyUserIds", vo.getCopyUserIds());
        map.put("totalCandidateCount", vo.getTotalCandidateCount());
        return map;
    }

    /**
     * 20260731-新增：取"自由提交"步骤列表——流程定义中所有 UserTask。
     * <p>
     * 包装 getAllUserTasksOfProcess，纠错真实 taskId 后委托给底层。
     * 排除 startEvent / endEvent / gateway / serviceTask 等非 userTask 节点。
     *
     * @param taskId 当前任务ID
     * @return 全部 UserTask 列表
     */
    public List<Map<String, Object>> getAllSubmitableSteps(String taskId) {
        log.info("获取自由提交候选步骤: taskId={}", taskId);
        try {
            String resolvedTaskId = taskSupportService.resolveRealTaskId(taskId, null);

            // 1. 获取基础任务信息
            // 20260803-修复：必须用 resolvedTaskId 而不是原始 taskId。
            // 理由：resolveRealTaskId 内部会按"Flowable 直查 → step_sign_user 精确查 →
            //       guessedStepId 反查 → procInstId 反查"逐步纠错，确保返回的
            //       resolvedTaskId 在 step_sign_user / Flowable 引擎里都能命中。
            //       原始 taskId 是虚拟格式（Activity_xxx_uuid16）或脏数据时，
            //       直接 selectByTaskId(taskId) 会查不到，所以必须用 resolvedTaskId。
            //       （这是与 getNextSteps L1390 保持一致的关键修复。）
            StepSignUserPO task = stepSignUserMapper.selectByTaskId(resolvedTaskId);
            if (task == null) {
                // resolvedTaskId 都查不到 → 任务确实不存在或已结束。
                // 不再用原始 taskId 重查，因为 resolveRealTaskId 已经把 taskId
                //   作为内部"按精确查 step_sign_user"的输入查过一次了（L141-147），
                //   查不到就意味着 step_sign_user 里也没有 taskId 这条记录，再查无意义。
                log.warn("任务不存在: taskId={}, resolvedTaskId={}", taskId, resolvedTaskId);
                return Collections.emptyList();
            }

            // 2. 获取流程所有 UserTask（只含基本信息）
            //    20261110-chenweihua：原实现调 getAllUserTasksOfProcess(processInstanceId)，
            //    传入的却是 taskId，查不到任何历史任务 → 自由提交候选恒为空。
            List<Map<String, Object>> baseUserTasks = flowableEngineService.getAllUserTasksByTaskId(resolvedTaskId);
            if (baseUserTasks == null || baseUserTasks.isEmpty()) {
                return Collections.emptyList();
            }

            // 3. 获取用户解析服务（fe_wf_step_config 已废弃，无需再查 StepConfigService）
            //     步骤人员配置唯一数据源 = fe_wf_step_setting.user_config JSON
            UserResolveAppService userResolveService = null;
            try {
                userResolveService = SpringUtil.getBean(UserResolveAppService.class);
            } catch (Exception e) {
                log.debug("UserResolveAppService 不可用");
            }

            // 5. 构建用户解析上下文
            InstInfoPO instInfo = instInfoMapper.selectByInstId(task.getInstid());
            UserResolveContext ctx = UserResolveContext.builder()
                .instId(task.getInstid())
                .stepId(task.getStepid())
                .starterId(instInfo != null ? instInfo.getStarter() : null)
                .build();

            // 6. 读 stepSetting：唯一数据源 = fe_wf_inst_info.snapshot_step_settings
            // （启动时刻的 stepSetting JSONB 快照，已在 PR #1~#5 期间从 legacy 表写入）
            Map<String, JsonNode> stepSettingDocMap = new HashMap<>();
            if (instInfo != null && instInfo.getSnapshotStepSettings() != null) {
                try {
                    JsonNode snapshot = objectMapper.readTree(instInfo.getSnapshotStepSettings());
                    if (snapshot != null && snapshot.isArray()) {
                        for (JsonNode stepDoc : snapshot) {
                            String sid = stepDoc.path("stepId").asText(null);
                            if (sid != null) {
                                stepSettingDocMap.put(sid, stepDoc.path("doc"));
                            }
                        }
                    } else if (snapshot != null && snapshot.isObject()) {
                        // 兼容：snapshot 是单 step 对象 {stepId, doc: {...}}
                        String sid = snapshot.path("stepId").asText(null);
                        if (sid != null) {
                            stepSettingDocMap.put(sid, snapshot.path("doc"));
                        }
                    }
                } catch (Exception ex) {
                    log.debug("[getAllSubmitableSteps] 解析 instInfo.snapshot_step_settings 失败: {}", ex.getMessage());
                }
            }

            // 7. 遍历每个 UserTask，填充人员配置（数据源唯一 = inst_info.snapshot_step_settings）
            // BPMN 兜底候选用户先按流程定义一次性取回：单条 getCandidateUsers 每个 stepId 都要
            // 查一遍流程定义并解析 BPMN，循环里就是 N 次引擎查询。
            Map<String, List<String>> bpmnCandidates = loadBpmnCandidates(
                    baseUserTasks, task == null ? null : task.getProcKey());
            List<Map<String, Object>> result = new ArrayList<>();
            for (Map<String, Object> stepInfo : baseUserTasks) {
                String stepId = (String) stepInfo.get("stepId");
                String stepName = (String) stepInfo.get("stepName");

                JsonNode stepDoc = stepSettingDocMap.get(stepId);
                Map<String, Object> stepUserFlags;
                if (stepDoc != null) {
                    stepUserFlags = extractStepUserFlagsFromJson(stepDoc.path("userConfig"));
                } else {
                    // Collections.emptyMap() 推断为 Map<Object, Object>，与 Map<String, Object> 不兼容，
                    // 必须显式 new 一个。
                    stepUserFlags = new HashMap<>();
                }

                Map<String, Object> enriched = new LinkedHashMap<>(stepInfo);
                // boolean 字段全部从 inst_info.snapshot_step_settings.doc.userConfig 取，缺省值按业务规则兜底
                enriched.put("showSponsor", getBoolOrDefault(stepUserFlags, "showSponsor", true));
                enriched.put("showParticipant", getBoolOrDefault(stepUserFlags, "showParticipant", true));
                // 20260802-调整：抄送人产品规则"始终显示"——后端默认改为 true（前端也会兜底为 true）
                enriched.put("showCopyUser", getBoolOrDefault(stepUserFlags, "showCopyUser", true));
                // allowSelectUser: 控制是否可增删人员，缺省 true
                // 【20260802-产品规则】即使 allowSelectUser=true，只要默认人员（sponsorList/participantList/copyList）为空，
                // 前端 StepSelector.vue 仍会强制视为"不允许自选"——不显示 + 按钮、不允许提交时选人。
                // 后端这里照原样返回即可，不强制覆写（后端无业务判断必要，由前端 isAddAllowed() 统一处理）。
                enriched.put("allowSelectUser", getBoolOrDefault(stepUserFlags, "allowSelectUser", true));
                // noDialog: 审批不弹窗，缺省 false
                enriched.put("noDialog", getBoolOrDefault(stepUserFlags, "noDialog", false));
                // autoNextStep / noParticipantStrategy 同样从 stepSetting.user_config 取
                enriched.put("autoNextStep", getBoolOrDefault(stepUserFlags, "autoNextStep", false));
                enriched.put("noParticipantStrategy", getStringOrDefault(stepUserFlags, "noParticipantStrategy", "alert"));

                List<OfficeGroupVO> sponsorsOffice = new ArrayList<>();
                List<OfficeGroupVO> participantsOffice = new ArrayList<>();
                List<OfficeGroupVO> copyUserOffice = new ArrayList<>();
                List<String> sponsorUserIdsOut = new ArrayList<>();
                List<String> participantUserIdsOut = new ArrayList<>();
                List<String> copyUserIdsOut = new ArrayList<>();

                // 解析用户：唯一数据源 = inst_info.snapshot_step_settings.doc.userConfig
                if (stepDoc != null && userResolveService != null) {
                    JsonNode userConfig = stepDoc.path("userConfig");
                    Map<String, List<String>> resolved = resolveUserGroupsFromStepSettingJson(
                            userConfig, ctx, userResolveService);
                    List<String> sponsorUserIds = resolved.get("sponsor");
                    if (sponsorUserIds != null && !sponsorUserIds.isEmpty()) {
                        sponsorsOffice = buildOfficeGroupsByUsers(sponsorUserIds);
                        sponsorUserIdsOut = sponsorUserIds;
                    }
                    List<String> participantUserIds = resolved.get("participant");
                    if (participantUserIds != null && !participantUserIds.isEmpty()) {
                        participantsOffice = buildOfficeGroupsByUsers(participantUserIds);
                        participantUserIdsOut = participantUserIds;
                    }
                    List<String> copyUserIds = resolved.get("copy");
                    if (copyUserIds != null && !copyUserIds.isEmpty()) {
                        copyUserOffice = buildOfficeGroupsByUsers(copyUserIds);
                        copyUserIdsOut = copyUserIds;
                    }
                }

                // 兜底：如果都没拿到，从 BPMN 节点获取候选用户
                if (sponsorsOffice.isEmpty() && participantsOffice.isEmpty()) {
                    List<String> bpmnUsers = bpmnCandidates.get(stepId);
                    if (bpmnUsers != null && !bpmnUsers.isEmpty()) {
                        sponsorsOffice = buildOfficeGroupsByUsers(bpmnUsers);
                        sponsorUserIdsOut = bpmnUsers;
                    }
                }

                enriched.put("sponsorsOffice", sponsorsOffice);
                enriched.put("participantsOffice", participantsOffice);
                enriched.put("copyUserOffice", copyUserOffice);
                enriched.put("sponsorUserIds", sponsorUserIdsOut);
                enriched.put("participantUserIds", participantUserIdsOut);
                enriched.put("copyUserIds", copyUserIdsOut);
                enriched.put("totalCandidateCount", sponsorUserIdsOut.size() + participantUserIdsOut.size() + copyUserIdsOut.size());
                result.add(enriched);
            }

            log.info("获取自由提交候选步骤完成: taskId={}, count={}", taskId, result.size());
            return result;
        } catch (Exception e) {
            log.error("[getAllSubmitableSteps] 调用失败: taskId={}, err={}", taskId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 根据用户ID列表构建按部门分组的OfficeGroupVO列表
     * 用于前端 StepSelector 组件的 officeGroup 展示
     */
    private List<OfficeGroupVO> buildOfficeGroupsByUsers(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        return nextStepUserService.getOfficeGroupUsers(userIds);
    }

    /**
     * 解析 inst_info.snapshot_step_settings.doc.userConfig 的 stepUser 子对象，
     * 提取 sponsorList / participantList / copyList 中的 userGroup 字段，并通过 userResolveService 转成实际用户ID。
     *
     * 返回 Map：key 为 "sponsor" / "participant" / "copy"，value 为对应 UserResolveContext 解析后的用户ID列表。
     */
    private Map<String, List<String>> resolveUserGroupsFromStepSettingJson(JsonNode userConfigNode,
                                                                           UserResolveContext ctx,
                                                                           UserResolveAppService userResolveService) {
        Map<String, List<String>> result = new HashMap<>();
        if (userConfigNode == null || userConfigNode.isNull() || userConfigNode.isMissingNode()) {
            return result;
        }
        try {
            Map<String, Object> stepUser = objectMapper.convertValue(userConfigNode,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (stepUser == null) {
                return result;
            }
            // 20261121-chenweihua：步骤人员配置存在两套历史字段名，必须全部兼容，否则解析不出默认审批人：
            //   ① 步骤设置页（ProcessDefSet/UserConfigPanel）保存的存量格式：
            //      主办人 {sponsorUserGroup, sponsor:[{userId}]}；经办人 {partnerUserGroup, participants:[{id}]}；
            //      抄送人 {copyUserGroup, copy:[{id}]}
            //   ② 另一套契约：{userGroup, userList:[{id}|{userId}|"1"]}
            // 只认 ② 时，存量配置解析为空 → StepSelector 显示"暂无默认主办人"，提交时必须人工选人。
            List<String> sponsor = new ArrayList<>();
            List<String> participant = new ArrayList<>();
            List<String> copy = new ArrayList<>();
            resolveGroupList(stepUser.get("sponsorList"),
                    new String[]{"sponsorUserGroup", "userGroup"},
                    new String[]{"sponsor", "userList"}, ctx, userResolveService, sponsor);
            resolveGroupList(stepUser.get("participantList"),
                    new String[]{"participantUserGroup", "partnerUserGroup", "userGroup"},
                    new String[]{"participant", "participants", "partner", "userList"},
                    ctx, userResolveService, participant);
            resolveGroupList(stepUser.get("copyList"),
                    new String[]{"copyUserGroup", "userGroup"},
                    new String[]{"copy", "userList"}, ctx, userResolveService, copy);
            result.put("sponsor", sponsor.stream().distinct().collect(Collectors.toList()));
            result.put("participant", participant.stream().distinct().collect(Collectors.toList()));
            result.put("copy", copy.stream().distinct().collect(Collectors.toList()));
        } catch (Exception e) {
            log.warn("解析 stepSetting.userConfig 失败: {}", e.getMessage(), e);
        }
        return result;
    }

    /**
     * 解析一类人员配置列表（主办/经办/抄送），把配置里的用户组展开成 userId 列表。
     *
     * <p>字段名按优先级取第一个非空值，从而同时兼容"存量格式"与"userGroup+userList 格式"：
     * <ul>
     *   <li>{@code groupKeys}：用户组类型字段，如 sponsorUserGroup / participantUserGroup / partnerUserGroup / copyUserGroup / userGroup</li>
     *   <li>{@code userKeys}：用户数组字段，如 sponsor / participant / participants / partner / copy / userList</li>
     * </ul>
     *
     * <p>解析规则与启动步骤初始化（WorkflowStartStepApplicationService#resolveUserGroup）保持一致：
     * user = 数组中直接给出 userId；flowStarter = 流程发起人；其余用户组交给 UserResolveAppService。
     */
    private void resolveGroupList(Object listObj, String[] groupKeys, String[] userKeys,
                                  UserResolveContext ctx, UserResolveAppService userResolveService,
                                  List<String> out) {
        if (!(listObj instanceof List<?> list)) {
            return;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> entry)) {
                continue;
            }
            String userGroup = firstNonBlank(entry, groupKeys);
            if (userGroup == null) {
                continue;
            }
            Object userArr = firstNonNull(entry, userKeys);
            if ("user".equalsIgnoreCase(userGroup)) {
                // 明确指定的人员：数组元素 {userId}/{id} 或纯字符串
                collectUserIds(userArr, out);
            } else if ("flowStarter".equalsIgnoreCase(userGroup)) {
                String starterId = ctx == null ? null : ctx.getStarterId();
                if (starterId != null && !starterId.isBlank()) {
                    out.add(starterId);
                }
            } else if (userResolveService != null) {
                try {
                    List<String> resolved = userResolveService.resolve(userGroup, ctx);
                    if (resolved != null) {
                        out.addAll(resolved);
                    }
                } catch (Exception ex) {
                    // 单个用户组解析失败不影响其它配置项，降级为"未解析出人员"
                    log.debug("[resolveGroupList] 解析用户组失败: group={}, err={}", userGroup, ex.getMessage());
                }
            }
        }
    }

    /** 按优先级取第一个非空白字符串值（keys 顺序即优先级）。 */
    private String firstNonBlank(Map<?, ?> map, String[] keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v != null && !v.toString().isBlank()) {
                return v.toString();
            }
        }
        return null;
    }

    /** 按优先级取第一个非 null 值（keys 顺序即优先级）。 */
    private Object firstNonNull(Map<?, ?> map, String[] keys) {
        for (String key : keys) {
            Object v = map.get(key);
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    /** 从用户数组提取 userId：优先 userId，兜底 id；也兼容直接字符串元素。 */
    private void collectUserIds(Object userArr, List<String> out) {
        if (!(userArr instanceof List<?> arr)) {
            return;
        }
        for (Object o : arr) {
            if (o instanceof Map<?, ?> m) {
                Object uid = m.get("userId");
                if (uid == null) {
                    uid = m.get("id");
                }
                if (uid != null && !uid.toString().isBlank()) {
                    out.add(uid.toString());
                }
            } else if (o != null && !o.toString().isBlank()) {
                out.add(o.toString());
            }
        }
    }

    /**
     * 从 inst_info.snapshot_step_settings.doc.userConfig 提取 stepUser 的所有标量配置。
     * 返回 Object 而不是 Boolean，因为 noParticipantStrategy 是字符串。
     */
    private Map<String, Object> extractStepUserFlagsFromJson(JsonNode userConfigNode) {
        Map<String, Object> result = new HashMap<>();
        if (userConfigNode == null || userConfigNode.isNull() || userConfigNode.isMissingNode()) {
            return result;
        }
        try {
            Map<String, Object> stepUser = objectMapper.convertValue(userConfigNode,
                    new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
            if (stepUser == null) return result;
            String[] keys = {
                "showSponsor", "showParticipant", "showCopyUser",
                "allowSelectUser", "noDialog", "noPopModel",
                "autoNextStep"
            };
            for (String k : keys) {
                Object v = stepUser.get(k);
                if (v == null) continue;
                if (v instanceof Boolean) result.put(k, v);
                else if (v instanceof Number) result.put(k, ((Number) v).intValue() != 0);
                else result.put(k, Boolean.parseBoolean(v.toString()));
            }
            // 字符串类型：noParticipantStrategy（alert / error / skip）
            Object strategy = stepUser.get("noParticipantStrategy");
            if (strategy != null) {
                result.put("noParticipantStrategy", strategy.toString());
            }
        } catch (Exception e) {
            log.warn("解析 stepSetting 标志位失败: {}", e.getMessage());
        }
        return result;
    }

    /**
     * 20260802-新增：从 flags Map 读 boolean，缺失或非 boolean 则返回默认值。
     */
    private Boolean getBoolOrDefault(Map<String, Object> flags, String key, boolean defaultValue) {
        Object v = flags.get(key);
        if (v instanceof Boolean) return (Boolean) v;
        if (v == null) return defaultValue;
        return Boolean.parseBoolean(v.toString());
    }

    /**
     * 20260802-新增：从 flags Map 读 String，缺失则返回默认值。
     */
    private String getStringOrDefault(Map<String, Object> flags, String key, String defaultValue) {
        Object v = flags.get(key);
        return v != null ? v.toString() : defaultValue;
    }

    /**
     * 将 SysUserPO 转换为 StepUserVO
     */
    private StepUserVO convertToStepUserVO(SysUserPO user) {
        return StepUserVO.builder()
            .id(user.getUserId() != null ? String.valueOf(user.getUserId()) : null)
            .name(user.getNickName() != null ? user.getNickName() : user.getUserName())
            .nickName(user.getNickName())
            .userName(user.getUserName())
            .photo(user.getAvatar() != null ? String.valueOf(user.getAvatar()) : null)
            .deptId(user.getDeptId() != null ? String.valueOf(user.getDeptId()) : null)
            .deptName(user.getDepartmentName())
            .positionId(user.getPostId() != null ? String.valueOf(user.getPostId()) : null)
            .positionName(user.getPostName())
            .build();
    }

    /**
     * 预先取回一批步骤在 BPMN 里配置的候选用户
     *
     * <p>遍历步骤时若在循环体内逐个调 {@code getCandidateUsers}，每个 stepId 都会重新
     * 查一次流程定义并解析一遍 BPMN XML。这里按流程定义分组，只解析一次模型后在内存里
     * 分发，循环体内只做 Map 查找。</p>
     *
     * <p>返回空 Map 表示没有可用的 BPMN 兜底数据，调用方按「取不到候选用户」处理，
     * 与逐个调用时全部返回空列表的语义一致。引擎查询失败不向上抛：候选用户只是兜底，
     * 不该让整个步骤列表接口挂掉，降级为空 Map 并留下日志。</p>
     *
     * <p>开发时间：2026-10-05
     * 作者：chenweihua</p>
     *
     * @param stepInfos 步骤信息列表，取其中的 stepId
     * @param procKey   流程定义 key，为空时直接返回空 Map
     * @return 步骤ID → 候选用户列表；无数据时为空 Map
     */
    private Map<String, List<String>> loadBpmnCandidates(List<Map<String, Object>> stepInfos, String procKey) {
        if (stepInfos == null || stepInfos.isEmpty() || procKey == null || procKey.isBlank()) {
            return Collections.emptyMap();
        }
        List<String> stepIds = new ArrayList<>(stepInfos.size());
        for (Map<String, Object> stepInfo : stepInfos) {
            if (stepInfo == null) {
                continue;
            }
            Object stepId = stepInfo.get("stepId");
            if (stepId instanceof String text && !text.isBlank()) {
                stepIds.add(text);
            }
        }
        if (stepIds.isEmpty()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, List<String>> candidates = flowableEngineService.getCandidateUsersBatch(stepIds, procKey);
            return candidates == null ? Collections.emptyMap() : candidates;
        } catch (Exception e) {
            log.warn("[BPMN候选用户] 批量查询失败，降级为无兜底: procKey={}, stepCount={}, err={}",
                    procKey, stepIds.size(), e.getMessage());
            return Collections.emptyMap();
        }
    }

}
