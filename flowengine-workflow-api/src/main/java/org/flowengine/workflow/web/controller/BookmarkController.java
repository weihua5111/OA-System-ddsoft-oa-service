package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.BookmarkApplicationService;
import org.flowengine.workflow.application.workflow.service.BookmarkApplicationService.BookmarkAddRequest;
import org.flowengine.workflow.application.workflow.service.BookmarkApplicationService.BookmarkUpdateRequest;
import org.flowengine.workflow.application.workflow.vo.BookmarkVO;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 书签管理控制器 *
 * API前缀: /workflow/bookmark
 * 旧端点兼容： /workflow/bookmark/*
 *
 * 功能:
 * - 用户可以给自己的常用流程/表单加书签
 * - 查询、添加、删除书签
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/bookmark")
@Tag(name = "书签管理", description = "流程书签相关接口")
public class BookmarkController {

    private final BookmarkApplicationService bookmarkApplicationService;

    /**
     * 获取用户书签列表
     * 旧端点： GET /workflow/bookmark/list
     */
    @GetMapping("/list")
    @Operation(summary = "获取书签列表", description = "获取指定用户的书签列表")
    @SaCheckPermission("workflow:bookmark:query")
    public R<List<BookmarkVO>> getBookmarkList(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "书签类型") @RequestParam(required = false) String bookmarkType) {
        log.info("获取书签列表: userId={}, bookmarkType={}", userId, bookmarkType);
        List<BookmarkVO> list = bookmarkApplicationService.getUserBookmarks(userId, bookmarkType);
        return R.ok(list);
    }

    /**
     * 添加书签
     * 旧端点： POST /workflow/bookmark/add
     */
    @PostMapping("/add")
    @Operation(summary = "添加书签", description = "添加新的书签")
    @SaCheckPermission("workflow:bookmark:edit")
    public R<Long> addBookmark(@RequestBody BookmarkAddRequest request) {
        log.info("添加书签: userId={}, name={}, url={}", request.getUserId(), request.getBookmarkName(), request.getBookmarkUrl());
        Long id = bookmarkApplicationService.addBookmark(request);
        return R.ok(id);
    }

    /**
     * 更新书签
     * 旧端点： PUT /workflow/bookmark/update
     */
    @PutMapping("/update")
    @Operation(summary = "更新书签", description = "更新书签信息")
    @SaCheckPermission("workflow:bookmark:edit")
    public R<Void> updateBookmark(@RequestBody BookmarkUpdateRequest request) {
        log.info("更新书签: id={}, name={}", request.getId(), request.getBookmarkName());
        bookmarkApplicationService.updateBookmark(request);
        return R.ok();
    }

    /**
     * 删除书签
     * 旧端点： DELETE /workflow/bookmark/delete
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除书签", description = "删除指定的书签")
    @SaCheckPermission("workflow:bookmark:edit")
    public R<Void> deleteBookmark(
            @Parameter(description = "书签ID") @RequestParam Long id,
            @Parameter(description = "用户ID") @RequestParam Long userId) {
        log.info("删除书签: id={}, userId={}", id, userId);
        bookmarkApplicationService.deleteBookmark(id, userId);
        return R.ok();
    }

    /**
     * 获取书签详情
     * 旧端点： GET /workflow/bookmark/detail
     */
    @GetMapping("/detail")
    @Operation(summary = "获取书签详情", description = "获取书签的详细信息")
    @SaCheckPermission("workflow:bookmark:query")
    public R<BookmarkVO> getBookmarkDetail(
            @Parameter(description = "书签ID") @RequestParam Long id) {
        log.info("获取书签详情: id={}", id);
        BookmarkVO bookmark = bookmarkApplicationService.getBookmarkById(id);
        return R.ok(bookmark);
    }

    /**
     * 检查书签是否存在
     * 旧端点： GET /workflow/bookmark/check
     */
    @GetMapping("/check")
    @Operation(summary = "检查书签是否存在", description = "检查用户是否已添加该书签")
    @SaCheckPermission("workflow:bookmark:query")
    public R<Boolean> checkBookmarkExists(
            @Parameter(description = "用户ID") @RequestParam Long userId,
            @Parameter(description = "实例ID") @RequestParam(required = false) String instId,
            @Parameter(description = "流程定义ID") @RequestParam(required = false) String procId) {
        log.info("检查书签是否存在: userId={}, instId={}, procId={}", userId, instId, procId);
        boolean exists = bookmarkApplicationService.checkBookmarkExists(userId, instId, procId);
        return R.ok(exists);
    }

    /**
     * 批量删除书签
     * 旧端点： POST /workflow/bookmark/batch-delete
     */
    @PostMapping("/batch-delete")
    @Operation(summary = "批量删除书签", description = "批量删除指定的书签")
    @SaCheckPermission("workflow:bookmark:edit")
    public R<Integer> batchDeleteBookmark(@RequestBody BatchDeleteRequest request) {
        log.info("批量删除书签: ids={}", request.getIds());
        int count = bookmarkApplicationService.batchDelete(request.getIds(), request.getUserId());
        return R.ok(count);
    }

    // ==================== 请求DTO ====================

    @lombok.Data
    public static class BatchDeleteRequest {
        private List<Long> ids;
        private Long userId;
    }
}
