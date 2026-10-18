package org.flowengine.ebook.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.ebook.application.dto.*;
import org.flowengine.ebook.application.service.EBookApplicationService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 电子书 Controller
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Tag(name = "电子书管理", description = "电子书管理接口")
@RestController
@RequestMapping("/ebook")
@RequiredArgsConstructor
public class EBookController {

    private final EBookApplicationService applicationService;

    @Operation(summary = "创建电子书", description = "创建新的电子书（管理员）")
    @SaCheckPermission("ebook:manage")
    @PostMapping("/create")
    public R<EBookDetailVO> create(@Validated @RequestBody EBookRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可创建电子书");
        }
        return applicationService.create(request);
    }

    @Operation(summary = "更新电子书", description = "更新电子书信息（管理员）")
    @SaCheckPermission("ebook:manage")
    @PutMapping("/update")
    public R<EBookDetailVO> update(@Validated @RequestBody EBookRequestDTO request) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可更新电子书");
        }
        return applicationService.update(request);
    }

    @Operation(summary = "删除电子书", description = "删除电子书（逻辑删除，管理员）")
    @SaCheckPermission("ebook:manage")
    @DeleteMapping("/delete/{id}")
    public R<Void> delete(@PathVariable @Parameter(description = "电子书ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可删除电子书");
        }
        return applicationService.delete(id);
    }

    @Operation(summary = "获取电子书详情", description = "获取电子书详情（含文件列表）")
    @GetMapping("/detail/{id}")
    public R<EBookDetailVO> getDetail(@PathVariable @Parameter(description = "电子书ID") String id) {
        return applicationService.getDetail(id);
    }

    @Operation(summary = "分页查询电子书", description = "分页查询电子书列表")
    @GetMapping("/page")
    public R<List<EBookDetailVO>> queryPage(@Validated EBookQueryDTO query) {
        return applicationService.queryPage(query);
    }

    @Operation(summary = "上架电子书", description = "将电子书公开（管理员）")
    @SaCheckPermission("ebook:manage")
    @PostMapping("/publish/{id}")
    public R<Void> publish(@PathVariable @Parameter(description = "电子书ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可上架电子书");
        }
        return applicationService.publish(id);
    }

    @Operation(summary = "下架电子书", description = "将电子书设为不公开（管理员）")
    @SaCheckPermission("ebook:manage")
    @PostMapping("/unpublish/{id}")
    public R<Void> unpublish(@PathVariable @Parameter(description = "电子书ID") String id) {
        if (!SecurityUtils.isAdmin()) {
            return R.fail("无权限：仅管理员可下架电子书");
        }
        return applicationService.unpublish(id);
    }

    @Operation(summary = "搜索电子书", description = "按书名搜索电子书")
    @GetMapping("/search")
    public R<List<EBookDetailVO>> search(@RequestParam @Parameter(description = "搜索关键词") String keyword) {
        return applicationService.search(keyword);
    }

    @Operation(summary = "记录阅读", description = "记录用户阅读行为，增加阅读量")
    @PostMapping("/read/{bookId}")
    public R<Void> recordRead(@PathVariable @Parameter(description = "电子书ID") String bookId) {
        return applicationService.recordRead(bookId);
    }

    @Operation(summary = "获取阅读历史", description = "获取当前登录用户的阅读历史")
    @GetMapping("/read/history")
    public R<List<EBookDetailVO>> getReadHistory(@RequestParam(required = false) @Parameter(description = "用户ID（已废弃，以登录态为准）") String userId) {
        // R2-G 低危：忽略前端传入的 userId，一律以登录态为准，避免遍历 userId 读取他人阅读史
        Long currentUserId = SecurityUtils.getUserId();
        return applicationService.getReadHistory(String.valueOf(currentUserId));
    }

    @Operation(summary = "提交书评", description = "用户提交电子书书评")
    @PostMapping("/review")
    public R<ReviewVO> submitReview(@Validated @RequestBody ReviewRequestDTO request) {
        return applicationService.submitReview(request);
    }

    @Operation(summary = "获取书评列表", description = "获取某电子书的书评列表")
    @GetMapping("/review/{bookId}")
    public R<List<ReviewVO>> getReviews(@PathVariable @Parameter(description = "电子书ID") String bookId) {
        return applicationService.getReviews(bookId);
    }

    @Operation(summary = "点赞书评", description = "对书评进行点赞")
    @PostMapping("/review/like/{reviewId}")
    public R<Void> likeReview(@PathVariable @Parameter(description = "书评ID") String reviewId) {
        return applicationService.likeReview(reviewId);
    }

    @Operation(summary = "取消点赞书评", description = "取消对书评的点赞")
    @PostMapping("/review/unlike/{reviewId}")
    public R<Void> unlikeReview(@PathVariable @Parameter(description = "书评ID") String reviewId) {
        return applicationService.unlikeReview(reviewId);
    }
}