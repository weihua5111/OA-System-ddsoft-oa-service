package org.flowengine.admin.web.oa.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.oa.project.dto.*;
import org.flowengine.admin.application.oa.project.service.OaCommentAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * OA评论REST API
 *
 */
@Slf4j
@RestController("feOaCommentController")
@RequiredArgsConstructor
@RequestMapping("/fe/oa/comment")
@Tag(name = "OA评论", description = "评论相关接口")
@SaCheckLogin
public class OaCommentController {

    private final OaCommentAppService commentAppService;

    @GetMapping("/list")
    @Operation(summary = "获取评论列表")
    public R<List<CommentDTO>> getList(
            @Parameter(description = "任务ID") @RequestParam String taskId) {
        log.info("获取评论列表: taskId={}", taskId);
        List<CommentDTO> comments = commentAppService.getComments(taskId);
        return R.ok(comments);
    }

    @PostMapping("/add")
    @Operation(summary = "添加评论")
    public R<Void> add(@Validated @RequestBody CommentCreateDTO dto) {
        log.info("添加评论: taskId={}", dto.getTaskId());
        commentAppService.addComment(dto);
        return R.ok("success");
    }

    @PostMapping("/like")
    @Operation(summary = "点赞评论")
    public R<Void> like(
            @Parameter(description = "评论ID") @RequestParam String commentId) {
        log.info("点赞评论: commentId={}", commentId);
        commentAppService.likeComment(commentId);
        return R.ok("success");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除评论")
    public R<Void> delete(
            @Parameter(description = "评论ID") @PathVariable String id) {
        log.info("删除评论: id={}", id);
        commentAppService.deleteComment(id);
        return R.ok("success");
    }
}
