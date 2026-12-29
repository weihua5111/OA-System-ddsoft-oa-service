package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.domain.idempotent.CommandIdempotencyService;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 任务写操作：办理 / 驳回 / 撤回 / 认领 / 委托。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 * <p>
 * <b>事务</b>：本类方法上的 {@code @Transactional} 有两条进入路径，只有经 Spring 代理
 * 的那条才生效。
 * <ul>
 *   <li><b>对外入口</b>（Controller → {@link TaskApplicationService} → 本类）：
 *       走代理，注解生效，方法各自独立事务。这条路径上的注解不能删。</li>
 *   <li><b>类内 this. 调用</b>（completeTask → handleRejectRoute → rejectTask）：
 *       不走代理，注解不生效，驳回与 completeTask 共处同一个事务。
 *       <b>这是期望行为</b>：驳回失败必须让整个 completeTask 一起回滚，
 *       若让 rejectTask 独立事务，驳回失败时 completeTask 已提交的写入不会撤销，
 *       反而会留下「任务已完成但没驳回」的脏数据。</li>
 * </ul>
 * 也就是说 completeTask 链路上的这几处注解是「有意不生效」，不要为了「让注解生效」
 * 而改成自注入 / 注入代理调用 —— 那是真正的行为变更，且方向是错的。
 *
 * <p>调用约束：事务边界与对 Controller 的暴露面由 {@link TaskApplicationService} 统一收口，
 * 外部一律通过它进入，不要直接注入本类。绕过门面调用虽然当前也能工作，
 * 但会跳过门面上标注的 {@code @Transactional}，事务边界就与经门面进来不一致了。</p>
 *
 * <p>AD-002 第二批（注入端口化）：FlowableEngineService / StepSignUserMapper /
 * InstInfoMapper / InstStepMapper / ProcessOperateLogMapper 直连已换成 domain 端口
 * （FlowableEngineGateway / StepSignUserRepository / InstInfoRepository /
 * StepInstanceRepository + InstStepQueryRepository / ProcessOperateLogRepository）。
 * 第十五批：OpinionMapper 直连收敛到 OpinionRepository——reject/withdraw 链路走
 * insertSelective（BaseMapper.insert null 列省略口径），handle* 链路走
 * insertFullColumns（insertOpinion 显式全列集口径），两口径分立不可互换。
 * 本次只做类型替换，事务边界、异常顺序与文案、调用顺序逐字不变。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskExecutionService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskExecutionService.class);

    private final FlowMetrics flowMetrics;
    private final FlowableEngineGateway flowableEngineGateway;
    private final CommandIdempotencyService idempotentService;
    private final InstInfoRepository instInfoRepository;
    /** 步骤「当前办理人」列与 deal_time 同步（fe_wf_inst_step 原始参数写） */
    private final StepInstanceRepository stepInstanceRepository;
    /** 步骤行存在性检查与缺行补插（InstStep 全字段模型） */
    private final InstStepQueryRepository instStepQueryRepository;
    /**
     * 意见写入端口（第十五批收编）：reject/withdraw 链路走 insertSelective
     * （BaseMapper.insert null 列省略、opinionId 保持 null），handle* 链路走
     * insertFullColumns（insertOpinion 显式列集，opinionId 经 fillOpinionOperator
     * 的 setter 做 UUID 兜底），两套列集口径与迁移前逐字一致。
     */
    private final OpinionRepository opinionRepository;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final WorkflowStatsCounterService statsCounterService;
    private final StepSignUserRepository stepSignUserRepository;
    private final SubmitPostProcessService submitPostProcessService;
    private final SubmitSnapshotService submitSnapshotService;
    private final TraceContext traceContext;
    private final TaskSupportService taskSupportService;
    // D3 会签（协同工作）运行时门槛
    private final CollaborationGateService collaborationGateService;
    // D2 自动化条件运行时路由
    private final AutomationRouteService automationRouteService;
    // 步骤跳过自动推进需读步骤 userConfig.skip
    private final org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver stepApproverResolver;
    private final ObjectMapper objectMapper;

    /**
     * 完成任务/提交审批
     *
     * <p>对齐旧流程 oa-jees…的 SubmitProcessComponent.submitProcess，主要扩展：
     * <ul>
     *   <li>调用 Flowable completeTask 完成任务</li>
     *   <li>调用 SubmitPostProcessService 写下一步骤 step_sign_user（待办）</li>
     *   <li>检测流程是否结束，更新 inst_info.status=3</li>
     *   <li>触发抄送 + 写操作日志 + 触发步骤附加操作</li>
     * </ul>
     *
     * @return ：D3 会签场景下"仅记录意见不推进流程"时返回提示文案
     *         （前端据此展示"会签意见已记录"）；正常推进流程返回 null。
     */
    @Transactional(rollbackFor = Exception.class)
    public String completeTask(String taskId, TaskActionDTO dto) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("task:complete");
        traceContext.setUserId(dto.getUserId());

        try {
            log.info("完成任务: taskId={}, action={}",
                    taskId, dto.getActionType());

            // 根据 dto.actionType 路由到不同分支
            //   - "reject"：驳回（按 rejectMode 分流到"上一步"/"指定步"）
            //   - "free"  ：自由提交（动作同 next，仅是 selectedStep 来自不同来源）
            //   - "next"  / 空：原"通过提交到下一步"主流程
            String actionType = dto.getActionType();
            if ("reject".equalsIgnoreCase(actionType)) {
                handleRejectRoute(taskId, dto);
                return null;
            }
            // free 与 next 走同一个 completeTask 主流程（区别仅是 selectedStep 来源，
            // 已经在后端解析时按 outgoing / 全量 UserTask 不同入口完成，
            // 这里到 completeTask 时只要 nextStepId 即可）

            // 提交前校验（办理人强校验）
            verifyBeforeSubmit(taskId, dto);

            // 获取任务信息（用于更新计数器）
            // 开发时间：2026-09-11 — 操作人优先取登录态，避免客户端伪造 userId
            StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
            // T-01：受审计系统直通链路强制以系统账号 0 办理，登录态（HITL 确认管理员）不得覆盖；
            // 普通用户路径保持“登录态优先”的既有行为零变化。
            boolean systemBypass = SystemApprovalBypass.matches(taskId);
            String loginUserId = taskSupportService.resolveLoginUserId();
            String userId;
            if (systemBypass) {
                userId = "0";
                dto.setUserId("0");
            } else {
                userId = loginUserId != null ? loginUserId
                        : (dto.getUserId() != null ? dto.getUserId()
                        : (task != null ? task.getUserId() : null));
                if (loginUserId != null) {
                    dto.setUserId(loginUserId);
                }
            }
            String procKey = task != null ? task.getProcKey() : null;

            // D3 会签门槛 —— 按步骤"协同工作"配置决定本次提交是
            // "推进流程"还是"仅记录会签意见"（顺序审批拦截 / 主办人提交门槛 / 无主办人推进规则）。
            // 返回非 null 表示仅记录意见：此时不得调用引擎 complete，直接把提示文案回传前端。
            String collabMessage = collaborationGateService.checkAndMaybeRecord(task, userId, dto);
            if (collabMessage != null) {
                return collabMessage;
            }

            // D2 自动化条件决策 —— 在引擎推进前求值步骤 automation_config
            // （此时表单数据已暂存落库）。条件不满足且配置了"提示错误"时拦截提交；
            // 无配置/求值失败返回 null，按默认流程走，不影响提交主链路。
            AutomationRouteService.RouteDecision route = task != null
                    ? automationRouteService.decide(task.getInstid(), task.getStepid()) : null;
            if (route != null && route.blockSubmit) {
                throw new WorkflowBusinessException(route.errorMsg);
            }

            Map<String, Object> variables = dto.getVariables();
            if (variables == null) {
                variables = new HashMap<>();
            }
            if (dto.getApprovalResult() != null) {
                variables.put("approvalResult", dto.getApprovalResult());
            }
            if (dto.getOpinion() != null) {
                variables.put("opinion", dto.getOpinion());
            }
            // 透传前端传的 participants/sponsor/handleType 给后处理器
            if (dto.getParticipants() != null) {
                variables.put("participants", dto.getParticipants());
            }
            if (dto.getSponsor() != null) {
                variables.put("sponsor", dto.getSponsor());
            }
            // 透传提交弹框最终选择的抄送人（需求 1.3：抄送人以提交时最终选择为准）。
            // 注意 null 与空串语义不同：null=未传（后端用步骤预设 copyList）；空串=用户显式清空（不抄送）。
            // 因此这里只判 null，不能用 isBlank 过滤，否则"清空抄送"会退化成"沿用预设"。
            if (dto.getCcUserIds() != null) {
                variables.put("ccUserIds", dto.getCcUserIds());
            }
            if (dto.getHandleType() != null) {
                variables.put("handleType", dto.getHandleType());
            }
            // D2 自动化条件结果=抄送 —— 把配置的抄送人并入提交变量。
            // 用户在提交弹框已选抄送人时取并集（去重）；未选时以自动化配置为准
            // （此时覆盖步骤预设 copyList：自动化配置优先级高于预设）。
            if (route != null && route.ccUserIds != null) {
                java.util.LinkedHashSet<String> merged = new java.util.LinkedHashSet<>();
                Object existing = variables.get("ccUserIds");
                if (existing instanceof String && !((String) existing).isBlank()) {
                    for (String s : ((String) existing).split(",")) {
                        if (!s.isBlank()) {
                            merged.add(s.trim());
                        }
                    }
                }
                for (String s : route.ccUserIds.split(",")) {
                    if (!s.isBlank()) {
                        merged.add(s.trim());
                    }
                }
                variables.put("ccUserIds", String.join(",", merged));
            }

            // 1) Flowable 完成任务
            flowableEngineGateway.completeTask(taskId, variables);

            // D2 自动化条件定向跳转 —— 引擎按默认连线走到的步骤若与
            // 决策目标不一致，用 changeState 校正到目标步骤。必须在 processAfterSubmit
            // 写下一步待办之前执行，待办才会落到目标步骤。
            if (route != null && route.nextStepId != null && task != null) {
                String routeProcInstId = flowableEngineGateway.findProcInstIdByBusinessKey(task.getInstid());
                if (routeProcInstId != null
                        && !flowableEngineGateway.redirectToStep(routeProcInstId, route.nextStepId)) {
                    log.warn("[完成任务] 自动化条件目标步骤无法定向（流程已走到结束事件）: taskId={}, targetStepId={}",
                            taskId, route.nextStepId);
                }
            }

            // 1.5) ★ 核心修复：将当前用户的 step_sign_user 标记为"已办"（deal_status = 1）
            // 对齐旧流程 SubmitProcessComponent.submitProcess 中 updateOaStepSignUserForFinish 的逻辑。
            // 若不更新：待我审批列表仍有该任务、已办列表查不到、用户可重复处理。
            // 注意：必须先更新为已办，再调用 SubmitPostProcessService（后者会查询待办状态做幂等判断）。
            // 开发时间：2026-09-11 — 待办状态更新失败必须抛出，禁止与引擎状态不一致后静默成功
            if (task != null && userId != null) {
                try {
                    int updated = stepSignUserRepository.updateByTaskIdAndUserId(taskId, userId, 1);
                    if (updated > 0) {
                        log.info("[完成任务] 更新待办状态为已办: taskId={}, userId={}", taskId, userId);
                    } else {
                        // updateByTaskIdAndUserId 已带 deal_status = 0 前置条件，
                        // 返回 0 只有两种可能：待办不存在（已被删除/从未写入），或它已经是已办（重复提交）。
                        // 原代码对这个结果完全不处理，等于吞掉了「Flowable 已推进但本表没有可流转记录」的
                        // 不一致信号：这条链路再往下不会再报任何错，用户只会看到待办凭空消失。
                        // 这里不抛异常——重复提交属于幂等重试，是合法路径；但必须以 WARN 落可供排障的证据。
                        log.warn("[完成任务] 待办状态未发生变更（已办结或无匹配待办记录）: taskId={}, userId={}",
                                taskId, userId);
                    }
                } catch (Exception e) {
                    log.error("[完成任务] 更新待办状态失败: taskId={}, userId={}, err={}",
                            taskId, userId, e.getMessage(), e);
                    throw new WorkflowBusinessException("完成任务失败：更新待办状态异常 — " + e.getMessage());
                }
                // D3 持久化本次提交的审批意见。
                // 此前审批意见只靠前端"暂存"落库，用户填完意见直接提交时意见会丢失，
                // 会签意见可见性（signOpinionOption）也无从谈起。opinion 为空时内部不写。
                collaborationGateService.writeOpinion(task, userId, dto.getOpinion(), dto.getApprovalResult());
                // D3 步骤推进后关闭同任务其余未办行（或签/强制提交场景），
                // 防止其他经办人的待办残留。单人步骤无其余行，为空操作。
                stepSignUserRepository.closePendingByTaskId(taskId, userId);
            }

            // ★★★ 把当前步骤的 deal_time 写入 fe_wf_inst_step
            //   旧版代码完全没写，导致步骤条永远停在"申请"。
            //   必须在 initNextStepSignUser 之前完成，否则新步骤会先创建、老步骤还是空的。
            //
            // 完整的"提交后处理"必须 atomic 地更新以下 6 张表：
            //   1. fe_wf_step_sign_user  → deal_status=1（已完成，已在 1.5 步做）
            //   2. fe_wf_inst_step       → deal_time=now（当前步骤流转，本步做）
            //   3. fe_wf_inst_info       → current_step_name=下一步（initNextStepSignUser 内部做）
            //   4. fe_wf_opinion         → 审批意见（fetchAddOpinion 写）
            //   5. fe_wf_operate_log     → 操作日志（fetchAddInstOperateLog 写）
            //   6. fe_wf_inst_step（下一步）→ 初始化新步骤（initNextStepSignUser 内部做）
            //
            //   旧版本（oa-jeesite 迁移过来）只做了 1/3/4/5，漏掉了 2。这会导致步骤条永远停在"申请"。
            //   后续会有人接手同样问题，所以这里提供一个工具方法 + 注释，方便后人维护。
            String currentInstId = task != null ? task.getInstid() : null;
            if (task != null && userId != null && currentInstId != null && task.getStepid() != null) {
                try {
                    int updated = stepInstanceRepository.updateDealTime(currentInstId, task.getStepid(), userId);
                    if (updated > 0) {
                        log.info("[完成任务] 更新当前步骤 deal_time 成功: instId={}, stepId={}, userId={}",
                                currentInstId, task.getStepid(), userId);
                    } else {
                        // updateDealTime 返回 0 有两种情况：
                        //   1) inst_step 已有 deal_time（已处理过，幂等 OK）
                        //   2) inst_step 完全没有该步骤记录（历史脏数据）
                        // 用 findOneByInstIdAndStepId（底层即原 selectByInstIdAndStepId，null 语义一致）区分。
                        InstStep existing =
                                instStepQueryRepository.findOneByInstIdAndStepId(currentInstId, task.getStepid());
                        if (existing == null) {
                            log.warn("[完成任务] inst_step 缺少该步骤，主动插入: instId={}, stepId={}, userId={}",
                                    currentInstId, task.getStepid(), userId);
                            InstStep insPo =
                                    new InstStep();
                            insPo.setStepInstanceId(java.util.UUID.randomUUID().toString().replace("-", ""));
                            insPo.setInstId(currentInstId);
                            insPo.setProcId(task.getProcKey());
                            insPo.setStepId(task.getStepid());
                            insPo.setStepName(task.getStepid()); // 步骤名取不到时用 stepId 兜底
                            insPo.setSortNo(1);
                            insPo.setReceiveTime(java.time.LocalDateTime.now());
                            insPo.setDealTime(java.time.LocalDateTime.now());
                            insPo.setDealUser(userId);
                            insPo.setDelFlag(0);
                            instStepQueryRepository.insertIfAbsent(insPo);
                        }
                    }
                } catch (Exception e) {
                    log.warn("[完成任务] 更新当前步骤 deal_time 失败（不影响主流程）: instId={}, stepId={}, err={}",
                            currentInstId, task.getStepid(), e.getMessage());
                }
            }

            // 2) 更新统计计数器：任务完成，待办-1，已办+1
            // 移到事务提交之后执行。
            // 原写法在事务提交前就改了 Redis 计数，而下面第 4 步的提交后处理会抛异常，
            // 届时 DB 回滚而 Redis 不回滚，待办数永久少 1、已办数永久多 1。
            if (userId != null) {
                runAfterCommit(() -> statsCounterService.onTaskCompleted(userId, procKey));
            }

            // 3) 记录审批通过指标
            flowMetrics.recordApprove(procKey, task != null ? task.getStepid() : null);

            // 4) ★ 提交后流程处理（写下一步骤 step_sign_user + 抄送 + 操作日志 + 流程结束判定）
            //    对齐旧流程 SubmitProcessComponent.submitProcess 在 complete 之后的所有动作。
            // 开发时间：2026-09-11 — 关键后处理失败必须对调用方可见，禁止静默成功
            try {
                submitPostProcessService.processAfterSubmit(
                        taskId,
                        userId,
                        dto.getOpinion(),
                        dto.getApprovalResult(),
                        variables);
            } catch (Exception e) {
                if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                    throw wbe;
                } else {
                    log.error("[TaskExecutionService] 提交后处理异常: taskId={}, err={}",
                            taskId, e.getMessage(), e);
                    throw new WorkflowBusinessException("提交后处理失败: " + e.getMessage());
                }
            }

            // D2 自动化条件结果=通知用户（引擎推进后逐人发送，
            // sendNotice 内部吞异常，不影响提交主链路）
            if (route != null && task != null) {
                automationRouteService.sendNotice(route, task.getInstid());
            }

            // 4.4 ：步骤跳过自动推进——仅通过/正常提交时检查，
            // 驳回/退回的目标步骤不自动跳过（否则退回发起人会被二次跳过）
            if (dto.getApprovalResult() == null || dto.getApprovalResult() == 1) {
                autoSkipNextSteps(currentInstId, task != null ? task.getStepid() : null);
            }

            // 主流程成功后立即采集快照（在主事务内，确保数据可见）
            //   快照表本身用 REQUIRES_NEW，主事务回滚也不影响快照落地。
            try {
                String snapInstId = currentInstId;
                String snapStepId = task != null ? task.getStepid() : null;
                String snapAction = dto.getActionType() != null ? dto.getActionType() : "next";
                submitSnapshotService.captureSnapshot(snapInstId, taskId, snapStepId, userId, snapAction);
            } catch (Exception e) {
                log.warn("[TaskExecutionService] 快照采集异常（不影响主流程）: taskId={}, err={}", taskId, e.getMessage());
            }
            // 正常推进流程：无会签提示文案
            return null;
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
            flowMetrics.recordApproveDuration(
                    task != null ? task.getProcKey() : null,
                    task != null ? task.getStepid() : null,
                    duration
            );
            log.debug("完成任务完成: taskId={}, duration={}ms", taskId, duration);
        }
    }

    /**
     * 步骤跳过运行时自动推进。
     * <p>提交后逐个检查当前活动步骤的 userConfig.skip；仅当步骤待办为单人且命中条件时，
     * 系统代该办理人提交（写"系统自动跳过"意见 + 标记已办 + 引擎推进 + 提交后处理），
     * 循环直到无命中，上限 20 防循环跳过。多人步骤保持人工办理。
     * <p>skip：1-处理人是发起人 2-历史处理过本步骤 3-上一步主办人 4-上一步经办人。
     * <p>与 completeTask 同事务：任一代提交失败整体回滚；系统代办语义，不走登录/协同门。
     */
    private void autoSkipNextSteps(String instId, String completedStepId) {
        if (instId == null || instId.isBlank()) {
            return;
        }
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        String procInstId = flowableEngineGateway.findProcInstIdByBusinessKey(instId);
        if (instInfo == null || procInstId == null) {
            return;
        }
        String starterId = instInfo.getStarter();
        String modelId = instInfo.getModelid();
        Integer procVersion = ProcIdVersionResolver.resolve(instInfo.getProcVersion(), instInfo.getProcId());
        String prevStepId = completedStepId;
        for (int depth = 0; depth < 20; depth++) {
            List<EngineTask> tasks = flowableEngineGateway.listActiveTasksByInstanceId(procInstId);
            if (tasks == null || tasks.isEmpty()) {
                return;
            }
            EngineTask hitTask = null;
            String hitHandler = null;
            for (EngineTask t : tasks) {
                String stepId = t.stepId();
                String skip = loadSkipFlag(modelId, procVersion, stepId);
                if (skip == null) {
                    continue;
                }
                List<StepSignUser> rows = stepSignUserRepository.listSignRowsByInstIdAndStepId(instId, stepId);
                Set<String> pending = new HashSet<>();
                for (StepSignUser r : rows) {
                    if (Integer.valueOf(0).equals(r.getDealStatus()) && r.getUserId() != null) {
                        pending.add(r.getUserId());
                    }
                }
                // 单人待办才自动跳过；多人/无人步骤不代办
                if (pending.size() != 1) {
                    continue;
                }
                String handler = pending.iterator().next();
                if (skipMatched(skip, handler, starterId, rows, instId, prevStepId)) {
                    hitTask = t;
                    hitHandler = handler;
                    break;
                }
            }
            if (hitTask == null) {
                return;
            }
            String hitStepId = hitTask.stepId();
            log.info("[步骤跳过] 命中 skip 自动推进: instId={}, stepId={}, handler={}", instId, hitStepId, hitHandler);
            // 代办理人提交：标记已办 → 意见 → deal_time → 引擎推进 → 提交后处理（写再下一步待办）
            stepSignUserRepository.updateByTaskIdAndUserId(hitTask.taskId(), hitHandler, 1);
            StepSignUser opinionCarrier = new StepSignUser();
            opinionCarrier.setInstid(instId);
            opinionCarrier.setStepid(hitStepId);
            opinionCarrier.setProcKey(instInfo.getProcKey());
            collaborationGateService.writeOpinion(opinionCarrier, hitHandler, "系统自动跳过（命中步骤跳过配置）", 1);
            stepInstanceRepository.updateDealTime(instId, hitStepId, hitHandler);
            Map<String, Object> vars = new HashMap<>();
            vars.put("approvalResult", 1);
            vars.put("autoSkip", Boolean.TRUE);
            flowableEngineGateway.completeTask(hitTask.taskId(), vars);
            submitPostProcessService.processAfterSubmit(hitTask.taskId(), hitHandler,
                    "系统自动跳过（命中步骤跳过配置）", 1, vars);
            final String countedUser = hitHandler;
            runAfterCommit(() -> statsCounterService.onTaskCompleted(countedUser, instInfo.getProcKey()));
            prevStepId = hitStepId;
        }
        log.warn("[步骤跳过] 达到自动推进上限20，停止: instId={}", instId);
    }

    /** skip 条件判定（rows 为当前步骤全部签字行，prevStepId 为刚完成的步骤） */
    private boolean skipMatched(String skip, String handler, String starterId,
                                List<StepSignUser> rows, String instId, String prevStepId) {
        switch (skip) {
            case "1":
                return handler.equals(starterId);
            case "2":
                for (StepSignUser r : rows) {
                    if (handler.equals(r.getUserId()) && Integer.valueOf(1).equals(r.getDealStatus())) {
                        return true;
                    }
                }
                return false;
            case "3":
            case "4":
                if (prevStepId == null) {
                    return false;
                }
                int wantType = "3".equals(skip) ? 1 : 2;
                for (StepSignUser r : stepSignUserRepository.listSignRowsByInstIdAndStepId(instId, prevStepId)) {
                    if (handler.equals(r.getUserId()) && Integer.valueOf(wantType).equals(r.getUserType())) {
                        return true;
                    }
                }
                return false;
            default:
                return false;
        }
    }

    /** 读步骤 userConfig.skip；无配置/未设置返回 null（不跳过） */
    private String loadSkipFlag(String modelId, Integer procVersion, String stepId) {
        if (modelId == null || modelId.isBlank() || procVersion == null) {
            return null;
        }
        try {
            JsonNode n = objectMapper.readTree(stepApproverResolver.loadUserConfigJson(modelId, procVersion, stepId));
            JsonNode s = n != null ? n.get("skip") : null;
            return s != null && !s.asText().isBlank() ? s.asText() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 根据 dto.rejectMode 路由到对应驳回实现。
     * <ul>
     *   <li>source  → rejectTask（退回上一步）</li>
     *   <li>target  → rejectTaskToStep（退回指定步，需 dto.nextStepId 作为目标 stepId）</li>
     * </ul>
     * <p>
     * 两个 reject* 方法内部已做了：
     * <ul>
     *   <li>fe_wf_step_sign_user 状态更新</li>
     *   <li>fe_wf_opinion 意见记录</li>
     *   <li>统计计数器</li>
     *   <li>Flowable rejectToPreviousStep / rejectTask 调用</li>
     * </ul>
     * 这里只负责分发。
     *
     * <p>private 是因为只有 completeTask 会调它；这是实现细节。
     * 注意它分发到的 rejectTask 是 this. 调用，不经过 Spring 代理，
     * 那两个方法上的 {@code @Transactional} 在这条链路上不生效 ——
     * 驳回与 completeTask 同处一个事务，这正是期望行为（详见类注释的「事务」段）。</p>
     */
    private void handleRejectRoute(String taskId, TaskActionDTO dto) {
        String mode = dto.getRejectMode();
        if (mode == null || mode.isBlank()) {
            // 没有传 rejectMode 默认按"上一步"
            mode = "source";
        }
        String opinion = dto.getOpinion();
        String userId = dto.getUserId();
        if ("target".equalsIgnoreCase(mode)) {
            String targetStepId = dto.getNextStepId();
            if (targetStepId == null || targetStepId.isBlank()) {
                throw new WorkflowBusinessException("退回指定步必须传入 nextStepId 作为目标步骤");
            }
            log.info("[completeTask→rejectRoute] 退回指定步: taskId={}, targetStepId={}, userId={}",
                    taskId, targetStepId, userId);
            rejectTaskToStep(taskId, targetStepId, opinion, userId);
            return;
        }
        // source 或未指定：退回上一步
        log.info("[completeTask→rejectRoute] 退回上一步: taskId={}, userId={}", taskId, userId);
        rejectTask(taskId, opinion, userId);
    }

    /**
     * 操作人授权校验：确认「当前操作人」有权对该任务执行操作。
     *
     * <p>：驳回入口此前完全跳过 {@link #verifyBeforeSubmit(String, TaskActionDTO)}。
     * 该方法位于 completeTask 的 actionType 分支之后，而 reject 分支在其之前就 return 了，
     * 于是 {@code POST /workflow/task/reject}、{@code /reject/to-step} 以及 completeTask 的
     * reject 分支三条路径都只校验「任务是否存在」，任意登录用户可把他人单据驳回到任意步骤。
     *
     * <p>本方法把「调用者是否为该任务办理人」抽成独立校验，供提交、驳回等所有改变任务流转方向的
     * 入口共用，避免各入口各自实现、各自遗漏。</p>
     *
     * <p>操作人识别顺序：登录态 → 调用方传入值。登录态优先，避免调用方伪造 userId 顶包；
     * 两者都取不到时拒绝操作（fail-closed），不做「放行以免打断业务」的降级。</p>
     *
     * @param taskId       目标任务
     * @param passedUserId 调用方传入的操作人，仅在无登录态时作为兜底
     * @throws WorkflowBusinessException 操作人无法识别，或无权办理该任务
     */
    private void verifyOperatorAuthorized(String taskId, String passedUserId) {
        String operatorId = taskSupportService.resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank()) {
            operatorId = passedUserId;
        }
        if (operatorId == null || operatorId.isBlank()) {
            log.warn("[TaskExecutionService] 操作拦截：无法识别当前操作人，taskId={}", taskId);
            throw new WorkflowBusinessException("无法识别当前操作人，禁止操作");
        }
        String realTaskId = taskSupportService.resolveRealTaskId(taskId, operatorId);
        try {
            EngineTask t = flowableEngineGateway.findTaskById(realTaskId);
            if (t == null) {
                throw new WorkflowBusinessException("任务不存在或已完成: " + taskId);
            }
            if (!taskSupportService.isAuthorizedTaskHandler(realTaskId, operatorId, t.assignee())) {
                log.warn("[TaskExecutionService] 越权操作拦截: operator={}, taskId={}, assignee={}",
                        operatorId, taskId, t.assignee());
                throw new WorkflowBusinessException("无权操作该任务：当前用户不是办理人");
            }
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.error("[TaskExecutionService] 操作人授权校验异常: taskId={}, err={}", taskId, e.getMessage(), e);
                throw new WorkflowBusinessException("操作权限校验失败: " + e.getMessage());
            }
        }
    }

    /**
     * T-01 领域层系统直通上下文（进程内 ThreadLocal）。
     *
     * <p>仅由 {@code OaActionGatewayImpl} 在网关侧完成“启用策略 + 本次 PENDING 记录 + nonce 绑定 +
     * 租户/任务归属”DB 复核后、调用 {@link #completeTask} 前设置，并在 finally 清除；
     * 与 workai-infrastructure 的 {@code WorkflowAutoApproveCapability.SystemBypass} 分离，
     * 因为 workflow-application 不依赖 workai-infrastructure。HTTP 外部入参无法开启本上下文。
     * 令牌只绑定单个 taskId，不能跨任务复用。
     */
    public static final class SystemApprovalBypass {

        private static final ThreadLocal<Token> CURRENT = new ThreadLocal<>();

        private SystemApprovalBypass() {
        }

        public record Token(long tenantId, String taskId, String recordId, String nonce) {
        }

        public static void open(Token token) {
            CURRENT.set(token);
        }

        public static Token current() {
            return CURRENT.get();
        }

        public static void clear() {
            CURRENT.remove();
        }

        /** 仅当线程内令牌存在且绑定当前 taskId 时返回 true（不做 DB 查询，DB 复核在网关守卫完成）。 */
        public static boolean matches(String taskId) {
            Token token = CURRENT.get();
            return token != null && taskId != null && taskId.equals(token.taskId());
        }
    }

    /**
     * 提交前校验。对齐旧流程 SubmitProcessComponent.submitProcessVerify。
     *
     * <p>校验项：
     * <ul>
     *   <li>taskId 不能为空</li>
     *   <li>任务必须存在</li>
     *   <li>当前登录用户必须是办理人 / 临时会签人 / 待办签收人（开发时间：2026-09-11 改为强校验）</li>
     * </ul>
     *
     * @throws WorkflowBusinessException 校验失败
     */
    private void verifyBeforeSubmit(String taskId, TaskActionDTO dto) {
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("taskId 不能为空");
        }
        // T-01：受审计系统直通（workflow.autoapprove.apply 唯一白名单链路）以系统账号 0 办理，
        // 跳过办理人强校验；任务存在性/实例删除冻结等其余校验一律保留，不放松。
        boolean systemBypass = SystemApprovalBypass.matches(taskId);
        String loginUserId = taskSupportService.resolveLoginUserId();
        String operatorId;
        if (systemBypass) {
            operatorId = "0";
        } else {
            operatorId = loginUserId != null ? loginUserId
                    : (dto != null ? dto.getUserId() : null);
        }
        // 虚拟 taskId 纠错（由 BPMN fallback 生成的 taskId 无法直接用于 Flowable API）
        String realTaskId = taskSupportService.resolveRealTaskId(taskId, operatorId);
        try {
            EngineTask t = flowableEngineGateway.findTaskById(realTaskId);
            if (t == null) {
                throw new WorkflowBusinessException("任务不存在或已完成: " + taskId);
            }
            // 20261130-chenweihua：办理入口此前只校验办理人身份，软删除/挂起的实例
            // 从 API 直调仍能提交；这里按真实任务反查实例状态，统一挡住
            var inst = instInfoRepository.findNotDeletedByTaskId(realTaskId).orElse(null);
            if (inst != null && inst.getDeleteStatus() != null && inst.getDeleteStatus() == 1) {
                throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                        .instanceDeleted(inst.getInstId());
            }
            if (inst != null && inst.getHoldUpStatus() != null && inst.getHoldUpStatus() == 1) {
                throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                        .instanceFrozen(inst.getInstId());
            }
            if (operatorId == null || operatorId.isBlank()) {
                throw new WorkflowBusinessException("无法识别当前操作人，禁止提交");
            }
            if (!systemBypass
                    && !taskSupportService.isAuthorizedTaskHandler(realTaskId, operatorId, t.assignee())) {
                log.warn("[TaskExecutionService] 越权提交拦截: operator={}, taskId={}, assignee={}",
                        operatorId, taskId, t.assignee());
                throw new WorkflowBusinessException("无权提交该任务：当前用户不是办理人");
            }
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.error("[TaskExecutionService] 提交前校验异常: taskId={}, err={}", taskId, e.getMessage(), e);
                throw new WorkflowBusinessException("提交前校验失败: " + e.getMessage());
            }
        }

        // ============ ：严格校验目标步骤必须实际选择主办人或经办人 ============
        // 【产品规则】任何提交动作（下一步 / 退回 / 自由提交）的目标步骤，
        // 主办人 + 经办人 合并后必须至少有一个可办理人。这是最后兜底，
        // 即使前端校验被绕过（接口调用方绕过 UI），后端也要拦住。
        //   - 流程结束（end）→ 跳过此校验；
        //   - sponsor、participants、targetUserId 都为空 → 抛 WorkflowBusinessException；
        //   - 抄送（ccUserIds）不在"必须有办理人"范围。
        if (dto == null || dto.getNextStepId() == null || dto.getNextStepId().isBlank()
                || "end".equalsIgnoreCase(dto.getNextStepId())) {
            return; // 流程结束无需校验
        }
        boolean hasSponsor = dto.getSponsor() != null && !dto.getSponsor().isBlank();
        boolean hasParticipants = dto.getParticipants() != null && !dto.getParticipants().isBlank();
        // 兼容外部接口使用 targetUserId 字段的场景
        boolean hasTargetUserId = dto.getTargetUserId() != null && !dto.getTargetUserId().isBlank();
        if (!hasSponsor && !hasParticipants && !hasTargetUserId) {
            log.warn("[TaskExecutionService] 提交拦截：目标步骤 {} 主办人、经办人、目标用户均为空，taskId={}",
                    dto.getNextStepId(), taskId);
            throw new WorkflowBusinessException("下一步用户为空不能提交，请设置办理人员");
        }
    }

    /**
     * 驳回任务 - 将任务驳回到上一步骤
     * 对应 flowsvc 的驳回功能
     *
     * @param taskId 当前任务ID
     * @param opinion 驳回意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectTask(String taskId, String opinion, String userId) {
        assertTaskInstanceOperable(taskId);
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("task:reject");
        traceContext.setUserId(userId);

        try {
            log.info("驳回任务: taskId={}, opinion={}, userId={}", taskId, opinion, userId);

            // 验证任务存在
            StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
            if (task == null) {
                throw new WorkflowBusinessException("任务不存在: " + taskId);
            }

            // 校验当前操作人确实是该任务办理人。
            // 此前本方法只校验任务存在，任意登录用户可对任意 taskId 发起驳回。
            verifyOperatorAuthorized(taskId, userId);

            // 获取发起人ID和流程Key（用于更新计数器）
            String starterUserId = task.getUserId();
            String procKey = task.getProcKey();

            // 调用引擎层驳回
            flowableEngineGateway.rejectToPreviousStep(taskId, opinion);

            // 记录驳回意见
            OpinionWrite opinionRecord = new OpinionWrite();
            opinionRecord.setStepId(task.getStepid());
            opinionRecord.setInstId(task.getInstid());
            opinionRecord.setUserId(userId);
            opinionRecord.setContent(opinion);
            opinionRecord.setOpinionTypeStr("reject");
            opinionRecord.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertSelective(opinionRecord);

            // 写驳回操作日志到 fe_wf_operate_log（之前一直漏写，导致日志面板看不到驳回记录）
            try {
                ProcessOperateLog logPO = new ProcessOperateLog();
                logPO.setId(IdWorker.getId());
                logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
                logPO.setProcessInstanceId(task.getInstid());
                logPO.setStepInstanceId(task.getStepid());
                logPO.setTaskId(taskId);
                logPO.setOperator(userId != null ? userId : "unknown");
                logPO.setAction("REJECT");
                logPO.setOperateType("REJECT");
                logPO.setComment("驳回：" + (opinion != null ? opinion : ""));
                logPO.setApprovalResult("2");
                logPO.setOperateTime(LocalDateTime.now());
                logPO.setDelFlag(0);
                processOperateLogRepository.insertSafe(logPO);
            } catch (Exception e) {
                // 操作日志属审计旁路：写失败不影响驳回本身的业务结果，但必须留痕以便事后追溯
                log.warn("[rejectTask] 操作日志写入失败: taskId={}, err={}", taskId, e.getMessage());
            }

            // 更新统计计数器：任务退回，发起人待办+1
            runAfterCommit(() -> statsCounterService.onTaskReturned(starterUserId, procKey));

            // 记录驳回指标
            flowMetrics.recordReject(procKey, task.getStepid());

            log.info("驳回任务成功: taskId={}", taskId);
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            log.debug("驳回任务完成: taskId={}, duration={}ms", taskId, duration);
        }
    }

    /**
     * 驳回任务到指定节点
     *
     * @param taskId 当前任务ID
     * @param targetStepId 目标步骤ID
     * @param opinion 驳回意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectTaskToStep(String taskId, String targetStepId, String opinion, String userId) {
        assertTaskInstanceOperable(taskId);
        log.info("驳回到指定步骤: taskId={}, targetStepId={}, opinion={}, userId={}",
                taskId, targetStepId, opinion, userId);

        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 校验当前操作人确实是该任务办理人。
        // targetStepId 完全由调用方控制，若不做人校验，等于把「把他人单据驳回到任意步骤」
        // 的能力开放给了任意登录用户。
        verifyOperatorAuthorized(taskId, userId);

        // 获取发起人ID和流程Key
        String starterUserId = task.getUserId();
        String procKey = task.getProcKey();

        // 执行驳回到指定步骤：引擎签名 rejectTask(taskId, reason, targetStepId)，
        // reason 写 __reject_reason 变量、targetStepId 写 __reject_target_step。
        // 旧实参 (taskId, targetStepId, opinion) 把步骤当原因、意见当目标步骤，回退目标错乱。
        flowableEngineGateway.rejectTask(taskId, opinion, targetStepId);

        // 记录驳回意见
        OpinionWrite opinionRecord = new OpinionWrite();
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion);
        opinionRecord.setOpinionTypeStr("reject");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionRepository.insertSelective(opinionRecord);

        // 更新统计计数器：任务退回，发起人待办+1
        runAfterCommit(() -> statsCounterService.onTaskReturned(starterUserId, procKey));

        log.info("驳回到指定步骤成功: taskId={}, targetStepId={}", taskId, targetStepId);
    }

    /**
     * 获取可驳回的步骤列表
     *
     * @param taskId 当前任务ID
     * @return 可驳回的节点列表
     */
    /**
     * 获取可驳回的步骤列表（真正实现）。
     * <p>
     * 修复点：
     *   - 旧实现仅返回空列表，前端"驳回指定步"功能不可用。
     *   - 新实现委托给 FlowableEngineService.getRejectableSteps，
     *     解析 act_hi_actinst 中已完成的 userTask 节点（按时间去重）。
     * <p>
     * 返回 Map 列表是为了与旧的兼容签名一致；前端 StepSelector 在切换
     * "退回 → 退回指定步" 视图时会按这个结构渲染。
     *
     * @param taskId 当前任务ID（已兼容 Activity key 污染）
     * @return 可驳回的历史步骤列表
     */
    public List<Map<String, Object>> getRejectableSteps(String taskId) {
        log.info("获取可驳回步骤: taskId={}", taskId);
        try {
            return flowableEngineGateway.getRejectableSteps(taskSupportService.resolveRealTaskId(taskId, null));
        } catch (Exception e) {
            log.error("[getRejectableSteps] 调用底层失败: taskId={}, err={}", taskId, e.getMessage(), e);
            return Collections.emptyList();
        }
    }

    /**
     * 取"退回上一步"的唯一候选步骤（来源步骤）。
     * <p>
     * - 由 FlowableEngineService.getPreviousSourceStep 实现，
     *   如果当前任务是流程第一步（无来源步骤），返回 null，前端应提示"没有上一步"。
     * - 任务不存在时底层会抛 FlowableObjectNotFoundException，让全局异常处理器返回 4xx，
     *   不要被吞掉成"没有上一步"（否则用户得不到准确错误）。
     * - 这里做一次额外包装，纠错真实 taskId。
     *
     * @param taskId 当前任务ID
     * @return 上一步信息（单条 Map）；若无返回 null
     */
    public Map<String, Object> getPreviousSourceStep(String taskId) {
        log.info("获取上一步（退回上一步）: taskId={}", taskId);
        return flowableEngineGateway.getPreviousSourceStep(taskSupportService.resolveRealTaskId(taskId, null));
    }

    /**
     * 收回（撤回）流程 —— 把流程从当前步骤退回到上一步骤。
     *
     * <p><b> 规则变更</b>：原规则为「只有流程发起人才能撤回自己发起的流程」，
     * 现改为：流程提交后、当前步骤的主办人/经办人<b>还没阅读</b>之前，只有
     * <b>实际把流程从上一环节下推到当前环节的人</b>才能收回上一步骤。
     * 同一步骤的其他经办人、下一步骤已读、流程已结束，均不允许收回。
     * 服务端在这里强校验（列表按钮显隐只是展示口径，不能替代校验）。
     *
     * <p>开发时间: 2026-09-05
     * 作者: chenweihua
     * 更新时间: 2026-09-07 添加并发控制
     * 更新时间: 2026-11-27 收回资格由「仅发起人」改为「实际下推人 + 下一步骤未读」
     *
     * <p>调用引擎层的撤回方法，通过 Flowable 动态节点迁移机制实现真正的流程回退。
     * 使用幂等性服务防止并发撤回。
     *
     * @param instId 流程实例ID
     * @param userId 撤回操作人ID（必须是该实例当前步骤的实际下推人）
     * @param opinion 撤回意见
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawProcess(String instId, String userId, String opinion) {
        // 20261130-chenweihua：软删除/冻结实例的撤回同样不许绕过
        InstInfo targetInst = instInfoRepository.findByInstId(instId).orElse(null);
        if (targetInst != null) {
            if (targetInst.getDeleteStatus() != null && targetInst.getDeleteStatus() == 1) {
                throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                        .instanceDeleted(instId);
            }
            if (targetInst.getHoldUpStatus() != null && targetInst.getHoldUpStatus() == 1) {
                throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                        .instanceFrozen(instId);
            }
        }
        log.info("撤回流程: instId={}, userId={}, opinion={}", instId, userId, opinion);

        // 安全加固（20261113 审计 P1-08）：撤回操作人必须取登录态，覆盖前端传入的 userId。
        // 此前直接信任请求参数，攻击者传发起人 ID 即可绕过「仅发起人可撤回」撤回他人流程。
        String loginUserId = taskSupportService.resolveLoginUserId();
        if (loginUserId == null || loginUserId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前操作人，禁止撤回");
        }
        userId = loginUserId;

        // 使用幂等性服务防止并发撤回（锁30秒）
        String idempotentKey = "withdraw:" + instId;
        boolean locked = idempotentService.tryLock(idempotentKey, 30);
        if (!locked) {
            throw new WorkflowBusinessException("流程正在撤回中，请稍后重试");
        }

        try {
            // 获取流程实例信息
            InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
            if (instInfo == null) {
                throw new WorkflowBusinessException("流程实例不存在: " + instId);
            }

            // ====================  收回规则变更 ====================
            // 原规则（2026-09-05 ~ 2026-11-26）：只有流程发起人才能撤回自己的流程。
            // 新规则（2026-11-27 用户明确）：流程提交后、当前步骤（即下一步骤）的主办人/经办人
            // 【还没阅读】之前，只有【实际把流程从上一环节下推到当前环节的人】才能收回到上一步骤。
            //   - 同一步骤的其他经办人不是实际下推人 → 不能收回；
            //   - 下一步骤的主办人/经办人有一人已阅读 → 不能收回；
            //   - 流程已结束（3-已完成 / 9-已退回 / 99-已作废）→ 不能收回。
            // 列表页的按钮显隐由 TaskFrontendCompatQueryService#enrichTaskDisplay 用同一口径批量计算，
            // 但那只影响显示；这里是服务端强校验，绕过前端直接调接口同样拦得住。
            Integer instStatus = instInfo.getStatus();
            if (instStatus != null && (instStatus == 3 || instStatus == 9 || instStatus == 99)) {
                throw new WorkflowBusinessException("流程已结束，不能收回");
            }

            // 1) 实际下推人：已办行中步骤不等于当前步骤、办理时间最晚的那位（会签取最后办理的人）
            List<String> instIds = List.of(instId);
            String pusherUserId = null;
            for (StepSignUser pusherRow : stepSignUserRepository.listLastPusherByInstIds(instIds)) {
                if (pusherRow != null && instId.equals(pusherRow.getInstid())) {
                    pusherUserId = pusherRow.getUserId();
                    break;
                }
            }
            if (pusherUserId == null || pusherUserId.isBlank()) {
                throw new WorkflowBusinessException("没有可收回的上一步骤");
            }
            if (!pusherUserId.equals(userId)) {
                throw new WorkflowBusinessException("只有将流程提交到当前步骤的办理人才能收回");
            }

            // 2) 当前步骤（= 收回要退掉的下一步骤）已有人阅读 → 不允许收回。
            //    已读口径沿用 fe_wf_step_sign_user.read_time：详情页打开时会 markRead。
            if (!stepSignUserRepository.listReadInstIdsAtCurrentStep(instIds).isEmpty()) {
                throw new WorkflowBusinessException("当前步骤的办理人已阅读流程，不能收回");
            }

            // 调用引擎层的撤回方法
            flowableEngineGateway.withdrawProcess(instId, userId, opinion);

            // 记录撤回意见
            OpinionWrite opinionRecord = new OpinionWrite();
            opinionRecord.setInstId(instId);
            opinionRecord.setUserId(userId);
            opinionRecord.setContent("撤回流程: " + (opinion != null ? opinion : ""));
            opinionRecord.setOpinionTypeStr("withdraw");
            opinionRecord.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertSelective(opinionRecord);

            // 更新统计计数器（userId 上方被重赋值为登录态，lambda 需捕获 final 副本）
            final String operatorId = userId;
            runAfterCommit(() -> statsCounterService.onTaskReturned(operatorId, instInfo.getProcKey()));

            log.info("撤回流程成功: instId={}", instId);
        } finally {
            // 锁必须在事务完成之后才释放，不能在这里直接放。
            // Java 的 finally 先于 Spring 事务代理的 commit 执行，锁一释放下一个线程就能拿到它，
            // 此时本事务的写还没落地：T2 在 READ COMMITTED 下读到的仍是旧数据，
            // 「实例不存在 / 不是发起人」这些校验会基于过期快照全部通过 —— 并发撤回等于没互斥。
            // 因此这里只做"把释放动作挂到事务完成回调"这件事，真正的释放发生在 afterCompletion。
            releaseLockAfterTransaction(idempotentKey);
        }
    }

    /**
     * 把 Redis 计数变更挂到数据库事务提交之后执行。
     *
     * <p>为什么必须这样：Redis 操作不受 DB 事务管辖，谁先谁后就决定了数据是否一致。
     * 事务提交前就改计数的话，后续步骤一抛异常就会导致 —— DB 整体回滚，Redis 计数却已经变更，
     * 回滚没有反向操作可补偿，于是待办数永久少 1、已办数永久多 1。
     *
     * <p>没有活动事务时（例如单元测试直调方法）直接同步执行，保证行为不因环境而异。
     */
    private void runAfterCommit(Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            task.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    task.run();
                } catch (Exception e) {
                    // 已提交的事务不能被这里抛出的异常回滚，只能留痕，避免把异常透给调用方造成"提交成功却报错"
                    log.error("[TaskExecution] 事务提交后的计数更新失败: err={}", e.getMessage(), e);
                }
            }
        });
    }

    /**
     * 把幂等锁的释放延后到事务完成（提交或回滚）之后。
     *
     * <p>为什么必须有这个方法：{@code finally} 块的执行时机早于事务提交，
     * 用它释放锁会让「锁保护区」比「事务区」短一个 commit 的时间窗，
     * 并发撤回时第二个请求会在这个窗口里读到未提交的旧状态。
     */
    private void releaseLockAfterTransaction(String idempotentKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    idempotentService.releaseLock(idempotentKey);
                }
            });
        } else {
            // 没有事务（例如被降级调用或在测试里直连方法）时不存在提交时序问题，直接释放
            idempotentService.releaseLock(idempotentKey);
        }
    }

    /**
     * 签收任务（从候选池领取）
     */
    @Transactional(rollbackFor = Exception.class)
    public void claimTask(String taskId, String userId) {
        assertTaskInstanceOperable(taskId);
        log.info("签收任务: taskId={}, userId={}", taskId, userId);
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在");
        }
        if (task.getUserId().equals(userId)) {
            throw new WorkflowBusinessException("该任务已分配给您");
        }
        
        String procKey = task.getProcKey();
        
        flowableEngineGateway.claimTask(taskId, userId);
        
        // 更新统计计数器：签收任务，待办+1
        runAfterCommit(() -> statsCounterService.onTaskAssigned(userId, procKey));
    }

    /**
     * 取消签收任务 - 将签收的任务释放回待签收池
     * 对应 flowsvc 的取消签收接口
     */
    @Transactional(rollbackFor = Exception.class)
    public void unclaimTask(String taskId) {
        assertTaskInstanceOperable(taskId);
        log.info("[取消签收] taskId={}", taskId);
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        // 调用 Flowable 引擎的取消签收
        flowableEngineGateway.unclaimTask(taskId);
        log.info("[取消签收] 成功: taskId={}", taskId);
    }

    /**
     * 委托任务 —— 把「我」在本流程本步骤的待办整体转给受托人。
     *
     * <p><b> 规则变更</b>（原实现只调引擎 delegateTask，业务表
     * fe_wf_step_sign_user 不动，导致受托人根本收不到待办）：
     * <ul>
     *   <li>只有「本人此刻确有该步骤待办」才能委托：我不是本步骤的主办人/经办人时
     *       直接报「你不是本步骤的主办人或经办人，无权限委托。」；</li>
     *   <li>委托后把本步骤属于我的未办行（主办 user_type=1 / 经办 user_type=2 双写会多行）
     *       整体改成被选择的唯一受托人，user_type/sort_no 不变；</li>
     *   <li>受托人本来就在本步骤待办里时，软删我的行，避免同人重复待办和唯一索引冲突；</li>
     *   <li>引擎侧同步 assignee / candidate（业务表为准，引擎同步失败只记警告）。</li>
     * </ul>
     * 不再调用 Flowable 的 delegateTask：那会把任务置成 delegationState=PENDING，
     * 受托人办理时必须先 resolve，与本系统「待办换人」的语义不符。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delegateTask(String taskId, String targetUserId, String userId) {
        assertTaskInstanceOperable(taskId);
        log.info("委托任务: taskId={}, targetUserId={}, userId={}",
                taskId, targetUserId, userId);

        // 安全加固（20261113 审计 P0-02）：委托会把任务办理权移交给目标用户，是权限变更动作。
        // 操作人只认登录态，不接受客户端伪造的 userId。
        String loginUserId = taskSupportService.resolveLoginUserId();
        String operatorRaw = org.flowengine.workflow.domain.model.user.UserIds.firstPresent(loginUserId, userId);
        // 统一去掉租户前缀后再与 fe_wf_step_sign_user.user_id 比对/落库
        final String operatorId = taskSupportService.normalizeUserId(operatorRaw);
        final String targetId = taskSupportService.normalizeUserId(targetUserId);
        // 20261212-chenweihua：三段校验（操作人→受托人→自己）归位 domain，顺序与文案不变
        org.flowengine.workflow.domain.service.TaskDelegationRules.requireParties(operatorId, targetId);

        // 获取任务信息（用于取 instId / stepId / procKey）
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }
        String instId = task.getInstid();
        String stepId = task.getStepid();

        // 委托只在「本人有待办」时生效。
        // 与 isAuthorizedTaskHandler 的区别：那里允许 assignee / 临时会签兜底，
        // 委托必须严格以业务表未办行为准（流程已结束、已提交过、不是我办的都拦掉）。
        List<StepSignUser> pendingRows = stepSignUserRepository.listPendingByInstIdAndStepId(instId, stepId);
        List<String> pendingUserIds = pendingRows == null ? null
                : pendingRows.stream().map(StepSignUser::getUserId).toList();
        boolean iAmPendingHandler = org.flowengine.workflow.domain.service.TaskDelegationRules
                .containsPendingHandler(pendingUserIds, operatorId);
        if (!iAmPendingHandler) {
            log.warn("[TaskExecutionService] 越权委托拦截: operator={}, instId={}, stepId={}",
                    operatorId, instId, stepId);
            throw new WorkflowBusinessException("你不是本步骤的主办人或经办人，无权限委托。");
        }

        // 流程必须仍在进行中（已完成/已退回/已作废的实例不再有可委托的待办）
        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        Integer instStatus = instInfo != null ? instInfo.getStatus() : null;
        org.flowengine.workflow.domain.service.TaskDelegationRules.requireInstanceActive(instStatus);

        // 业务表换人：把我在本步骤的全部未办行改成受托人
        boolean targetAlreadyPending = org.flowengine.workflow.domain.service.TaskDelegationRules
                .containsPendingHandler(pendingUserIds, targetId);
        if (targetAlreadyPending) {
            // 受托人本就在本步骤待办中：删掉我的未办行即可（避免重复待办 / 唯一索引冲突）
            stepSignUserRepository.softDeletePendingByUserId(instId, stepId, operatorId);
        } else {
            stepSignUserRepository.updatePendingUserId(instId, stepId, operatorId, targetId);
        }

        // 同步「当前办理人」列。
        // 列表/详情的当前办理人取 fe_wf_inst_step.deal_user（逗号分隔的用户ID），
        // 只改 sign_user 会让列表继续显示原办理人，用户会以为委托没生效。
        try {
            java.util.LinkedHashSet<String> handlerIds = new java.util.LinkedHashSet<>();
            List<StepSignUser> afterRows = stepSignUserRepository.listPendingByInstIdAndStepId(instId, stepId);
            if (afterRows != null) {
                for (StepSignUser row : afterRows) {
                    String uid = taskSupportService.normalizeUserId(row.getUserId());
                    if (uid != null && !uid.isBlank()) {
                        handlerIds.add(uid);
                    }
                }
            }
            stepInstanceRepository.updatePendingCurhandler(instId, stepId, String.join(",", handlerIds));
        } catch (Exception e) {
            log.warn("[委托] 同步当前办理人失败(待办已换人): instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }

        // 引擎侧同步：待办与权限以业务表为准，引擎同步失败不影响委托结果
        try {
            EngineTask flowableTask = flowableEngineGateway.findTaskById(taskId);
            if (flowableTask != null) {
                String assignee = flowableTask.assignee();
                flowableEngineGateway.removeCandidateUser(taskId, operatorId);
                flowableEngineGateway.addCandidateUser(taskId, targetId);
                // 我原本是 assignee 时把 assignee 也让给受托人，否则保持原主办不动
                if (operatorId.equals(taskSupportService.normalizeUserId(assignee))) {
                    flowableEngineGateway.transferTask(taskId, targetId);
                }
            }
        } catch (Exception e) {
            log.warn("[委托] 引擎同步失败(业务表已生效): taskId={}, err={}", taskId, e.getMessage());
        }

        // 更新统计计数器：原用户待办-1，新用户待办+1
        String procKey = task.getProcKey();
        runAfterCommit(() -> statsCounterService.onTaskTransferred(operatorId, targetId, procKey));
    }

    /**
     * 20261130-chenweihua：所有任务写动作的公共准入校验。
     *
     * <p>软删除 / 挂起冻结的实例即使列表已隐藏，只要有人直调任务接口仍可能推进流程；
     * 这里统一按真实任务反查实例状态并挡住，避免每个入口各写一份漏掉其中一个。</p>
     */
    private void assertTaskInstanceOperable(String taskId) {
        if (taskId == null || taskId.isBlank()) {
            return;
        }
        InstInfo inst = instInfoRepository.findNotDeletedByTaskId(taskId).orElse(null);
        if (inst == null) {
            return;
        }
        if (inst.getDeleteStatus() != null && inst.getDeleteStatus() == 1) {
            throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                    .instanceDeleted(inst.getInstId());
        }
        if (inst.getHoldUpStatus() != null && inst.getHoldUpStatus() == 1) {
            throw org.flowengine.workflow.domain.service.WorkflowBusinessException
                    .instanceFrozen(inst.getInstId());
        }
    }

    /**
     * 完成任务办理
     *
     * @param taskId 任务ID
     * @param request 完成任务请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleCompleteTask(String taskId, TaskCompleteRequest request) {
        assertTaskInstanceOperable(taskId);
        log.info("完成任务办理: taskId={}, comment={}", taskId, request.getComment());

        // 构建变量
        Map<String, Object> variables = new HashMap<>();
        if (request.getFormData() != null) {
            variables.putAll(request.getFormData());
        }
        if (request.getVariables() != null) {
            variables.putAll(request.getVariables());
        }
        if (request.getComment() != null) {
            variables.put("opinion", request.getComment());
        }
        if (request.getApprovalResult() != null) {
            variables.put("approvalResult", request.getApprovalResult());
        }

        // 完成任务
        flowableEngineGateway.completeTask(taskId, variables);

        // 记录审批意见
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task != null && request.getComment() != null) {
            OpinionWrite opinion = new OpinionWrite();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            taskSupportService.fillOpinionOperator(opinion, null);
            opinion.setContent(request.getComment());
            opinion.setOpinionTypeStr("approve");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertFullColumns(opinion);
        }

        log.info("任务办理完成: taskId={}", taskId);
    }

    /**
     * 转交任务
     *
     * @param taskId 任务ID
     * @param request 转交请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleDelegateTask(String taskId, TaskDelegateRequest request) {
        assertTaskInstanceOperable(taskId);
        log.info("转交任务: taskId={}, targetUserId={}, reason={}",
                taskId, request.getUserId(), request.getReason());

        flowableEngineGateway.delegateTask(taskId, request.getUserId());

        // 记录转交意见
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task != null) {
            OpinionWrite opinion = new OpinionWrite();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            taskSupportService.fillOpinionOperator(opinion, null);
            opinion.setContent("任务转交给: " + taskSupportService.getUserNameById(request.getUserId()) +
                    (request.getReason() != null ? "，原因: " + request.getReason() : ""));
            opinion.setOpinionTypeStr("delegate");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertFullColumns(opinion);
        }

        log.info("任务转交成功: taskId={}", taskId);
    }

    /**
     * 退回任务
     *
     * @param taskId 任务ID
     * @param request 退回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleBackTask(String taskId, TaskBackRequest request) {
        assertTaskInstanceOperable(taskId);
        log.info("退回任务: taskId={}, targetStepKey={}, reason={}",
                taskId, request.getTargetStepKey(), request.getReason());

        if (request.getTargetStepKey() != null && !request.getTargetStepKey().isEmpty()) {
            // 驳回到指定步骤：引擎签名 (taskId, reason, targetStepId)，reason 在前、目标步骤在后
            flowableEngineGateway.rejectTask(taskId, request.getReason(), request.getTargetStepKey());
        } else {
            // 退回上一步
            flowableEngineGateway.rejectToPreviousStep(taskId, request.getReason());
        }

        // 记录退回意见
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task != null) {
            OpinionWrite opinion = new OpinionWrite();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            taskSupportService.fillOpinionOperator(opinion, null);
            opinion.setContent("任务退回" + (request.getReason() != null ? "，原因: " + request.getReason() : ""));
            opinion.setOpinionTypeStr("back");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertFullColumns(opinion);
        }

        log.info("任务退回成功: taskId={}", taskId);
    }

    /**
     * 驳回任务
     *
     * @param taskId 任务ID
     * @param request 驳回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleRejectTask(String taskId, TaskRejectRequest request) {
        assertTaskInstanceOperable(taskId);
        log.info("驳回任务: taskId={}, opinion={}", taskId, request.getOpinion());

        if (request.getTargetStepId() != null && !request.getTargetStepId().isEmpty()) {
            // 驳回到指定步骤：引擎签名 (taskId, reason, targetStepId)，reason 在前、目标步骤在后
            flowableEngineGateway.rejectTask(taskId, request.getOpinion(), request.getTargetStepId());
        } else {
            // 驳回到发起人
            flowableEngineGateway.rejectToPreviousStep(taskId, request.getOpinion());
        }

        // 记录驳回意见
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task != null) {
            OpinionWrite opinion = new OpinionWrite();
            opinion.setStepId(task.getStepid());
            opinion.setInstId(task.getInstid());
            taskSupportService.fillOpinionOperator(opinion, null);
            opinion.setContent(request.getOpinion() != null ? request.getOpinion() : "任务驳回");
            opinion.setOpinionTypeStr("reject");
            opinion.setCreateTime(java.time.LocalDateTime.now());
            opinionRepository.insertFullColumns(opinion);
        }

        log.info("任务驳回成功: taskId={}", taskId);
    }

}
