package org.flowengine.workflow.application.workflow.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.opinion.OpinionWrite;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.model.user.StepSignUserRow;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.model.user.TempSignUser;
import org.flowengine.workflow.domain.model.user.UserIds;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.StepInstanceRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.service.TaskSignRules;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 加签 / 减签 / 临时签收人相关操作。
 * <p>
 * 由 {@link TaskApplicationService} 拆分而来：方法体自拆分起未做任何逻辑改动，
 * 只把原先同类内的直接调用改为对协作类的调用。
 *
 * <p>调用约束：事务边界与对 Controller 的暴露面由 {@link TaskApplicationService} 统一收口，
 * 外部一律通过它进入，不要直接注入本类。绕过门面调用虽然当前也能工作，
 * 但会跳过门面上标注的 {@code @Transactional}，事务边界就与经门面进来不一致了。</p>
 *
 * <p>AD-002 第一批（注入端口化）：FlowableEngineService / StepSignUserMapper /
 * SysUserMapper / InstStepMapper 直连已换成 domain 端口（FlowableEngineGateway /
 * StepSignUserRepository / SysUserRepository / StepInstanceRepository），
 * TempSignUserMapper 的写入与计数收敛到 TempSignUserRepository。
 * 刻意保留的两处直连（原因见各字段注释）：OpinionMapper（意见写入）、
 * TempSignUserMapper（两个 PO 列表读方法，返回类型经门面直达 api）。
 * 202612-第十五批：OpinionMapper 直连已收敛到 OpinionRepository 端口——
 * addSign/removeSign 走 insertSelective（BaseMapper.insert null 列省略口径），
 * addTempSignUser 走 insertFullColumns（insertOpinion 显式全列集口径），
 * 两套列集在适配器侧逐字重建迁移前 PO setter 集，落库行为零变化。</p>
 */
@Service
@RequiredArgsConstructor
public class TaskSignService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskSignService.class);

    private final FlowableEngineGateway flowableEngineGateway;
    /**
     * 意见写入端口（第十五批收编）：addSign/removeSign 走 insertSelective
     * （BaseMapper.insert null 列省略、opinionId 保持 null），addTempSignUser 走
     * insertFullColumns（insertOpinion 显式全列集 + UUID 兜底），两口径分立不可互换。
     */
    private final OpinionRepository opinionRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final SysUserRepository sysUserRepository;
    private final TempSignUserRepository tempSignUserRepository;
    private final TaskSupportService taskSupportService;
    /** 加签/临时经办人要同步「当前办理人」列（fe_wf_inst_step.deal_user） */
    private final StepInstanceRepository stepInstanceRepository;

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
        log.info("加签: instId={}, stepId={}, targetUserId={}, signType={}, userId={}",
                instId, stepId, targetUserId, signType, userId);

        // 执行加签
        flowableEngineGateway.addSign(instId, stepId, targetUserId, signType);

        // 记录加签意见
        OpinionWrite opinionRecord = new OpinionWrite();
        opinionRecord.setInstId(instId);
        opinionRecord.setStepId(stepId);
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("加签: " + targetUserId);
        opinionRecord.setOpinionTypeStr("addSign");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionRepository.insertSelective(opinionRecord);

        log.info("加签成功: instId={}, targetUserId={}", instId, targetUserId);
    }

    /**
     * 加签 - 会签前的加签
     * 对应 flowsvc 的 /process/addSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void addSign(String instId, String stepId, String targetUserId, String userId) {
        addSign(instId, stepId, targetUserId, "parallel", userId);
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
        log.info("减签: taskId={}, targetUserId={}, opinion={}, userId={}",
                taskId, targetUserId, opinion, userId);

        // 获取任务信息
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 执行减签：引擎签名 removeSign(instId, stepId, targetUserId)，
        // 按任务反查实例/步骤定位候选用户。旧实参 (taskId, targetUserId, opinion)
        // 把任务ID当实例ID、目标用户当步骤ID，引擎查无任务必抛异常，减签从未可用。
        flowableEngineGateway.removeSign(task.getInstid(), task.getStepid(), targetUserId);

        // 记录减签意见
        OpinionWrite opinionRecord = new OpinionWrite();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent(opinion != null ? opinion : "减签: " + targetUserId);
        opinionRecord.setOpinionTypeStr("removeSign");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionRepository.insertSelective(opinionRecord);

        log.info("减签成功: taskId={}, targetUserId={}", taskId, targetUserId);
    }

    /**
     * 减签 - 移除会签中的某个办理人
     * 对应 flowsvc 的 /process/removeSign
     */
    @Transactional(rollbackFor = Exception.class)
    public void removeSign(String taskId, String targetUserId, String userId) {
        removeSign(taskId, targetUserId, null, userId);
    }

    /**
     * 获取会签用户列表
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签用户列表
     */
    public List<String> getSignUsers(String instId, String stepId) {
        log.info("获取会签用户: instId={}, stepId={}", instId, stepId);
        return flowableEngineGateway.getSignUsers(instId, stepId);
    }

    /**
     * 获取会签进度
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 会签进度信息
     */
    public Map<String, Object> getSignProgress(String instId, String stepId) {
        log.info("获取会签进度: instId={}, stepId={}", instId, stepId);
        return flowableEngineGateway.getSignProgress(instId, stepId);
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
        log.info("添加临时会签人: taskId={}, targetUserId={}, userId={}, opinion={}",
                taskId, targetUserId, userId, opinion);

        // 开发时间：2026-09-11 — 操作人强制取登录态
        // 20261212-chenweihua：兜底判定收进 UserIds.firstPresent，拒绝文案留在本入口
        String operatorId = UserIds.firstPresent(taskSupportService.resolveLoginUserId(), userId);
        if (operatorId == null) {
            throw new WorkflowBusinessException("无法识别当前操作人");
        }

        // 验证任务存在
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        String assignee = null;
        try {
            assignee = flowableEngineGateway.findTaskAssignee(taskId);
        } catch (Exception ignore) {
            // 可能非 Flowable 任务 id
        }
        if (!taskSupportService.isAuthorizedTaskHandler(taskId, operatorId, assignee)
                && !org.flowengine.common.security.utils.SecurityUtils.isAdmin()) {
            throw new WorkflowBusinessException("无权添加临时会签人：当前用户不是该任务办理人");
        }

        // 检查目标用户是否已是会签人
        if (tempSignUserRepository.isTempSignUser(targetUserId, taskId)) {
            throw new WorkflowBusinessException("该用户已是临时会签人");
        }

        // 获取用户信息
        SysUser targetUser = sysUserRepository.findByUserId(Long.valueOf(targetUserId));
        if (targetUser == null) {
            throw new WorkflowBusinessException("目标用户不存在: " + targetUserId);
        }

        SysUser operatorUser;
        try {
            operatorUser = sysUserRepository.findByUserId(Long.valueOf(operatorId));
        } catch (Exception e) {
            operatorUser = null;
        }

        // 获取流程定义名称
        String stepName = task.getStepid();

        // 创建临时会签人记录
        String tempSignUserId = UUID.randomUUID().toString().replace("-", "");
        TempSignUser tempSignUser = new TempSignUser();
        tempSignUser.setTempSignUserId(tempSignUserId);
        tempSignUser.setInstId(task.getInstid());
        tempSignUser.setProcKey(task.getProcKey());
        tempSignUser.setStepId(task.getStepid());
        tempSignUser.setStepName(stepName);
        tempSignUser.setUserId(targetUserId);
        tempSignUser.setUserName(targetUser.getUserName());
        tempSignUser.setTaskId(null); // 临时会签人没有独立任务ID
        tempSignUser.setParentTaskId(taskId);
        tempSignUser.setAddUserId(operatorId);
        tempSignUser.setAddUserName(operatorUser != null ? operatorUser.getUserName() : operatorId);
        tempSignUser.setAddTime(LocalDateTime.now());
        tempSignUser.setDealStatus(0); // 待办理
        tempSignUser.setValidStatus(1); // 有效
        tempSignUser.setAffectFlow(0); // 不影响主流程
        tempSignUser.setDelFlag(0);
        tempSignUser.setCreateTime(LocalDateTime.now());
        tempSignUser.setUpdateTime(LocalDateTime.now());

        tempSignUserRepository.insert(tempSignUser);

        // 加签/临时经办人 = 给「当前进行中的步骤」增加一个经办人。
        // 原实现只写 fe_wf_temp_sign_user + Flowable candidate，而待办列表读的是
        // fe_wf_step_sign_user，被加签人根本看不到这条待办、也没有本步骤办理权限。
        // 这里补一条真实的经办人待办行（user_type=2），并同步「当前办理人」列。
        addPendingTempHandlerRow(task, targetUserId);

        // 在Flowable中为任务添加候选用户
        flowableEngineGateway.addCandidateUser(taskId, targetUserId);

        // 记录意见
        OpinionWrite opinionRecord = new OpinionWrite();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        taskSupportService.fillOpinionOperator(opinionRecord, operatorId);
        opinionRecord.setContent("添加临时会签人: " + targetUser.getUserName() +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("addTempSign");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionRepository.insertFullColumns(opinionRecord);

        // 记录操作日志
        taskSupportService.logTaskAction(task.getInstid(), taskId, operatorId, operatorUser != null ? operatorUser.getUserName() : operatorId,
                "addTempSign", "添加临时会签人: " + targetUser.getUserName(), null);

        log.info("添加临时会签人成功: tempSignUserId={}, targetUserId={}", tempSignUserId, targetUserId);
        return tempSignUserId;
    }

    /**
     * 为「被加签人」补一条本步骤的经办人待办（fe_wf_step_sign_user）。
     *
     * <p><b>为什么需要</b>：加签的业务语义是「给当前正在进行的步骤增加多一个经办人」。
     * 待办列表、办理权限、当前办理人三处都只认 fe_wf_step_sign_user；
     * 只写 fe_wf_temp_sign_user 的话，被加签人在列表上看不到这条待办，也无法办理。
     *
     * <p>细节：
     * <ul>
     *   <li>user_type=2（经办人），主办人仍是原办理人，不改变步骤主办；</li>
     *   <li>复用同一条 Flowable 任务（task_id 与原待办一致），办理时走同一 taskId；</li>
     *   <li>temp_status=1 标记「临时加签产生」，便于和步骤原有经办人区分；</li>
     *   <li>sort_no 排在本步骤现有行之后；已存在同人未办行时直接跳过（避免重复待办/唯一索引冲突）。</li>
     * </ul>
     *
     * @param task         当前待办行（提供 instId/stepId/taskId/procKey/版本信息）
     * @param targetUserId 被加签人
     */
    private void addPendingTempHandlerRow(StepSignUser task, String targetUserId) {
        String instId = task.getInstid();
        String stepId = task.getStepid();
        List<StepSignUser> rows = stepSignUserRepository.listByInstIdAndStepId(instId, stepId);
        List<StepSignUserRow> signRows = rows == null ? null
                : rows.stream().map(TaskSignService::toSignRow).toList();

        // 该用户在本步骤已有未办行 → 不需要再插（否则会同人重复待办）
        if (TaskSignRules.hasPendingRow(signRows, targetUserId)) {
            log.info("[加签] 该用户已是本步骤未办办理人，跳过插入待办: instId={}, stepId={}, userId={}",
                    instId, stepId, targetUserId);
            return;
        }

        StepSignUser pendingRow = new StepSignUser();
        pendingRow.setStepSignUserId(UUID.randomUUID().toString().replace("-", ""));
        pendingRow.setInstid(instId);
        pendingRow.setProcKey(task.getProcKey());
        pendingRow.setStepid(stepId);
        pendingRow.setUserId(targetUserId);
        pendingRow.setUserType(2);          // 2-经办人
        pendingRow.setSortNo(TaskSignRules.nextSortNo(rows == null ? null
                : rows.stream().map(StepSignUser::getSortNo).toList()));
        pendingRow.setDealStatus(0);         // 0-待办理
        pendingRow.setCreateTime(LocalDateTime.now());
        pendingRow.setShowStatus(1);
        pendingRow.setJumpStatus(0);
        pendingRow.setTempStatus(1);         // 临时加签产生
        pendingRow.setTransferStatus(0);
        pendingRow.setTaskId(task.getTaskId());
        pendingRow.setDelFlag(0);
        pendingRow.setProcVersion(task.getProcVersion());
        pendingRow.setModelId(task.getModelId());
        stepSignUserRepository.insertIgnore(pendingRow);

        // 同步 fe_wf_inst_step.deal_user（列表「当前办理人」取自这一列）
        stepInstanceRepository.updatePendingCurhandler(instId, stepId,
                String.join(",", TaskSignRules.pendingHandlerIds(signRows, targetUserId)));
    }

    /** 领域行 → 读侧轻量投影，供 TaskSignRules 纯规则使用（字段一一对应，无口径转换）。 */
    private static StepSignUserRow toSignRow(StepSignUser row) {
        return new StepSignUserRow(row.getUserId(), row.getUserType(), row.getDealStatus(), row.getTaskId());
    }

    public String addTempSignUserByInstStep(String instId, String stepId, String targetUserId, String userId, String opinion) {
        TaskSignRules.requireInstStep(instId, stepId);
        List<StepSignUser> tasks = stepSignUserRepository.listByInstIdAndStepId(instId, stepId);
        String taskId = TaskSignRules.pickCurrentTaskId(
                tasks.stream().map(TaskSignService::toSignRow).toList(), instId, stepId);
        return addTempSignUser(taskId, targetUserId, userId, opinion);
    }

    /**
     * 获取临时会签人列表
     *
     * <p>wfapi1 M3 批次：读侧收敛走端口，返回领域模型（23 字段与 PO 全等，
     * 门面 JSON 等价测试锁定）；分支判定与日志逐字保持。
     *
     * @param instId 流程实例ID
     * @param stepId 步骤ID
     * @return 临时会签人列表
     */
    public List<TempSignUser> getTempSignUsers(String instId, String stepId) {
        log.info("获取临时会签人: instId={}, stepId={}", instId, stepId);
        if (stepId != null && !stepId.isEmpty()) {
            return tempSignUserRepository.listByInstIdAndStepId(instId, stepId);
        }
        return tempSignUserRepository.listByInstId(instId);
    }

    /**
     * 获取用户的临时会签待办任务
     *
     * @param userId 用户ID
     * @return 待处理的临时会签任务列表
     */
    public List<TempSignUser> getPendingTempSignTasks(String userId) {
        log.info("获取临时会签待办: userId={}", userId);
        return tempSignUserRepository.listPendingByUserId(userId);
    }

    /**
     * 获取临时会签人数量统计
     *
     * @param userId 用户ID
     * @return 待处理数量
     */
    public long countPendingTempSignTasks(String userId) {
        return tempSignUserRepository.countPendingByUserId(userId);
    }

}