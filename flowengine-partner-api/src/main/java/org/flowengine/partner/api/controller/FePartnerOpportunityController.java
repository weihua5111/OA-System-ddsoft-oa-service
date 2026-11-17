package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCertRenewCmd;
import org.flowengine.partner.application.cmd.PartnerLeadConvertCmd;
import org.flowengine.partner.application.cmd.PartnerOppCloseCmd;
import org.flowengine.partner.application.cmd.PartnerOppReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOpportunityCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionReviewCmd;
import org.flowengine.partner.application.service.FePartnerOpportunityService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 专项商机族接口（契约 05 卷 §5.2：/partner/opportunity，穷尽 12 端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 族级复用标准动词权限（sourcing/settlement 先例）：两个 list → partner:opportunity:list；
 * 商机报备/方案创建/线索转化 → partner:opportunity:add；其余动作 → partner:opportunity:edit。
 * create 类回新 id（R.ok("操作成功", id)）；纯动作 R.ok()（00 §2.3 前端不读返回值，成功 toast 前端自弹）。
 * id 路径按 String 接收经 PartnerIds 转 Long；带 body 的动作端点把路径 id 回填进 cmd。</p>
 */
@Slf4j
@RestController("partnerOpportunityController")
@RequestMapping("/partner/opportunity")
@RequiredArgsConstructor
public class FePartnerOpportunityController {

    private final FePartnerOpportunityService opportunityService;

    // ==================== 列表 ====================

    @SaCheckPermission("partner:opportunity:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerOpportunity> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerOpportunityQuery query) {
        PageResult<FePartnerOpportunity> result = opportunityService.pageOpportunity(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:opportunity:list")
    @GetMapping("/lead/list")
    public TableDataInfo<FePartnerLead> leadList(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerLeadQuery query) {
        PageResult<FePartnerLead> result = opportunityService.pageLead(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    // ==================== 商机报备 / 推进 / 关闭 / 补录复盘 ====================

    @SaCheckPermission("partner:opportunity:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerOpportunityCmd cmd) {
        return R.ok("操作成功", String.valueOf(opportunityService.createOpportunity(cmd)));
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/{id}/advance")
    public R<Void> advance(@PathVariable String id) {
        opportunityService.advanceOpportunity(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/{id}/close")
    public R<Void> close(@PathVariable String id, @RequestBody PartnerOppCloseCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        opportunityService.closeOpportunity(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/{id}/review")
    public R<Void> backfillReview(@PathVariable String id, @RequestBody PartnerOppReviewCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        opportunityService.backfillReview(cmd);
        return R.ok();
    }

    // ==================== 线索转化 ====================

    @SaCheckPermission("partner:opportunity:add")
    @PostMapping("/lead/convert")
    public R<String> convertLead(@RequestBody PartnerLeadConvertCmd cmd) {
        return R.ok("操作成功", String.valueOf(opportunityService.convertLead(cmd)));
    }

    // ==================== 联合方案 ====================

    @SaCheckPermission("partner:opportunity:add")
    @PostMapping("/solution")
    public R<String> createSolution(@RequestBody PartnerSolutionCmd cmd) {
        return R.ok("操作成功", String.valueOf(opportunityService.createSolution(cmd)));
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/solution/{id}/submit")
    public R<Void> submitSolution(@PathVariable String id) {
        opportunityService.submitSolution(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/solution/{id}/review")
    public R<Void> reviewSolution(@PathVariable String id, @RequestBody PartnerSolutionReviewCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        opportunityService.reviewSolution(cmd);
        return R.ok();
    }

    // ==================== 里程碑 / 生态认证 ====================

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/milestone/{id}/complete")
    public R<Void> completeMilestone(@PathVariable String id) {
        opportunityService.completeMilestone(PartnerIds.parse(id));
        return R.ok();
    }

    @SaCheckPermission("partner:opportunity:edit")
    @PostMapping("/cert/{id}/renew")
    public R<Void> renewCert(@PathVariable String id, @RequestBody PartnerCertRenewCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        opportunityService.renewCert(cmd);
        return R.ok();
    }
}