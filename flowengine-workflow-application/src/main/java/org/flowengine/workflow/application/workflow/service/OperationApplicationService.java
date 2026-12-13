package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.opinion.Opinion;
import org.flowengine.workflow.domain.model.user.StepSignUser;
import org.flowengine.workflow.domain.repository.OpinionRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 兼容层聚合的流程操作（退回、催办、加签、转交、审批历史），供旧版 /process/* 调用。
 */
@Service
@RequiredArgsConstructor
public class OperationApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OperationApplicationService.class);

    private final TaskApplicationService taskApplicationService;
    private final SendMsgApplicationService sendMsgApplicationService;
    private final StepSignUserRepository stepSignUserRepository;
    // 第十五批：审批历史读取收敛到 OpinionRepository#findByInstId
    // （SQL 同 OpinionMapper.selectByInstId，出参 Opinion 字段集与 PO 全等，toLegacyOpinion 取值不变）。
    private final OpinionRepository opinionRepository;

    /**
     * 退回上一步（与oa-jees…系统 backPrevStep 对齐）
     */
    @Transactional(rollbackFor = Exception.class)
    public void backToPrevious(String taskId, Long userId, String opinion, String opinionType) {
        taskApplicationService.rejectTask(taskId, opinion, String.valueOf(userId));
    }

    /**
     * 催办：向当前任务关联步骤上的待办人发送催办消息
     */
    public void urge(String taskId, String instId, Long userId, String opinion) {
        String stepId = null;
        List<String> targetUserIds = List.of();
        if (taskId != null && !taskId.isEmpty()) {
            StepSignUser t = stepSignUserRepository.findByTaskId(taskId);
            if (t != null) {
                final String currentStepId = t.getStepid();
                stepId = currentStepId;
                List<String> pending = stepSignUserRepository.listByInstId(t.getInstid()).stream()
                        .filter(u -> u.getStepid() != null && u.getStepid().equals(currentStepId))
                        .filter(u -> Integer.valueOf(0).equals(u.getDealStatus()))
                        .map(u -> u.getUserId())
                        .distinct()
                        .collect(Collectors.toList());
                targetUserIds = pending;
            }
        }
        if (targetUserIds.isEmpty() && instId != null) {
            targetUserIds = stepSignUserRepository.listByInstId(instId).stream()
                    .filter(u -> Integer.valueOf(0).equals(u.getDealStatus()))
                    .map(StepSignUser::getUserId)
                    .distinct()
                    .collect(Collectors.toList());
        }
        if (targetUserIds.isEmpty()) {
            log.warn("[urge] 未找到待催办人 instId={}, taskId={}", instId, taskId);
            return;
        }
        sendMsgApplicationService.sendUrgeMsg(instId, stepId, targetUserIds,
                opinion != null ? opinion : "请尽快处理", String.valueOf(userId));
    }

    /**
     * 加签：将第一个办理人作为加签对象（旧接口多指会签前加人）
     */
    @Transactional(rollbackFor = Exception.class)
    public void sign(String taskId, List<Long> assigneeIds, String signType, Long userId, String opinion) {
        if (assigneeIds == null || assigneeIds.isEmpty()) {
            throw new WorkflowBusinessException("加签人员不能为空");
        }
        StepSignUser task = stepSignUserRepository.findByTaskId(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在: " + taskId);
        }
        String target = String.valueOf(assigneeIds.get(0));
        String st = signType != null && signType.contains("seq") ? "sequential" : "parallel";
        taskApplicationService.addSign(task.getInstid(), task.getStepid(), target, st, String.valueOf(userId));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delegate(String taskId, Long targetUserId, Long userId, String opinion) {
        taskApplicationService.delegateTask(taskId, String.valueOf(targetUserId), String.valueOf(userId));
    }

    /**
     * 审批历史（意见列表）
     */
    public List<Map<String, Object>> getApprovalHistory(String instId) {
        List<Opinion> list = opinionRepository.findByInstId(instId);
        return list.stream().map(this::toLegacyOpinion).collect(Collectors.toList());
    }

    private Map<String, Object> toLegacyOpinion(Opinion o) {
        Map<String, Object> m = new HashMap<>();
        m.put("opinionId", o.getOpinionId());
        m.put("instId", o.getInstId());
        m.put("stepId", o.getStepId());
        m.put("content", o.getContent());
        m.put("opinionType", o.getOpinionType());
        m.put("userId", o.getUserId());
        m.put("createTime", o.getCreateTime() != null ? o.getCreateTime().toString() : null);
        return m;
    }
}
