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
 * Controller for news solution operations
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/news/solution")
@Tag(name = "News Solution API", description = "News solution management API")
public class NewsSolutionController {

    private final NewsCollectApplicationService applicationService;

    @GetMapping("/page")
    @Operation(summary = "Get solution page", description = "Get paginated solution list")
    public Result<List<NewsSolutionDTO>> getPage(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "Keyword") @RequestParam(required = false) String keyword,
            @Parameter(description = "Column dictionary ID") @RequestParam(required = false) String columnDictId) {
        PageQueryDTO query = new PageQueryDTO(pageNum, pageSize, keyword, columnDictId);
        return Result.success(applicationService.getSolutionPage(query));
    }

    @PostMapping
    @Operation(summary = "Create solution", description = "Create a new solution")
    public Result<NewsSolutionDTO> create(@RequestBody @Validated NewsSolutionSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.createSolution(dto, userId));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update solution", description = "Update an existing solution（管理员）")
    public Result<NewsSolutionDTO> update(
            @Parameter(description = "Solution ID") @PathVariable Long id,
            @RequestBody @Validated NewsSolutionSaveDTO dto) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可修改方案");
        }
        return Result.success(applicationService.updateSolution(new NewsSolutionSaveDTO(
            id, dto.title(), dto.isTop(), dto.isStat(), dto.columnDictId(),
            dto.typeDictId(), dto.backImg(), dto.coverImg(), dto.topImg(), dto.introduction()
        )));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete solution", description = "Delete a solution（管理员）")
    public Result<Void> delete(
            @Parameter(description = "Solution ID") @PathVariable Long id) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可删除方案");
        }
        applicationService.deleteSolution(id);
        return Result.success();
    }

    @PutMapping("/{id}/top")
    @Operation(summary = "Toggle top status", description = "Toggle solution top/featured status（管理员）")
    public Result<NewsSolutionDTO> toggleTop(
            @Parameter(description = "Solution ID") @PathVariable Long id) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可设置方案置顶");
        }
        return Result.success(applicationService.toggleTop(id));
    }

    @PostMapping("/tab")
    @Operation(summary = "Create tab", description = "Create a new tab for solution（管理员）")
    public Result<NewsSolutionTabDTO> createTab(@RequestBody @Validated NewsSolutionTabSaveDTO dto) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可新建方案页签");
        }
        return Result.success(applicationService.createTab(dto));
    }

    @DeleteMapping("/tab/{id}")
    @Operation(summary = "Delete tab", description = "Delete a tab（管理员）")
    public Result<Void> deleteTab(
            @Parameter(description = "Tab ID") @PathVariable Long id) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可删除方案页签");
        }
        applicationService.deleteTab(id);
        return Result.success();
    }

    // ==================== Theme operations ====================

    @GetMapping("/theme/page")
    @Operation(summary = "Get theme page", description = "Get paginated theme list")
    public Result<List<NewsSolutionThemeDTO>> getThemePage(
            @Parameter(description = "Page number") @RequestParam(defaultValue = "1") Integer pageNum,
            @Parameter(description = "Page size") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "Keyword") @RequestParam(required = false) String keyword,
            @Parameter(description = "Column dictionary ID") @RequestParam(required = false) String columnDictId) {
        PageQueryDTO query = new PageQueryDTO(pageNum, pageSize, keyword, columnDictId);
        return Result.success(applicationService.getThemePage(query));
    }

    @PostMapping("/theme")
    @Operation(summary = "Create theme", description = "Create a new theme")
    public Result<NewsSolutionThemeDTO> createTheme(
            @RequestBody @Validated NewsSolutionThemeSaveDTO dto) {
        Long userId = SecurityUtils.getUserId();
        return Result.success(applicationService.createTheme(dto, userId));
    }

    @PutMapping("/theme/{id}")
    @Operation(summary = "Update theme", description = "Update an existing theme（管理员）")
    public Result<NewsSolutionThemeDTO> updateTheme(
            @Parameter(description = "Theme ID") @PathVariable Long id,
            @RequestBody @Validated NewsSolutionThemeSaveDTO dto) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可修改主题");
        }
        return Result.success(applicationService.updateTheme(new NewsSolutionThemeSaveDTO(
            id, dto.title(), dto.introduction(), dto.banner(), dto.columnDictId()
        )));
    }

    @DeleteMapping("/theme/{id}")
    @Operation(summary = "Delete theme", description = "Delete a theme（管理员）")
    public Result<Void> deleteTheme(
            @Parameter(description = "Theme ID") @PathVariable Long id) {
        if (!SecurityUtils.isAdmin()) {
            return Result.fail("无权限：仅管理员可删除主题");
        }
        applicationService.deleteTheme(id);
        return Result.success();
    }
}
