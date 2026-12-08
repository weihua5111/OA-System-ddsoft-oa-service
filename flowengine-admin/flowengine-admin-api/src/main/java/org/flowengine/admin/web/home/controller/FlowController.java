package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.*;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 流程REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/flow")
@Tag(name = "流程管理", description = "流程相关接口")
@SaCheckLogin
public class FlowController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取待办任务列表
     *
     * @param pageNum  页码，默认1
     * @param pageSize 每页数量，默认10
     * @param urgency  紧急程度筛选：all-全部，urgent-紧急，normal-一般，timeout-超时
     * @return 分页后的待办任务列表
     */
    @GetMapping("/todo")
    @Operation(summary = "获取待办任务", description = "获取当前用户的待办任务列表")
    public R<PageResultDTO<TodoTaskDTO>> getTodoTasks(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "all") String urgency) {
        log.info("获取待办任务: pageNum={}, pageSize={}, urgency={}", pageNum, pageSize, urgency);
        TodoTaskQuery query = new TodoTaskQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setUrgency(urgency);
        PageResultDTO<TodoTaskDTO> result = homeDashboardAppService.getTodoTasks(query);
        return R.ok(result);
    }

    /**
     * 获取已办任务列表
     *
     * @param pageNum  页码，默认1
     * @param pageSize 每页数量，默认10
     * @return 分页后的已办任务列表
     */
    @GetMapping("/done")
    @Operation(summary = "获取已办任务", description = "获取当前用户的已办任务列表")
    public R<PageResultDTO<DoneTaskDTO>> getDoneTasks(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("获取已办任务: pageNum={}, pageSize={}", pageNum, pageSize);
        DoneTaskQuery query = new DoneTaskQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        PageResultDTO<DoneTaskDTO> result = homeDashboardAppService.getDoneTasks(query);
        return R.ok(result);
    }

    /**
     * 获取我发起的流程列表
     *
     * @param pageNum  页码，默认1
     * @param pageSize 每页数量，默认10
     * @param status   状态筛选：all-全部，running-进行中，completed-已完成，cancelled-已取消
     * @return 分页后的我发起的流程列表
     */
    @GetMapping("/myapply")
    @Operation(summary = "获取我发起的流程", description = "获取当前用户发起的流程列表")
    public R<PageResultDTO<MyApplyDTO>> getMyApplyList(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(defaultValue = "all") String status) {
        log.info("获取我发起的流程: pageNum={}, pageSize={}, status={}", pageNum, pageSize, status);
        MyApplyQuery query = new MyApplyQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        query.setStatus(status);
        PageResultDTO<MyApplyDTO> result = homeDashboardAppService.getMyApplyList(query);
        return R.ok(result);
    }

    /**
     * 获取抄送我的任务列表
     *
     * @param pageNum  页码，默认1
     * @param pageSize 每页数量，默认10
     * @return 分页后的抄送我的任务列表
     */
    @GetMapping("/ccme")
    @Operation(summary = "获取抄送我的任务", description = "获取抄送给当前用户的任务列表")
    public R<PageResultDTO<CcTaskDTO>> getCcTasks(
            @RequestParam(defaultValue = "1") Integer pageNum,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        log.info("获取抄送我的任务: pageNum={}, pageSize={}", pageNum, pageSize);
        CcTaskQuery query = new CcTaskQuery();
        query.setPageNum(pageNum);
        query.setPageSize(pageSize);
        PageResultDTO<CcTaskDTO> result = homeDashboardAppService.getCcTasks(query);
        return R.ok(result);
    }

    /**
     * 获取可启动流程列表
     */
    @GetMapping("/definition/list")
    @Operation(summary = "获取可启动流程列表", description = "获取当前用户有权启动的流程定义列表")
    public R<List<FlowDefinitionDTO>> getFlowDefinitionList() {
        log.info("获取可启动流程列表");
        List<FlowDefinitionDTO> definitions = homeDashboardAppService.getFlowDefinitionList();
        return R.ok(definitions);
    }

    /**
     * 启动流程
     */
    @PostMapping("/start")
    @Operation(summary = "启动流程", description = "启动一个新的流程实例")
    public R<String> startFlow(@RequestBody @Valid FlowStartRequest request) {
        log.info("启动流程: processKey={}", request.getProcessDefinitionKey());
        String processInstanceId = homeDashboardAppService.startFlow(request);
        return R.ok("流程启动成功", processInstanceId);
    }

    /**
     * 获取流程统计数据
     */
    @GetMapping("/report")
    @Operation(summary = "获取流程统计数据", description = "获取当前用户的流程统计数据")
    public R<FlowReportDTO> getFlowReport() {
        log.info("获取流程统计数据");
        FlowReportDTO report = homeDashboardAppService.getFlowReport();
        return R.ok(report);
    }

    /**
     * 获取所有流程列表（兼容前端 /fe/flow/process/allList）
     */
    @GetMapping("/process/allList")
    @Operation(summary = "获取所有流程列表", description = "获取所有可用的流程定义列表")
    public R<List<FlowDefinitionDTO>> getAllProcessList() {
        log.info("获取所有流程列表");
        List<FlowDefinitionDTO> definitions = homeDashboardAppService.getFlowDefinitionList();
        return R.ok(definitions);
    }
}
