package org.flowengine.workflow.web.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.dto.ExternalApplyDTO;
import org.flowengine.workflow.application.workflow.dto.ExternalStartDTO;
import org.flowengine.workflow.application.workflow.dto.TaskActionDTO;
import org.flowengine.workflow.application.workflow.dto.UrgeProcessDTO;
import org.flowengine.workflow.application.workflow.service.AttachmentService;
import org.flowengine.workflow.application.workflow.service.ExternalUseService;
import org.flowengine.workflow.application.workflow.service.ProcessOperationService;
import org.flowengine.workflow.application.workflow.service.TaskApplicationService;
import org.flowengine.workflow.application.workflow.service.WorkflowUrgeApplicationService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.OpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.OpinionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/flow/external")
@Tag(name = "外部系统使用(旧接口)", description = "兼容 flowsvc 的外部系统访问接口")
public class ExternalUseLegacyController {

    private final ExternalUseService externalUseService;
    private final FlowableEngineService flowableEngineService;
    private final TaskApplicationService taskApplicationService;
    private final ProcessOperationService processOperationService;
    private final AttachmentService attachmentService;
    private final WorkflowUrgeApplicationService workflowUrgeApplicationService;
    private final OpinionMapper opinionMapper;
    private final InstUrgeMapper instUrgeMapper;
    private final WfSubscribeMapper wfSubscribeMapper;

    @GetMapping("/use/getApplyStep")
    @Operation(summary = "获取申请步骤", description = "获取外部使用的流程申请步骤信息")
    public R<ExternalApplyDTO> getApplyStep(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("外部获取申请步骤: procId={}", procId);
        // 对齐说明：补充旧端同类接口的必填校验，避免空流程ID返回伪成功。
        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }
        return R.ok(externalUseService.getApplyStep(procId));
    }

    @PostMapping("/use/startProcess")
    @Operation(summary = "启动流程", description = "外部系统启动流程实例")
    public R<Map<String, Object>> startProcess(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "登录名") @RequestParam(required = false) String loginName,
            @Parameter(description = "标题") @RequestParam(required = false) String title,
            @Parameter(description = "业务Key") @RequestParam(required = false) String businessKey) {
        log.info("外部启动流程: procId={}, loginName={}, title={}", procId, loginName, title);

        // 对齐说明：对齐旧端 /start 的必填校验与错误边界，空流程ID直接失败。
        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }

        ExternalStartDTO dto = new ExternalStartDTO();
        dto.setProcId(procId);
        dto.setLoginName(loginName);
        dto.setTitle(title);
        dto.setBusinessKey(businessKey);

        return R.ok(externalUseService.startProcess(dto));
    }

    @PostMapping("/use/submitForm")
    @Operation(summary = "提交表单", description = "外部系统提交表单数据")
    public R<Map<String, Object>> submitForm(@Validated @RequestBody ExternalStartDTO dto) {
        log.info("外部提交表单: procId={}, businessKey={}", dto.getProcId(), dto.getBusinessKey());
        // 对齐说明：补充旧端 submitForm 的流程ID边界校验，避免空流程ID进入后续链路。
        if (dto.getProcId() == null || dto.getProcId().isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }
        return R.ok(externalUseService.submitForm(dto));
    }

    @GetMapping("/use/queryInst")
    @Operation(summary = "查询流程实例", description = "外部系统查询流程实例信息")
    public R<Map<String, Object>> queryInst(
            @Parameter(description = "APIKey") @RequestParam(required = false) String apiKey,
            @Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("外部查询流程实例: instId={}", instId);
        // 对齐说明：统一空值校验与返回字段口径，兼容旧端弱鉴权场景。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        Map<String, Object> raw;
        if (apiKey == null || apiKey.isBlank()) {
            raw = externalUseService.queryInstWithoutApiKey(instId);
        } else {
            raw = externalUseService.queryInst(apiKey, instId);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instId", raw.get("instId"));
        result.put("procId", raw.get("procId"));
        result.put("businessKey", raw.get("businessKey"));
        result.put("status", raw.get("status"));
        result.put("startUserId", raw.get("startUserId"));
        result.put("startTime", raw.get("startTime"));
        result.put("endTime", raw.get("endTime"));
        result.put("currentStepName", raw.get("currentStepName"));
        return R.ok(result);
    }

    @GetMapping("/use/queryInstList")
    @Operation(summary = "查询流程实例列表", description = "外部系统查询流程实例列表")
    public R<List<Map<String, Object>>> queryInstList(
            @Parameter(description = "APIKey") @RequestParam(required = false) String apiKey,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "页码") @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "20") int size) {
        log.info("外部查询流程实例列表: procId={}", procId);
        // 对齐说明：补齐分页边界校验并统一返回字段，避免旧端在非法分页参数时出现语义漂移。
        if (page < 0) {
            throw new WorkflowBusinessException("页码不能小于0");
        }
        if (size <= 0) {
            throw new WorkflowBusinessException("每页数量必须大于0");
        }
        List<Map<String, Object>> raw;
        if (apiKey == null || apiKey.isBlank()) {
            raw = externalUseService.queryInstListWithoutApiKey(procId, page, size);
        } else {
            raw = externalUseService.queryInstList(apiKey, procId, page, size);
        }
        List<Map<String, Object>> result = raw.stream().map(item -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("instId", item.get("instId"));
            m.put("procId", item.get("procId"));
            m.put("businessKey", item.get("businessKey"));
            m.put("status", item.get("status"));
            m.put("startUserId", item.get("startUserId"));
            m.put("startTime", item.get("startTime"));
            m.put("endTime", item.get("endTime"));
            m.put("currentStepName", item.get("currentStepName"));
            return m;
        }).toList();
        return R.ok(result);
    }

    @GetMapping("/use/getSteps")
    @Operation(summary = "获取流程步骤", description = "获取流程的所有步骤信息")
    public R<Map<String, Object>> getSteps(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程步骤: instId={}", instId);
        // 对齐说明：补充 instId 必填与实例存在性校验，并返回步骤集合+历史+首步骤表单关系以贴近旧语义。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        Map<String, Object> inst = externalUseService.queryInstWithoutApiKey(instId);

        Map<String, Object> result = new HashMap<>();
        result.put("instId", instId);
        result.put("steps", flowableEngineService.getPendingTasksByInstanceId(instId));
        result.put("history", flowableEngineService.getHistoricTaskTimeline(instId));

        Object procIdObj = inst.get("procId");
        if (procIdObj != null && !String.valueOf(procIdObj).isBlank()) {
            ExternalApplyDTO apply = externalUseService.getApplyStep(String.valueOf(procIdObj));
            Map<String, Object> firstStepForm = new HashMap<>();
            firstStepForm.put("stepId", apply.getFirstStepId());
            firstStepForm.put("formId", apply.getFormKey());
            firstStepForm.put("formVersion", "");
            result.put("firstStepForm", firstStepForm);
        } else {
            result.put("firstStepForm", Map.of("stepId", "", "formId", "", "formVersion", ""));
        }
        return R.ok(result);
    }

    @PostMapping("/use/submit")
    @Operation(summary = "提交流程", description = "外部系统提交流程")
    public R<Map<String, Object>> submit(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "审批意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "下一处理人") @RequestParam(required = false) String nextAssignee) {
        log.info("外部提交流程: instId={}, stepId={}", instId, stepId);
        // 对齐说明：优先按 stepId 精确定位待办任务；未传 stepId 时再回退到首个待办，避免旧端多步骤场景误提交流程。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        List<Map<String, Object>> tasks = flowableEngineService.getPendingTasksByInstanceId(instId);
        if (tasks.isEmpty()) {
            throw new WorkflowBusinessException("流程任务不存在或已被处理");
        }

        Map<String, Object> targetTask = null;
        if (stepId != null && !stepId.isBlank()) {
            for (Map<String, Object> task : tasks) {
                Object taskStepId = task.get("stepId");
                if (taskStepId != null && stepId.equals(String.valueOf(taskStepId))) {
                    targetTask = task;
                    break;
                }
            }
            if (targetTask == null) {
                throw new WorkflowBusinessException("指定步骤不存在或不可办理");
            }
        } else {
            targetTask = tasks.get(0);
        }

        String taskId = String.valueOf(targetTask.get("taskId"));
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(taskId);
        dto.setUserId(nextAssignee);
        dto.setActionType("submit");
        dto.setOpinion(opinion);
        dto.setApprovalResult(1);
        taskApplicationService.completeTask(taskId, dto);

        Map<String, Object> result = new LinkedHashMap<>();
        // 对齐说明：固定返回字段顺序，保证旧端按 key 顺序反序列化场景稳定。
        result.put("success", true);
        result.put("instId", instId);
        result.put("taskId", taskId);
        result.put("stepId", targetTask.get("stepId"));
        result.put("action", "submit");
        return R.ok(result);
    }

    @PostMapping("/use/withdraw")
    @Operation(summary = "撤回流程", description = "外部系统撤回流程")
    public R<Map<String, Object>> withdraw(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "发起人ID") @RequestParam(required = false) String userId,
            @Parameter(description = "撤回原因") @RequestParam(required = false) String reason) {
        log.info("外部撤回流程: instId={}, userId={}", instId, userId);
        // 对齐说明：撤回前补齐发起人/状态边界校验并细化异常语义，避免“非发起人撤回”或“已结束实例撤回”误成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }

        Map<String, Object> inst = externalUseService.queryInstWithoutApiKey(instId);
        Object statusObj = inst.get("status");
        if (statusObj != null && "completed".equalsIgnoreCase(String.valueOf(statusObj))) {
            throw new WorkflowBusinessException("流程已结束，不允许撤回");
        }

        Object startUserIdObj = inst.get("startUserId");
        String startUserId = startUserIdObj == null ? "" : String.valueOf(startUserIdObj);
        if (userId != null && !userId.isBlank() && !startUserId.isBlank() && !userId.equals(startUserId)) {
            throw new WorkflowBusinessException("仅流程发起人可撤回");
        }

        flowableEngineService.withdrawProcess(instId, userId, reason);
        return okSimple(instId, "withdraw");
    }

    @GetMapping("/use/getHistory")
    @Operation(summary = "获取流程历史", description = "获取流程的处理历史记录")
    public R<List<Map<String, Object>>> getHistory(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程历史: instId={}", instId);
        // 对齐说明：补充实例存在性校验并统一历史字段口径，避免旧端在无效实例上收到空成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        List<Map<String, Object>> timeline = flowableEngineService.getHistoricTaskTimeline(instId).stream().map(item -> {
            Map<String, Object> m = new LinkedHashMap<>();
            // 对齐说明：固定历史返回字段顺序，避免旧端依赖字段序反序列化时漂移。
            m.put("taskId", item.get("taskId"));
            m.put("stepId", item.get("stepId"));
            m.put("stepName", item.get("name"));
            m.put("assignee", item.get("assignee"));
            m.put("startTime", item.get("startTime"));
            m.put("endTime", item.get("endTime"));
            m.put("duration", item.get("duration"));
            return m;
        }).toList();
        return R.ok(timeline);
    }

    @GetMapping("/use/getTodoTasks")
    @Operation(summary = "获取待办任务", description = "获取外部系统的待办任务列表")
    public R<List<Map<String, Object>>> getTodoTasks(
            @Parameter(description = "APIKey") @RequestParam(required = false) String apiKey,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("获取待办任务: userId={}", userId);
        // 对齐说明：兼容旧端弱鉴权场景，apiKey 为空时允许按 userId 查询；有值时执行原校验。
        if (apiKey != null && !apiKey.isBlank()) {
            externalUseService.validateApiKey(apiKey);
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        List<Map<String, Object>> list = taskApplicationService.getMyTasks(userId).stream().map(task -> {
            Map<String, Object> m = new LinkedHashMap<>();
            // 对齐说明：统一待办返回字段顺序与命名，贴近旧端契约读取习惯。
            m.put("taskId", task.getTaskId());
            m.put("instId", task.getInstId());
            m.put("stepId", task.getStepId());
            m.put("stepName", task.getStepName());
            m.put("assignee", task.getUserId());
            m.put("status", task.getDealStatus());
            m.put("createTime", task.getCreateTime());
            return m;
        }).toList();
        return R.ok(list);
    }

    @PostMapping("/use/handleTask")
    @Operation(summary = "处理任务", description = "外部系统处理待办任务")
    public R<Map<String, Object>> handleTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "审批结果") @RequestParam(required = false) String result,
            @Parameter(description = "审批意见") @RequestParam(required = false) String opinion,
            @Parameter(description = "处理人") @RequestParam(required = false) String userId) {
        log.info("处理任务: taskId={}, result={}", taskId, result);
        // 对齐说明：补充任务存在性和处理人透传，保证外部端对 reject/approve 的动作语义稳定。
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        flowableEngineService.getTaskById(taskId);
        if (result == null || result.isBlank()) {
            // 对齐说明：旧端处理任务未传结果时按失败处理，避免新端默认approve造成语义偏差。
            throw new WorkflowBusinessException("审批结果不能为空");
        }
        if ("reject".equalsIgnoreCase(result) || "0".equals(result)) {
            taskApplicationService.rejectTask(taskId, opinion, userId);
            return okSimple(null, "reject");
        }
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(taskId);
        dto.setUserId(userId);
        dto.setActionType("approve");
        dto.setOpinion(opinion);
        dto.setApprovalResult(1);
        taskApplicationService.completeTask(taskId, dto);
        return okSimple(null, "approve");
    }

    @GetMapping("/use/getAttachments")
    @Operation(summary = "获取流程附件", description = "获取流程实例的附件列表")
    public R<List<Map<String, Object>>> getAttachments(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程附件: instId={}", instId);
        // 对齐说明：补充 instId 空值与实例存在性校验，避免旧端在无效实例上收到空成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：按旧接口风格返回轻量字段集合，避免外部调用方依赖 VO 结构。
        List<Map<String, Object>> list = attachmentService.getAttachmentsByInstId(instId).stream().map(item -> {
            Map<String, Object> m = new HashMap<>();
            m.put("fileId", item.getAttachmentId());
            m.put("fileName", item.getFileName());
            m.put("fileUrl", item.getFileUrl());
            m.put("fileSize", item.getFileSize());
            m.put("uploadTime", item.getUploadTime());
            return m;
        }).toList();
        return R.ok(list);
    }

    @PostMapping("/use/uploadAttachment")
    @Operation(summary = "上传附件", description = "为流程实例上传附件")
    public R<Map<String, Object>> uploadAttachment(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "附件名称") @RequestParam String fileName,
            @Parameter(description = "附件URL") @RequestParam String fileUrl) {
        log.info("上传附件: instId={}, fileName={}", instId, fileName);
        // 对齐说明：补充必要参数和实例存在性校验，保持旧端失败即报错语义。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (fileName == null || fileName.isBlank()) {
            throw new WorkflowBusinessException("附件名称不能为空");
        }
        if (fileUrl == null || fileUrl.isBlank()) {
            throw new WorkflowBusinessException("附件URL不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：旧接口传 URL 而非 multipart，这里按 URL 直写附件记录。
        var vo = attachmentService.uploadAttachment(instId, null, null, fileName, fileUrl, null, "external", "external");
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("instId", instId);
        result.put("fileId", vo.getAttachmentId());
        result.put("fileName", vo.getFileName());
        result.put("fileUrl", vo.getFileUrl());
        return R.ok(result);
    }

    @GetMapping("/use/getFormDefinition")
    @Operation(summary = "获取表单定义", description = "获取流程步骤的表单定义")
    public R<Map<String, Object>> getFormDefinition(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取表单定义: procId={}, stepId={}", procId, stepId);
        // 对齐说明：扩展为旧端可消费的表单上下文字段集合，减少 `/use/apply` 与 `/use/getFormDefinition` 的语义偏差。
        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }
        ExternalApplyDTO apply = externalUseService.getApplyStep(procId);
        String resolvedStepId = stepId != null && !stepId.isBlank() ? stepId : apply.getFirstStepId();
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);
        result.put("stepId", resolvedStepId);
        result.put("stepName", apply.getFirstStepName());
        result.put("formKey", apply.getFormKey());
        result.put("formId", apply.getFormKey());
        result.put("formVersion", "");
        result.put("nodeTableJson", apply.getNodeTableJson() != null
                ? apply.getNodeTableJson()
                : List.of(Map.of("stepId", resolvedStepId, "formId", apply.getFormKey() == null ? "" : apply.getFormKey(), "formVersion", "")));
        result.put("formContent", apply.getFormContent() != null ? apply.getFormContent() : "{}");
        return R.ok(result);
    }

    @GetMapping("/use/getProcessDiagram")
    @Operation(summary = "获取流程图", description = "获取流程定义的流程图信息")
    public R<Map<String, Object>> getProcessDiagram(@Parameter(description = "流程定义ID") @RequestParam String procId) {
        log.info("获取流程图: procId={}", procId);
        // 对齐说明：补充 procId 参数校验并校验流程可用性，再返回稳定 SVG 文本，避免旧端收到空成功。
        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }
        externalUseService.getApplyStep(procId);
        Map<String, Object> result = new HashMap<>();
        result.put("procId", procId);
        result.put("diagramSvg", flowableEngineService.getProcessTraceSvg(procId));
        return R.ok(result);
    }

    @GetMapping("/use/getCurrentNodes")
    @Operation(summary = "获取当前节点", description = "获取流程实例当前所在的节点")
    public R<List<Map<String, Object>>> getCurrentNodes(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取当前节点: instId={}", instId);
        // 对齐说明：补充 instId 参数与实例存在性校验，并统一返回节点轻量字段集合。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        List<Map<String, Object>> list = flowableEngineService.getRunningTaskTimeline(instId).stream().map(item -> {
            Map<String, Object> m = new HashMap<>();
            m.put("taskId", item.get("taskId"));
            m.put("stepId", item.get("stepId"));
            m.put("stepName", item.get("name"));
            m.put("assignee", item.get("assignee"));
            m.put("startTime", item.get("startTime"));
            return m;
        }).toList();
        return R.ok(list);
    }

    @GetMapping("/use/getAssignees")
    @Operation(summary = "获取处理人", description = "获取流程步骤的处理人列表")
    public R<List<Map<String, Object>>> getAssignees(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取处理人: instId={}, stepId={}", instId, stepId);
        // 对齐说明：补充实例校验并统一返回 userId/userName 字段，减少旧端字段适配成本。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        List<Map<String, Object>> users = flowableEngineService.getSignUsers(instId, stepId).stream().map(user -> {
            Map<String, Object> m = new HashMap<>();
            m.put("userId", user);
            m.put("userName", user);
            return m;
        }).toList();
        return R.ok(users);
    }

    @PostMapping("/use/setAssignees")
    @Operation(summary = "设置处理人", description = "为流程步骤设置处理人")
    public R<Map<String, Object>> setAssignees(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @RequestBody List<String> assignees) {
        log.info("设置处理人: instId={}, stepId={}, assignees={}", instId, stepId, assignees);
        // 对齐说明：补充实例/步骤/人员参数校验与实例存在性校验，减少旧端批量设置时的隐式成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (stepId == null || stepId.isBlank()) {
            throw new WorkflowBusinessException("步骤ID不能为空");
        }
        if (assignees == null || assignees.isEmpty()) {
            throw new WorkflowBusinessException("处理人列表不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：旧接口允许批量设置，会签语义对齐为逐个 addSign。
        for (String assignee : assignees) {
            if (assignee == null || assignee.isBlank()) {
                continue;
            }
            flowableEngineService.addSign(instId, stepId, assignee, "parallel");
        }
        return okSimple(instId, "setAssignees");
    }

    @PostMapping("/use/transfer")
    @Operation(summary = "转发任务", description = "将任务转交给其他人")
    public R<Map<String, Object>> transfer(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "转发原因") @RequestParam(required = false) String reason) {
        log.info("转发任务: taskId={}, targetUserId={}", taskId, targetUserId);
        // 对齐说明：补充任务存在性和目标人校验，避免旧端在非法输入时误判成功。
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new WorkflowBusinessException("目标用户ID不能为空");
        }
        flowableEngineService.getTaskById(taskId);
        // 对齐说明：转发使用引擎 forwardTask 保留转发语义变量。
        flowableEngineService.forwardTask(taskId, targetUserId, reason);
        return okSimple(null, "transfer");
    }

    @GetMapping("/use/getVariables")
    @Operation(summary = "获取流程变量", description = "获取流程实例的变量值")
    public R<Map<String, Object>> getVariables(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取流程变量: instId={}", instId);
        // 对齐说明：补充 instId 参数与实例存在性校验，避免旧端在无效实例下返回空成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        return R.ok(flowableEngineService.getVariables(instId));
    }

    @PostMapping("/use/setVariables")
    @Operation(summary = "设置流程变量", description = "设置流程实例的变量值")
    public R<Map<String, Object>> setVariables(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @RequestBody Map<String, Object> variables) {
        log.info("设置流程变量: instId={}, variables={}", instId, variables == null ? "null" : variables.keySet());
        // 对齐说明：补充实例存在性与变量边界校验，保持旧端“非法输入即失败”的处理语义。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        if (variables == null || variables.isEmpty()) {
            throw new WorkflowBusinessException("变量不能为空");
        }
        variables.forEach((k, v) -> {
            if (k == null || k.isBlank()) {
                return;
            }
            flowableEngineService.setVariable(instId, k, v);
        });
        return okSimple(instId, "setVariables");
    }

    @PostMapping("/use/delegate")
    @Operation(summary = "委托任务", description = "将任务委托给其他人处理")
    public R<Map<String, Object>> delegate(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "目标用户ID") @RequestParam String targetUserId,
            @Parameter(description = "委托原因") @RequestParam(required = false) String reason) {
        log.info("委托任务: taskId={}, targetUserId={}", taskId, targetUserId);
        // 对齐说明：补充任务存在性与目标人参数校验，保证旧端委托失败路径语义一致。
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        if (targetUserId == null || targetUserId.isBlank()) {
            throw new WorkflowBusinessException("目标用户ID不能为空");
        }
        flowableEngineService.getTaskById(taskId);
        // 对齐说明：委托语义复用任务应用服务 delegateTask。
        taskApplicationService.delegateTask(taskId, targetUserId, null);
        return okSimple(null, "delegate");
    }

    @GetMapping("/use/getSignStatus")
    @Operation(summary = "获取会签状态", description = "获取步骤的会签状态")
    public R<Map<String, Object>> getSignStatus(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam String stepId) {
        log.info("获取会签状态: instId={}, stepId={}", instId, stepId);
        // 对齐说明：补充 instId/stepId 必填和实例存在性校验，保证会签查询边界与旧端一致。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (stepId == null || stepId.isBlank()) {
            throw new WorkflowBusinessException("步骤ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        return R.ok(flowableEngineService.getSignProgress(instId, stepId));
    }

    @PostMapping("/use/signPass")
    @Operation(summary = "会签通过", description = "当前会签人通过")
    public R<Map<String, Object>> signPass(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "审批意见") @RequestParam(required = false) String opinion) {
        log.info("会签通过: taskId={}", taskId);
        // 对齐说明：补充 taskId 校验与任务存在性检查，避免旧端收到伪成功。
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        flowableEngineService.getTaskById(taskId);
        TaskActionDTO dto = new TaskActionDTO();
        dto.setTaskId(taskId);
        dto.setActionType("signPass");
        dto.setOpinion(opinion);
        dto.setApprovalResult(1);
        taskApplicationService.completeTask(taskId, dto);
        return okSimple(null, "signPass");
    }

    @PostMapping("/use/signReject")
    @Operation(summary = "会签拒绝", description = "当前会签人拒绝")
    public R<Map<String, Object>> signReject(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "拒绝原因") @RequestParam(required = false) String reason) {
        log.info("会签拒绝: taskId={}", taskId);
        // 对齐说明：补充 taskId 校验与任务存在性检查，拒绝动作统一走驳回语义。
        if (taskId == null || taskId.isBlank()) {
            throw new WorkflowBusinessException("任务ID不能为空");
        }
        flowableEngineService.getTaskById(taskId);
        taskApplicationService.rejectTask(taskId, reason, null);
        return okSimple(null, "signReject");
    }

    @GetMapping("/use/getComments")
    @Operation(summary = "获取评论列表", description = "获取流程实例的评论列表")
    public R<List<Map<String, Object>>> getComments(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        log.info("获取评论列表: instId={}, stepId={}", instId, stepId);
        // 对齐说明：补充实例参数与存在性校验，避免旧端在无效实例上获得空成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：评论数据复用意见表，保持旧端 comments 读取能力。
        List<OpinionPO> opinions = stepId == null || stepId.isBlank()
                ? opinionMapper.selectByInstId(instId)
                : opinionMapper.selectByInstIdAndStepId(instId, stepId);
        List<Map<String, Object>> list = opinions.stream().map(op -> {
            Map<String, Object> m = new HashMap<>();
            m.put("opinionId", op.getOpinionId());
            m.put("instId", op.getInstId());
            m.put("stepId", op.getStepId());
            m.put("userId", op.getUserId());
            m.put("content", op.getContent());
            m.put("opinionType", op.getOpinionType());
            m.put("createTime", op.getCreateTime());
            return m;
        }).toList();
        return R.ok(list);
    }

    @PostMapping("/use/addComment")
    @Operation(summary = "添加评论", description = "为流程实例添加评论")
    public R<Map<String, Object>> addComment(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "评论内容") @RequestParam String content,
            @Parameter(description = "评论人") @RequestParam(required = false) String userId) {
        log.info("添加评论: instId={}, content={}", instId, content);
        // 对齐说明：补充 instId/content 边界校验并校验实例存在，避免旧端收到伪成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (content == null || content.isBlank()) {
            throw new WorkflowBusinessException("评论内容不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：旧 addComment 写入意见表，opinionType 固定 comment。
        OpinionPO opinion = new OpinionPO();
        opinion.setOpinionId(UUID.randomUUID().toString());
        opinion.setInstId(instId);
        opinion.setUserId(userId);
        opinion.setContent(content);
        opinion.setOpinionTypeStr("comment");
        opinion.setCreateTime(LocalDateTime.now());
        opinion.setDelFlag(0);
        opinionMapper.insert(opinion);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("opinionId", opinion.getOpinionId());
        return R.ok(result);
    }

    @GetMapping("/use/getUrgeCount")
    @Operation(summary = "获取催办次数", description = "获取流程实例被催办的次数")
    public R<Map<String, Object>> getUrgeCount(@Parameter(description = "流程实例ID") @RequestParam String instId) {
        log.info("获取催办次数: instId={}", instId);
        // 对齐说明：补充实例参数与存在性校验，再按实例维度统计催办次数。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：旧接口读取实例维度催办次数，使用催办记录数量等价返回。
        int count = instUrgeMapper.selectByInstId(instId).size();
        Map<String, Object> result = new HashMap<>();
        result.put("instId", instId);
        result.put("urgeCount", count);
        return R.ok(result);
    }

    @PostMapping("/use/urge")
    @Operation(summary = "催办", description = "催办当前处理人")
    public R<Map<String, Object>> urge(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "催办人") @RequestParam(required = false) String userId,
            @Parameter(description = "催办内容") @RequestParam(required = false) String message) {
        log.info("催办: instId={}, userId={}", instId, userId);
        // 对齐说明：补充 instId 边界与实例存在性校验，保障催办失败路径与旧端一致。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：复用统一催办应用服务，确保通知与记录同时落库。
        UrgeProcessDTO dto = new UrgeProcessDTO(instId, null, message, "ALL");
        workflowUrgeApplicationService.workFlowInstUrge(dto, userId != null ? userId : "external");
        return okSimple(instId, "urge");
    }

    @PostMapping("/use/subscribe")
    @Operation(summary = "订阅流程状态", description = "订阅流程状态变更通知")
    public R<Map<String, Object>> subscribe(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "订阅人") @RequestParam String userId,
            @Parameter(description = "订阅类型") @RequestParam(required = false, defaultValue = "all") String type) {
        log.info("订阅流程状态: instId={}, userId={}, type={}", instId, userId, type);
        // 对齐说明：补充必要参数与实例存在性校验，避免非法入参订阅成功。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：旧 subscribe 行为等价为写入有效订阅记录。
        WfSubscribePO po = wfSubscribeMapper.selectByUserAndTarget(userId, "PROCESS_INST", null, instId, "ACTIVE");
        if (po == null) {
            po = new WfSubscribePO();
            po.setSubscribeId(UUID.randomUUID().toString());
            po.setSubscribeType("PROCESS_INST");
            po.setInstId(instId);
            po.setUserId(userId);
            po.setStatus("ACTIVE");
            po.setNotifyTypes(type);
            po.setSubscribeTime(LocalDateTime.now());
            po.setCreateTime(LocalDateTime.now());
            po.setDelFlag(0);
            wfSubscribeMapper.insert(po);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("subscriptionId", po.getSubscribeId());
        result.put("status", po.getStatus());
        return R.ok(result);
    }

    @PostMapping("/use/unsubscribe")
    @Operation(summary = "取消订阅", description = "取消流程状态订阅")
    public R<Map<String, Object>> unsubscribe(
            @Parameter(description = "订阅ID") @RequestParam String subscriptionId) {
        log.info("取消订阅: subscriptionId={}", subscriptionId);
        // 对齐说明：补充 subscriptionId 必填校验，保持旧端非法参数直接失败语义。
        if (subscriptionId == null || subscriptionId.isBlank()) {
            throw new WorkflowBusinessException("订阅ID不能为空");
        }
        // 对齐说明：旧 unsubscribe 为逻辑取消，保留记录并置为 INACTIVE。
        WfSubscribePO po = wfSubscribeMapper.selectBySubscribeId(subscriptionId);
        if (po == null) {
            throw new WorkflowBusinessException("订阅不存在: " + subscriptionId);
        }
        po.setStatus("INACTIVE");
        po.setUnsubscribeTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        wfSubscribeMapper.updateById(po);
        return okSimple(null, "unsubscribe");
    }

    @GetMapping("/use/getSubscription")
    @Operation(summary = "获取订阅状态", description = "获取用户对流程的订阅状态")
    public R<Map<String, Object>> getSubscription(
            @Parameter(description = "流程实例ID") @RequestParam String instId,
            @Parameter(description = "用户ID") @RequestParam String userId) {
        log.info("获取订阅状态: instId={}, userId={}", instId, userId);
        // 对齐说明：补充 instId/userId 必填与实例存在性校验，保证查询边界与旧端一致。
        if (instId == null || instId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        externalUseService.queryInstWithoutApiKey(instId);
        // 对齐说明：按用户+实例查询最新有效订阅状态。
        WfSubscribePO po = wfSubscribeMapper.selectByUserAndTarget(userId, "PROCESS_INST", null, instId, null);
        Map<String, Object> result = new HashMap<>();
        result.put("instId", instId);
        result.put("userId", userId);
        result.put("subscribed", po != null && "ACTIVE".equalsIgnoreCase(po.getStatus()));
        result.put("subscriptionId", po != null ? po.getSubscribeId() : null);
        result.put("status", po != null ? po.getStatus() : "NONE");
        return R.ok(result);
    }

    @PostMapping("/use/start")
    @Operation(summary = "启动流程(旧端同路径)", description = "兼容旧 flowsvc 的 /flow/external/use/start")
    public Map<String, Object> startProcessLegacy(
            @Parameter(description = "流程ID") @RequestParam String procId ) {
        log.info("外部旧端启动流程: procId={}", procId);
        // 对齐说明：旧端 /start 直接返回 Result 结构（code/message/success/data），此处不再二次包裹 R。
        if (procId == null || procId.isBlank()) {
            return legacyFail("010036", "流程ID为空");
        }
        try {
            ExternalStartDTO dto = new ExternalStartDTO();
            dto.setProcId(procId);
            dto.setLoginName("guest");
            Map<String, Object> data = externalUseService.startProcess(dto);
            Map<String, Object> orderedData = new LinkedHashMap<>();
            orderedData.put("token", data.getOrDefault("token", "guest-token"));
            orderedData.put("instId", data.get("instId"));
            orderedData.put("procId", data.get("procId"));
            orderedData.put("processInstanceId", data.get("processInstanceId"));
            orderedData.put("success", data.getOrDefault("success", true));
            orderedData.put("message", data.getOrDefault("message", "流程启动成功"));
            return legacyOk(orderedData);
        } catch (WorkflowBusinessException ex) {
            return legacyFail("010010", "流程发起失败");
        } catch (Exception ex) {
            return legacyFail("010000", "服务器抛出异常");
        }
    }

    @GetMapping("/use/apply")
    @Operation(summary = "获取申请步骤(旧端同路径)", description = "兼容旧 flowsvc 的 /flow/external/use/apply")
    public Map<String, Object> applyLegacy(
            @Parameter(description = "流程ID") @RequestParam String procId) {
        log.info("外部旧端获取申请步骤: procId={}", procId);
        // 对齐说明：旧端 apply 返回 Result 顶层结构，data 为流程申请 map；此处保持相同形态。
        if (procId == null || procId.isBlank()) {
            return legacyFail("010036", "流程ID为空");
        }
        try {
            ExternalApplyDTO apply = externalUseService.getApplyStep(procId);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("procId", apply.getProcId());
            data.put("stepId", apply.getFirstStepId());
            data.put("stepName", apply.getFirstStepName());
            data.put("formId", apply.getFormKey());
            data.put("formVersion", "");

            Object nodeTable = apply.getNodeTableJson();
            if (nodeTable == null) {
                List<Map<String, Object>> fallback = new ArrayList<>();
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("stepId", apply.getFirstStepId());
                item.put("formId", apply.getFormKey() == null ? "" : apply.getFormKey());
                item.put("formVersion", "");
                fallback.add(item);
                nodeTable = fallback;
            }
            data.put("nodeTableJson", nodeTable);
            data.put("formContent", apply.getFormContent() != null ? apply.getFormContent() : "{}");
            data.put("busNo", "");
            data.put("instId", "");
            data.put("token", "guest-token");
            return legacyOk(data);
        } catch (WorkflowBusinessException ex) {
            return legacyFail("010005", "流程不存在");
        } catch (Exception ex) {
            return legacyFail("010026", "步骤设置不正确");
        }
    }

    @GetMapping("/use/business/query")
    @Operation(summary = "业务查询(旧端同路径)", description = "兼容旧 flowsvc 的 /flow/external/use/business/query")
    public Map<String, Object> businessQueryLegacy(
            @Parameter(description = "业务流水号") @RequestParam String busNo) {
        log.info("外部旧端业务查询: busNo={}", busNo);
        // 对齐说明：旧端业务查询失败返回 FLOW_INST_BUSINESS_NOT_EXIST，成功返回 Result.data 为实例业务数据。
        if (busNo == null || busNo.isBlank()) {
            return legacyFail("010083", "您的查询业务不存在！");
        }
        try {
            Map<String, Object> matched = externalUseService.queryInstByBusinessKey(busNo);
            if (matched == null) {
                return legacyFail("010083", "您的查询业务不存在！");
            }
            Map<String, Object> ordered = new LinkedHashMap<>();
            ordered.put("busNo", matched.get("busNo"));
            ordered.put("procId", matched.get("procId"));
            ordered.put("instId", matched.get("instId"));
            ordered.put("stepId", matched.get("stepId"));
            ordered.put("stepName", matched.get("stepName"));
            ordered.put("formId", matched.get("formId"));
            ordered.put("formVersion", matched.get("formVersion"));
            ordered.put("nodeTableJson", matched.get("nodeTableJson"));
            ordered.put("formContent", matched.get("formContent"));
            ordered.put("token", matched.get("token"));
            return legacyOk(ordered);
        } catch (Exception e) {
            return legacyFail("010000", "服务器抛出异常");
        }
    }

    private Map<String, Object> legacyOk(Object data) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("code", "0");
        payload.put("message", "成功");
        payload.put("success", true);
        payload.put("data", data);
        return payload;
    }

    private Map<String, Object> legacyFail(String code, String message) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("code", code);
        payload.put("message", message);
        payload.put("success", false);
        payload.put("data", null);
        return payload;
    }

    private R<Map<String, Object>> okSimple(String instId, String action) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("action", action);
        if (instId != null) {
            result.put("instId", instId);
        }
        return R.ok(result);
    }
}
