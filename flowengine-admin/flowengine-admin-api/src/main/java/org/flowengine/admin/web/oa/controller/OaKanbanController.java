package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaKanbanAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA看板管理REST API
 *
 */
@Slf4j
@RestController("feOaKanbanController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/kanban")
@Tag(name = "OA看板管理", description = "看板管理相关接口")
@SaCheckLogin
public class OaKanbanController {

    private final OaKanbanAppService kanbanAppService;

    @GetMapping("/board")
    @Operation(summary = "获取看板数据")
    public R<KanbanBoardDTO> getBoard(
            @Parameter(description = "项目ID") @RequestParam(required = false) String projectId) {
        log.info("获取看板数据: projectId={}", projectId);
        KanbanBoardDTO board = kanbanAppService.getBoard(projectId);
        return R.ok(board);
    }

    @GetMapping("/columns")
    @Operation(summary = "获取看板列配置")
    public R<List<KanbanColumnDTO>> getColumns() {
        log.info("获取看板列配置");
        List<KanbanColumnDTO> columns = kanbanAppService.getColumns();
        return R.ok(columns);
    }

    @PutMapping("/move")
    @Operation(summary = "移动任务到指定列")
    public R<Void> moveTask(
            @Parameter(description = "任务ID") @RequestParam String taskId,
            @Parameter(description = "列ID") @RequestParam String columnId) {
        log.info("移动任务到指定列: taskId={}, columnId={}", taskId, columnId);
        kanbanAppService.moveTaskToColumn(taskId, columnId);
        return R.ok("success");
    }

    @PostMapping("/column")
    @Operation(summary = "创建看板列")
    public R<String> createColumn(@Validated @RequestBody KanbanColumnCreateDTO dto) {
        log.info("创建看板列: name={}", dto.getName());
        String id = kanbanAppService.createColumn(dto);
        return R.ok("创建成功", id);
    }

    @PutMapping("/column/{id}")
    @Operation(summary = "更新看板列")
    public R<Void> updateColumn(
            @Parameter(description = "列ID") @PathVariable String id,
            @Validated @RequestBody KanbanColumnCreateDTO dto) {
        log.info("更新看板列: id={}", id);
        kanbanAppService.updateColumn(id, dto);
        return R.ok("success");
    }

    @DeleteMapping("/column/{id}")
    @Operation(summary = "删除看板列")
    public R<Void> deleteColumn(
            @Parameter(description = "列ID") @PathVariable String id) {
        log.info("删除看板列: id={}", id);
        kanbanAppService.deleteColumn(id);
        return R.ok("success");
    }

    @PutMapping("/column/sort")
    @Operation(summary = "更新看板列排序")
    public R<Void> updateColumnSort(@RequestBody List<String> columnIds) {
        log.info("更新看板列排序: columnIds={}", columnIds);
        kanbanAppService.updateColumnSort(columnIds);
        return R.ok("success");
    }
}
