package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstCc;
import org.flowengine.workflow.domain.model.instance.ProcessOperateLog;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.task.EngineTask;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.springframework.stereotype.Service;

/**
 * 任务通用支撑。具体承担四类无状态的横切关注点：
 * <ol>
 *   <li>taskId 反解：虚拟 taskId → 真实 taskId / procInstId</li>
 *   <li>身份归一：当前登录用户与操作用户的取值、格式归一</li>
 *   <li>操作日志：写 flowengine_process_operate_log</li>
 *   <li>授权与用户名查询：判断操作人是否为该任务合法办理人、按 id 取用户名</li>
 * </ol>
 * <p>
 * 其余五个协作类都依赖这一层，故它不依赖任何协作类，避免循环注入。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 *
 * <p>调用约束：本类是纯查询与日志工具，不写业务数据也不开事务，
 * 供其余五个协作类内部复用；不属于对外 API，不要从 Controller 或门面直接注入。</p>
 *
 * <p>20261212-chenweihua：AD-002 第三批注入端口化——FlowableEngineService→FlowableEngineGateway、
 * ProcessOperateLogMapper/StepSignUserMapper/SysUserMapper/TempSignUserMapper→对应 domain 端口，
 * PO 类型换成领域模型，方法体逻辑/异常顺序/文案逐字不变。
 * {@link #fillOpinionOperator(OpinionWrite, String)}：AD-002 第十五批（意见链路重构裁决）
 * 解除原「OpinionPO 入参」红线，入参换为领域写入投影 OpinionWrite，
 * setter 语义（opinionId null→UUID 兜底、五列补齐）逐字保留。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskSupportService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskSupportService.class);

    private final FlowableEngineGateway flowableEngineGateway;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final SysUserRepository sysUserRepository;
    private final TempSignUserRepository tempSignUserRepository;
    private final InstCcRepository instCcRepository;

    /**
     * taskId 纠错。
     * 当流程启动时未查到 Flowable 运行时任务（如启动异步/事件触发场景），会写"虚拟 taskId"到 step_sign_user。
     * 后续所有 Flowable API 调用（verify/complete/getNextSteps）需要真实 taskId。
     * 本方法从 step_sign_user 查到 instId，再从 Flowable 运行时表查到真实 taskId。
     *
     * @param taskId 可能为真实 ID（如 "abc123"）或虚拟格式（如 "Activity_xxx_uuid16"）
     * @param userId 可选，用于更精确的查询条件
     * @return 真实 Flowable taskId，若查不到则返回原始 taskId（让下游抛明确错误）
     */
    /**
     * fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
     *                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
     *                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
     * 新增 guessedStepId 推断，支持虚拟 taskId（stepId_UUID）反查。
     */
    String guessStepIdFromTaskId(String taskId) {
        if (taskId == null || taskId.isBlank()) return null;
        // 1. 虚拟格式 stepId_uuid16
        if (taskId.contains("_")) {
            int idx = taskId.indexOf('_');
            String head = taskId.substring(0, idx);
            if (head.startsWith("Activity_") || head.startsWith("Task_") || head.startsWith("UserTask_")) {
                return head;
            }
        }
        // 2. 真实 taskId 时，从 Flowable 拿 taskDefinitionKey
        try {
            EngineTask t = flowableEngineGateway.findTaskById(taskId);
            if (t != null) {
                return t.stepId();
            }
            EngineTask ht = flowableEngineGateway.findHistoricTaskById(taskId);
            if (ht != null) {
                return ht.stepId();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    String resolveRealTaskId(String taskId, String userId) {
        if (taskId == null || taskId.isBlank()) {
            return taskId;
        }
        // 先尝试直接查 Flowable（真实 taskId 走此分支，无额外开销）
        try {
            EngineTask realTask = flowableEngineGateway.findTaskById(taskId);
            if (realTask != null) {
                return taskId; // 真实 taskId，直接使用
            }
        } catch (Exception ignored) {
            // 查不到继续走虚拟逻辑
        }
        // taskId 查不到 → 可能是虚拟格式（stepId_UUID16），或历史脏数据已经被回填到真实 taskId 后又被前端
        //              用旧虚拟 taskId 调用进来。先尝试按"虚拟格式 = stepId_xxx"反查 step_sign_user，
        //              再尝试按 instId 纠错。
        log.debug("[taskId纠错] taskId={} 查不到真实任务，尝试从 step_sign_user 推断 instId", taskId);

        // 辅助1：从 taskId 字符串里提取 stepId（虚拟格式为 stepId_uuid16，按 '_' 切，前半段即为 stepId）
        String guessedStepId = null;
        if (taskId.contains("_")) {
            int idx = taskId.indexOf('_');
            String head = taskId.substring(0, idx);
            // 仅当 head 不含数字、看起来像 BPMN id（Activity_xxx）时才视为虚拟格式
            if (head.startsWith("Activity_") || head.startsWith("Task_") || head.startsWith("UserTask_")) {
                guessedStepId = head;
            }
        }

        String instId = null;

        // 辅助2：用 taskId 精确查 step_sign_user
        try {
            StepSignUser signUser = stepSignUserRepository.findByTaskId(taskId);
            if (signUser != null && signUser.getInstid() != null) {
                instId = signUser.getInstid();
            }
        } catch (Exception e) {
            log.debug("[taskId纠错] selectByTaskId({}) 异常: {}", taskId, e.getMessage());
        }

        // 辅助3：用 guessedStepId 兜底查 step_sign_user（处理 step_sign_user.task_id 已被回填为真 taskId 的情况）
        if (instId == null && guessedStepId != null) {
            try {
                List<StepSignUser> rows = stepSignUserRepository.listByStepId(guessedStepId);
                if (rows != null && !rows.isEmpty()) {
                    instId = rows.get(0).getInstid();
                    log.debug("[taskId纠错] 按 guessedStepId={} 命中 step_sign_user，instId={}", guessedStepId, instId);
                }
            } catch (Exception e) {
                log.debug("[taskId纠错] selectByStepId({}) 异常: {}", guessedStepId, e.getMessage());
            }
        }

        // 辅助4：入参本身可能就是 instId（businessKey）——「我的申请」列表进详情时前端只有 instId，
        //        部分入口把它当 taskId 传进来。此前缺这个分支，导致 getNextSteps 恒空、complete 报任务不存在。
        //        直接按 businessKey 反查引擎实例，命中即把入参视为 instId，走下方统一的活动任务解析。
        if (instId == null) {
            try {
                String procInstIdByKey = flowableEngineGateway.findProcInstIdByBusinessKey(taskId);
                if (procInstIdByKey != null && !procInstIdByKey.isBlank()) {
                    instId = taskId;
                    log.debug("[taskId纠错] 入参为 instId(businessKey)={}, procInstId={}", taskId, procInstIdByKey);
                }
            } catch (Exception e) {
                log.debug("[taskId纠错] findProcInstIdByBusinessKey({}) 异常: {}", taskId, e.getMessage());
            }
        }

        if (instId == null) {
            log.debug("[taskId纠错] 找不到 instId, 返回原始值: taskId={}", taskId);
            return taskId;
        }

        // fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
        //                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
        //                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
        String realProcInstId = null;
        try {
            realProcInstId = flowableEngineGateway.findProcInstIdByBusinessKey(instId);
        } catch (Exception e) {
            log.warn("[taskId纠错] findProcInstIdByBusinessKey({}) 异常: {}", instId, e.getMessage());
        }
        if (realProcInstId == null || realProcInstId.isBlank()) {
            realProcInstId = instId;
        }

        // 用真实 procInstId 找 active task；优先按 guessedStepId 匹配，否则取第一个
        try {
            List<EngineTask> tasks =
                    flowableEngineGateway.listActiveTasksByInstanceId(realProcInstId);
            if (tasks != null && !tasks.isEmpty()) {
                EngineTask picked = null;
                if (guessedStepId != null) {
                    for (EngineTask t : tasks) {
                        if (guessedStepId.equals(t.stepId())) {
                            picked = t;
                            break;
                        }
                    }
                }
                if (picked == null) picked = tasks.get(0);
                String realId = picked.taskId();
                log.info("[taskId纠错] 虚拟taskId={} → 真实taskId={}（instId={}, realProcInstId={}, stepKey={}）",
                        taskId, realId, instId, realProcInstId, picked.stepId());
                return realId;
            }
        } catch (Exception e) {
            log.warn("[taskId纠错] listActiveTasksByInstanceId({}) 异常: {}", realProcInstId, e.getMessage());
        }

        log.warn("[taskId纠错] 无法找到真实 taskId（realProcInstId={} 无 active task）：taskId={}", realProcInstId, taskId);
        return taskId; // 查不到就返回原始，让下游抛明确错误
    }

    /**
     * 解析当前登录用户 ID（<b>裸 userId，与业务列 starter/create_by/operator 一致</b>）。
     * <ul>
     *   <li>入参 userId 非空：直接返回入参</li>
     *   <li>否则优先 {@code LoginHelper.getUserId()}（它先读登录态 Extra，再从 loginId 解析）</li>
     *   <li>都拿不到 → 返回 null（调用方按业务需要返回空集）</li>
     * </ul>
     *
     * <p>：原实现把 {@code StpUtil.getLoginIdDefaultNull()} 排在
     * {@code LoginHelper} 之前，而本项目的 loginId 是
     * {@code LoginUser#getLoginId()} 拼出来的 {@code userType + ":" + userId}
     * （形如 {@code sys_user:1001}）。只要处于登录态就先返回带前缀的值，
     * 下游 {@code eq(starter, userId)} 永远匹配不上，
     * 表现为「传空 userId 时待我审批 Tab 恒为 0 条」。
     * 该分支仅在入参为空时触发（Controller 已改为直接传登录态 userId），
     * 属潜伏问题，但会坑到后续新调用方，故一并修正：LoginHelper 优先。
     */
    String resolveCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            // 优先 LoginHelper：它返回的是裸 userId，与业务表列口径一致
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // 登录态上下文可能未初始化，继续尝试 Sa-Token
        }
        // 兜底仍取不到时返回 null，不返回带 "userType:" 前缀的 loginId ——
        // 那会让所有按 userId 精确匹配的查询恒空集，比返回 null 更难排查。
        return null;
    }

    /**
     * 仅从登录态解析用户 ID（不信任入参）。
     * 开发时间：2026-09-11
     */
    String resolveLoginUserId() {
        try {
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            if (loginId != null) {
                return normalizeUserId(String.valueOf(loginId));
            }
        } catch (Exception ignore) {
            // continue
        }
        try {
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // continue
        }
        return null;
    }

    /**
     * 用户ID归一化：去掉租户前缀（形如 {@code 123:456} → {@code 456}）。
     * 由 private 放宽到包内可见——委托（TaskExecutionService#delegateTask）
     * 需要用同一口径比对登录态与 fe_wf_step_sign_user.user_id，避免两套归一化规则导致误判。
     * 20261212-chenweihua：规则本体归位 domain（UserIds.normalize），此处保留包内入口不改调用点。
     */
    static String normalizeUserId(String userId) {
        return org.flowengine.workflow.domain.model.user.UserIds.normalize(userId);
    }

    /**
     * 记录任务操作日志
     * 之前是占位实现（只 log.debug，不写库）。
     * 现在通过 ProcessOperateLogMapper.insertSafe 真正写入 fe_wf_operate_log 表，
     * 确保后端关键操作（加签/转发/委托/抄送等）都有审计记录。
     */
    void logTaskAction(String instId, String taskId, String userId, String userName, String action, String content, Map<String, Object> extraData) {
        try {
            ProcessOperateLog logPO = new ProcessOperateLog();
            logPO.setId(IdWorker.getId());
            logPO.setLogId(UUID.randomUUID().toString().replace("-", ""));
            logPO.setProcessInstanceId(instId);
            logPO.setTaskId(taskId);
            logPO.setOperator(userId != null ? userId : "unknown");
            logPO.setOperatorName(userName);
            // DB 表只有 action 列没有 operate_type，operateType 实际是 action
            String resolvedAction = action != null ? action : "UNKNOWN";
            logPO.setAction(resolvedAction);
            logPO.setOperateType(resolvedAction);
            logPO.setOperateContent(content);
            logPO.setOperateTime(LocalDateTime.now());
            logPO.setDelFlag(0);
            if (extraData != null && !extraData.isEmpty()) {
                logPO.setExtraData(new ObjectMapper().writeValueAsString(extraData));
            }
            processOperateLogRepository.insertSafe(logPO);
        } catch (Exception e) {
            // 日志写入失败不影响主流程，仅记录 warn
            log.warn("[TaskSupportService] logTaskAction 写入操作日志失败: instId={}, action={}, err={}",
                    instId, action, e.getMessage());
        }
    }

    /**
     * 根据用户ID获取用户名
     */
    String getUserNameById(String userId) {
        if (userId == null || userId.isEmpty()) {
            return null;
        }
        try {
            SysUser user = sysUserRepository.findByUserId(Long.valueOf(userId));
            return user != null ? user.getUserName() : userId;
        } catch (Exception e) {
            log.warn("获取用户信息失败: userId={}", userId, e);
            return userId;
        }
    }

    /**
     * 是否允许办理任务：Flowable assignee、step_sign_user 待办人或临时会签人。
     */
    boolean isAuthorizedTaskHandler(String taskId, String operatorId, String assignee) {
        String op = normalizeUserId(operatorId);
        if (op == null || op.isBlank()) {
            return false;
        }
        if (assignee != null && !assignee.isBlank() && op.equals(normalizeUserId(assignee))) {
            return true;
        }
        try {
            // D1 修复——多人办理同一步骤（会签）时 step_sign_user 有多行，
            // 原 selectByTaskId 只取 id 最小的一行，导致除首个办理人外其他人全被判"不是办理人"。
            // 改为取该任务全部行，逐行匹配当前操作人（仍要求该行未办理 deal_status=0）。
            List<StepSignUser> signs = stepSignUserRepository.listAllByTaskId(taskId);
            if (signs != null) {
                for (StepSignUser sign : signs) {
                    if (sign.getUserId() != null
                            && op.equals(normalizeUserId(sign.getUserId()))
                            && (sign.getDealStatus() == null || sign.getDealStatus() == 0)) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查 step_sign_user 失败: taskId={}, err={}", taskId, e.getMessage());
        }
        try {
            if (tempSignUserRepository.isTempSignUser(op, taskId)
                    || tempSignUserRepository.isTempSignUser(operatorId, taskId)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查临时会签失败: taskId={}, err={}", taskId, e.getMessage());
        }
        return false;
    }

    /**
     * 当前登录人是否为指定步骤的待办主办人/经办人（含临时加签）。
     *
     * <p>供详情页置灰操作按钮使用：按钮显示由步骤按钮配置决定，本方法只回答"能不能操作"。
     * 只认登录态，不信任前端传入的 userId；判权来源与委托（step_sign_user 未办行）
     * 及提交（临时会签）保持一致，避免前端显示可点而后端拒绝。</p>
     *
     * @param instId 实例ID
     * @param stepId 生效步骤ID
     * @return 是主办人/经办人返回 true
     */
    public boolean isCurrentStepHandler(String instId, String stepId) {
        String operatorId = resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank() || instId == null || instId.isBlank()
                || stepId == null || stepId.isBlank()) {
            return false;
        }
        try {
            List<StepSignUser> pending = stepSignUserRepository.listPendingByInstIdAndStepId(instId, stepId);
            if (pending != null) {
                for (StepSignUser row : pending) {
                    if (operatorId.equals(normalizeUserId(row.getUserId()))) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[办理人判定] 查 step_sign_user 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        try {
            List<TempSignUser> temps = tempSignUserRepository.listByInstIdAndStepId(instId, stepId);
            if (temps != null) {
                for (TempSignUser temp : temps) {
                    if ((temp.getDealStatus() == null || temp.getDealStatus() == 0)
                            && (temp.getValidStatus() == null || temp.getValidStatus() == 1)
                            && operatorId.equals(normalizeUserId(temp.getUserId()))) {
                        return true;
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[办理人判定] 查临时加签失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        return false;
    }

    /**
     * 当前登录人在指定步骤命中的按钮配置角色与办理状态。
     *
     * <p>按钮配置面板按五角色 × do/done 各存一套按钮，这里返回当前登录人该取哪一套。
     * 同一人可能同时命中主办与经办、或多行会签记录，按「主办优先、待办优先」收敛为唯一一套，
     * 避免同一步骤出现自相矛盾的按钮集合。assignUser 没有运行时行，由配置侧单独判定。</p>
     */
    public record StepRoleContext(String role, boolean done, boolean matched) {
        public static final StepRoleContext NONE = new StepRoleContext(null, false, false);
    }

    /**
     * 解析当前登录人在指定步骤的角色与办理状态。
     *
     * <p>只认登录态，不信任前端传入的 userId。主办/经办取 step_sign_user.user_type，
     * 待办/已办取 deal_status；临时经办人取独立表（权威来源）；抄送人取 inst_cc，
     * 抄送没有待办/已办语义，固定按 do 配置取。</p>
     *
     * @param instId 实例ID
     * @param stepId 步骤定义ID（BPMN userTask key）
     * @return 命中的角色上下文；未命中任何角色返回 NONE
     */
    public StepRoleContext resolveStepRoleContext(String instId, String stepId) {
        String operatorId = resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank() || instId == null || instId.isBlank()
                || stepId == null || stepId.isBlank()) {
            return StepRoleContext.NONE;
        }

        // 主办优先于经办；同角色多行时待办优先，待办才需要操作入口。
        StepSignUser sponsor = null;
        StepSignUser signer = null;
        try {
            List<StepSignUser> rows = stepSignUserRepository.listByInstIdAndStepId(instId, stepId);
            if (rows != null) {
                for (StepSignUser row : rows) {
                    if (row.getDelFlag() != null && row.getDelFlag() != 0) {
                        continue;
                    }
                    if (!operatorId.equals(normalizeUserId(row.getUserId()))) {
                        continue;
                    }
                    if (Integer.valueOf(1).equals(row.getUserType())) {
                        if (sponsor == null || (!isDone(sponsor) && isDone(row))) {
                            sponsor = row;
                        }
                    } else if (row.getUserType() == null || Integer.valueOf(2).equals(row.getUserType())) {
                        if (signer == null || (!isDone(signer) && isDone(row))) {
                            signer = row;
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[角色判定] 查 step_sign_user 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        if (sponsor != null) {
            return new StepRoleContext("sponsor", isDone(sponsor), true);
        }
        if (signer != null) {
            return new StepRoleContext("signUser", isDone(signer), true);
        }

        // 临时加签以独立表为准；已失效（valid_status=0）的行不算。
        try {
            List<TempSignUser> temps = tempSignUserRepository.listByInstIdAndStepId(instId, stepId);
            if (temps != null) {
                for (TempSignUser temp : temps) {
                    if (!operatorId.equals(normalizeUserId(temp.getUserId()))) {
                        continue;
                    }
                    if (temp.getDelFlag() != null && temp.getDelFlag() != 0) {
                        continue;
                    }
                    if (temp.getValidStatus() != null && temp.getValidStatus() != 1) {
                        continue;
                    }
                    return new StepRoleContext("tempSignUser",
                            temp.getDealStatus() != null && temp.getDealStatus() != 0, true);
                }
            }
        } catch (Exception e) {
            log.debug("[角色判定] 查 temp_sign_user 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }

        // 抄送人不在 step_sign_user，只在 inst_cc；抄送无待办/已办，按 do 配置取。
        try {
            List<InstCc> ccList = instCcRepository.findByInstIdAndUserId(instId, operatorId);
            if (ccList != null) {
                for (InstCc cc : ccList) {
                    if (stepId.equals(cc.getStepId())) {
                        return new StepRoleContext("ccSignUser", false, true);
                    }
                }
            }
        } catch (Exception e) {
            log.debug("[角色判定] 查 inst_cc 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        return StepRoleContext.NONE;
    }

    /**
     * 20261201-chenweihua：详情页按钮角色与「是否当前办理人」一次算完。
     * 原实现分别调 {@link #resolveStepRoleContext} 与 {@link #isCurrentStepHandler}，
     * 同一 (instId, stepId) 的签字人、临时加签各查两遍；这里共用一次取回的行，
     * 各分支的过滤口径与原方法逐项保持一致。
     */
    public record StepAccess(StepRoleContext roleContext, boolean currentStepHandler) {
    }

    public StepAccess resolveStepAccess(String instId, String stepId, List<InstCc> preloadedCcRows) {
        String operatorId = resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank() || instId == null || instId.isBlank()
                || stepId == null || stepId.isBlank()) {
            return new StepAccess(StepRoleContext.NONE, false);
        }

        List<StepSignUser> rows = List.of();
        try {
            List<StepSignUser> found = stepSignUserRepository.listByInstIdAndStepId(instId, stepId);
            if (found != null) rows = found;
        } catch (Exception e) {
            log.debug("[办理人判定] 查 step_sign_user 失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }
        List<TempSignUser> temps = List.of();
        try {
            List<TempSignUser> found = tempSignUserRepository.listByInstIdAndStepId(instId, stepId);
            if (found != null) temps = found;
        } catch (Exception e) {
            log.debug("[办理人判定] 查临时加签失败: instId={}, stepId={}, err={}",
                    instId, stepId, e.getMessage());
        }

        StepSignUser sponsor = null;
        StepSignUser signer = null;
        boolean handler = false;
        for (StepSignUser row : rows) {
            if (row.getDelFlag() != null && row.getDelFlag() != 0) continue;
            if (!operatorId.equals(normalizeUserId(row.getUserId()))) continue;
            if (Integer.valueOf(1).equals(row.getUserType())) {
                if (sponsor == null || (!isDone(sponsor) && isDone(row))) sponsor = row;
            } else if (row.getUserType() == null || Integer.valueOf(2).equals(row.getUserType())) {
                if (signer == null || (!isDone(signer) && isDone(row))) signer = row;
            }
            if (Integer.valueOf(0).equals(row.getDealStatus())) handler = true;
        }
        if (sponsor != null) return new StepAccess(new StepRoleContext("sponsor", isDone(sponsor), true), handler);
        if (signer != null) return new StepAccess(new StepRoleContext("signUser", isDone(signer), true), handler);

        for (TempSignUser temp : temps) {
            if (!operatorId.equals(normalizeUserId(temp.getUserId()))) continue;
            if (temp.getDelFlag() != null && temp.getDelFlag() != 0) continue;
            if (temp.getValidStatus() != null && temp.getValidStatus() != 1) continue;
            if ((temp.getDealStatus() == null || temp.getDealStatus() == 0)
                    && (temp.getValidStatus() == null || temp.getValidStatus() == 1)) {
                handler = true;
            }
            return new StepAccess(new StepRoleContext("tempSignUser",
                    temp.getDealStatus() != null && temp.getDealStatus() != 0, true), handler);
        }

        List<InstCc> ccRows = preloadedCcRows;
        if (ccRows == null) {
            try {
                ccRows = instCcRepository.findByInstIdAndUserId(instId, operatorId);
            } catch (Exception e) {
                log.debug("[角色判定] 查 inst_cc 失败: instId={}, stepId={}, err={}",
                        instId, stepId, e.getMessage());
                ccRows = List.of();
            }
        }
        if (ccRows != null) {
            for (InstCc cc : ccRows) {
                if (stepId.equals(cc.getStepId())) {
                    return new StepAccess(new StepRoleContext("ccSignUser", false, true), handler);
                }
            }
        }
        return new StepAccess(StepRoleContext.NONE, handler);
    }

    private static boolean isDone(StepSignUser row) {
        return row.getDealStatus() != null && row.getDealStatus() != 0;
    }

    /**
     * 填充意见操作人真实列（login_name / user_name / approver）。
     * 开发时间：2026-09-11
     * <p>AD-002 第十五批：入参 OpinionPO → 领域写入投影 {@link OpinionWrite}，
     * 「opinionId 空白时 setOpinionId(null) 触发 UUID 兜底」语义由 OpinionWrite
     * 的同名 setter 逐字承载；方法体逻辑、取号顺序与列补齐口径逐字不变。
     */
    void fillOpinionOperator(OpinionWrite opinion, String preferredUserId) {
        if (opinion.getOpinionId() == null || opinion.getOpinionId().isBlank()) {
            opinion.setOpinionId(null); // 触发 PO 内 UUID 兜底
        }
        String uid = resolveLoginUserId();
        if (uid == null || uid.isBlank()) {
            uid = preferredUserId != null ? normalizeUserId(preferredUserId) : null;
        }
        if (uid == null || uid.isBlank()) {
            return;
        }
        String name = getUserNameById(uid);
        opinion.setUserId(uid);
        opinion.setLoginName(uid);
        opinion.setApprover(uid);
        opinion.setUserName(name);
        opinion.setApproverName(name);
    }

}