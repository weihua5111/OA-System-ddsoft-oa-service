package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerReviewCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerReviewPlanCmd;
import org.flowengine.partner.application.service.FePartnerReviewPlanService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerReviewPlan;
import org.flowengine.partner.domain.query.FePartnerReviewPlanQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 伙伴复审计划接口（契约 01 卷资源 reviewPlan，owner 档子资源）。
 * 20261116-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p>路径用契约通用桥接名 /partner/reviewPlan；权限点沿用迁移 11 的 kebab-case
 * 资源段 partner:review-plan:*（menu 12068~12073），复审完成用专用 partner:review-plan:complete。
 * pending→in_progress 无专用端点，走通用 PUT（契约 §1.3）。
 */
@Slf4j
@RestController("partnerReviewPlanController")
@RequestMapping("/partner/reviewPlan")
@RequiredArgsConstructor
public class FePartnerReviewPlanController {

    private final FePartnerReviewPlanService reviewPlanService;

    @SaCheckPermission("partner:review-plan:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerReviewPlan> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   FePartnerReviewPlanQuery query) {
        PageResult<FePartnerReviewPlan> result = reviewPlanService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:review-plan:query")
    @GetMapping("/{id}")
    public R<FePartnerReviewPlan> detail(@PathVariable String id) {
        return R.ok(reviewPlanService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:review-plan:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerReviewPlanCmd cmd) {
        return R.ok("操作成功", String.valueOf(reviewPlanService.create(cmd)));
    }

    @SaCheckPermission("partner:review-plan:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerReviewPlanCmd cmd) {
        reviewPlanService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:review-plan:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        reviewPlanService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 复审完成（契约 01 卷 §1.3）：{ id, result, score, notes, expiredQualificationIds?, revokedQualificationIds? } */
    @SaCheckPermission("partner:review-plan:complete")
    @PostMapping("/complete")
    public R<Void> complete(@RequestBody PartnerReviewCompleteCmd cmd) {
        reviewPlanService.complete(cmd);
        return R.okMsg("复审结论已保存");
    }
}