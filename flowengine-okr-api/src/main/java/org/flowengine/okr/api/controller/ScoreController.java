package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.service.ScoreApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrScore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 评分接口（方案 §4 M6）。
 * 20261010-chenweihua：两阶段评分的 HTTP 契约——
 * /suggest 只算不存（预览），/save 落库，/finalize 人工定稿，/lock 终态。
 */
@Slf4j
@RestController("okrScoreController")
@RequestMapping("/okr/score")
@RequiredArgsConstructor
public class ScoreController {

    private final ScoreApplicationService scoreService;

    /** 评分分页列表（评分表） */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrScore>> page(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            @RequestParam(required = false) Long cycleId,
                                            @RequestParam(required = false) String targetType,
                                            @RequestParam(required = false) Long deptId) {
        PageResult<FeOkrScore> result = scoreService.page(pageNum, pageSize, cycleId, targetType, deptId);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 某周期的全部评分 */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/list")
    public R<List<FeOkrScore>> listByCycle(@RequestParam Long cycleId) {
        return R.ok(scoreService.listByCycle(cycleId));
    }

    /**
     * 周期评分表（含权重汇总）。
     * 20261010-chenweihua：与 /list 的区别是 /list 给原始行、本端点给「算好的口径」——
     * 权重归一、未定稿取建议分、未出分剔除。前端评分表页直接用这个，
     * 不必自己再实现一遍汇总逻辑（两处实现必然口径漂移）。
     */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/sheet")
    public R<List<ScoreApplicationService.CycleScoreRow>> sheet(@RequestParam Long cycleId) {
        return R.ok(scoreService.scoreSheet(cycleId));
    }

    /**
     * 按目标汇总的周期分数（目标级加权平均）。
     * 20261010-chenweihua：返回 Map 的 key 是目标 id。
     */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/objectiveSummary")
    public R<Map<Long, BigDecimal>> objectiveSummary(@RequestParam Long cycleId) {
        return R.ok(scoreService.objectiveScoreSummary(cycleId));
    }

    /** 某 KR 的评分详情 */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/keyResult/{keyResultId}")
    public R<FeOkrScore> detailByKeyResult(@PathVariable Long keyResultId) {
        return R.ok(scoreService.detailByKeyResult(keyResultId));
    }

    /**
     * 引擎算分预览（不落库）。
     * 20261010-chenweihua：单独成端点是为了让前端能「先看再存」——
     * 评分页需要在用户调整口径前展示引擎会算出什么。
     */
    @SaCheckPermission("okr:score:list")
    @GetMapping("/suggest/{keyResultId}")
    public R<FeOkrScore> suggest(@PathVariable Long keyResultId) {
        return R.ok(scoreService.computeSuggest(keyResultId));
    }

    /** 保存引擎建议分（落库） */
    @SaCheckPermission("okr:score:score")
    @PostMapping("/save/{keyResultId}")
    public R<Long> saveSuggest(@PathVariable Long keyResultId) {
        return R.ok(scoreService.saveSuggest(keyResultId));
    }

    /** 人工定稿（改分必须说明原因） */
    @SaCheckPermission("okr:score:score")
    @PostMapping("/{id}/finalize")
    public R<Void> finalize(@PathVariable Long id,
                            @RequestParam BigDecimal finalScore,
                            @RequestParam(required = false) String adjustReason) {
        scoreService.finalizeScore(id, finalScore, adjustReason, LoginHelper.getUserId());
        return R.ok();
    }

    /** 锁定评分（终态，不可再改） */
    @SaCheckPermission("okr:score:score")
    @PostMapping("/{id}/lock")
    public R<Void> lock(@PathVariable Long id) {
        scoreService.lock(id, LoginHelper.getUserId());
        return R.ok();
    }
}
