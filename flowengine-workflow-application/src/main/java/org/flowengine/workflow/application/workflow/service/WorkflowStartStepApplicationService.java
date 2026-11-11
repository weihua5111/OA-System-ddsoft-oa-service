package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowable.task.api.Task;
import org.flowengine.workflow.application.workflow.dto.StartStepInitContext;
import org.flowengine.workflow.application.workflow.enums.StartMode;
import org.flowengine.workflow.application.workflow.enums.TriggerScene;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.service.stepsetting.StepApproverResolver;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessDefinitionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 流程启动后"第一个步骤"初始化服务。
 *
 * <p>职责范围：在 Flowable 引擎完成 startProcessInstance 之后，<strong>幂等地</strong>生成业务侧的
 * 待办记录（fe_wf_inst_step / fe_wf_step_sign_user），并回填 fe_wf_inst_info 的当前步骤字段，
 * 让"待我审批 / 我发起的 / 流程详情"等查询接口能够正确返回数据。
 *
 * <h3>业务规则（来自《流程功能说明.txt》第 11-13 行）</h3>
 * <ul>
 *   <li><b>手动发起</b>（/workflow/workflow/start）：第一个步骤的待办人（主办人 + 经办人）均为发起人。</li>
 *   <li><b>外部发起</b>（定时任务 / 集成接口等）：第一个步骤的待办人按该步骤配置的"主办人 / 经办人"解析。</li>
 * </ul>
 *
 * <h3>健壮性策略</h3>
 * <ol>
 *   <li>未拿到任何 UserTask（如流程全是 manualTask / gateway）→ 直接返回，<strong>不抛异常</strong>，
 *       避免影响流程已成功启动的事实。</li>
 *   <li>已有 step_sign_user 记录 → 跳过，避免重复发待办。</li>
 *   <li>外部发起但步骤未配置主办人/经办人 → 降级为发起人（与手动发起一致）。</li>
 *   <li>解析 user_config JSON 失败 → 降级为发起人，记 warn 日志。</li>
 * </ol>
 *
 * @author 陈伟华
 * @since 2026-07-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowStartStepApplicationService {

    /** fe_wf_step_sign_user.user_type：1 = 主办人 */
    private static final int SIGN_USER_TYPE_SPONSOR = 1;
    /** fe_wf_step_sign_user.user_type：2 = 经办人 */
    private static final int SIGN_USER_TYPE_PARTICIPANT = 2;
    /** fe_wf_step_sign_user.deal_status：0 = 未办理 */
    private static final int DEAL_STATUS_PENDING = 0;
    /** fe_wf_step_sign_user.show_status：1 = 显示 */
    private static final int SHOW_STATUS_VISIBLE = 1;
    /** 默认 starter 兜底值（理论上 Controller 已拦截） */
    private static final String SAFE_DEFAULT_STARTER = "SYSTEM";

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final FlowableEngineService flowableEngineService;
    private final InstInfoMapper instInfoMapper;
    private final InstStepMapper instStepMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final UserResolveAppService userResolveAppService;
    private final org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper workflowModelMapper;
    /** PR #3 硬阻塞：legacy 表 step 配置 + 审批人解析 */
    private final StepApproverResolver stepApproverResolver;
    // 20260724-新增（ADR-0010 流程定义版本化快照）：用于启动时反查 version 表的快照 JSON
    private final ProcessDefinitionMapper processDefinitionMapper;
    // 20260723-新增：用于发待办通知（包含 WebSocket 推送）。
    // 20260724-注意：本服务虽然保留字段，但 L3 副作用（待办通知 / 抄送 / WebSocket 推送）已重构为
    // 由 InstanceStartedEventListener 异步消费，本类内部不再调用 sendTodoNotification。
    // 字段保留仅用于向后兼容（如果将来有旧路径直接调用 sendTodoNotificationsForNewInst 兜底）。
    private final NotificationApplicationService notificationApplicationService;
    // 20261016-chenweihua：启动即生成运行时快照（产品第 7 条）
    private final ProcessInstanceSnapshotService processInstanceSnapshotService;

    /**
     * 初始化流程启动后的第一个步骤。
     *
     * <p>20260724-修复：传播行为改为 {@link Propagation#REQUIRED}（跟随外层事务），
     * 与 {@code ProcessInstanceApplicationService.start} 共用同一事务，
     * 保证 fe_wf_inst_info / fe_wf_inst_step / fe_wf_step_sign_user 三张表的原子性。
     * <p>为什么放弃原来的 {@link Propagation#REQUIRES_NEW}：
     * <ul>
     *   <li>REQUIRES_NEW 让 step_sign_user 在独立子事务里先 commit；</li>
     *   <li>当外层主事务（{@code start}）因任何原因 rollback 时，step_sign_user 已被子事务 commit 落库；
     *       </li>
     *   <li>结果：act_ru_task / act_ru_execution（Flowable 自己的事务）+ fe_wf_step_sign_user 留下，
     *       但 fe_wf_inst_info 被回滚，出现"待办 5 条 / 流程实例 0 条"的脏数据。</li>
     * </ul>
     *
     * <p>新方案采用 REQUIRED + 每步 try/catch 的组合：
     * <ul>
     *   <li>所有 SQL 都跟随主事务，主事务 commit 失败 → 全部回滚，数据强一致；</li>
     *   <li>单步异常被局部 try/catch 兜住，避免污染整个事务的 rollback-only；</li>
     *   <li>关键步骤失败会让本方法返回 {@link StartStepResult#isWritten()} = false，
     *       调用方根据业务决定是否容忍（手动发起场景允许步骤初始化失败但流程已启动）。
     *   </li>
     * </ul>
     *
     * <p>20260724-补充：返回值从 {@code boolean} 改为 {@link StartStepResult}，
     * 多带一个 {@code assigneeUsers} 集合。
     * 原因是 L3 副作用（通知 / 抄送 / WebSocket 推送）已改为发布事件，
     * 监听器需要知道"本次启动产生了哪些待办人"。
     * 外部发起场景（如定时任务 / 集成接口）会有多个待办人，只放 starterId 会漏发通知。</p>
     *
     * @param ctx 上下文（包含 instId / procId / procKey / starter / 触发场景 / 流程变量）
     * @return {@link StartStepResult}，含成功标志 + 待办人集合
     */
    public StartStepResult initStartStep(StartStepInitContext ctx) {
        try {
            return doInitStartStep(ctx);
        } catch (Exception e) {
            // 20260724-修复：方法级兜底。任何异常都不能冒到调用方（会污染外层事务）。
            // 注意：因为 doInitStartStep 已用 REQUIRED 跟随外层事务，本 catch 不会让 SQL 自动回滚——
            // 异常发生在 Spring 拦截器 catch 之前时可能已污染事务状态。
            // 20261015-chenweihua（P1-09）：改为返回"失败"语义而不是普通 notWritten()。
            // 为什么不直接抛出：抛出会把外层 start 事务标记 rollback-only，而本方法正是靠
            // "不抛"来保持事务可提交，交给调用方按业务场景决定回滚还是容忍。
            log.error("[启动步骤初始化] 失败: instId={}, err={}",
                    ctx == null ? null : ctx.getInstId(), e.getMessage(), e);
            return StartStepResult.failed("初始化首个步骤失败: " + e.getMessage());
        }
    }

    /**
     * {@link #initStartStep(StartStepInitContext)} 的真实实现。
     * 用 {@link Propagation#REQUIRED} 跟随外层事务，保证所有写入与
     * {@code ProcessInstanceApplicationService.start} 内的 inst_info 写入原子提交。
     *
     * <p>20260724-修复：原 REQUIRES_NEW 方案会导致 step_sign_user 子事务先 commit，
     * 当外层主事务 commit 失败时 step_sign_user 留下而 inst_info 被回滚，造成脏数据。
     * 现改为 REQUIRED，并配合方法内每步的 try/catch，保证数据一致性。</p>
     *
     * <p>20260724-补充：返回值类型改为 {@link StartStepResult}，承载成功标志 + 待办人集合。</p>
     */
    @Transactional(propagation = Propagation.REQUIRED, rollbackFor = Exception.class)
    public StartStepResult doInitStartStep(StartStepInitContext ctx) {
        if (ctx == null || ctx.getInstId() == null || ctx.getInstId().isBlank()) {
            log.warn("[启动步骤初始化] 跳过：上下文或 instId 为空");
            return StartStepResult.notWritten();
        }

        String instId = ctx.getInstId();
        String procId = ctx.getProcId();
        String procKey = ctx.getProcKey();
        String starterId = (ctx.getStarterId() != null && !ctx.getStarterId().isBlank())
                ? ctx.getStarterId() : SAFE_DEFAULT_STARTER;
        StartMode startMode = ctx.getStartMode() == null ? StartMode.MANUAL_START : ctx.getStartMode();

        log.info("[启动步骤初始化] 开始: instId={}, procId={}, procKey={}, starter={}, mode={}, scene={}",
                instId, procId, procKey, starterId, startMode, ctx.getTriggerScene());

        // ============ 1. 幂等保护：已有 step_sign_user → 直接返回 ============
        List<StepSignUserPO> existing = stepSignUserMapper.selectByInstId(instId);
        if (existing != null && !existing.isEmpty()) {
            log.info("[启动步骤初始化] 幂等跳过：instId={} 已存在 {} 条待办记录", instId, existing.size());
            // 20260724-保留：幂等命中时也回传已有待办人集合，让通知能正常发出
            Set<String> existingUsers = existing.stream()
                    .map(StepSignUserPO::getUserId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
            return StartStepResult.notWritten().withAssignees(existingUsers);
        }

        // ============ 2. 获取第一个任务节点 ============
        // 优先从 Flowable 运行时表获取 active UserTask
        // 20260731-修复：fe_wf_inst_info.inst_id 在历史实现中是作为 businessKey 传给 Flowable 的，
        //                所以 ACT_RU_TASK.PROC_INST_ID_ != fe_wf_inst_info.inst_id（Flowable 会自己分配 procInstId）。
        //                必须先用 findProcInstIdByBusinessKey 反查真正的 procInstId，否则 listActiveTasksByInstanceId 会返回空，
        //                进而误触发下面"无运行时 UserTask"分支，生成 fake taskId（stepId_UUID 后缀），
        //                这个 fake taskId 之后在 getProfileDetail 中被原样返回给前端，
        //                前端拿去调 /workflow/task/{fakeTaskId}/next-steps 就抛"任务不存在"。
        String realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
        if (realProcInstId == null || realProcInstId.isBlank()) {
            // 兜底：兼容"inst_id == procInstId"的设计（即未走历史实现的实例）。
            realProcInstId = instId;
        }
        List<Task> activeTasks = flowableEngineService.listActiveTasksByInstanceId(realProcInstId);
        
        String firstStepId;
        String firstTaskId;
        String firstStepName;
        
        if (!activeTasks.isEmpty()) {
            // 有运行时 UserTask → 使用第一个
            Task firstTask = activeTasks.get(0);
            firstStepId = firstTask.getTaskDefinitionKey();
            firstTaskId = firstTask.getId();
            firstStepName = firstTask.getName();
            log.info("[启动步骤初始化] 使用运行时 UserTask: stepId={}, taskId={}", firstStepId, firstTaskId);
        } else {
            // 无运行时 UserTask（如普通 task / serviceTask 自动执行）→ 从 BPMN 模型解析第一个任务节点
            log.info("[启动步骤初始化] 无运行时 UserTask，尝试从 BPMN 模型解析: instId={}", instId);
            Map<String, String> firstBpmnTask = findFirstTaskFromBpmnModel(procKey);
            if (firstBpmnTask != null) {
                firstStepId = firstBpmnTask.get("id");
                firstStepName = firstBpmnTask.get("name");
                // 普通任务没有运行时 taskId，用 stepId 加上 UUID 后缀作为虚拟 taskId
                firstTaskId = firstStepId + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
                log.info("[启动步骤初始化] 从 BPMN 模型解析到第一个任务: stepId={}, taskId={}, name={}", 
                        firstStepId, firstTaskId, firstStepName);
            } else {
                // 无法从模型解析 → 跳过（可能是纯 Gateway/无任务的流程）
                log.warn("[启动步骤初始化] 跳过：instId={} 既无运行时 UserTask 也无法从 BPMN 模型解析任务节点",
                        instId);
                return StartStepResult.notWritten();
            }
        }
        
        if (firstStepName == null || firstStepName.isBlank()) {
            firstStepName = firstStepId;
        }

        // ============ 3. 写 fe_wf_inst_step（步骤记录） ============
        // 20260724-修复：加 try/catch，单条失败不能让整个事务 rollback-only。
        // 用 REQUIRED 后，insert 抛异常会污染外层事务（start 方法里 inst_info 写入同一个事务），
        // 所以必须在局部 catch 住，让后续 step_sign_user 等步骤仍能继续。
        InstStepPO instStep = new InstStepPO();
        instStep.setStepInstanceId(UUID.randomUUID().toString().replace("-", ""));
        instStep.setInstId(instId);
        instStep.setProcId(procId);
        instStep.setStepId(firstStepId);
        instStep.setStepName(firstStepName);
        instStep.setSortNo(1);
        instStep.setReceiveTime(LocalDateTime.now());
        instStep.setDealUser(starterId);
        instStep.setDelFlag(0);
        try {
            instStepMapper.insert(instStep);
        } catch (Exception ex) {
            log.error("[启动步骤初始化] 写 fe_wf_inst_step 失败: instId={}, stepId={}, err={}",
                    instId, firstStepId, ex.getMessage(), ex);
            // inst_step 写入失败不再继续 step_sign_user（没 step 主表，待办孤悬）
            // 20261015-chenweihua（P1-09）：走"失败"语义，让调用方回滚启动，而不是留一个无待办的空实例。
            return StartStepResult.failed("写入流程步骤记录失败: " + ex.getMessage());
        }

        // ============ 4. 解析第一个步骤的待办人 ============
        List<String> sponsorUsers = new ArrayList<>();
        List<String> participantUsers = new ArrayList<>();

        if (startMode == StartMode.MANUAL_START) {
            // 手动发起 → 待办人 = 发起人（功能说明 11 行）
            sponsorUsers.add(starterId);
            participantUsers.add(starterId);
        } else {
            // 外部发起 → 待办人按 step_setting 配置解析（功能说明 13 行）
            // 20260729-版本化部署：ctx 已经携带启动时的 procVersion 和 modelId，传入 selectStepSetting
            //                  用于按版本精确查 step_setting，避免跨版本读错。
            resolveStepUsersFromSetting(procId, procKey, firstStepId, starterId, ctx, sponsorUsers, participantUsers);
        }

        // 去重（保留顺序）：主办人优先
        Set<String> dedupSponsor = new LinkedHashSet<>(sponsorUsers);
        Set<String> dedupParticipant = new LinkedHashSet<>(participantUsers);

        // 主办人为空时降级：使用经办人覆盖（保留"至少有 1 个待办"的业务底线）
        if (dedupSponsor.isEmpty()) {
            dedupSponsor.addAll(dedupParticipant);
        }
        // 经办人为空时降级：使用主办人
        if (dedupParticipant.isEmpty()) {
            dedupParticipant.addAll(dedupSponsor);
        }
        // 极端兜底：主办人和经办人都为空 → 用发起人
        if (dedupSponsor.isEmpty() && dedupParticipant.isEmpty()) {
            dedupSponsor.add(starterId);
            dedupParticipant.add(starterId);
        }

        // ============ 5. 写 fe_wf_step_sign_user ============
        // 20260723-业务规则修正：同人写 2 条记录（主办人 + 经办人）。
        //
        // 业务规则（用户 8:46 明确指出）：
        //   ① 主办人 = 流程发起人（user_type=1），1 个流程固定 1 个主办人；
        //   ② 经办人 = 当前节点的处理人（user_type=2），可以 1..N 个；
        //   ③ 主办人 ⊆ 经办人 —— 也就是说，主办人永远是经办人之一。
        //
        // 20260723-修复：同人双写独立 try/catch 分开写主办人和经办人，保证两者都尝试入库，
        // 即使一边异常另一边也能成功。当前实测发现只有 user_type=1 写入，没 user_type=2，
        // 是因为同人双写循环在 REQUIRES_NEW 内共用一个事务，
        // MP insert 实际是 autocommit，但中间的 updateInstInfoCurrentStep/bpmn_xml_snapshot
        // 抛异常时子事务被标记 rollback-only，后续循环里 insert 即便 autocommit 也可能受
        // 事务状态影响（具体取决于 MP 行为）。这里把同人双写拆开两次独立的 REQUIRES_NEW 调用，
        // 保证 user_type=2 一定能写入。
        // 每个 insert 单独 try/catch 兜底，单条失败不影响后续。
        int sortNo = 1;
        // 先写主办人：同一个人保留 1 条
        // 20260724-修复：writtenSponsors 只记录"实际 insert 成功"的人，避免经办人写失败时
        // writtenUsers 包含没落库的人 → 给"不存在的人"发通知。
        Set<String> writtenSponsors = new LinkedHashSet<>();
        for (String userId : dedupSponsor) {
            if (userId == null || userId.isBlank() || writtenSponsors.contains(userId)) {
                continue;
            }
            try {
                insertSignUser(instId, firstStepId, firstTaskId, userId, SIGN_USER_TYPE_SPONSOR, sortNo++,
                        ctx.getProcVersion(), ctx.getModelId());
                writtenSponsors.add(userId);
            } catch (Exception ex) {
                log.error("[启动步骤初始化] 写入主办人失败: instId={}, userId={}, err={}",
                        instId, userId, ex.getMessage(), ex);
            }
        }
        // 再写经办人：同人写 2 条（同人在 db 里同时有 user_type=1 和 user_type=2 两行）
        // 20260724-修复：writtenParticipants 也只记录实际 insert 成功的人。
        // 之前的代码会把整个 dedupParticipant 都当成"已写入"，如果某个 insert 失败（unique
        // 索引冲突 / 数据库抖动），通知会发给一个 step_sign_user 里没有的人。
        Set<String> writtenParticipants = new LinkedHashSet<>();
        for (String userId : dedupParticipant) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            try {
                insertSignUser(instId, firstStepId, firstTaskId, userId, SIGN_USER_TYPE_PARTICIPANT, sortNo++,
                        ctx.getProcVersion(), ctx.getModelId());
                writtenParticipants.add(userId);
            } catch (Exception ex) {
                log.error("[启动步骤初始化] 写入经办人失败: instId={}, userId={}, err={}",
                        instId, userId, ex.getMessage(), ex);
            }
        }
        // 总写入 = 实际写入的主办人 ∪ 实际写入的经办人（同人重复只算一次）
        Set<String> writtenUsers = new LinkedHashSet<>();
        writtenUsers.addAll(writtenSponsors);
        writtenUsers.addAll(writtenParticipants);
        log.info("[启动步骤初始化] 同人双写汇总: instId={}, sponsorSet={}, participantSet={}, 总待办={}人",
                instId, dedupSponsor, dedupParticipant, writtenUsers.size());

        // 20261015-chenweihua（P1-09）：已经解析出首个任务节点，却一个待办人都没写进去，
        // 等于流程实例跑起来了但没人能办。必须在回填当前步骤之前中止，让调用方回滚启动。
        if (writtenUsers.isEmpty()) {
            log.error("[启动步骤初始化] 待办写入全部失败: instId={}, stepId={}, taskId={}, sponsorSet={}, participantSet={}",
                    instId, firstStepId, firstTaskId, dedupSponsor, dedupParticipant);
            return StartStepResult.failed("首个步骤待办全部写入失败");
        }

        // ============ 6. 回填 fe_wf_inst_info 的当前步骤字段 ============
        updateInstInfoCurrentStep(instId, firstStepId, firstStepName, firstTaskId, writtenUsers,
                ctx.getModelId(), ctx.getProcVersion());

        log.info("[启动步骤初始化] 完成: instId={}, stepId={}, taskId={}, 写入待办 {} 人",
                instId, firstStepId, firstTaskId, writtenUsers.size());

        // 20260723-新增：保存 BPMN XML 快照 - 防止已启动实例被后续改图影响。
        // 20260724-扩展（ADR-0010）：不仅快照 BPMN XML，还要把 version 表的全部 snapshot JSON
        // 复制到 inst_info（双保险），让实例配置、按钮、表单、人员规则全都被冻结。
        // 20260724-说明：快照保存保留在主事务里，因为是 inst_info 字段更新，必须与 inst_info 原子。
        persistStartSnapshot(instId, procKey, ctx.getProcId());

        // 20261016-chenweihua：在启动这一步就生成运行时快照。
        // 放在 updateInstInfoCurrentStep 之后——那一步才刚把 modelid 与 proc_version 回填进
        // fe_wf_inst_info，快照需要这两个值才能定位到「该实例版本」的步骤配置。
        // 之前只在流程结束时写，导致：① 在途时改配置会把溯源起点改掉；
        // ② 以管理员终止/取消等非正常路径收尾的实例根本没有快照。
        // 依赖字段就绪才写，因此瞬时失败可接受：由结束快照兜底。
        processInstanceSnapshotService.persistStartSnapshot(instId);

        // 20260724-重构：L3 副作用（待办通知 / 开始事件抄送 / WebSocket 推送）已从本方法移除，
        // 改为由 ProcessInstanceApplicationService.start 在主事务 commit 之后发布
        // InstanceStartedEvent 事件，由 InstanceStartedEventListener 在 @TransactionalEventListener
        // (AFTER_COMMIT) 阶段异步消费。这样即使通知 / 抄送 / WebSocket 全部挂掉，
        // 也不会影响流程已启动的事实（业务主表已 commit），且不会让主事务 rollback-only。
        // 旧实现的副作用调用 sendTodoNotificationsForNewInst / triggerStartEventCc 已删除。
        //
        // 20260724-补充：返回 StartStepResult 把 writtenUsers 透传给调用方，
        // 让 L3 事件能拿到正确的"本次启动产生的待办人"（不只是发起人）。
        return StartStepResult.written(writtenUsers);
    }

    /**
     * 给新启动流程的所有待办人发送"待办通知"。
     *
     * <p><b>20260724-废弃</b>：本方法已不再被任何地方调用。L3 副作用走
     * {@link org.flowengine.workflow.application.workflow.event.InstanceStartedEventListener}
     * 异步消费。保留本方法仅为编译兼容（删除前请确认无其它调用），可以安全删除。
     */
    @Deprecated
    private void sendTodoNotificationsForNewInst(String instId, String firstStepName, Set<String> writtenUsers) {
        if (writtenUsers == null || writtenUsers.isEmpty()) {
            return;
        }
        // 查询实例拿到 process_name / name 作为通知标题
        InstInfoPO instPo = instInfoMapper.selectByInstId(instId);
        String processName = (instPo != null && instPo.getProcessName() != null && !instPo.getProcessName().isBlank())
                ? instPo.getProcessName()
                : (instPo != null && instPo.getName() != null ? instPo.getName() : firstStepName);

        String title = "您有一条【" + processName + "】业务需要办理";
        String content = "当前节点:" + firstStepName + ",请尽快处理";

        for (String userId : writtenUsers) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            try {
                notificationApplicationService.sendTodoNotification(
                        userId, instId, processName, firstStepName, title, content);
            } catch (Exception ex) {
                log.error("[启动步骤初始化] 发待办通知失败: instId={}, userId={}, err={}",
                        instId, userId, ex.getMessage(), ex);
            }
        }
    }

    /**
     * 写一条 step_sign_user。
     * <p>20260729-版本化部署：必须把 proc_version 和 model_id 一起写入，
     * 否则后续按版本隔离的查询（包括 fe_wf_step_sign_user.user_config 关联 step_setting）
     * 会跨版本污染。
     */
    private void insertSignUser(String instId, String stepId, String taskId, String userId, int userType, int sortNo,
                                Integer procVersion, String modelId) {
        StepSignUserPO signUser = new StepSignUserPO();
        signUser.setStepSignUserId(UUID.randomUUID().toString().replace("-", ""));
        signUser.setInstid(instId);
        signUser.setStepid(stepId);
        signUser.setTaskId(taskId);
        signUser.setUserId(userId);
        signUser.setUserType(userType);
        signUser.setSortNo(sortNo);
        signUser.setDealStatus(DEAL_STATUS_PENDING);
        signUser.setShowStatus(SHOW_STATUS_VISIBLE);
        signUser.setJumpStatus(0);
        signUser.setTempStatus(0);
        signUser.setTransferStatus(0);
        signUser.setProcVersion(procVersion != null ? procVersion : 1);
        signUser.setModelId(modelId);
        signUser.setCreateTime(LocalDateTime.now());
        signUser.setDelFlag(0);
        stepSignUserMapper.insert(signUser);
    }

    /**
     * 根据 fe_wf_step_setting.user_config 解析主办人和经办人。
     * <p>user_config 是 JSON，结构示例：
     * <pre>
     * {
     *   "sponsorList":    [{"sponsorUserGroup":"user","sponsor":[{"userId":"1",...}]}],
     *   "participantList":[{"participantUserGroup":"user","participants":[{"userId":"2",...}]}]
     * }
     * </pre>
     */
    private void resolveStepUsersFromSetting(String procId, String procKey, String stepId,
                                             String starterId, StartStepInitContext ctx,
                                             List<String> sponsorUsers, List<String> participantUsers) {
        // 20260805-P0-fix (V3)：按 (modelId = procId, procVersion, stepId) 三元组精确读取 step 配置，
        // 避免跨版本（已发布版本 vs 草稿版本）读到错误配置。
        // 兜底：ctx 内 procVersion/modelId 任一为空 → 尝试解析 procId（key:version:deploymentId），
        //       仍失败 → 抛 STEP_HAS_NO_APPROVER 强制上游补齐。
        Integer procVersion = ctx.getProcVersion();
        String modelId = ctx.getModelId();
        if (procVersion == null || procVersion < 1) {
            ParsedProcRef ref = parseProcRef(procId);
            if (ref != null) {
                procVersion = ref.version;
                if (modelId == null || modelId.isBlank()) {
                    modelId = ref.modelKey;
                }
            }
        }
        if (modelId == null || modelId.isBlank()) {
            modelId = procId;
        }
        if (procVersion == null || procVersion < 1) {
            log.warn("[启动步骤初始化] procVersion 解析失败, 视为无审批人: modelId={}, stepId={}", modelId, stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
        // StepApproverResolver 在 step 无配置或 userConfig 为空时直接抛 STEP_HAS_NO_APPROVER
        String userConfigJson = stepApproverResolver.loadUserConfigJson(modelId, procVersion, stepId);

        Map<String, Object> userConfigMap;
        try {
            userConfigMap = OBJECT_MAPPER.readValue(userConfigJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("[启动步骤初始化] userConfig 解析失败, 视为无审批人: stepId={}, err={}", stepId, e.getMessage());
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }

        // 主办人
        // 20260805-P0-fix (#18)：兼容新旧两种字段名
        //   新：sponsorUserGroup + sponsor   （前端当前保存格式）
        //   旧：sponsorUserGroup + sponsor   （历史实现）
        //   更旧：userGroup + userList       （前端 UserConfigPanel.vue 输出）
        Object sponsorListObj = userConfigMap.get("sponsorList");
        if (sponsorListObj instanceof List<?> sponsorList) {
            for (Object item : sponsorList) {
                if (item instanceof Map<?, ?> map) {
                    // 优先级：sponsorUserGroup > userGroup（兼容）
                    String userGroup = strVal(map.get("sponsorUserGroup"));
                    if (userGroup == null || userGroup.isBlank()) {
                        userGroup = strVal(map.get("userGroup"));
                    }
                    // 优先级：sponsor > userList（兼容）
                    Object userArr = map.get("sponsor");
                    if (userArr == null) {
                        userArr = map.get("userList");
                    }

                    // 20260807-fix (#2)：conditionUser 类型需要把 condition 配置注入 ctx.variables
                    // 供下游 ConditionUserAppService 解析
                    injectConditionJsonForConditionUser(userGroup, userArr, ctx);

                    resolveUserGroup(userGroup, userArr, stepId, starterId, ctx, sponsorUsers);
                }
            }
        }

        // 经办人
        Object participantListObj = userConfigMap.get("participantList");
        if (participantListObj instanceof List<?> participantList) {
            for (Object item : participantList) {
                if (item instanceof Map<?, ?> map) {
                    String userGroup = strVal(map.get("participantUserGroup"));
                    if (userGroup == null || userGroup.isBlank()) {
                        // 20261111-chenweihua：存量配置用的是 partnerUserGroup（partner 而非 participant），
                        // 只认 participantUserGroup 会解析不出经办人，导致外部发起时经办人被兜底成主办人。
                        userGroup = strVal(map.get("partnerUserGroup"));
                    }
                    if (userGroup == null || userGroup.isBlank()) {
                        userGroup = strVal(map.get("userGroup"));
                    }
                    Object participantArr = map.get("participant");
                    if (participantArr == null) {
                        participantArr = map.get("participants");
                    }
                    if (participantArr == null) {
                        participantArr = map.get("partner");
                    }
                    if (participantArr == null) {
                        participantArr = map.get("userList");
                    }

                    // 20260807-fix (#2)：conditionUser 类型需要把 condition 配置注入 ctx.variables
                    injectConditionJsonForConditionUser(userGroup, participantArr, ctx);

                    resolveUserGroup(userGroup, participantArr, stepId, starterId, ctx, participantUsers);
                }
            }
        }

        // 如果解析结果全为空，降级为发起人
        if (sponsorUsers.isEmpty() && participantUsers.isEmpty()) {
            // PR #3 硬阻塞：解析完所有 userGroup 仍无任何用户 → 视为"未配置有效审批人"
            log.warn("[启动步骤初始化] userConfig 解析完但无任何有效审批人: stepId={}", stepId);
            throw WorkflowBusinessException.stepHasNoApprover(stepId);
        }
    }

    /**
     * 如果是 conditionUser 类型，则把 condition 配置序列化后注入到 ctx.variables。
     *
     * <p>20260807-fix (#2)：修复 conditionUser 流程启动时永远拿不到用户的问题。
     * <p>根因：前端 toBackendUserItem 把 condition 配置序列化到 userList 项中，
     * 但后端从未从 userArr 中提取出来，导致 ConditionUserAppService 解析时拿到的 conditionJson 为空。
     *
     * @param userGroup 用户组类型
     * @param userArr   用户数组
     * @param ctx       启动步骤上下文
     */
    private void injectConditionJsonForConditionUser(String userGroup, Object userArr, StartStepInitContext ctx) {
        // 仅处理 conditionUser 类型
        if (!"conditionUser".equalsIgnoreCase(userGroup)) {
            return;
        }
        // userArr 必须是 List 且非空
        if (!(userArr instanceof List<?> arr) || arr.isEmpty()) {
            log.debug("[conditionUser] userArr 为空，跳过注入: userGroup={}", userGroup);
            return;
        }
        // 取第一个元素尝试获取 condition 配置
        Object firstItem = arr.get(0);
        if (!(firstItem instanceof Map<?, ?> conditionMap)) {
            log.debug("[conditionUser] 第一个元素不是 Map，跳过注入: userGroup={}", userGroup);
            return;
        }
        Object conditionConfig = conditionMap.get("condition");
        if (conditionConfig == null) {
            log.debug("[conditionUser] 未找到 condition 配置，跳过注入: userGroup={}", userGroup);
            return;
        }
        // 序列化 condition 配置并注入到 ctx.variables
        String conditionJson = toJsonString(conditionConfig);
        if (conditionJson == null || conditionJson.isBlank()) {
            log.warn("[conditionUser] condition 配置序列化失败，跳过注入: userGroup={}", userGroup);
            return;
        }
        // 确保 ctx.variables 非空
        if (ctx.getVariables() == null) {
            ctx.setVariables(new java.util.HashMap<>());
        }
        // 注入 conditionJson（覆盖已有值，因为可能有多个 conditionUser 配置）
        ctx.getVariables().put("conditionJson", conditionJson);
        log.debug("[conditionUser] 已注入 conditionJson: userGroup={}, jsonLen={}", userGroup, conditionJson.length());
    }

    /**
     * 解析一个用户组配置，按 group 决定直接拿 userId 还是走 UserResolveAppService。
     */
    @SuppressWarnings("unchecked")
    private void resolveUserGroup(String userGroup, Object userArr, String stepId, String starterId,
                                  StartStepInitContext ctx, List<String> outList) {
        if (userGroup == null || userGroup.isBlank()) {
            return;
        }

        // 1) "user" 类型：直接从 userId 列表取值
        if ("user".equalsIgnoreCase(userGroup) && userArr instanceof List<?> arr) {
            for (Object o : arr) {
                if (o instanceof Map<?, ?> m) {
                    // 20260807-fix (#4 #5)：优先读 userId，兜底读 id，兼容历史数据
                    Object uid = m.get("userId");
                    if (uid == null) {
                        uid = m.get("id");
                    }
                    if (uid != null) {
                        String s = String.valueOf(uid);
                        if (!s.isBlank()) {
                            outList.add(s);
                        }
                    }
                }
            }
            return;
        }

        // 2) "flowStarter" 类型：直接用发起人
        if ("flowStarter".equalsIgnoreCase(userGroup)) {
            outList.add(starterId);
            return;
        }

        // 3) 其它类型（部门/角色/职位/上级/表单字段等）走 UserResolveAppService
        try {
            UserResolveContext resolveCtx = UserResolveContext.builder()
                    .instId(ctx.getInstId())
                    .procId(ctx.getProcId())
                    .stepId(stepId)
                    .currentUserId(starterId)
                    .starterId(starterId)
                    .userIds(extractUserIds(userArr))
                    .deptIds(extractUserIds(userArr))
                    .variables(ctx.getVariables())
                    .build();
            List<String> resolved = userResolveAppService.resolve(userGroup, resolveCtx);
            if (resolved != null) {
                outList.addAll(resolved);
            }
        } catch (Exception e) {
            log.warn("[启动步骤初始化] UserResolveAppService 解析失败: group={}, err={}", userGroup, e.getMessage());
        }
    }

    /**
     * 从 [{userId:"1"},...] 这样的列表里抽取 userId 字段。
     *
     * <p>20260807-fix (#4 #5)：兜底读取 id 字段，兼容历史数据只有 id 而无 userId 的情况。
     *
     * @param userArr 用户数组
     * @return userId 列表
     */
    private List<String> extractUserIds(Object userArr) {
        if (!(userArr instanceof List<?> arr)) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Object o : arr) {
            if (o instanceof Map<?, ?> m) {
                // 20260807-fix (#4 #5)：优先读 userId，兜底读 id，兼容历史数据
                Object uid = m.get("userId");
                if (uid == null) {
                    uid = m.get("id");
                }
                if (uid != null) {
                    String s = String.valueOf(uid);
                    if (!s.isBlank()) {
                        ids.add(s);
                    }
                }
            }
        }
        return ids;
    }

    /**
     * 将对象序列化为 JSON 字符串。
     *
     * <p>20260807-fix (#2)：用于将 conditionUser 的 condition 配置序列化后存入 ctx.variables，
     * 供下游 ConditionUserAppService 解析。
     *
     * @param obj 待序列化对象
     * @return JSON 字符串，失败返回 null
     */
    private String toJsonString(Object obj) {
        if (obj == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("[toJsonString] 对象序列化失败: {}", e.getMessage());
            return null;
        }
    }


    /**
     * 回填 fe_wf_inst_info 的 current_step_id / current_step_name / taskid 等字段，
     * 方便"我的申请 / 流程详情"接口直接展示。
     *
     * <p>注意：InstInfoPO 不带 currentHandler / currentHandlerName 字段（当前办理人是从
     * fe_wf_step_sign_user 联表查的），所以本方法不写这两个字段，避免编译失败。
     */
    private void updateInstInfoCurrentStep(String instId, String stepId, String stepName,
                                           String taskId, Set<String> todoUserIds,
                                           String modelId, Integer procVersion) {
        try {
            InstInfoPO po = instInfoMapper.selectByInstId(instId);
            if (po == null) {
                log.warn("[启动步骤初始化] inst_info 不存在，跳过回填: instId={}", instId);
                return;
            }
            po.setStepid(stepId);
            po.setCurrentStepId(stepId);
            po.setCurrentStepName(stepName);
            po.setTaskid(taskId);
            // 20260802-修复：同步回填 modelid + procVersion，
            //   否则后续按 (model_id, proc_version) 查 fe_wf_step_setting / fe_wf_step_sign_user
            //   都要再额外加 fallback，影响性能且容易漏。
            if (modelId != null && !modelId.isBlank()) {
                po.setModelid(modelId);
            }
            // 20261016-chenweihua：入参 procVersion 为 null 时就地解析 proc_id 兜底。
            //   起因：两个生产调用方（ProcessInstanceLifecycleService / ExternalUseService）
            //   都没给 builder 传 procVersion，`if (procVersion != null)` 守卫直接把写入跳过了，
            //   结果 fe_wf_inst_info.proc_version 全表为 NULL —— 领域层拿不到版本号，
            //   详情页只能靠 proc_id 单来源推导，失去了交叉校验能力。
            //   po 是刚从库里 select 出来的完整行，proc_id 一定拿得到，
            //   在写库现场解析最稳：不依赖任何调用方是否记得传参。
            Integer versionToWrite = procVersion != null ? procVersion : parseProcVersion(po.getProcId());
            if (versionToWrite != null) {
                po.setProcVersion(versionToWrite);
            }
            po.setUpdateTime(LocalDateTime.now());
            instInfoMapper.updateById(po);
            // 当前办理人由前端/接口侧联表 fe_wf_step_sign_user 实时取，此处不写库
            log.debug("[启动步骤初始化] 回填 inst_info 完成: instId={}, stepId={}, taskId={}, 待办人数={}",
                    instId, stepId, taskId, todoUserIds == null ? 0 : todoUserIds.size());
        } catch (Exception e) {
            // 回填失败不影响主流程
            log.warn("[启动步骤初始化] 回填 inst_info 失败: instId={}, err={}", instId, e.getMessage());
        }
    }

    private static String strVal(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    /**
     * 从 Flowable 流程定义 ID 解析业务版本号。
     *
     * <p>20261016-chenweihua：抽出到 {@link ProcIdVersionResolver} 统一口径。
     * 本类原先有一份私有实现，项目里另有几份拷贝且各自出错（详见工具类注释）。</p>
     */
    private static Integer parseProcVersion(String procId) {
        return ProcIdVersionResolver.parseFromProcId(procId);
    }

    /**
     * 从 BPMN 模型 XML 解析第一个任务节点（userTask / task / serviceTask）。
     * <p>
     * 当流程不含 userTask（如全是 task / serviceTask 自动执行）时，
     * Flowable 不会创建 act_ru_task，导致 initStartStep 无法拿到运行时任务。
     * 此时改用 BPMN XML 静态解析，找到 StartEvent 之后的第一个任务节点。
     *
     * <p>支持的节点类型：
     * <ul>
     *   <li>bpmn:userTask - 用户任务（需要人工审批）</li>
     *   <li>bpmn:task - 普通任务（Flowable 自动执行，但业务上视为"待办"）</li>
     *   <li>bpmn:serviceTask - 服务任务（Flowable 自动执行，但业务上视为"待办"）</li>
     * </ul>
     *
     * @param procKey 流程定义 key
     * @return 第一个任务的 { id, name }，无任务返回 null
     */
    private Map<String, String> findFirstTaskFromBpmnModel(String procKey) {
        if (procKey == null || procKey.isBlank()) {
            return null;
        }
        try {
            // 1. 查 fe_wf_model 表获取 BPMN XML
            var model = workflowModelMapper.selectByModelKey(procKey);
            if (model == null) {
                log.warn("[findFirstTaskFromBpmn] 未找到模型: procKey={}", procKey);
                return null;
            }

            String bpmnXml = extractBpmnXml(model);
            if (bpmnXml == null || bpmnXml.isBlank()) {
                log.warn("[findFirstTaskFromBpmn] BPMN XML 为空: procKey={}", procKey);
                return null;
            }

            // 2. 找 StartEvent 之后的第一个任务节点
            // 思路：找到 startEvent 的 outgoing flow 指向的节点，再找该节点的 incoming flow
            // 更简单的方法：按文档顺序找到 startEvent，然后向后找第一个 task/userTask/serviceTask
            String firstTaskId = null;
            String firstTaskName = null;

            // 用正则匹配所有任务节点，保留文档顺序
            java.util.regex.Pattern taskPattern = java.util.regex.Pattern.compile(
                    "<(bpmn:userTask|bpmn:task|bpmn:serviceTask)([^>]*)>",
                    java.util.regex.Pattern.CASE_INSENSITIVE);
            java.util.regex.Matcher taskMatcher = taskPattern.matcher(bpmnXml);

            // 找第一个有 id 的任务节点
            while (taskMatcher.find()) {
                String attrs = taskMatcher.group(2);
                String id = extractAttr(attrs, "id");
                if (id != null && !id.isBlank()) {
                    firstTaskId = id;
                    firstTaskName = extractAttr(attrs, "name");
                    if (firstTaskName == null || firstTaskName.isBlank()) {
                        firstTaskName = id;
                    }
                    log.info("[findFirstTaskFromBpmn] 解析到第一个任务: id={}, name={}", firstTaskId, firstTaskName);
                    break;
                }
            }

            if (firstTaskId == null) {
                log.warn("[findFirstTaskFromBpmn] BPMN 中未找到任何任务节点: procKey={}", procKey);
                return null;
            }

            Map<String, String> result = new java.util.LinkedHashMap<>();
            result.put("id", firstTaskId);
            result.put("name", firstTaskName);
            return result;

        } catch (Exception e) {
            log.warn("[findFirstTaskFromBpmn] 解析 BPMN 模型失败: procKey={}, err={}", procKey, e.getMessage());
            return null;
        }
    }

    /**
     * 从 WorkflowModelPO 中提取 BPMN XML（优先 bpmn_xml，否则从 model_editor_json 解 JSON 拿 bpmnXml）。
     */
    private String extractBpmnXml(org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO model) {
        if (model == null) return null;
        String bpmnXml = model.getBpmnXml();
        if (bpmnXml != null && !bpmnXml.isBlank()) return bpmnXml;
        String editorJson = model.getModelEditorJson();
        if (editorJson == null || editorJson.isBlank()) return null;
        String trimmed = editorJson.trim();
        if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions")
                || trimmed.startsWith("<bpmn:definitions")) {
            return trimmed;
        }
        if (trimmed.startsWith("{")) {
            try {
                Map<String, Object> json = OBJECT_MAPPER.readValue(editorJson, Map.class);
                Object xml = json.get("bpmnXml");
                if (xml != null && xml.toString().startsWith("<")) {
                    return xml.toString();
                }
            } catch (Exception e) {
                log.warn("[extractBpmnXml] 解析 model_editor_json 失败: {}", e.getMessage());
            }
        }
        return null;
    }

    /**
     * 从属性字符串中提取指定属性值。
     */
    private String extractAttr(String attrs, String attrName) {
        java.util.regex.Pattern p = java.util.regex.Pattern.compile(
                "\\b" + attrName + "=\"([^\"]+)\"", java.util.regex.Pattern.CASE_INSENSITIVE);
        java.util.regex.Matcher m = p.matcher(attrs);
        return m.find() ? m.group(1) : null;
    }

    /**
     * 启动步骤初始化结果。
     *
     * <p>20260724-新增：因为 L3 副作用（通知 / 抄送 / WebSocket 推送）改成事件异步处理，
     * 调用方需要知道"本次启动产生了哪些待办人"。
     * 简单地用 {@code boolean} 表达不了"幂等命中时已有待办人"和"新写入时的待办人"
     * 两种场景，所以用 {@link StartStepResult} 显式承载。</p>
     *
     * <p>典型用法：</p>
     * <pre>
     * StartStepResult r = workflowStartStepApplicationService.initStartStep(ctx);
     * if (r.isWritten() || !r.getAssigneeUsers().isEmpty()) {
     *     // 触发通知：发给 r.getAssigneeUsers() 这些人
     * }
     * </pre>
     */
    @lombok.Data
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class StartStepResult {
        /** 本次是否有写入操作（false = 幂等跳过 / 无 UserTask / 异常） */
        private boolean written;
        /** 本次启动关联的待办人集合（写入的新待办人 + 幂等命中时的已有待办人） */
        private Set<String> assigneeUsers;

        /**
         * 20261015-chenweihua（P1-09）：本次"未写入"是流程本身没有任务节点，还是初始化真的失败了。
         * <p>为什么必须区分：原实现两条路径都返回 notWritten()，调用方一律把发起人塞进通知集合后
         * 继续提交。初始化失败时流程实例已落库但 fe_wf_step_sign_user 一条待办都没有，
         * 流程静默卡死、无人可办，且从界面看不出异常。区分之后调用方可以据此回滚启动。
         */
        private boolean failed;
        /** 失败原因，供调用方组装错误信息 */
        private String failureReason;

        /** 无任务节点 / 幂等命中：正常语义，不算失败 */
        public static StartStepResult notWritten() {
            return new StartStepResult(false, new LinkedHashSet<>(), false, null);
        }

        /** 初始化失败：调用方必须回滚启动，不得按"无待办"继续 */
        public static StartStepResult failed(String reason) {
            return new StartStepResult(false, new LinkedHashSet<>(), true, reason);
        }

        public static StartStepResult written(Set<String> assigneeUsers) {
            return new StartStepResult(true,
                    assigneeUsers == null ? new LinkedHashSet<>() : new LinkedHashSet<>(assigneeUsers),
                    false, null);
        }

        /**
         * 重新设置待办人集合（用于幂等命中场景：先创建 notWritten()，
         * 再把已有的待办人挂上去）。
         */
        public StartStepResult withAssignees(Set<String> assigneeUsers) {
            this.assigneeUsers = (assigneeUsers == null) ? new LinkedHashSet<>() : new LinkedHashSet<>(assigneeUsers);
            return this;
        }
    }

    // ==================== 20260724 新增（ADR-0010 流程定义版本化快照）====================

    /**
     * 启动时双快照：把 version 表（fe_wf_process_definition）的全部 snapshot JSON 复制到 inst_info。
     *
     * <p>20260724-新增（ADR-0010 流程定义版本化快照）：
     * <ul>
     *   <li>第 1 优先：按 (procKey, procVersion) 查 version 表，把全部 snapshot 字段复制到 inst_info；</li>
     *   <li>第 2 兜底：version 表无记录时，退化为只快照 BPMN XML（兼容老逻辑）；</li>
     *   <li>幂等：inst_info 已存在 snapshot 时不覆盖（避免覆盖后续手工调整的快照）；</li>
     *   <li>失败隔离：任何异常都被 try/catch 兜住，不影响主流程启动；</li>
     *   <li>在主事务里执行：与 inst_info 写入原子（避免半截快照）。</li>
     * </ul>
     *
     * @param instId  实例 ID
     * @param procKey 流程模型 key（fe_wf_model.model_key）
     * @param procId  Flowable procId（格式 key:version:deploymentId，可空）
     */
    private void persistStartSnapshot(String instId, String procKey, String procId) {
        if (instId == null || procKey == null) {
            log.warn("[启动快照] instId 或 procKey 为空，跳过: instId={}, procKey={}", instId, procKey);
            return;
        }
        try {
            InstInfoPO instPo = instInfoMapper.selectByInstId(instId);
            if (instPo == null) {
                log.warn("[启动快照] inst_info 不存在，跳过: instId={}", instId);
                return;
            }

            // 第 1 优先：按 (procKey, version) 查 version 表
            ParsedProcRef ref = parseProcRef(procId);
            ProcessDefinitionPO versionPo = null;
            if (ref != null) {
                versionPo = processDefinitionMapper.selectByKeyAndVersion(ref.modelKey, ref.version);
            }

            if (versionPo != null) {
                boolean dirty = false;
                if (isBlank(instPo.getSnapshotStepSettings())
                        && isNotBlank(versionPo.getStepSettingsSnapshot())) {
                    instPo.setSnapshotStepSettings(versionPo.getStepSettingsSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotFormConfig())
                        && isNotBlank(versionPo.getFormConfigsSnapshot())) {
                    instPo.setSnapshotFormConfig(versionPo.getFormConfigsSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotButtonConfig())
                        && isNotBlank(versionPo.getButtonConfigsSnapshot())) {
                    instPo.setSnapshotButtonConfig(versionPo.getButtonConfigsSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotParticipantRules())
                        && isNotBlank(versionPo.getParticipantRulesSnapshot())) {
                    instPo.setSnapshotParticipantRules(versionPo.getParticipantRulesSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotTimingRules())
                        && isNotBlank(versionPo.getTimingRulesSnapshot())) {
                    instPo.setSnapshotTimingRules(versionPo.getTimingRulesSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotGuideConfig())
                        && isNotBlank(versionPo.getGuideConfigSnapshot())) {
                    instPo.setSnapshotGuideConfig(versionPo.getGuideConfigSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getBpmnXmlSnapshot())
                        && isNotBlank(versionPo.getBpmnXmlSnapshot())) {
                    instPo.setBpmnXmlSnapshot(versionPo.getBpmnXmlSnapshot());
                    dirty = true;
                }
                if (isBlank(instPo.getSnapshotHash())
                        && isNotBlank(versionPo.getSnapshotHash())) {
                    instPo.setSnapshotHash(versionPo.getSnapshotHash());
                    dirty = true;
                }
                if (instPo.getProcVersion() == null) {
                    instPo.setProcVersion(ref.version);
                    dirty = true;
                }
                if (instPo.getProcDefinitionDbId() == null && versionPo.getId() != null) {
                    instPo.setProcDefinitionDbId(versionPo.getId());
                    dirty = true;
                }
                if (dirty) {
                    instPo.setUpdateTime(LocalDateTime.now());
                    instInfoMapper.updateById(instPo);
                    log.info("[启动快照] 已冻结 version 表快照: instId={}, key={}, version={}, "
                                    + "versionDbId={}, hash={}",
                            instId, ref.modelKey, ref.version, versionPo.getId(),
                            versionPo.getSnapshotHash());
                } else {
                    log.debug("[启动快照] inst_info 快照字段均已存在，跳过写入: instId={}", instId);
                }
            } else {
                // 第 2 兜底：version 表无记录，老逻辑保留（仅快照 BPMN XML）
                if (isBlank(instPo.getBpmnXmlSnapshot())) {
                    org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO
                            modelPo = workflowModelMapper.selectByModelKey(procKey);
                    String bpmnXml = extractBpmnXml(modelPo);
                    if (isNotBlank(bpmnXml)) {
                        instPo.setBpmnXmlSnapshot(bpmnXml);
                        instPo.setUpdateTime(LocalDateTime.now());
                        instInfoMapper.updateById(instPo);
                        log.info("[启动快照] version 表无记录，回退到 BPMN XML 兜底: instId={}, procKey={}, "
                                + "xmlLen={}", instId, procKey, bpmnXml.length());
                    }
                }
            }
        } catch (Exception e) {
            // 快照保存失败不影响主流程
            log.warn("[启动快照] 失败但不影响主流程: instId={}, procKey={}, err={}",
                    instId, procKey, e.getMessage(), e);
        }
    }

    /**
     * 解析 Flowable procId（格式 key:version:deploymentId），返回 ParsedProcRef。
     *
     * @param procId procId（如 "model_xxx:3:55004"）
     * @return 解析失败返回 null
     */
    private static ParsedProcRef parseProcRef(String procId) {
        if (procId == null || procId.isBlank()) {
            return null;
        }
        String[] parts = procId.split(":");
        if (parts.length < 2) {
            return null;
        }
        try {
            ParsedProcRef ref = new ParsedProcRef();
            ref.modelKey = parts[0];
            ref.version = Integer.parseInt(parts[1]);
            return ref;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** 解析后的 (modelKey, version) */
    private static final class ParsedProcRef {
        String modelKey;
        Integer version;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static boolean isNotBlank(String s) {
        return !isBlank(s);
    }
}