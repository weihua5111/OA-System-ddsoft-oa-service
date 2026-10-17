package org.flowengine.workflow.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.service.InstinfoUeditorService;
import org.flowengine.workflow.application.workflow.service.UserStampService;
import org.flowengine.workflow.application.workflow.vo.InstinfoUeditorVO;
import org.flowengine.workflow.application.workflow.vo.InstinfoUeditorStampVO;
import org.flowengine.workflow.application.workflow.vo.InstinfoUeditorLogVO;
import org.flowengine.workflow.application.workflow.vo.StepsettingUeditorVO;
import org.flowengine.workflow.application.workflow.vo.UserStampPngVO;
import org.flowengine.workflow.web.support.CurrentUser;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/process/InstinfoUeditor")
@Tag(name = "文档编辑器(前端匹配)", description = "URL与前端保持一致")
public class InstinfoUeditorFrontendController {

    private final InstinfoUeditorService instinfoUeditorService;
    private final UserStampService userStampService;

    @GetMapping("/getNewInstinfoUeditor")
    @Operation(summary = "获取编辑器最新版本")
    public R<InstinfoUeditorVO> getNewInstinfoUeditor(
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "流程ID") @RequestParam(required = false) String procId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("获取编辑器最新版本 instId={}, procId={}, stepId={}", instId, procId, stepId);
        me = CurrentUser.id(me);
        var po = instinfoUeditorService.getLatestVersion(instId, stepId, me);
        return R.ok(WorkflowPOConverter.INSTANCE.toInstinfoUeditorVOFromDomain(po));
    }

    @GetMapping("/getInstinfoUeditorAll")
    @Operation(summary = "获取编辑器所有版本")
    public R<java.util.List<InstinfoUeditorVO>> getInstinfoUeditorAll(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "对象ID") @RequestParam(required = false) String objectId,
            @Parameter(description = "主键ID") @RequestParam(required = false) String mainKeyId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("获取编辑器所有版本 instId={}, objectId={}, mainKeyId={}", instId, objectId, mainKeyId);
        var poList = instinfoUeditorService.getAllVersions(instId, objectId, mainKeyId);
        return R.ok(WorkflowPOConverter.INSTANCE.toInstinfoUeditorVOListFromDomain(poList));
    }

    @PostMapping("/saveInstinfoUeditor")
    @Operation(summary = "保存编辑器内容")
    public R<Void> saveInstinfoUeditor(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("保存编辑器内容 instId={}, userId={}", params.get("instId"), me);
        me = CurrentUser.id(me);
        instinfoUeditorService.saveEditorContent(params, me);
        return R.ok();
    }

    @PostMapping("/generatePdf")
    @Operation(summary = "生成PDF")
    public R<String> generatePdf(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("生成PDF: instId={}, userId={}", params.get("instId"), me);
        me = CurrentUser.id(me);
        String pdfUrl = instinfoUeditorService.generatePdf(params, me);
        return new R<>(R.SUCCESS_CODE, "success", pdfUrl);
    }

    @GetMapping("/getInstinfoUeditorStampList")
    @Operation(summary = "获取盖章列表")
    public R<java.util.List<InstinfoUeditorStampVO>> getInstinfoUeditorStampList(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "对象ID") @RequestParam(required = false) String objectId,
            @Parameter(description = "主键ID") @RequestParam(required = false) String mainKeyId) {
        log.info("获取盖章列表: instId={}, stepId={}", instId, stepId);
        var poList = instinfoUeditorService.getStampList(instId, stepId, objectId, mainKeyId);
        return R.ok(WorkflowPOConverter.INSTANCE.toInstinfoUeditorStampVOListFromDomain(poList));
    }

    @PostMapping("/addInstinfoUeditorStamp")
    @Operation(summary = "保存盖章信息")
    public R<Void> addInstinfoUeditorStamp(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("保存盖章信息: instId={}, userId={}", params.get("instId"), me);
        me = CurrentUser.id(me);
        instinfoUeditorService.addStamp(params, me);
        return R.ok();
    }

    @GetMapping("/deleteInstinfoUeditorStampById")
    @Operation(summary = "删除盖章记录")
    public R<Void> deleteInstinfoUeditorStampById(
            @Parameter(description = "盖章ID") @RequestParam String id,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("删除盖章记录: id={}, userId={}", id, me);
        me = CurrentUser.id(me);
        instinfoUeditorService.deleteStamp(id, me);
        return R.ok();
    }

    @GetMapping("/getUserStampPngByName")
    @Operation(summary = "获取个人印章")
    public R<UserStampPngVO> getUserStampPngByName(
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("获取个人印章: userId={}", me);
        me = CurrentUser.id(me);
        var po = userStampService.getUserStamp(me);
        return R.ok(WorkflowPOConverter.INSTANCE.toUserStampPngVOFromDomain(po));
    }

    @PostMapping("/addUserStampPng")
    @Operation(summary = "保存个人印章")
    public R<Void> addUserStampPng(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("保存个人印章: userId={}", params.get("userId"));
        me = CurrentUser.id(me);
        userStampService.saveUserStamp(params, me);
        return R.ok();
    }

    @GetMapping("/deleteUserStampPngById")
    @Operation(summary = "删除个人印章")
    public R<Void> deleteUserStampPngById(
            @Parameter(description = "印章ID") @RequestParam String id,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("删除个人印章: id={}, userId={}", id, me);
        me = CurrentUser.id(me);
        userStampService.deleteStamp(Long.valueOf(id), me);
        return R.ok();
    }

    @GetMapping("/getInstinfoUeditorLogByinstid")
    @Operation(summary = "获取审批记录")
    public R<java.util.List<InstinfoUeditorLogVO>> getInstinfoUeditorLogByinstid(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        log.info("获取审批记录: instId={}", instId);
        var poList = instinfoUeditorService.getReviewLog(instId);
        return R.ok(WorkflowPOConverter.INSTANCE.toInstinfoUeditorLogVOListFromDomain(poList));
    }

    @GetMapping("/getStampConditionByProcIdAndstepid")
    @Operation(summary = "查询加签条件")
    public R<Map<String, Object>> getStampConditionByProcIdAndstepid(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "表单ID") @RequestParam(required = false) String formEditorId) {
        log.info("查询加签条件: procId={}, stepId={}", procId, stepId);
        Map<String, Object> conditions = instinfoUeditorService.getStampCondition(procId, stepId, formEditorId);
        return R.ok(conditions);
    }

    @PostMapping("/addOrUpdateStampCondition")
    @Operation(summary = "新增/修改加签条件")
    public R<Void> addOrUpdateStampCondition(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("新增/修改加签条件: procId={}", params.get("procId"));
        me = CurrentUser.id(me);
        instinfoUeditorService.saveStampCondition(params, me);
        return R.ok();
    }

    @GetMapping("/getInstinfoUeditorByTab")
    @Operation(summary = "获取多表编辑器")
    public R<Map<String, Object>> getInstinfoUeditorByTab(
            @Parameter(description = "实例ID") @RequestParam String instId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId,
            @Parameter(description = "标签页ID") @RequestParam(required = false) String tabId) {
        log.info("获取多表编辑器: instId={}, stepId={}, tabId={}", instId, stepId, tabId);
        Map<String, Object> result = instinfoUeditorService.getMultiFormEditor(instId, stepId, tabId);
        return R.ok(result);
    }

    @PostMapping("/addStepsettingUeditor")
    @Operation(summary = "新增/修改编辑器组建设置")
    public R<Void> addStepsettingUeditor(
            @RequestBody Map<String, Object> params,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("新增/修改编辑器组建设置 procId={}, stepId={}", params.get("procId"), params.get("stepId"));
        me = CurrentUser.id(me);
        instinfoUeditorService.saveStepsettingUeditor(params, me);
        return R.ok();
    }

    @GetMapping("/getStepsettingUeditorByprocIdAndstepid")
    @Operation(summary = "查询编辑器设置")
    public R<StepsettingUeditorVO> getStepsettingUeditorByprocIdAndstepid(
            @Parameter(description = "流程ID") @RequestParam String procId,
            @Parameter(description = "步骤ID") @RequestParam String stepId,
            @Parameter(description = "表单ID") @RequestParam(required = false) String formEditorId,
            @Parameter(description = "用户ID") @RequestParam(required = false) String me) {
        log.info("查询编辑器设置 procId={}, stepId={}, formEditorId={}", procId, stepId, formEditorId);
        var po = instinfoUeditorService.getStepsettingUeditor(procId, stepId, formEditorId);
        return R.ok(WorkflowPOConverter.INSTANCE.toStepsettingUeditorVOFromDomain(po));
    }
}
