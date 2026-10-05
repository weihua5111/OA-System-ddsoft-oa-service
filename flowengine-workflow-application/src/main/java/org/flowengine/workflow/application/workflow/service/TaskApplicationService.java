package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import cn.hutool.extra.spring.SpringUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.step.StepOperationConfigApplicationServiceImpl;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.application.workflow.dto.NextStepVO;
import org.flowengine.workflow.application.workflow.dto.OfficeGroupVO;
import org.flowengine.workflow.application.workflow.dto.StepUserVO;
import org.flowengine.workflow.application.workflow.request.task.TaskBackRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskCompleteRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskDelegateRequest;
import org.flowengine.workflow.application.workflow.request.task.TaskRejectRequest;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.domain.model.user.UserResolveContext;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.application.workflow.dto.PagedResult;
import org.flowengine.workflow.application.workflow.dto.TaskUserProfile;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.domain.cqrs.idempotent.IdempotentService;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TempSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.TempSignUserPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

/**
 * 任务应用服务 - 对应 flowsvc 的 StepController
 * 提供任务办理相关的完整服务
 */
@Service
@RequiredArgsConstructor
public class TaskApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskApplicationService.class);

    // ==================== 拆分后的协作类 ====================
    // 本类只保留对外入口与方法委派；具体实现按职责落在下列协作类中。
    // 拆分前所有逻辑都在本类内，拆分过程未改动任何方法体。
    private final TaskSupportService taskSupportService;
    private final TaskNextStepService taskNextStepService;
    private final TaskSignService taskSignService;
    private final TaskForwardService taskForwardService;
    private final TaskExecutionService taskExecutionService;
    private final TaskQueryService taskQueryService;

    /**
     * 获取我的待办任务
     * <p>
     * 20260723-修复：userId 为空（前端没传 / 没登录态）时，从 SaToken 安全上下文兜底取当前登录用户，
     * 避免 {@code stepSignUserMapper.selectByUserId(null)} 在 PostgreSQL 下
     * 走 {@code WHERE user_id = NULL} 永远返回空集，导致「待我审批」Tab 始终显示 0 条。
     * <p>
     * 取不到登录态时再返回空列表（与前端异常兜底一致）。
     */
    public List<TaskVO> getMyTasks(String userId) {
        return taskQueryService.getMyTasks(userId);
    }

    /**
     * 获取任务详情
     */
    public TaskVO getTaskDetail(String taskId) {
        return taskQueryService.getTaskDetail(taskId);
    }

    /**
     * 签收任务（从候选池领取）
     */
    @Transactional(rollbackFor = Exception.class)
    public void claimTask(String taskId, String userId) {
        taskExecutionService.claimTask(taskId, userId);
    }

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
     */
    @Transactional(rollbackFor = Exception.class)
    public void completeTask(String taskId, TaskActionDTO dto) {
        taskExecutionService.completeTask(taskId, dto);
    }

    /**
     * 委托任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void delegateTask(String taskId, String targetUserId, String userId) {
        taskExecutionService.delegateTask(taskId, targetUserId, userId);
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
        taskExecutionService.rejectTask(taskId, opinion, userId);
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
        taskExecutionService.rejectTaskToStep(taskId, targetStepId, opinion, userId);
    }

    /**
     * 获取可驳回的步骤列表
     *
     * @param taskId 当前任务ID
     * @return 可驳回的节点列表
     */
    /**
     * 20260731-修复：获取可驳回的步骤列表（真正实现）。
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
        return taskExecutionService.getRejectableSteps(taskId);
    }

    /**
     * 20260731-新增：取"退回上一步"的唯一候选步骤（来源步骤）。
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
        return taskExecutionService.getPreviousSourceStep(taskId);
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
        return taskNextStepService.getAllSubmitableSteps(taskId);
    }

    /**
     * 撤回流程 - 发起人撤回自己发起的流程
     * 只能撤回尚未办结的、自己发起的流程
     * <p>
     * 开发时间: 2026-09-05
     * 作者: chenweihua
     * 更新时间: 2026-09-07 添加并发控制
     * <p>
     * 调用引擎层的撤回方法，通过 Flowable 动态节点迁移机制实现真正的流程回退。
     * 使用幂等性服务防止并发撤回。
     *
     * @param instId 流程实例ID
     * @param userId 撤回操作人ID（必须是发起人）
     * @param opinion 撤回意见
     */
    @Transactional(rollbackFor = Exception.class)
    public void withdrawProcess(String instId, String userId, String opinion) {
        taskExecutionService.withdrawProcess(instId, userId, opinion);
    }

    /**
     * 转发任务 - 将任务转发给其他人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param opinion 转发意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void forwardTask(String taskId, String targetUserId, String opinion, String userId) {
        taskForwardService.forwardTask(taskId, targetUserId, opinion, userId);
    }

    /**
     * 获取会签用户列表
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签用户列表
     */
    public List<String> getSignUsers(String instId, String stepId) {
        return taskSignService.getSignUsers(instId, stepId);
    }

    /**
     * 获取会签进度
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签进度信息
     */
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        return taskSignService.getSignProgress(instId, stepId);
    }

    /**
     * 加签 - 添加会签办理人
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @param targetUserId 目标用户ID
     * @param signType 会签类型: "parallel"(并行), "sequential"(串行)
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String signType, String userId) {
        taskSignService.addSign(instId, stepId, targetUserId, signType, userId);
    }

    /**
     * 减签 - 移除会签办理人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 要移除的用户ID
     * @param opinion 减签意见
     * @param userId 操作人ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String opinion, String userId) {
        taskSignService.removeSign(taskId, targetUserId, opinion, userId);
    }

    /**
     * 获取实例的任务列表
     */
    public List<TaskVO> getTasksByInstance(String instId) {
        return taskQueryService.getTasksByInstance(instId);
    }

    /**
     * 获取我的已办任务
     * 对应 flowsvc 的 /process/yiBan
     * <p>
     * 20260723-修复：userId 为空时同样走 resolveCurrentUserId 兜底，与 getMyTasks 行为一致。
     */
    public List<TaskVO> getMyDoneTasks(String userId, Integer page, Integer size) {
        return taskQueryService.getMyDoneTasks(userId, page, size);
    }

    /**
     * 获取已办任务数量
     * <p>
     * 20260723-修复：userId 为空时同样走 resolveCurrentUserId 兜底。
     */
    public long getMyDoneTasksCount(String userId) {
        return taskQueryService.getMyDoneTasksCount(userId);
    }

    /**
     * 转派任务
     * 对应 flowsvc 的 /process/transferTask
     */
    @Transactional(rollbackFor = Exception.class)
    public void transferTask(String taskId, String targetUserId, String userId) {
        taskForwardService.transferTask(taskId, targetUserId, userId);
    }

    /**
     * 获取下一节点信息（含用户选择数据）
     * 对应 flowsvc 的 /process/getNextSteps
     * 前端 StepSelector 组件需要 sponsorsOffice/participantsOffice/copyUserOffice 数据
     */
    public List<NextStepVO> getNextSteps(String taskId, Map<String, Object> variables) {
        return taskNextStepService.getNextSteps(taskId, variables);
    }

    /**
     * 兼容旧方法 - 返回 Map 结构
     */
    public List<Map<String, Object>> getNextStepsAsMap(String taskId, Map<String, Object> variables) {
        return taskNextStepService.getNextStepsAsMap(taskId, variables);
    }

    /**
     * 获取意见列表
     * 对应 flowsvc 的 /inststep/opinionsList
     */
    public List<OpinionVO> getOpinionList(String instId, String stepId) {
        return taskQueryService.getOpinionList(instId, stepId);
    }

    /**
     * 加签 - 会签前的加签
     * 对应 flowsvc 的 /process/addSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String userId) {
        taskSignService.addSign(instId, stepId, targetUserId, userId);
    }

    /**
     * 减签 - 移除会签中的某个办理人
     * 对应 flowsvc 的 /process/removeSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String userId) {
        taskSignService.removeSign(taskId, targetUserId, userId);
    }

    /**
     * 兼容层：用户信息
     */
    public TaskUserProfile getUserInfo(Long userId) {
        return taskQueryService.getUserInfo(userId);
    }

    /**
     * 兼容层：待办分页
     */
    public PagedResult<TaskVO> getTodoTasks(Long userId, int pageNum, int pageSize) {
        return taskQueryService.getTodoTasks(userId, pageNum, pageSize);
    }

    /**
     * 兼容层：已办分页
     */
    public PagedResult<TaskVO> getDoneTasks(Long userId, int pageNum, int pageSize) {
        return taskQueryService.getDoneTasks(userId, pageNum, pageSize);
    }

    /**
     * 兼容层：任务详情（别名）
     */
    public TaskVO getTask(String taskId) {
        return taskQueryService.getTask(taskId);
    }

    /**
     * 兼容层：下一环节（无流程变量）
     */
    public List<Map<String, Object>> getNextSteps(String taskId, Long userId) {
        return taskNextStepService.getNextSteps(taskId, userId);
    }

    /**
     * 获取任务办理详情
     * 包含任务信息、表单配置、流程变量、审批历史等
     *
     * @param taskId 任务ID
     * @return 任务详情DTO
     */
    public TaskDetailDTO getTaskDetailForHandle(String taskId) {
        return taskQueryService.getTaskDetailForHandle(taskId);
    }

    /**
     * 获取任务变量
     *
     * @param taskId 任务ID
     * @return 流程变量Map
     */
    public Map<String, Object> getTaskVariables(String taskId) {
        return taskQueryService.getTaskVariables(taskId);
    }

    /**
     * 获取任务审批历史
     *
     * @param taskId 任务ID
     * @return 审批历史列表
     */
    public List<HistoryStepDTO> getTaskHistory(String taskId) {
        return taskQueryService.getTaskHistory(taskId);
    }

    /**
     * 完成任务办理
     *
     * @param taskId 任务ID
     * @param request 完成任务请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleCompleteTask(String taskId, TaskCompleteRequest request) {
        taskExecutionService.handleCompleteTask(taskId, request);
    }

    /**
     * 转交任务
     *
     * @param taskId 任务ID
     * @param request 转交请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleDelegateTask(String taskId, TaskDelegateRequest request) {
        taskExecutionService.handleDelegateTask(taskId, request);
    }

    /**
     * 退回任务
     *
     * @param taskId 任务ID
     * @param request 退回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleBackTask(String taskId, TaskBackRequest request) {
        taskExecutionService.handleBackTask(taskId, request);
    }

    /**
     * 驳回任务
     *
     * @param taskId 任务ID
     * @param request 驳回请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void handleRejectTask(String taskId, TaskRejectRequest request) {
        taskExecutionService.handleRejectTask(taskId, request);
    }

    /**
     * 添加临时会签人
     * 在会签场景下动态增加临时签收人
     * 临时会签人不能影响原会签逻辑，只作为额外审批人
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param userId 操作人ID
     * @param opinion 添加意见
     * @return 临时会签记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String addTempSignUser(String taskId, String targetUserId, String userId, String opinion) {
        return taskSignService.addTempSignUser(taskId, targetUserId, userId, opinion);
    }

    public String addTempSignUserByInstStep(String instId, String stepId, String targetUserId, String userId, String opinion) {
        return taskSignService.addTempSignUserByInstStep(instId, stepId, targetUserId, userId, opinion);
    }

    /**
     * 获取临时会签人列表
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 临时会签人列表
     */
    public List<TempSignUserPO> getTempSignUsers(String instId, String stepId) {
        return taskSignService.getTempSignUsers(instId, stepId);
    }

    /**
     * 获取用户的临时会签待办任务
     *
     * @param userId 用户ID
     * @return 待处理的临时会签任务列表
     */
    public List<TempSignUserPO> getPendingTempSignTasks(String userId) {
        return taskSignService.getPendingTempSignTasks(userId);
    }

    /**
     * 获取临时会签人数量统计
     *
     * @param userId 用户ID
     * @return 待处理数量
     */
    public long countPendingTempSignTasks(String userId) {
        return taskSignService.countPendingTempSignTasks(userId);
    }

    /**
     * 转发任务 - 任务转给其他人但保留原办理记录
     * 原办理人仍然保留办理权限
     *
     * @param taskId 当前任务ID
     * @param targetUserId 目标用户ID
     * @param opinion 转发意见
     * @param userId 操作人ID
     * @param keepOriginalPermission 是否保留原办理人权限
     * @return 转发记录ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String forwardTaskWithRecord(String taskId, String targetUserId, String opinion,
                                        String userId, boolean keepOriginalPermission) {
        return taskForwardService.forwardTaskWithRecord(taskId, targetUserId, opinion, userId, keepOriginalPermission);
    }

    /**
     * 转发任务（默认保留原办理人权限）
     */
    public String forwardTaskWithRecord(String taskId, String targetUserId, String opinion, String userId) {
        return taskForwardService.forwardTaskWithRecord(taskId, targetUserId, opinion, userId);
    }

    /**
     * 获取转发记录列表
     *
     * @param instId 流程实例ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecords(String instId) {
        return taskForwardService.getForwardRecords(instId);
    }

    /**
     * 获取任务的所有转发记录
     *
     * @param taskId 任务ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecordsByTaskId(String taskId) {
        return taskForwardService.getForwardRecordsByTaskId(taskId);
    }

    /**
     * 获取用户作为转发目标的待处理任务
     *
     * @param userId 用户ID
     * @return 待处理转发记录列表
     */
    public List<ForwardRecordPO> getPendingForwardTasks(String userId) {
        return taskForwardService.getPendingForwardTasks(userId);
    }

    /**
     * 获取用户作为原办理人的转发任务（保留权限的）
     *
     * @param userId 用户ID
     * @return 转发记录列表
     */
    public List<ForwardRecordPO> getForwardRecordsAsOriginal(String userId) {
        return taskForwardService.getForwardRecordsAsOriginal(userId);
    }

    /**
     * 检查用户是否有任务办理权限（包括原办理人和转发目标）
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否有权限
     */
    public boolean hasTaskHandlePermission(String taskId, String userId) {
        return taskForwardService.hasTaskHandlePermission(taskId, userId);
    }

    /**
     * 取消签收任务 - 将签收的任务释放回待签收池
     * 对应 flowsvc 的取消签收接口
     */
    @Transactional(rollbackFor = Exception.class)
    public void unclaimTask(String taskId) {
        taskExecutionService.unclaimTask(taskId);
    }

    /**
     * 20260731-新增：流程数据完整性诊断。
     * <p>
     * 检查某实例相关的 6 张表是否数据齐全，用于端到端测试 / 排错。
     * 任何 @GetMapping("/diagnose") 都可以调用此接口查看流程状态。
     * </p>
     *
     * @param instId 流程实例 ID
     * @return 诊断报告 Map
     */
    public java.util.Map<String, Object> diagnoseFlowData(String instId) {
        return taskQueryService.diagnoseFlowData(instId);
    }

}
