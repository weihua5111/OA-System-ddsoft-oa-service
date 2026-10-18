package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 自由流程应用服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FreeFlowApplicationService {

    private final FlowableEngineGateway flowableEngineGateway;
    private final InstInfoRepository instInfoRepository;
    // 20261016-chenweihua：自由流结束/取消时冻结运行时快照
    private final ProcessInstanceSnapshotService processInstanceSnapshotService;
    // 20261017-R2B(R2-042)：办理人归属校验 / 登录态解析
    private final TaskSupportService taskSupportService;
    private final FlowableEngineService flowableEngineService;

    public List<Map<String, Object>> getFreeFlowList(String status) {
        log.info("获取自由流程列表: status={}", status);
        List<InstInfo> list = instInfoRepository.findAll(0, 200);
        List<Map<String, Object>> result = new ArrayList<>();
        for (InstInfo po : list) {
            if (!"freeflow".equalsIgnoreCase(po.getBusinessType())) {
                continue;
            }
            String mappedStatus = mapStatus(po.getStatus());
            if (status != null && !status.isBlank() && !status.equalsIgnoreCase(mappedStatus)) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", po.getProcId());
            item.put("definitionId", po.getProcKey());
            item.put("name", po.getProcessName() != null ? po.getProcessName() : po.getName());
            item.put("status", mappedStatus);
            item.put("createTime", po.getCreateTime());
            result.add(item);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public String applyFreeFlow(Map<String, Object> params) {
        String definitionId = toStr(params.get("definitionId"));
        String title = toStr(params.get("title"));
        String urgency = defaultStr(toStr(params.get("urgency")), "general");
        String reason = toStr(params.get("reason"));
        String targetUserId = toStr(params.get("targetUserId"));
        String targetUserName = toStr(params.get("targetUserName"));
        String userId = toStr(params.get("userId"));

        // 兼容旧前端：部分页面仅传 targetUserName 未传 targetUserId，
        // 此处回退为 name 值，保证流程仍可发起，后续再由用户中心做强约束。
        if ((targetUserId == null || targetUserId.isBlank()) && targetUserName != null && !targetUserName.isBlank()) {
            targetUserId = targetUserName;
        }

        // 兼容旧前端：userId 常由后端会话推导，前端不显式传递。
        // 在迁移阶段先给出稳定兜底，避免因入参差异导致“完全不可发起”。
        if (userId == null || userId.isBlank()) {
            userId = "system";
        }

        if (definitionId == null) {
            throw new WorkflowBusinessException("流程定义ID不能为空");
        }
        if (title == null) {
            throw new WorkflowBusinessException("申请标题不能为空");
        }
        if (targetUserId == null) {
            throw new WorkflowBusinessException("目标处理人不能为空");
        }
        if (userId == null) {
            throw new WorkflowBusinessException("发起人不能为空");
        }

        // P2-7：原实现用 "INST_" + System.currentTimeMillis()，同毫秒内并发发起会生成同一个 instId，
        // 两条流程实例互相串号（后写的覆盖先写的、待办与附件挂错实例）。改用 UUID 生成，与项目
        // 其它位置（如 FormMacroApplicationService 的 MACRO_ 前缀）保持一致的命名习惯。
        String idSuffix = UUID.randomUUID().toString().replace("-", "");
        String instId = "INST_" + idSuffix;
        InstInfo instInfo = new InstInfo();
        instInfo.setInstId(instId);
        instInfo.setName(title);
        instInfo.setProcessName(title);
        instInfo.setUrgency(urgency);
        instInfo.setStarter(userId);
        instInfo.setStatus(1);
        instInfo.setDeleteStatus(0);
        instInfo.setStartime(LocalDateTime.now());
        instInfo.setCreateTime(LocalDateTime.now());
        instInfo.setUpdateTime(LocalDateTime.now());
        instInfo.setProcId(definitionId);
        instInfo.setProcKey(definitionId);
        instInfo.setBusinessType("freeflow");
        // 20260801-修复：fe_wf_inst_info.num 是 NOT NULL，必须赋值
        instInfo.setNum("NUM" + idSuffix.substring(0, 16));
        // 约束说明：当前库表没有独立自由流程扩展字段，这里把补充信息落到 businessKey，
        // 保证不改表结构也能还原“申请原因+目标办理人”。
        instInfo.setBusinessKey(buildBusinessKey(reason, targetUserId, targetUserName));

        instInfoRepository.insert(instInfo);

        Map<String, Object> variables = new HashMap<>();
        variables.put("title", title);
        variables.put("reason", reason);
        variables.put("targetUserId", targetUserId);
        variables.put("targetUserName", targetUserName);
        variables.put("starter", userId);
        variables.put("urgency", urgency);

        flowableEngineGateway.startProcessInstance(definitionId, instId, variables);
        log.info("申请自由流程成功: instId={}", instId);
        return instId;
    }

    @Transactional(rollbackFor = Exception.class)
    public void approveFreeFlow(Map<String, Object> params) {
        String instId = toStr(params.get("instId"));
        String taskId = toStr(params.get("taskId"));
        String opinion = toStr(params.get("opinion"));
        String approvalResult = defaultStr(toStr(params.get("approvalResult")), "pass");

        if (instId == null) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (taskId == null) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }

        InstInfo instInfo = instInfoRepository.findByInstId(instId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        if (!"freeflow".equalsIgnoreCase(instInfo.getBusinessType())) {
            throw new WorkflowBusinessException("当前实例不是自由流程");
        }
        if (!Objects.equals(instInfo.getDeleteStatus(), 0) || !Objects.equals(instInfo.getStatus(), 1)) {
            throw new WorkflowBusinessException("当前流程状态不允许审批");
        }

        // 20261017-R2B(R2-042)：审批前校验当前登录人是否为该任务办理人，防越权审批他人自由流程
        String operatorId = taskSupportService.resolveLoginUserId();
        if (operatorId == null || operatorId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前操作人，禁止审批");
        }
        org.flowable.task.api.Task task = flowableEngineService.getTaskById(taskId);
        if (task == null) {
            throw new WorkflowBusinessException("任务不存在或已完成: " + taskId);
        }
        if (!taskSupportService.isAuthorizedTaskHandler(taskId, operatorId, task.getAssignee())) {
            log.warn("[FreeFlow] 越权审批拦截: operator={}, taskId={}, assignee={}",
                    operatorId, taskId, task.getAssignee());
            throw new WorkflowBusinessException("无权审批该任务：当前用户不是办理人");
        }

        Map<String, Object> variables = new HashMap<>();
        variables.put("opinion", opinion);
        variables.put("approvalResult", approvalResult);
        flowableEngineGateway.completeTask(taskId, variables);

        if ("pass".equalsIgnoreCase(approvalResult) || "agree".equalsIgnoreCase(approvalResult)) {
            instInfoRepository.updateStatus(instId, 3);
            // 20261016-chenweihua：自由流审批同样要走结束快照，否则这条结束路径没有溯源数据
            processInstanceSnapshotService.persistEndSnapshot(instId);
        } else if ("reject".equalsIgnoreCase(approvalResult) || "disagree".equalsIgnoreCase(approvalResult)) {
            instInfoRepository.updateStatus(instId, 9);
            processInstanceSnapshotService.persistEndSnapshot(instId);
        }

        log.info("审批自由流程成功: instId={}, taskId={}", instId, taskId);
    }

    public List<Map<String, Object>> getFreeFlowApplyList(String userId, int page, int size) {
        // 20261017-R2B(R2-042)：忽略客户端传入 userId，统一取登录态，防读取他人申请记录
        String currentUserId = taskSupportService.resolveLoginUserId();
        if (currentUserId == null || currentUserId.isBlank()) {
            throw new WorkflowBusinessException("无法识别当前用户");
        }
        userId = currentUserId;
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, size);
        int offset = (safePage - 1) * safeSize;

        List<InstInfo> list = instInfoRepository.findByStarter(userId, offset, safeSize);
        List<Map<String, Object>> result = new ArrayList<>();
        for (InstInfo po : list) {
            if (!"freeflow".equalsIgnoreCase(po.getBusinessType())) {
                continue;
            }
            result.add(toApplyItem(po));
        }
        return result;
    }

    public Map<String, Object> getFreeFlowDetail(String instId) {
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        if (!"freeflow".equalsIgnoreCase(po.getBusinessType())) {
            throw new WorkflowBusinessException("当前实例不是自由流程");
        }

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("instId", po.getInstId());
        detail.put("definitionId", po.getProcId());
        detail.put("definitionName", po.getProcessName());
        detail.put("title", po.getName());
        detail.put("urgency", po.getUrgency());
        detail.put("status", mapStatus(po.getStatus()));
        detail.put("currentStepName", po.getCurrentStepName());
        detail.put("createTime", po.getCreateTime());
        detail.put("businessMeta", parseBusinessMeta(po.getBusinessKey()));
        detail.put("historyTimeline", flowableEngineGateway.getHistoricTaskTimeline(instId));
        detail.put("runningTimeline", flowableEngineGateway.getRunningTaskTimeline(instId));
        return detail;
    }

    @Transactional(rollbackFor = Exception.class)
    public void cancelFreeFlow(String instId, String reason) {
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        InstInfo po = instInfoRepository.findByInstId(instId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("流程实例不存在");
        }
        if (!"freeflow".equalsIgnoreCase(po.getBusinessType())) {
            throw new WorkflowBusinessException("当前实例不是自由流程");
        }
        if (!Objects.equals(po.getDeleteStatus(), 0) || (!Objects.equals(po.getStatus(), 1) && !Objects.equals(po.getStatus(), 2))) {
            throw new WorkflowBusinessException("当前流程状态不允许取消");
        }

        // 20261017-R2B(R2-042)：仅发起人或管理员可取消，不信任客户端传入身份
        String operatorId = taskSupportService.resolveLoginUserId();
        boolean isStarter = operatorId != null && normalizedUserIdEquals(operatorId, po.getStarter());
        if (!SecurityUtils.isAdmin() && !isStarter) {
            throw new WorkflowBusinessException("仅流程发起人可取消");
        }

        instInfoRepository.updateStatus(instId, 4);
        // 20261016-chenweihua：取消也是终态，同样冻结运行时快照。
        // 必须在 updateByInstId 之前调——那一步会把整个 po 回写，
        // 顺序颠倒会让快照写进去的字段被随后的整体更新覆盖掉。
        processInstanceSnapshotService.persistEndSnapshot(instId);
        po.setBusinessKey(buildBusinessKey(reason, null, null));
        po.setUpdateTime(LocalDateTime.now());
        instInfoRepository.updateByInstId(po);
        flowableEngineGateway.deleteProcessInstance(instId, reason == null ? "cancel freeflow" : reason);
    }

    /**
     * 20261017-R2B(R2-042)：比较两个用户 ID，忽略 userType: 前缀差异。
     */
    private static boolean normalizedUserIdEquals(String a, String b) {
        return stripUserId(a).equals(stripUserId(b));
    }

    private static String stripUserId(String value) {
        if (value == null) {
            return "";
        }
        String pure = value.trim();
        int idx = pure.lastIndexOf(':');
        if (idx >= 0 && idx < pure.length() - 1) {
            pure = pure.substring(idx + 1);
        }
        return pure;
    }

    private Map<String, Object> toApplyItem(InstInfo po) {        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", po.getId());
        item.put("instId", po.getInstId());
        item.put("definitionId", po.getProcId());
        item.put("definitionName", po.getProcessName());
        item.put("title", po.getName());
        item.put("urgency", po.getUrgency());
        item.put("status", mapStatus(po.getStatus()));
        item.put("currentStepName", po.getCurrentStepName());
        item.put("createTime", po.getCreateTime());
        return item;
    }

    private Map<String, Object> parseBusinessMeta(String businessKey) {
        Map<String, Object> result = new LinkedHashMap<>();
        if (businessKey == null || businessKey.isBlank()) {
            return result;
        }
        String[] pairs = businessKey.split(";");
        for (String pair : pairs) {
            int index = pair.indexOf('=');
            if (index <= 0 || index >= pair.length() - 1) {
                continue;
            }
            result.put(pair.substring(0, index), pair.substring(index + 1));
        }
        return result;
    }

    private String buildBusinessKey(String reason, String targetUserId, String targetUserName) {
        return String.format("reason=%s;targetUserId=%s;targetUserName=%s",
                defaultStr(reason, ""), defaultStr(targetUserId, ""), defaultStr(targetUserName, ""));
    }

    private String mapStatus(Integer status) {
        if (status == null) {
            return "unknown";
        }
        return switch (status) {
            case 1, 2 -> "running";
            case 3 -> "finished";
            case 4 -> "cancelled";
            case 9 -> "rejected";
            default -> "unknown";
        };
    }

    private String toStr(Object value) {
        if (value == null) {
            return null;
        }
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    private String defaultStr(String value, String defaultValue) {
        return value == null ? defaultValue : value;
    }
}
