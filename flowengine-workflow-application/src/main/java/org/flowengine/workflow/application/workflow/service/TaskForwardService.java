package org.flowengine.workflow.application.workflow.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.*;
import org.flowengine.workflow.domain.model.instance.ForwardRecord;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ForwardRecordMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepSignUserMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ForwardRecordPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepSignUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 任务转发与转交记录。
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
public class TaskForwardService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(TaskForwardService.class);

    private final FlowableEngineService flowableEngineService;
    private final ForwardRecordMapper forwardRecordMapper;
    private final ForwardRecordRepository forwardRecordRepository;
    private final OpinionMapper opinionMapper;
    private final WorkflowStatsCounterService statsCounterService;
    private final StepSignUserMapper stepSignUserMapper;
    private final SysUserMapper sysUserMapper;
    private final TaskSupportService taskSupportService;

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
        log.info("转发任务: taskId={}, targetUserId={}, opinion={}, userId={}",
                taskId, targetUserId, opinion, userId);

        // 验证任务存在
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 20261018-安全加固：与 transferTask 同源问题——转发此前也只校验任务存在。
        // 转发会把任务 delegate 给目标用户，是权限变更动作，必须确认调用者确实持有该任务的办理权。
        String operatorId = resolveOperatorId(userId);
        if (!hasTaskHandlePermission(taskId, operatorId)) {
            log.warn("[TaskForwardService] 越权转发拦截: operator={}, taskId={}, target={}",
                    operatorId, taskId, targetUserId);
            throw new WorkflowBusinessException("无权转发该任务：当前用户不是办理人");
        }

        // 获取原处理人和流程Key
        String fromUserId = task.getUserId();
        String procKey = task.getProcKey();

        // 执行转发：使用 delegateTask 临时替代（委托给目标用户）
        // 注意：转发与委托的区别是转发会保留原办理人的权限记录
        flowableEngineService.delegateTask(taskId, targetUserId);

        // 记录转发意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("转发任务给: " + targetUserId +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("forward");
        opinionRecord.setCreateTime(java.time.LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        // 更新统计计数器：转发任务，原用户待办-1，新用户待办+1。
        // N3-03：Redis 计数挂到事务提交后，事务回滚不再泄漏计数。
        runAfterCommit(() -> statsCounterService.onTaskTransferred(fromUserId, targetUserId, procKey));

        log.info("转发任务成功: taskId={}, targetUserId={}", taskId, targetUserId);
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
        log.info("转发任务: taskId={}, targetUserId={}, userId={}, keepOriginal={}",
                taskId, targetUserId, userId, keepOriginalPermission);

        // 验证任务存在
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }

        // 20261018-安全加固：forwardTaskWithRecord 与 transferTask / forwardTask 同源，
        // 同样只校验任务存在。此处会写 forward_record 并（后续）delegate 任务，
        // 属于权限变更动作，必须确认调用者确实持有该任务的办理权。
        String operatorId = resolveOperatorId(userId);
        if (!hasTaskHandlePermission(taskId, operatorId)) {
            log.warn("[TaskForwardService] 越权转发拦截(withRecord): operator={}, taskId={}, target={}",
                    operatorId, taskId, targetUserId);
            throw new WorkflowBusinessException("无权转发该任务：当前用户不是办理人");
        }

        // 获取原办理人信息
        String fromUserId = task.getUserId();
        SysUserPO fromUser = sysUserMapper.selectByUserId(Long.valueOf(fromUserId));
        SysUserPO toUser = sysUserMapper.selectByUserId(Long.valueOf(targetUserId));
        SysUserPO operatorUser = sysUserMapper.selectByUserId(Long.valueOf(userId));

        if (toUser == null) {
            throw new WorkflowBusinessException("目标用户不存在: " + targetUserId);
        }

        // 创建转发记录
        String forwardRecordId = UUID.randomUUID().toString().replace("-", "");
        ForwardRecordPO forwardRecord = new ForwardRecordPO();
        forwardRecord.setForwardRecordId(forwardRecordId);
        forwardRecord.setInstId(task.getInstid());
        forwardRecord.setProcKey(task.getProcKey());
        forwardRecord.setStepId(task.getStepid());
        forwardRecord.setStepName(task.getStepid()); // 步骤名称
        forwardRecord.setTaskId(taskId);
        forwardRecord.setFromUserId(fromUserId);
        forwardRecord.setFromUserName(fromUser != null ? fromUser.getUserName() : fromUserId);
        forwardRecord.setFromDeptName(null); // 可从用户服务获取
        forwardRecord.setToUserId(targetUserId);
        forwardRecord.setToUserName(toUser.getUserName());
        forwardRecord.setToDeptName(null);
        forwardRecord.setForwardUserId(userId);
        forwardRecord.setForwardUserName(operatorUser != null ? operatorUser.getUserName() : userId);
        forwardRecord.setForwardTime(LocalDateTime.now());
        forwardRecord.setForwardOpinion(opinion);
        forwardRecord.setForwardStatus(0); // 待处理
        forwardRecord.setKeepOriginalPermission(keepOriginalPermission ? 1 : 0);
        forwardRecord.setOriginalCanHandle(keepOriginalPermission ? 1 : 0);
        forwardRecord.setNewTaskId(null);
        forwardRecord.setForwardLevel(1);
        forwardRecord.setParentForwardId(null);
        forwardRecord.setNotifyStatus(keepOriginalPermission ? 2 : 1); // 保留权限时通知双方
        forwardRecord.setDelFlag(0);
        forwardRecord.setCreateTime(LocalDateTime.now());
        forwardRecord.setUpdateTime(LocalDateTime.now());

        forwardRecordMapper.insert(forwardRecord);

        // 在Flowable中执行转发：为目标用户创建任务
        // 通过委托方式实现，委托后原任务会被目标用户处理
        flowableEngineService.delegateTask(taskId, targetUserId);

        // 如果保留原办理人权限，需要将原办理人添加为候选用户
        if (keepOriginalPermission) {
            flowableEngineService.addCandidateUser(taskId, fromUserId);
        }

        // 记录意见
        OpinionPO opinionRecord = new OpinionPO();
        opinionRecord.setInstId(task.getInstid());
        opinionRecord.setStepId(task.getStepid());
        opinionRecord.setUserId(userId);
        opinionRecord.setContent("转发任务给: " + toUser.getUserName() +
                "，" + (keepOriginalPermission ? "原办理人保留权限" : "原办理人不再有权限") +
                (opinion != null ? "，" + opinion : ""));
        opinionRecord.setOpinionTypeStr("forward");
        opinionRecord.setCreateTime(LocalDateTime.now());
        opinionMapper.insert(opinionRecord);

        // 记录操作日志
        taskSupportService.logTaskAction(task.getInstid(), taskId, userId,
                operatorUser != null ? operatorUser.getUserName() : userId,
                "forward", "转发任务给: " + toUser.getUserName(), null);

        // 更新统计（N3-03：挂到事务提交后，回滚不泄漏计数）
        if (keepOriginalPermission) {
            // 保留权限时：目标用户待办+1，原用户不变
            runAfterCommit(() -> statsCounterService.onTaskAssigned(targetUserId, task.getProcKey()));
        } else {
            // 不保留权限时：目标用户待办+1，原用户待办-1
            runAfterCommit(() -> statsCounterService.onTaskTransferred(fromUserId, targetUserId, task.getProcKey()));
        }

        log.info("转发任务成功: forwardRecordId={}, targetUserId={}", forwardRecordId, targetUserId);
        return forwardRecordId;
    }

    /**
     * 转发任务（默认保留原办理人权限）
     */
    public String forwardTaskWithRecord(String taskId, String targetUserId, String opinion, String userId) {
        return forwardTaskWithRecord(taskId, targetUserId, opinion, userId, true);
    }

    /**
     * 获取转发记录列表
     *
     * @param instId 流程实例ID
     * @return 转发记录列表
     */
    public List<ForwardRecord> getForwardRecords(String instId) {
        log.info("获取转发记录: instId={}", instId);
        return forwardRecordRepository.getForwardRecords(instId);
    }

    /**
     * 获取任务的所有转发记录
     *
     * @param taskId 任务ID
     * @return 转发记录列表
     */
    public List<ForwardRecord> getForwardRecordsByTaskId(String taskId) {
        log.info("获取任务转发记录: taskId={}", taskId);
        return forwardRecordRepository.getForwardRecordsByTaskId(taskId);
    }

    /**
     * 获取用户作为原办理人的转发任务（保留权限的）
     *
     * @param userId 用户ID
     * @return 转发记录列表
     */
    public List<ForwardRecord> getForwardRecordsAsOriginal(String userId) {
        log.info("获取原办理人转发记录: userId={}", userId);
        return forwardRecordRepository.getForwardRecordsAsOriginal(userId);
    }

    /**
     * 获取用户作为转发目标的待处理任务
     *
     * @param userId 用户ID
     * @return 待处理转发记录列表
     */
    public List<ForwardRecord> getPendingForwardTasks(String userId) {
        log.info("获取待处理转发任务: userId={}", userId);
        return forwardRecordRepository.getPendingForwardTasks(userId);
    }

    /**
     * 检查用户是否有任务办理权限（包括原办理人和转发目标）
     *
     * @param taskId 任务ID
     * @param userId 用户ID
     * @return 是否有权限
     */
    public boolean hasTaskHandlePermission(String taskId, String userId) {
        // 检查是否是转发目标
        if (forwardRecordMapper.isForwardTarget(userId, taskId)) {
            return true;
        }
        // 检查是否是原办理人（保留权限的）
        if (forwardRecordMapper.hasOriginalPermission(userId, taskId)) {
            return true;
        }
        // 检查是否是任务的直接办理人
        StepSignUserPO task = stepSignUserMapper.selectByTaskId(taskId);
        if (task != null && userId.equals(task.getUserId())) {
            return true;
        }
        return false;
    }

    /**
     * 转派任务
     * 对应 flowsvc 的 /process/transferTask
     */
    @Transactional(rollbackFor = Exception.class)
    public void transferTask(String taskId, String targetUserId, String userId) {
        log.info("转派任务: taskId={}, targetUserId={}, userId={}", taskId, targetUserId, userId);

        // 20261018-安全加固：此前方法体只有上面这行日志 + 一行无校验的引擎调用，
        // 任意登录用户可把他人 taskId 转派到自己名下再自批完成审批。
        // 这里复用本类既有的 hasTaskHandlePermission（转发目标 / 原办理人保留权限 / 直接办理人），
        // 不再新增第四套判定逻辑——该方法此前已定义但从未被转派/转发路径调用。
        String operatorId = resolveOperatorId(userId);
        if (!hasTaskHandlePermission(taskId, operatorId)) {
            log.warn("[TaskForwardService] 越权转派拦截: operator={}, taskId={}, target={}",
                    operatorId, taskId, targetUserId);
            throw new WorkflowBusinessException("无权转派该任务：当前用户不是办理人");
        }

        // 转派: 将任务从当前办理人转移给其他人
        flowableEngineService.transferTask(taskId, targetUserId);
    }

    /**
     * 解析当前操作人：登录态优先，调用方传入值仅作无登录态时的兜底。
     *
     * <p>20261018-安全加固：控制层的 {@code userId} 是 {@code @RequestParam}，可被调用方任意伪造。
     * 因此凡涉及「改变任务归属」的操作，一律以登录态为准，避免顶包。</p>
     *
     * @param passedUserId 调用方传入的操作人
     * @return 操作人ID
     * @throws WorkflowBusinessException 登录态与传入值都取不到时拒绝操作（fail-closed）
     */
    private String resolveOperatorId(String passedUserId) {
        String operatorId = taskSupportService.resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank()) {
            operatorId = passedUserId;
        }
        if (operatorId == null || operatorId.isBlank()) {
            log.warn("[TaskForwardService] 操作拦截：无法识别当前操作人");
            throw new WorkflowBusinessException("无法识别当前操作人，禁止操作");
        }
        return operatorId;
    }

    /**
     * N3-03：把 Redis 统计计数变更挂到数据库事务提交之后执行。
     * <p>Redis 操作不受 DB 事务管辖，提交前直接 incr/decr，事务回滚后计数已变更且无反向补偿，
     * 会造成待办/已办计数永久偏差。无活动事务（批量自调用、测试直调）时同步执行，行为不变。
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
                    // 已提交事务不能被此处异常回滚，只留痕
                    log.error("[统计计数] 事务提交后的计数更新失败: err={}", e.getMessage(), e);
                }
            }
        });
    }

}
