package org.flowengine.okr.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.okr.api.vo.PageResultVO;
import org.flowengine.okr.application.service.ReviewApplicationService;
import org.flowengine.okr.domain.common.PageResult;
import org.flowengine.okr.domain.entity.FeOkrReview;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 复盘接口（方案 §4 M11）。
 * 20261010-chenweihua：草稿保存与提交分成两个端点——
 * 前端编辑时反复调 draft（不校验四维），点提交时调 submit（校验四维齐全）。
 */
@Slf4j
@RestController("okrReviewController")
@RequestMapping("/okr/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewApplicationService reviewService;

    /** 复盘分页列表 */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/page")
    public R<PageResultVO<FeOkrReview>> page(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             @RequestParam(required = false) Long cycleId,
                                             @RequestParam(required = false) Long deptId,
                                             @RequestParam(required = false) String status) {
        PageResult<FeOkrReview> result = reviewService.page(pageNum, pageSize, cycleId, deptId, status);
        return R.ok(PageResultVO.of(result.getRows(), result.getTotal(), result.getPageNum(), result.getPageSize()));
    }

    /** 学习库（全公司可见的已提交复盘） */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/library")
    public R<List<FeOkrReview>> library(@RequestParam(defaultValue = "20") int limit) {
        return R.ok(reviewService.library(limit));
    }

    /**
     * 学习库检索：按关键词在某个维度（或全部维度）里找。
     *
     * <p>20261010-chenweihua：不能检索的学习库只是一份没人会读的归档。
     * {@code keyword} 为空时退化为「浏览最新若干条」，前端不必分两个接口调用；
     * {@code dimension} 传非法值不报错，按全维度处理——前端拼错枚举名不该让整页挂掉。
     *
     * @param keyword   关键词，可空
     * @param dimension title/goodPoints/badPoints/learnings/nextActions，可空表示全维度
     * @param limit     条数，非法值回落默认
     */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/library/search")
    public R<List<FeOkrReview>> searchLibrary(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String dimension,
            @RequestParam(defaultValue = "20") int limit) {
        return R.ok(reviewService.searchLibrary(keyword, dimension, limit));
    }

    /**
     * 复制上季：取源周期已提交的复盘要点，作为本季规划的参考材料。
     *
     * <p>只读接口——返回的是文本参考，<b>不含任何进度/指标数值</b>。
     * 若把上季完成度带进新季，考核分母会被静默污染，故返回结构体刻意为纯文本。
     */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/carry/{fromCycleId}")
    public R<ReviewApplicationService.LastCycleCarry> carry(@PathVariable Long fromCycleId) {
        return R.ok(reviewService.carryFromCycle(fromCycleId));
    }

    /** 某周期的复盘列表 */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/cycle/{cycleId}")
    public R<List<FeOkrReview>> listByCycle(@PathVariable Long cycleId) {
        return R.ok(reviewService.listByCycle(cycleId));
    }

    /** 复盘详情 */
    @SaCheckPermission("okr:review:list")
    @GetMapping("/{id}")
    public R<FeOkrReview> detail(@PathVariable Long id) {
        return R.ok(reviewService.detail(id));
    }

    /** 保存草稿（允许字段不全） */
    @SaCheckPermission("okr:review:edit")
    @PostMapping("/draft")
    public R<Long> saveDraft(@RequestBody FeOkrReview review) {
        return R.ok(reviewService.saveDraft(review));
    }

    /** 提交复盘（四维必须齐全） */
    @SaCheckPermission("okr:review:edit")
    @PostMapping("/submit")
    public R<Long> submit(@RequestBody FeOkrReview review) {
        return R.ok(reviewService.submit(review));
    }

    /** 分享 / 取消分享到学习库 */
    @SaCheckPermission("okr:review:edit")
    @PostMapping("/{id}/share")
    public R<Void> share(@PathVariable Long id, @RequestParam(defaultValue = "true") boolean shared) {
        reviewService.share(id, shared);
        return R.ok();
    }

    /** 删除复盘 */
    @SaCheckPermission("okr:review:edit")
    @PostMapping("/{id}/remove")
    public R<Void> remove(@PathVariable Long id) {
        reviewService.remove(id);
        return R.ok();
    }
}
