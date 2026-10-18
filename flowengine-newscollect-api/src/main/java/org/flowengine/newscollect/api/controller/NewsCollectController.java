package org.flowengine.newscollect.api.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.newscollect.application.dto.*;
import org.flowengine.newscollect.application.service.NewsCollectApplicationService;
import org.flowengine.common.result.Result;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller for news collect operations
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/news/collect")
@Tag(name = "News Collect API", description = "News collection management API")
public class NewsCollectController {

    private final NewsCollectApplicationService applicationService;

    @GetMapping("/page")
    @Operation(summary = "Get news collect page", description = "Get paginated news collect list")
    public Result<List<NewsCollectDTO>> getPage(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "Keyword") @RequestParam(required = false) String keyword,
            @Parameter(description = "Column dictionary ID") @RequestParam(required = false) String columnDictId) {
        PageQueryDTO query = new PageQueryDTO(pageNum, pageSize, keyword, columnDictId);
        return Result.success(applicationService.getCollectPage(query));
    }

    @PostMapping
    @Operation(summary = "Create news collect", description = "Create a new news collect")
    public Result<NewsCollectDTO> create(@RequestBody @Validated NewsCollectSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.createCollect(dto, userId));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update news collect", description = "Update an existing news collect")
    public Result<NewsCollectDTO> update(
            @Parameter(description = "Collect ID") @PathVariable Long id,
            @RequestBody @Validated NewsCollectSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.updateCollect(new NewsCollectSaveDTO(
            id, dto.name(), dto.columnDictId(), dto.typeDictId(), dto.columnDictName(),
            dto.typeDictName(), dto.coverImg(), dto.sort(), dto.tagDictId(),
            dto.nameColour(), dto.fontSize(), dto.display(), dto.description()
        ), userId));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete news collect", description = "Delete a news collect")
    public Result<Void> delete(
            @Parameter(description = "Collect ID") @PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        applicationService.deleteCollect(id, userId);
        return Result.success();
    }

    @PutMapping("/{id}/display")
    @Operation(summary = "Toggle display status", description = "Toggle news collect visibility")
    public Result<NewsCollectDTO> toggleDisplay(
            @Parameter(description = "Collect ID") @PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.toggleDisplay(id, userId));
    }

    @PostMapping("/changeSort")
    @Operation(summary = "Change sort order", description = "Change node sort order with drag mode")
    public Result<Void> changeSort(@RequestBody @Validated ChangeSortDTO dto) {
        Long userId = SecurityUtils.getUserId();
        applicationService.changeSort(dto, userId);
        return Result.success();
    }

    @PostMapping("/node")
    @Operation(summary = "Create node", description = "Create a new node in collection tree")
    public Result<NewsCollectNodeDTO> createNode(
            @RequestBody @Validated NewsCollectNodeSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.createNode(dto, userId));
    }

    @DeleteMapping("/node/{id}")
    @Operation(summary = "Delete node", description = "Delete a node from collection tree")
    public Result<Void> deleteNode(
            @Parameter(description = "Node ID") @PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        applicationService.deleteNode(id, userId);
        return Result.success();
    }

    @GetMapping("/tree")
    @Operation(summary = "Get tree structure", description = "Get tree structure of a collection")
    public Result<List<NewsCollectNodeDTO>> getTree(
            @Parameter(description = "Collection ID") @RequestParam Long collectId) {
        return Result.success(applicationService.getTree(collectId));
    }
}
