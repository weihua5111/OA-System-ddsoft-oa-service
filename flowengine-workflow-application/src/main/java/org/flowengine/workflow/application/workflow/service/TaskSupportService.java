package org.flowengine.workflow.application.workflow.service;

import cn.hutool.extra.spring.SpringUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 任务通用支撑：taskId 反解、登录用户归一化、操作日志、用户名查询。
 * <p>
 * 其余五个协作类都依赖这一层，故它不依赖任何协作类，避免循环注入。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 */
@Service
@RequiredArgsConstructor
public class TaskSupportService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskSupportService.class);

    private final FlowableEngineService flowableEngineService;
    private final ProcessOperateLogMapper processOperateLogMapper;
    private final StepSignUserMapper stepSignUserMapper;
    private final SysUserMapper sysUserMapper;
    private final TempSignUserMapper tempSignUserMapper;

    /**
     * 20260723-新增：taskId 纠错。
     * 当流程启动时未查到 Flowable 运行时任务（如启动异步/事件触发场景），会写"虚拟 taskId"到 step_sign_user。
     * 后续所有 Flowable API 调用（verify/complete/getNextSteps）需要真实 taskId。
     * 本方法从 step_sign_user 查到 instId，再从 Flowable 运行时表查到真实 taskId。
     *
     * @param taskId 可能为真实 ID（如 "abc123"）或虚拟格式（如 "Activity_xxx_uuid16"）
     * @param userId 可选，用于更精确的查询条件
     * @return 真实 Flowable taskId，若查不到则返回原始 taskId（让下游抛明确错误）
     */
    /**
     * 20260731-修复：fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
     *                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
     *                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
     * 20260731-修复：新增 guessedStepId 推断，支持虚拟 taskId（stepId_UUID）反查。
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
            org.flowable.task.api.Task t = flowableEngineService.getTaskById(taskId);
            if (t != null) {
                return t.getTaskDefinitionKey();
            }
            org.flowable.task.api.history.HistoricTaskInstance ht = flowableEngineService.getHistoricTaskById(taskId);
            if (ht != null) {
                return ht.getTaskDefinitionKey();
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
            org.flowable.task.api.Task realTask = flowableEngineService.getTaskById(taskId);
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
            StepSignUserPO signUser = stepSignUserMapper.selectByTaskId(taskId);
            if (signUser != null && signUser.getInstid() != null) {
                instId = signUser.getInstid();
            }
        } catch (Exception e) {
            log.debug("[taskId纠错] selectByTaskId({}) 异常: {}", taskId, e.getMessage());
        }

        // 辅助3：用 guessedStepId 兜底查 step_sign_user（处理 step_sign_user.task_id 已被回填为真 taskId 的情况）
        if (instId == null && guessedStepId != null) {
            try {
                List<StepSignUserPO> rows = stepSignUserMapper.selectByStepId(guessedStepId);
                if (rows != null && !rows.isEmpty()) {
                    instId = rows.get(0).getInstid();
                    log.debug("[taskId纠错] 按 guessedStepId={} 命中 step_sign_user，instId={}", guessedStepId, instId);
                }
            } catch (Exception e) {
                log.debug("[taskId纠错] selectByStepId({}) 异常: {}", guessedStepId, e.getMessage());
            }
        }

        if (instId == null) {
            log.debug("[taskId纠错] 找不到 instId, 返回原始值: taskId={}", taskId);
            return taskId;
        }

        // 20260731-修复：fe_wf_inst_info.inst_id 是作为 businessKey 传给 Flowable 的，
        //                必须用 findProcInstIdByBusinessKey 反查真正的 procInstId，
        //                否则 listActiveTasksByInstanceId 会因为 PROC_INST_ID_ != inst_id 而返回空。
        String realProcInstId = null;
        try {
            realProcInstId = flowableEngineService.findProcInstIdByBusinessKey(instId);
        } catch (Exception e) {
            log.warn("[taskId纠错] findProcInstIdByBusinessKey({}) 异常: {}", instId, e.getMessage());
        }
        if (realProcInstId == null || realProcInstId.isBlank()) {
            realProcInstId = instId;
        }

        // 用真实 procInstId 找 active task；优先按 guessedStepId 匹配，否则取第一个
        try {
            List<org.flowable.task.api.Task> tasks =
                    flowableEngineService.listActiveTasksByInstanceId(realProcInstId);
            if (tasks != null && !tasks.isEmpty()) {
                org.flowable.task.api.Task picked = null;
                if (guessedStepId != null) {
                    for (org.flowable.task.api.Task t : tasks) {
                        if (guessedStepId.equals(t.getTaskDefinitionKey())) {
                            picked = t;
                            break;
                        }
                    }
                }
                if (picked == null) picked = tasks.get(0);
                String realId = picked.getId();
                log.info("[taskId纠错] 虚拟taskId={} → 真实taskId={}（instId={}, realProcInstId={}, stepKey={}）",
                        taskId, realId, instId, realProcInstId, picked.getTaskDefinitionKey());
                return realId;
            }
        } catch (Exception e) {
            log.warn("[taskId纠错] listActiveTasksByInstanceId({}) 异常: {}", realProcInstId, e.getMessage());
        }

        log.warn("[taskId纠错] 无法找到真实 taskId（realProcInstId={} 无 active task）：taskId={}", realProcInstId, taskId);
        return taskId; // 查不到就返回原始，让下游抛明确错误
    }

    /**
     * 20260723-新增：从入参 userId / SaToken 安全上下文 / LoginHelper 三段兜底解析出当前登录用户 ID。
     * <ul>
     *   <li>入参 userId 非空：直接返回入参</li>
     *   <li>否则从 SaToken 上下文取，失败再退到 LoginHelper</li>
     *   <li>都拿不到 → 返回 null（调用方按业务需要返回空集）</li>
     * </ul>
     */
    String resolveCurrentUserId(String userId) {
        if (userId != null && !userId.isBlank()) {
            return userId;
        }
        try {
            // SaToken 优先
            Object loginId = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            if (loginId != null) {
                return String.valueOf(loginId);
            }
        } catch (Exception ignore) {
            // SaToken 上下文可能未初始化，继续尝试 LoginHelper
        }
        try {
            // RuoYi 的 LoginHelper 兜底
            Long uid = org.flowengine.common.satoken.utils.LoginHelper.getUserId();
            if (uid != null) {
                return String.valueOf(uid);
            }
        } catch (Exception ignore) {
            // 取不到也不抛，避免影响主流程
        }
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

    static String normalizeUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            return userId;
        }
        String pure = userId.trim();
        int idx = pure.lastIndexOf(':');
        if (idx >= 0 && idx < pure.length() - 1) {
            pure = pure.substring(idx + 1);
        }
        return pure;
    }

    /**
     * 记录任务操作日志
     * 20260731-修复：之前是占位实现（只 log.debug，不写库）。
     * 现在通过 ProcessOperateLogMapper.insertSafe 真正写入 fe_wf_operate_log 表，
     * 确保后端关键操作（加签/转发/委托/抄送等）都有审计记录。
     */
    void logTaskAction(String instId, String taskId, String userId, String userName, String action, String content, Map<String, Object> extraData) {
        try {
            org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO logPO =
                    new org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO();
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
            processOperateLogMapper.insertSafe(logPO);
        } catch (Exception e) {
            // 日志写入失败不影响主流程，仅记录 warn
            log.warn("[TaskApplicationService] logTaskAction 写入操作日志失败: instId={}, action={}, err={}",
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
            SysUserPO user = sysUserMapper.selectByUserId(Long.valueOf(userId));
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
            StepSignUserPO sign = stepSignUserMapper.selectByTaskId(taskId);
            if (sign != null && sign.getUserId() != null
                    && op.equals(normalizeUserId(sign.getUserId()))
                    && (sign.getDealStatus() == null || sign.getDealStatus() == 0)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查 step_sign_user 失败: taskId={}, err={}", taskId, e.getMessage());
        }
        try {
            if (tempSignUserMapper.isTempSignUser(op, taskId)
                    || tempSignUserMapper.isTempSignUser(operatorId, taskId)) {
                return true;
            }
        } catch (Exception e) {
            log.debug("[授权校验] 查临时会签失败: taskId={}, err={}", taskId, e.getMessage());
        }
        return false;
    }

    /**
     * 填充意见操作人真实列（login_name / user_name / approver）。
     * 开发时间：2026-09-11
     */
    void fillOpinionOperator(OpinionPO opinion, String preferredUserId) {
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
