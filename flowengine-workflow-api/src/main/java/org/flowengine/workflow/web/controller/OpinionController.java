package org.flowengine.workflow.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.workflow.service.OpinionApplicationService;
import org.flowengine.workflow.application.workflow.service.OpinionScoreApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.workflow.web.dto.OpinionScoreRequest;
import org.flowengine.workflow.web.dto.OpinionScoreResponse;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 流程意见控制器 - 2.10 意见与评分
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/workflow/opinion", "/workflow/workflow/approval/opinion"})
@Tag(name = "流程意见管理", description = "2.10 意见与评分 - 意见评分相关接口")
public class OpinionController {

    private final OpinionApplicationService opinionApplicationService;
    private final OpinionScoreApplicationService opinionScoreApplicationService;

    /**
     * 意见评分
     * 旧端点： /inststep/addOpinionScore
     */
    @PostMapping("/{opinionId}/score")
    @Operation(summary = "意见评分", description = "对意见进行星级评分(1-5星)，一个用户只能评分一次，重复评分会更新评分")
    @SaCheckPermission("workflow:opinion:score")
    public R<OpinionScoreResponse> addOpinionScore(
            @Parameter(description = "意见ID") @PathVariable @NotBlank String opinionId,
            @RequestBody @Validated OpinionScoreRequest request) {

        Long userId = StpUtil.getLoginIdAsLong();
        String userName = StpUtil.getLoginDevice();

        log.info("意见评分: opinionId={}, score={}, userId={}", opinionId, request.score(), userId);

        Long scoreId = opinionScoreApplicationService.addOpinionScore(
                opinionId, userId, userName, request.score(), request.scoreType());

        Map<String, Object> stats = opinionScoreApplicationService.getOpinionScoreStats(opinionId);

        OpinionScoreResponse response = new OpinionScoreResponse(
                scoreId,
                opinionId,
                userId,
                userName,
                request.score(),
                ((Number) stats.get("averageScore")).doubleValue(),
                ((Number) stats.get("scoreCount")).intValue()
        );

        return R.ok(response);
    }

    /**
     * 获取意见评分统计
     */
    @GetMapping("/{opinionId}/score/stats")
    @Operation(summary = "获取意见评分统计", description = "获取意见的平均分和评分人数")
    @SaCheckPermission("workflow:opinion:query")
    public R<Map<String, Object>> getOpinionScoreStats(
            @Parameter(description = "意见ID") @PathVariable @NotBlank String opinionId) {
        log.info("获取意见评分统计: opinionId={}", opinionId);
        Map<String, Object> stats = opinionScoreApplicationService.getOpinionScoreStats(opinionId);
        return R.ok(stats);
    }

    /**
     * 获取用户对意见的评分
     */
    @GetMapping("/{opinionId}/score/user")
    @Operation(summary = "获取用户对意见的评分", description = "获取当前用户对指定意见的评分")
    @SaCheckPermission("workflow:opinion:query")
    public R<OpinionScoreResponse> getUserOpinionScore(
            @Parameter(description = "意见ID") @PathVariable @NotBlank String opinionId) {
        Long userId = StpUtil.getLoginIdAsLong();
        log.info("获取用户对意见的评分: opinionId={}, userId={}", opinionId, userId);

        var score = opinionScoreApplicationService.getUserOpinionScore(opinionId, userId);
        if (score == null) {
        return new R<>(R.SUCCESS_CODE, "success", null);
        }

        OpinionScoreResponse response = new OpinionScoreResponse(
                score.getId(),
                score.getOpinionId(),
                score.getUserId(),
                score.getUserName(),
                score.getScore(),
                null,
                null
        );

        return R.ok(response);
    }

    /**
     * 删除意见评分
     */
    @DeleteMapping("/score/{scoreId}")
    @Operation(summary = "删除意见评分", description = "删除指定的意见评分")
    @SaCheckPermission("workflow:opinion:score")
    public R<Void> deleteOpinionScore(
            @Parameter(description = "评分ID") @PathVariable @NotNull Long scoreId) {
        log.info("删除意见评分: scoreId={}", scoreId);
        opinionScoreApplicationService.deleteOpinionScore(scoreId);
        return R.ok();
    }
}
