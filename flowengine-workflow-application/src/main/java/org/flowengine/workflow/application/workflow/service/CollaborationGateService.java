package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepUserConfigResolveService;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;

/**
 * D3 会签（步骤"协同工作" collaboration_config）运行时门槛。
 *
 * <p>此前 collaboration_config 只做存取回显，运行时完全不消费，导致多人办理同一步骤时
 * 第一个人提交就把整个步骤推进了。本服务把配置真正落到提交链路上：
 * <ul>
 *   <li><b>会签顺序</b> signOrder=queue/reverse：经办人必须按 sort_no 顺序（逆序则反序）审批，
 *       未轮到的经办人提交会被拦截；主办人不受顺序限制。</li>
 *   <li><b>有主办人</b>：经办人提交只记录意见（不推进引擎），由主办人统一提交；
 *       主办人提交时校验门槛 sponsorSubmitRule（人数 num / 占比 rate），
 *       forceSubmit=true 时允许未达标强制提交。</li>
 *   <li><b>无主办人</b>：按 notSponsorSubmitRule 决定谁能推进 ——
 *       allUser=或签（任意经办人提交即推进）、lastUser=最后审批经办人推进、
 *       userIndex=第 N 个审批经办人推进、userId=指定经办人推进；其余人提交只记录意见。</li>
 *   <li><b>会签通知规则</b> signNoticeRule=order：进入步骤只通知顺序上的第一位经办人，
 *       每记录一次意见再通知下一位（见 {@link #filterEntryNotifyUsers}）。</li>
 *   <li><b>意见可见性</b> signOpinionOption=false 时经办人间不可交叉查看本步意见；
 *       signOpinionMaskFlag=true 时可见但内容打 **（见 {@link #applyOpinionVisibility}）。</li>
 * </ul>
 *
 * <p>配置经 {@link StepSettingDocLocator} 读取：优先 inst_info.snapshot_step_settings
 * 启动快照（流程运行中改配置不影响在途实例，兼容数组/单对象/平铺 map 三种落库格式），
 * 快照缺失时回退 legacy 表，仍无配置才落默认值。
 * 配置内容兼容两种格式：新版嵌套对象（ProcessDefSet.vue handleCollaborationConfigUpdate 写入）
 * 与历史平铺字符串格式。
 *
 * <p>事务：本类方法全部加入调用方（completeTask / getNextSteps）的既有事务，不另开事务。
 *
 * <p>AD-002 第二批：checkAndMaybeRecord / writeOpinion 的 task 参数类型由 StepSignUserPO
 * 换为领域模型 StepSignUser（唯一调用方 TaskExecutionService 已端口化，纯类型替换、逻辑零改动）。
 * <p>AD-002 第十五批：本类剩余的 InstInfoMapper / StepSignUserMapper / OpinionMapper /
 * ProcessOperateLogMapper 直连全部收敛到对应 domain 端口——
 * 办理人行读写走 StepSignUserRepository（listAllByTaskId / updateByTaskIdAndUserId /
 * listByInstIdAndStepId / listByInstId，均为同 Mapper 方法薄委托）；
 * 实例读取走 InstInfoRepository#findByInstId；会签意见写入走
 * OpinionRepository#insertSelective（BaseMapper.insert null 列省略口径，
 * NOT NULL 列显式赋值集逐字保留）；操作日志走 ProcessOperateLogRepository#insertSafe
 * （同 Mapper insertSafe 显式列集）。判定顺序、短路条件与异常语义逐字不变。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CollaborationGateService {

    private final InstInfoRepository instInfoRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final OpinionRepository opinionRepository;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final NotificationApplicationService notificationApplicationService;
    private final TaskSupportService taskSupportService;
    private final ObjectMapper objectMapper;
    // 步骤配置共享定位器（快照数组格式兼容 + legacy 表回退）
    private final StepSettingDocLocator stepSettingDocLocator;
    // 指定提交人支持与「用户设置」相同的 18 种用户类型，复用统一解析器
    private final StepUserConfigResolveService stepUserConfigResolveService;

    /** 主办人 */
    private static final int USER_TYPE_SPONSOR = 1;
    /** 经办人 */
    private static final int USER_TYPE_PARTICIPANT = 2;
    private static final int DEAL_STATUS_PENDING = 0;
    private static final int DEAL_STATUS_DONE = 1;

    /**
     * 归一化后的协同工作配置（字段语义对齐 ProcessDefSet.vue 协同工作表单）。
     * 默认值 = 自由审批 + 全部通知 + 占比100% + 最后审批经办人提交 + 允许交叉查看意见。
     */
    public static class CollabConfig {
        /** 会签顺序：free-自由审批 / queue-顺序审批 / reverse-逆序审批 */
        public String signOrder = "free";
        /** 会签通知规则：all-全部通知 / order-按顺序逐个通知（仅 queue/reverse 有意义） */
        public String signNoticeRule = "all";
        /** 有主办人会签提交规则类型：num-已审批人数大于等于 / rate-已审批人数占比 */
        public String sponsorType = "rate";
        /** num 时为人数 N；rate 时为百分比 N（0-100） */
        public int sponsorValue = 100;
        /** 强制提交：未达标时主办人也可提交 */
        public boolean forceSubmit = false;
        /** 无主办人会签提交规则：lastUser / allUser / userIndex / userId */
        public String notSponsorType = "lastUser";
        /** userIndex 时为序号 N（字符串解析）；userId 时为指定经办人 userId */
        public String notSponsorValue = "";
        /**
         * 新版「指定会签经办人提交」规则对象，
         * 结构与用户设置 participantList 条目一致（partnerUserGroup + participants 等）。
         */
        public Map<String, Object> notSponsorRule = null;
        /** 本步骤经办人间允许交叉查看会签意见 */
        public boolean signOpinionOption = true;
        /** 允许显示但意见打 ** */
        public boolean signOpinionMaskFlag = false;
    }

    // ====================================================================================
    // 1. 配置读取（快照优先，兼容嵌套/平铺两种格式）
    // ====================================================================================

    /**
     * 读取指定步骤的协同工作配置。任何读取/解析失败都回退默认配置（不阻断提交主链路）。
     */
    public CollabConfig loadConfig(String instId, String stepId) {
        CollabConfig cfg = new CollabConfig();
        // 改用共享定位器读取。修复两个问题：
        // ① 快照主流格式是数组 [{stepId,doc}]，原实现按平铺 map root.get(stepId) 恒取不到，
        //    导致会签配置永远落默认值；② 老实例无快照 / 旧快照缺 collaborationConfig 列时
        //    原实现直接落默认值，现在回退 legacy 表按版本精确读取。
        String json = stepSettingDocLocator.getConfigJson(instId, stepId, "collaborationConfig");
        if (json == null || json.isBlank()) {
            return cfg;
        }
        try {
            parseConfig(objectMapper.readTree(json), cfg);
        } catch (Exception e) {
            log.warn("[协同工作] 解析 collaboration_config 失败，使用默认配置: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        return cfg;
    }

    /** 把 collaborationConfig JSON 归一化到 CollabConfig（兼容新版嵌套与历史平铺格式） */
    private void parseConfig(JsonNode collab, CollabConfig cfg) {
        cfg.signOrder = textOr(collab, "signOrder", cfg.signOrder);
        cfg.signNoticeRule = textOr(collab, "signNoticeRule", cfg.signNoticeRule);
        if (collab.has("signOpinionOption")) {
            cfg.signOpinionOption = collab.get("signOpinionOption").asBoolean(true);
        }
        if (collab.has("signOpinionMaskFlag")) {
            cfg.signOpinionMaskFlag = collab.get("signOpinionMaskFlag").asBoolean(false);
        }

        // ---- 有主办人会签提交规则 ----
        JsonNode sponsor = collab.get("sponsorSubmitRule");
        if (sponsor != null && sponsor.isObject()) {
            // 新版嵌套格式：{type:'num'|'rate', value:N, forceSubmit:bool}
            cfg.sponsorType = textOr(sponsor, "type", cfg.sponsorType);
            cfg.sponsorValue = sponsor.path("value").asInt(cfg.sponsorValue);
            cfg.forceSubmit = sponsor.path("forceSubmit").asBoolean(false);
        } else if (sponsor != null && sponsor.isTextual()) {
            // 历史平铺格式：'signApprovalNum_radio' / 'signApprovalRate_radio' + 顶层数值字段
            String v = sponsor.asText();
            if ("signApprovalNum_radio".equals(v)) {
                cfg.sponsorType = "num";
                cfg.sponsorValue = collab.path("signApprovalNum").asInt(1);
            } else if ("signApprovalRate_radio".equals(v)) {
                cfg.sponsorType = "rate";
                cfg.sponsorValue = collab.path("signApprovalRate").asInt(100);
            }
            cfg.forceSubmit = collab.path("forceSubmitFlag").asBoolean(false);
        }

        // ---- 无主办人会签提交规则 ----
        JsonNode notSponsor = collab.get("notSponsorSubmitRule");
        if (notSponsor != null && notSponsor.isObject()) {
            // 新版嵌套格式：{type:'lastUser'|'allUser'|'userIndex'|'userId'|'userRule', value:N或userId或规则对象}
            cfg.notSponsorType = textOr(notSponsor, "type", cfg.notSponsorType);
            JsonNode rawValue = notSponsor.path("value");
            if (rawValue.isObject() || "userRule".equals(cfg.notSponsorType)) {
                // asText() 对 ObjectNode 返回空串，会把新规则静默吞掉
                cfg.notSponsorType = "userRule";
                if (rawValue.isObject()) {
                    cfg.notSponsorRule = objectMapper.convertValue(rawValue, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                } else {
                    // 配置不完整时不能让所有经办人只记录意见、流程永久卡住：降级为默认“最后提交者推进”
                    log.warn("[协同工作] userRule 缺少 value 对象，降级为 lastUser: {}", notSponsor);
                    cfg.notSponsorType = "lastUser";
                }
            } else {
                cfg.notSponsorValue = rawValue.asText("");
            }
        } else if (notSponsor != null && notSponsor.isTextual()) {
            // 历史平铺格式：字符串枚举 + 顶层 assignApprovalUserIndex / assignApprovalUser
            String v = notSponsor.asText();
            switch (v) {
                case "lastApprovalUser": cfg.notSponsorType = "lastUser"; break;
                case "allApprovalUser": cfg.notSponsorType = "allUser"; break;
                case "assignApprovalUserIndex_radio":
                    cfg.notSponsorType = "userIndex";
                    cfg.notSponsorValue = collab.path("assignApprovalUserIndex").asText("1");
                    break;
                case "assignApprovalUser_radio":
                    JsonNode flatRule = collab.path("assignApprovalUserRule");
                    if (flatRule.isObject()) {
                        cfg.notSponsorType = "userRule";
                        cfg.notSponsorRule = objectMapper.convertValue(flatRule, new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                    } else {
                        cfg.notSponsorType = "userId";
                        cfg.notSponsorValue = collab.path("assignApprovalUser").asText("");
                    }
                    break;
                default: break;
            }
        }
    }

    private static String textOr(JsonNode node, String field, String fallback) {
        JsonNode v = node.get(field);
        return (v != null && v.isTextual() && !v.asText().isEmpty()) ? v.asText() : fallback;
    }

    // ====================================================================================
    // 2. 提交门槛（completeTask 在引擎 complete 之前调用）
    // ====================================================================================

    /**
     * 会签提交门槛：决定本次提交是"推进流程"还是"仅记录会签意见"。
     *
     * @param task   当前步骤的 step_sign_user 行（findByTaskId 结果，可能为 null）
     * @param userId 操作人（已优先取登录态）
     * @param dto    提交参数（取 opinion / approvalResult 用于记录）
     * @return null=允许推进流程（调用方继续走引擎 complete）；
     *         非 null=仅记录会签意见，返回给前端的提示文案（调用方必须直接 return，不得推进引擎）
     * @throws WorkflowBusinessException 不满足提交条件（顺序未到 / 门槛未达标）
     */
    public String checkAndMaybeRecord(StepSignUser task, String userId, TaskActionDTO dto) {
        if (task == null || userId == null || task.getTaskId() == null) {
            return null;
        }
        List<StepSignUser> rows = stepSignUserRepository.listAllByTaskId(task.getTaskId());
        // 单人办理（含历史数据无行）没有会签语义，直接放行
        if (rows == null || rows.size() <= 1) {
            return null;
        }
        CollabConfig cfg = loadConfig(task.getInstid(), task.getStepid());

        boolean isSponsor = hasRole(rows, userId, USER_TYPE_SPONSOR);
        boolean hasSponsor = rows.stream().anyMatch(r -> Integer.valueOf(USER_TYPE_SPONSOR).equals(r.getUserType()));
        List<StepSignUser> participants = filterParticipants(rows);

        // ---- 顺序/逆序审批：未轮到的经办人禁止审批（主办人不受顺序限制） ----
        if (!isSponsor && isOrdered(cfg)) {
            StepSignUser current = firstPendingParticipant(participants, cfg.signOrder);
            if (current != null && !userId.equals(current.getUserId())) {
                throw new WorkflowBusinessException("当前步骤为" + orderName(cfg.signOrder)
                        + "，请等待前序经办人审批后再提交");
            }
        }

        boolean advance;
        if (hasSponsor) {
            if (isSponsor) {
                // 主办人提交：校验经办人审批门槛（forceSubmit=true 跳过）。
                // 同人兼办主办+经办两行时，本次提交会把自己的经办行一并标记已办，
                // 因此门槛统计要把自己尚未办理的经办行计入"已审批"。
                long done = participants.stream()
                        .filter(r -> Integer.valueOf(DEAL_STATUS_DONE).equals(r.getDealStatus())
                                || userId.equals(r.getUserId()))
                        .count();
                int total = participants.size();
                // total=0（只有主办人）时恒可提交，避免 num 规则死锁
                if (!cfg.forceSubmit && total > 0) {
                    boolean ok = "num".equals(cfg.sponsorType)
                            ? done >= cfg.sponsorValue
                            : done * 100 >= (long) total * cfg.sponsorValue; // 整数运算避免浮点误差
                    if (!ok) {
                        String need = "num".equals(cfg.sponsorType)
                                ? "需至少 " + cfg.sponsorValue + " 人审批"
                                : "需审批占比达到 " + cfg.sponsorValue + "%";
                        throw new WorkflowBusinessException("会签提交条件未满足：经办人已审批 "
                                + done + "/" + total + "，" + need + "（未开启强制提交）");
                    }
                }
                advance = true;
            } else {
                // 有主办人时经办人提交只记录意见，由主办人统一提交
                advance = false;
            }
        } else {
            advance = decideWithoutSponsor(cfg, participants, userId,
                    buildUserResolveContext(task.getInstid(), task.getStepid(), userId));
        }

        if (advance) {
            return null;
        }
        recordOnly(task, userId, dto, cfg);
        return "会签意见已记录" + (hasSponsor ? "，待主办人提交" : "，等待其他经办人审批");
    }

    /**
     * 构造人员解析上下文。发起人由实例表读取；查询失败时降级为 null，
     * 只影响「发起人/发起人上级/发起人部门系」规则的解析，不阻断提交主链路。
     */
    private UserResolveContext buildUserResolveContext(String instId, String stepId, String userId) {
        String starterId = null;
        if (instId != null) {
            try {
                InstInfo inst = instInfoRepository.findByInstId(instId).orElse(null);
                if (inst != null) {
                    starterId = inst.getStarter();
                }
            } catch (Exception e) {
                log.warn("[协同工作] 读取发起人失败: instId={}, err={}", instId, e.getMessage());
            }
        }
        return UserResolveContext.builder()
                .instId(instId)
                .stepId(stepId)
                .currentUserId(userId)
                .starterId(starterId)
                .build();
    }

    /** 无主办人时按 notSponsorSubmitRule 判定当前经办人本次提交是否推进流程 */
    private boolean decideWithoutSponsor(CollabConfig cfg, List<StepSignUser> participants, String userId,
                                         UserResolveContext ctx) {
        switch (cfg.notSponsorType) {
            case "allUser":
                // 或签：任意经办人提交即推进
                return true;
            case "userId":
                // 指定会签经办人提交：仅指定人推进，其余人只记录
                return userId.equals(cfg.notSponsorValue);
            case "userRule":
                // 与用户设置同构的多类型规则，复用统一解析器。
                // 规则缺失/解析为空/异常时降级为“最后提交者推进”，避免无人可推进的死流程。
                if (cfg.notSponsorRule == null) {
                    log.warn("[协同工作] userRule 规则为空，降级为 lastUser: instId={}",
                            ctx == null ? null : ctx.getInstId());
                    return advanceAsLastUser(participants, userId);
                }
                try {
                    Map<String, Object> rule = new HashMap<>(cfg.notSponsorRule);
                    // 兼容前端早期字段命名：userGroup/users → partnerUserGroup/participants
                    if (!rule.containsKey("partnerUserGroup") && rule.containsKey("userGroup")) {
                        rule.put("partnerUserGroup", rule.get("userGroup"));
                    }
                    if (!rule.containsKey("participants") && rule.containsKey("users")) {
                        rule.put("participants", rule.get("users"));
                    }
                    List<String> allowed = stepUserConfigResolveService.resolveItem(
                            rule, "partnerUserGroup", "participants", ctx);
                    if (allowed.isEmpty()) {
                        log.warn("[协同工作] userRule 未解析出人员，降级为 lastUser: instId={}, rule={}",
                                ctx == null ? null : ctx.getInstId(), cfg.notSponsorRule);
                        return advanceAsLastUser(participants, userId);
                    }
                    return allowed.contains(userId);
                } catch (Exception e) {
                    log.warn("[协同工作] 指定提交人规则解析失败，降级为 lastUser: instId={}, err={}",
                            ctx == null ? null : ctx.getInstId(), e.getMessage());
                    return advanceAsLastUser(participants, userId);
                }
            case "userIndex": {
                // 第 N 个审批经办人提交：记录自己后已办数恰好 == N 才推进
                int n = parseIntSafe(cfg.notSponsorValue, 1);
                long doneBefore = participants.stream()
                        .filter(r -> Integer.valueOf(DEAL_STATUS_DONE).equals(r.getDealStatus()))
                        .count();
                return doneBefore + 1 == n;
            }
            default:
                return advanceAsLastUser(participants, userId);
        }
    }

    /** 最后提交者推进：其他经办人都已办才推进（also 用作 userRule 异常降级） */
    private boolean advanceAsLastUser(List<StepSignUser> participants, String userId) {
        long othersPending = participants.stream()
                .filter(r -> !userId.equals(r.getUserId())
                        && !Integer.valueOf(DEAL_STATUS_DONE).equals(r.getDealStatus()))
                .count();
        return othersPending == 0;
    }

    /**
     * 仅记录会签意见（不推进引擎）：标记自己已办 + 写意见 + 写操作日志 + 顺序通知下一位。
     * 在调用方 completeTask 的事务内执行，失败整体回滚。
     */
    private void recordOnly(StepSignUser task, String userId, TaskActionDTO dto, CollabConfig cfg) {
        String taskId = task.getTaskId();
        // 1. 标记自己已办（兼办两行时一并更新）
        stepSignUserRepository.updateByTaskIdAndUserId(taskId, userId, DEAL_STATUS_DONE);
        // 2. 持久化会签意见（此前审批意见仅靠前端暂存落库，提交即丢失）
        writeOpinion(task, userId, dto.getOpinion(), dto.getApprovalResult());
        // 3. 操作日志：会签记录（字段口径对齐 TaskExecutionService 驳回分支的 fe_wf_operate_log 写法）
        try {
            ProcessOperateLog logPO = new ProcessOperateLog();
            logPO.setId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getId());
            logPO.setLogId(java.util.UUID.randomUUID().toString().replace("-", ""));
            logPO.setProcessInstanceId(task.getInstid());
            logPO.setStepInstanceId(task.getStepid());
            logPO.setTaskId(taskId);
            logPO.setOperator(userId);
            logPO.setAction("SUBMIT");
            logPO.setOperateType("SUBMIT");
            logPO.setComment("会签意见已记录（不推进流程）");
            logPO.setApprovalResult(dto.getApprovalResult() != null ? String.valueOf(dto.getApprovalResult()) : "1");
            logPO.setOperateTime(LocalDateTime.now());
            logPO.setDelFlag(0);
            processOperateLogRepository.insertSafe(logPO);
        } catch (Exception e) {
            log.warn("[协同工作] 写会签操作日志失败（不阻断）: taskId={}, err={}", taskId, e.getMessage());
        }
        // 4. 顺序通知规则：记录完成后通知顺序上的下一位待办经办人
        if ("order".equals(cfg.signNoticeRule) && isOrdered(cfg)) {
            try {
                List<StepSignUser> latest = stepSignUserRepository.listAllByTaskId(taskId);
                StepSignUser next = firstPendingParticipant(filterParticipants(latest), cfg.signOrder);
                if (next != null) {
                    // 必须按业务列 inst_id 查询。fe_wf_inst_info 主键 id 是 bigint，
                    // 用 selectById(instId) 会把 32 位 UUID 传给 bigint 主键，PostgreSQL 直接报
                    // "operator does not exist: bigint = character varying"；该异常被本方法的
                    // try/catch 吞掉后事务仍处于 aborted 状态，后续任何 SQL 都会报 25P02，
                    // 表现为提交接口 500（且污染连接池，后续请求继续失败）。
                    InstInfo instInfo = instInfoRepository.findByInstId(task.getInstid()).orElse(null);
                    String processName = instInfo != null && instInfo.getProcessName() != null
                            ? instInfo.getProcessName() : task.getStepid();
                    String stepName = instInfo != null && instInfo.getCurrentStepName() != null
                            ? instInfo.getCurrentStepName() : task.getStepid();
                    notificationApplicationService.sendNextStepTodoBatch(
                            task.getInstid(), processName, stepName, List.of(next.getUserId()));
                }
            } catch (Exception e) {
                log.warn("[协同工作] 顺序通知下一位经办人失败（不阻断）: taskId={}, err={}", taskId, e.getMessage());
            }
        }
        log.info("[协同工作] 会签意见仅记录: taskId={}, userId={}, signOrder={}, rule={}",
                taskId, userId, cfg.signOrder, cfg.notSponsorType);
    }

    /**
     * 持久化审批/会签意见（opinion 为空时不写）。
     * 字段口径对齐 TaskExecutionService 驳回分支的 opinionMapper.insert 写法。
     */
    public void writeOpinion(StepSignUser task, String userId, String opinion, Integer approvalResult) {
        if (task == null || opinion == null || opinion.isBlank()) {
            return;
        }
        OpinionWrite po = new OpinionWrite();
        // opinion_id 带唯一约束且库默认值为空串，不显式赋值时
        // 多条意见会撞空串唯一键（表内已存在历史空串记录，第二次写入即报
        // duplicate key "fe_wf_opinion_opinion_id_key" 致整个提交事务回滚）。
        // 这里生成 32 位无横线 UUID，口径与 OpinionWrite/OpinionPO 的兜底格式一致。
        po.setOpinionId(java.util.UUID.randomUUID().toString().replace("-", ""));
        po.setStepId(task.getStepid());
        po.setInstId(task.getInstid());
        // fe_wf_opinion 的真实作者列是 login_name（userId 为非持久化字段），
        // 统一走 fillOpinionOperator 补 loginName/userName/approver（登录态优先，userId 兜底）
        taskSupportService.fillOpinionOperator(po, userId);
        po.setContent(opinion);
        po.setOpinionTypeStr("approve");
        po.setApprovalResult(approvalResult != null ? approvalResult : 1);
        // NOT NULL 列显式赋值（口径对齐 OpinionApplicationService.addOpinion，不能依赖数据库默认值）
        LocalDateTime now = LocalDateTime.now();
        po.setDepartment("");
        po.setStartTime(now);
        po.setPostTime(now);
        po.setCreateTime(now);
        po.setProgress("");
        po.setEfficiency(0);
        po.setForceStatus(0);
        po.setDelFlag(0);
        po.setType("host");
        opinionRepository.insertSelective(po);
    }

    // ====================================================================================
    // 3. getNextSteps 标志：本次提交是否"仅记录意见"（前端据此跳过下一步人员选择）
    // ====================================================================================

    /**
     * 预判当前登录用户本次提交是否仅记录会签意见（与 checkAndMaybeRecord 同一套规则，
     * 但不产生任何写入）。顺序审批未轮到时后端会拦截，这里不重复判断。
     */
    public boolean willRecordOnly(String taskId, String userId) {
        if (taskId == null || userId == null) {
            return false;
        }
        List<StepSignUser> rows = stepSignUserRepository.listAllByTaskId(taskId);
        if (rows == null || rows.size() <= 1) {
            return false;
        }
        StepSignUser any = rows.get(0);
        CollabConfig cfg = loadConfig(any.getInstid(), any.getStepid());
        boolean isSponsor = hasRole(rows, userId, USER_TYPE_SPONSOR);
        boolean hasSponsor = rows.stream().anyMatch(r -> Integer.valueOf(USER_TYPE_SPONSOR).equals(r.getUserType()));
        if (hasSponsor) {
            return !isSponsor;
        }
        return !decideWithoutSponsor(cfg, filterParticipants(rows), userId,
                buildUserResolveContext(any.getInstid(), any.getStepid(), userId));
    }

    // ====================================================================================
    // 4. 进入步骤时的通知过滤（signNoticeRule=order 只通知顺序首位）
    // ====================================================================================

    /**
     * 进入步骤时的待办通知名单过滤：
     * 顺序/逆序审批 + 按顺序通知时，只通知顺序上的第一位待办经办人；其余场景原样返回。
     * 后续每记录一次会签意见，由 recordOnly 通知下一位。
     */
    public List<String> filterEntryNotifyUsers(String instId, String stepId, List<String> defaults) {
        try {
            CollabConfig cfg = loadConfig(instId, stepId);
            if (!"order".equals(cfg.signNoticeRule) || !isOrdered(cfg)) {
                return defaults;
            }
            List<StepSignUser> rows = stepSignUserRepository.listByInstIdAndStepId(instId, stepId);
            StepSignUser first = firstPendingParticipant(filterParticipants(rows), cfg.signOrder);
            if (first != null && first.getUserId() != null) {
                return List.of(first.getUserId());
            }
        } catch (Exception e) {
            log.warn("[协同工作] 进入步骤通知过滤失败，按全量通知: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        return defaults;
    }

    // ====================================================================================
    // 5. 意见可见性（signOpinionOption / signOpinionMaskFlag）
    // ====================================================================================

    /**
     * 按步骤协同工作配置过滤/脱敏意见列表（查询侧调用，不影响落库数据）：
     * <ul>
     *   <li>当前用户不是该步骤经办人（或是主办人）→ 全部可见；</li>
     *   <li>自己的意见、主办人/非经办人的意见 → 始终可见；</li>
     *   <li>signOpinionMaskFlag=true → 其他经办人意见可见但内容打 **；</li>
     *   <li>signOpinionOption=false → 其他经办人意见不可见（移除）。</li>
     * </ul>
     * 任何异常都回退原始列表（不阻断意见查询）。
     */
    public List<Opinion> applyOpinionVisibility(String instId, List<Opinion> opinions) {
        if (instId == null || opinions == null || opinions.isEmpty()) {
            return opinions;
        }
        try {
            String userId = taskSupportService.resolveLoginUserId();
            if (userId == null) {
                return opinions;
            }
            List<StepSignUser> allRows = stepSignUserRepository.listByInstId(instId);
            if (allRows == null || allRows.isEmpty()) {
                return opinions;
            }
            // 按步骤分组，避免每条意见重复查库
            Map<String, List<StepSignUser>> rowsByStep = new HashMap<>();
            for (StepSignUser r : allRows) {
                if (r.getStepid() != null) {
                    rowsByStep.computeIfAbsent(r.getStepid(), k -> new ArrayList<>()).add(r);
                }
            }
            Map<String, CollabConfig> cfgCache = new HashMap<>();
            List<Opinion> result = new ArrayList<>(opinions.size());
            for (Opinion op : opinions) {
                List<StepSignUser> stepRows = op.getStepId() != null ? rowsByStep.get(op.getStepId()) : null;
                // 无该步骤办理记录 / 当前用户不是该步经办人 / 当前用户兼主办 → 不限制
                if (stepRows == null || !hasRole(stepRows, userId, USER_TYPE_PARTICIPANT)
                        || hasRole(stepRows, userId, USER_TYPE_SPONSOR)) {
                    result.add(op);
                    continue;
                }
                String author = op.getLoginName() != null ? op.getLoginName() : op.getUserId();
                // 自己的意见始终可见
                if (userId.equals(author)) {
                    result.add(op);
                    continue;
                }
                // 作者不是该步经办人（主办人/发起人/系统）→ 可见
                boolean authorIsParticipant = stepRows.stream()
                        .anyMatch(r -> Integer.valueOf(USER_TYPE_PARTICIPANT).equals(r.getUserType())
                                && author != null && author.equals(r.getUserId()));
                boolean authorIsSponsor = hasRole(stepRows, author, USER_TYPE_SPONSOR);
                if (!authorIsParticipant || authorIsSponsor) {
                    result.add(op);
                    continue;
                }
                CollabConfig cfg = cfgCache.computeIfAbsent(op.getStepId(), k -> loadConfig(instId, k));
                if (cfg.signOpinionMaskFlag) {
                    // 允许显示但意见打 **
                    op.setContent("**");
                    result.add(op);
                } else if (cfg.signOpinionOption) {
                    result.add(op);
                }
                // signOpinionOption=false 且未开启打码 → 移除（经办人间不可交叉查看）
            }
            return result;
        } catch (Exception e) {
            log.warn("[协同工作] 意见可见性过滤失败，返回原始列表: instId={}, err={}", instId, e.getMessage());
            return opinions;
        }
    }

    // ====================================================================================
    // 工具方法
    // ====================================================================================

    private static boolean hasRole(List<StepSignUser> rows, String userId, int userType) {
        if (userId == null) {
            return false;
        }
        return rows.stream().anyMatch(r -> userId.equals(r.getUserId())
                && Integer.valueOf(userType).equals(r.getUserType()));
    }

    private static List<StepSignUser> filterParticipants(List<StepSignUser> rows) {
        List<StepSignUser> list = new ArrayList<>();
        if (rows != null) {
            for (StepSignUser r : rows) {
                if (Integer.valueOf(USER_TYPE_PARTICIPANT).equals(r.getUserType())) {
                    list.add(r);
                }
            }
        }
        return list;
    }

    private static boolean isOrdered(CollabConfig cfg) {
        return "queue".equals(cfg.signOrder) || "reverse".equals(cfg.signOrder);
    }

    private static String orderName(String signOrder) {
        return "reverse".equals(signOrder) ? "逆序审批" : "顺序审批";
    }

    /**
     * 顺序上的第一位待办经办人：queue 按 sort_no 升序，reverse 按 sort_no 降序；
     * sort_no 相同按 id 升序保证稳定。
     */
    private static StepSignUser firstPendingParticipant(List<StepSignUser> participants, String signOrder) {
        Comparator<StepSignUser> bySort = Comparator.comparing(
                (StepSignUser r) -> r.getSortNo() != null ? r.getSortNo() : Integer.MAX_VALUE);
        if ("reverse".equals(signOrder)) {
            bySort = bySort.reversed();
        }
        return participants.stream()
                .filter(r -> !Integer.valueOf(DEAL_STATUS_DONE).equals(r.getDealStatus()))
                .sorted(bySort.thenComparing((StepSignUser r) -> r.getId() != null ? r.getId() : Long.MAX_VALUE))
                .findFirst()
                .orElse(null);
    }

    private static int parseIntSafe(String v, int fallback) {
        try {
            return Integer.parseInt(v.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}