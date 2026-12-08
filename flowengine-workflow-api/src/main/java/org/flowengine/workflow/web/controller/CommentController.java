package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.CommentService;
import org.flowengine.workflow.application.workflow.vo.CommentVO;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 评论控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/workflow/comment")
@Tag(name = "评论管理", description = "流程评论相关接口")
@SaCheckLogin
public class CommentController {

    private final CommentService commentService;

    @GetMapping("/list")
    @Operation(summary = "获取评论列表", description = "根据实例ID获取评论列表")
    public R<List<CommentVO>> getComments(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        return R.ok(commentService.getCommentsByInstId(instId));
    }

    @GetMapping("/opinions")
    @Operation(summary = "获取意见列表", description = "获取流程意见列表（兼容旧接口 /step/opinions）")
    public R<List<CommentVO>> getOpinions(
            @Parameter(description = "实例ID") @RequestParam String instanceId,
            @Parameter(description = "步骤ID") @RequestParam(required = false) String stepId) {
        return R.ok(commentService.getOpinions(instanceId, stepId));
    }

    @GetMapping("/main")
    @Operation(summary = "获取主评论", description = "获取流程的主评论列表")
    public R<List<CommentVO>> getMainComments(
            @Parameter(description = "实例ID") @RequestParam String instId) {
        return R.ok(commentService.getMainComments(instId));
    }

    @PostMapping("/add")
    @Operation(summary = "添加评论", description = "添加流程评论")
    public R<CommentVO> addComment(@Validated @RequestBody CommentVO comment) {
        if (comment.getInstId() == null) {
            return R.fail("实例ID不能为空");
        }
        return R.ok(commentService.addCommentFromVO(comment));
    }

    @PostMapping("/reply")
    @Operation(summary = "回复评论", description = "回复指定的评论")
    public R<CommentVO> replyComment(
            @Parameter(description = "父评论ID") @RequestParam String pid,
            @Validated @RequestBody CommentVO comment) {
        return R.ok(commentService.replyCommentFromVO(pid, comment));
    }

    @DeleteMapping("/{commentId}")
    @Operation(summary = "删除评论", description = "删除指定的评论")
    public R<String> deleteComment(
            @Parameter(description = "评论ID") @PathVariable String commentId) {
        commentService.deleteComment(commentId);
        return new R<>(R.SUCCESS, "success", "删除成功");
    }

    @PutMapping("/{commentId}")
    @Operation(summary = "更新评论", description = "更新指定的评论内容")
    public R<CommentVO> updateComment(
            @Parameter(description = "评论ID") @PathVariable String commentId,
            @Parameter(description = "新内容") @RequestParam String content) {
        return R.ok(commentService.updateComment(commentId, content));
    }

    @PostMapping("/opinion-score")
    @Operation(summary = "添加意见评分", description = "为流程意见添加评分")
    public R<Void> addOpinionScore(
            @Parameter(description = "意见ID") @RequestParam String opinionId,
            @Parameter(description = "评分") @RequestParam Integer score) {
        commentService.addOpinionScore(opinionId, score);
        return R.ok("success");
    }
}
