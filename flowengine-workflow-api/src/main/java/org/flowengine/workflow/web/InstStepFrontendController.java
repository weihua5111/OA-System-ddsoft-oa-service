package org.flowengine.workflow.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.flowengine.workflow.application.workflow.converter.OpinionFrontendConverter;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.service.AttachmentService;
import org.flowengine.workflow.application.workflow.service.InstRelatedDataService;
import org.flowengine.workflow.application.workflow.service.OpinionApplicationService;
import org.flowengine.workflow.application.workflow.vo.AttachmentVO;
import org.flowengine.workflow.application.workflow.vo.OpinionFrontendVO;
import org.flowengine.workflow.application.workflow.vo.OpinionVO;
import org.flowengine.workflow.application.workflow.vo.RelatedDataVO;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/inststep", "/inststep"})
@Tag(name = "实例步骤操作(前端)")
@Lazy(false)  // 关键工作流Controller，立即初始化确保前端连接时立即可用
public class InstStepFrontendController {

    private final AttachmentService attachmentService;
    private final OpinionApplicationService opinionApplicationService;
    private final InstRelatedDataService instRelatedDataService;
    private final OpinionFrontendConverter opinionFrontendConverter;

    @GetMapping("/attachments")
    @Operation(summary = "获取附件列表（兼容）")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<AttachmentVO>> attachments(
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId) {
        log.info("附件列表(attachments): instId={}, stepId={}", instId, stepId);
        return getAttachments(instId, stepId);
    }

    @GetMapping("/attachmentsList")
    @Operation(summary = "获取附件列表（兼容）")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<AttachmentVO>> attachmentsList(
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId) {
        log.info("附件列表(attachmentsList): instId={}, stepId={}", instId, stepId);
        return getAttachments(instId, stepId);
    }

    @GetMapping("/list")
    @Operation(summary = "获取附件列表")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<AttachmentVO>> getAttachments(
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId) {
        log.info("获取附件列表: instId={}, stepId={}", instId, stepId);
        List<AttachmentVO> list;
        if (stepId != null && !stepId.isEmpty() && instId != null && !instId.isEmpty()) {
            // 20261016-chenweihua：instId 与 stepId 都在时必须两个条件一起查。
            // 原实现只要 stepId 非空就单查，把 instId 丢掉；step_id 是 BPMN 节点 ID、
            // 所有实例共用，会把别的流程实例的附件一并返回。
            list = attachmentService.getAttachmentsByInstIdAndStepId(instId, stepId);
        } else if (stepId != null && !stepId.isEmpty()) {
            // 兼容：只传了 stepId 的旧调用方，无法确定实例，只能按步骤查并逐条校验可读性
            list = attachmentService.getAttachmentsByStepId(stepId);
        } else if (instId != null && !instId.isEmpty()) {
            list = attachmentService.getAttachmentsByInstId(instId);
        } else {
            list = List.of();
        }
        return R.ok(list);
    }

    @PostMapping("/addattach")
    @Operation(summary = "上传附件（兼容）")
    @SaCheckPermission("workflow:attachment:upload")
    public R<AttachmentVO> addattach(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId,
            @Parameter(description = "文件名") @RequestParam String fileName,
            @Parameter(description = "文件URL") @RequestParam String fileUrl,
            @Parameter(description = "文件大小") @RequestParam(required = false) Long fileSize,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId,
            @Parameter(description = "用户名") @RequestParam(required = false) String userName) {
        log.info("上传附件(addattach): instId={}, fileName={}", instId, fileName);
        // 20260720-修复：前端不一定传 userId/userName，这里兜底取当前登录用户，
        // 避免附件列表显示"system/system"占位数据。
        // 20261017-chenweihua-安全加固(N-05)：改为只认登录态。原实现优先采信客户端传入的
        // userId/userName，附件列表里的上传人可以任意伪造，审计链失真。
        userId = CurrentUser.id(userId);
        userName = org.flowengine.common.satoken.utils.LoginHelper.getUsername();
        return R.ok(attachmentService.uploadAttachment(instId, procId, stepId, fileName, fileUrl, fileSize, userId, userName));
    }

    @PostMapping("/delAttach")
    @Operation(summary = "删除附件（兼容）")
    @SaCheckPermission("workflow:attachment:delete")
    public R<Void> delAttach(
            @Parameter(description = "附件ID") @RequestParam String attachmentId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("删除附件(delAttach): attachmentId={}, userId={}", attachmentId, userId);
        attachmentService.deleteAttachment(attachmentId);
        return R.ok();
    }

    @DeleteMapping("/{fileId}")
    @Operation(summary = "删除附件")
    @SaCheckPermission("workflow:attachment:delete")
    public R<Void> deleteAttachment(
            @Parameter(description = "文件ID") @PathVariable String fileId) {
        log.info("删除附件: fileId={}", fileId);
        attachmentService.deleteAttachment(fileId);
        return R.ok();
    }

    @PostMapping("/delAttachByPath")
    @Operation(summary = "按路径删除附件")
    @SaCheckPermission("workflow:attachment:delete")
    public R<Void> delAttachByPath(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "文件路径") @RequestParam String filePath) {
        log.info("按路径删除附件: instId={}, filePath={}", instId, filePath);
        boolean success = attachmentService.deleteAttachmentByPath(instId, filePath);
        if (!success) {
            return R.fail("附件不存在或删除失败");
        }
        return R.ok();
    }

    @GetMapping("/opinions")
    @Operation(summary = "获取意见")
    @SaCheckPermission("workflow:attachment:query")
    public R<List<OpinionFrontendVO>> getOpinions(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId) {
        log.info("获取意见");
        // 20260729-修复：原本返回 OpinionVO（驼峰字段 userName/startTime/postTime），与前端
        // FlowOpinionItem 接口字段名（username/startime/postime）不一致，导致头像/时间/耗时全为空。
        // 改用 OpinionFrontendConverter.toFrontendVOList 直接给前端能识别的字段。
        List<OpinionFrontendVO> list;
        if (stepId != null && !stepId.isEmpty()) {
            // 20261016-chenweihua：原按 stepId 单查，instId 被丢弃。step_id 是 BPMN 节点 ID，
            // 所有实例共用同一个值，只用它查会把别的流程实例的意见也带出来（实测已发生）。
            // 端口层本来就有 findByInstIdAndStepId，只是没被调用。
            list = opinionFrontendConverter.toFrontendVOListFromDomain(
                    opinionApplicationService.getOpinionsByInstIdAndStepId(instId, stepId));
        } else {
            list = opinionFrontendConverter.toFrontendVOListFromDomain(
                    opinionApplicationService.getOpinionsByInstId(instId));
        }
        return R.ok(list);
    }

    @PostMapping("/addOpinionScore")
    @Operation(summary = "添加意见评分")
    public R<Void> addOpinionScore(
            @Parameter(description = "意见ID") @RequestParam String opinionId,
            @Parameter(description = "评分") @RequestParam Integer score,
            @Parameter(description = "用户ID") @RequestParam(required = false) String userId) {
        log.info("添加意见评分: opinionId={}, score={}, userId={}", opinionId, score, userId);

        try {
            opinionApplicationService.updateOpinionScore(opinionId, score, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("添加意见评分失败: opinionId={}, error={}", opinionId, e.getMessage(), e);
            return R.fail("评分失败: " + e.getMessage());
        }
    }

    @PostMapping("/saveInstRelatedData")
    @Operation(summary = "保存相关数据")
    public R<Void> saveInstRelatedData(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me,
            @RequestBody List<Map<String, Object>> dataList) {
        log.info("保存相关数据: instId={}, stepId={}, count={}", instId, stepId, dataList != null ? dataList.size() : 0);

        try {
            me = CurrentUser.id(me);
            instRelatedDataService.saveInstRelatedData(instId, stepId, me, "", dataList);
            return R.ok();
        } catch (Exception e) {
            log.error("保存相关数据失败: instId={}, error={}", instId, e.getMessage(), e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    @GetMapping("/getInstRelatedData")
    @Operation(summary = "获取相关数据")
    public R<Map<String, Object>> getInstRelatedData(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤") @RequestParam(required = false) String stepId) {
        log.info("获取相关数据: instId={}, stepId={}", instId, stepId);

        try {
            List<RelatedDataVO> list = instRelatedDataService.getInstRelatedDataList(instId, stepId);
            Map<String, Object> result = new HashMap<>();
            result.put("list", list);
            result.put("total", list.size());
            return R.ok(result);
        } catch (Exception e) {
            log.error("获取相关数据失败: instId={}, error={}", instId, e.getMessage(), e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    @GetMapping("/getInstRelatedDataList")
    @Operation(summary = "获取相关数据列表")
    public R<List<RelatedDataVO>> getInstRelatedDataList(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤") @RequestParam String stepId) {
        log.info("获取相关数据列表: instId={}, stepId={}", instId, stepId);

        try {
            List<RelatedDataVO> list = instRelatedDataService.getInstRelatedDataList(instId, stepId);
            return R.ok(list);
        } catch (Exception e) {
            log.error("获取相关数据列表失败: instId={}, error={}", instId, e.getMessage(), e);
            return R.fail("获取失败: " + e.getMessage());
        }
    }

    @PostMapping("/deleteInstRelatedDataById")
    @Operation(summary = "删除相关数据")
    public R<Void> deleteInstRelatedDataById(
            @Parameter(description = "数据ID") @RequestParam String id) {
        log.info("删除相关数据: id={}", id);

        try {
            instRelatedDataService.deleteInstRelatedDataById(id);
            return R.ok();
        } catch (Exception e) {
            log.error("删除相关数据失败: id={}, error={}", id, e.getMessage(), e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }
}
