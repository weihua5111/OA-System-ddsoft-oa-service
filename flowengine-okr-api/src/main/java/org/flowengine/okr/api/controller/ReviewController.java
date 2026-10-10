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
