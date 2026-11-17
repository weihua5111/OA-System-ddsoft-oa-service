package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSensitiveChangeCmd;
import org.flowengine.partner.application.cmd.PartnerSensitiveReviewCmd;
import org.flowengine.partner.application.service.FePartnerSensitiveChangeService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.query.FePartnerSensitiveChangeQuery;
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
 * 伙伴敏感字段变更接口（契约 01 卷资源 sensitiveChange，owner 档子资源）。
 * 20261116-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p>路径用契约通用桥接名 /partner/sensitiveChange；权限点沿用迁移 11 的 kebab-case
 * 资源段 partner:sensitive-change:*（menu 12074~12080），审批通过/驳回分别用
 * 专用 partner:sensitive-change:approve / :reject（双人复核的两个动作独立授权）。
 *
 * <p>期满流转是读时惰性判定（list/detail/approve/reject 入口先 settle），控制器无额外动作。
 */
@Slf4j
@RestController("partnerSensitiveChangeController")
@RequestMapping("/partner/sensitiveChange")
@RequiredArgsConstructor
public class FePartnerSensitiveChangeController {

    private final FePartnerSensitiveChangeService sensitiveChangeService;

    @SaCheckPermission("partner:sensitive-change:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerSensitiveChange> list(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        FePartnerSensitiveChangeQuery query) {
        PageResult<FePartnerSensitiveChange> result = sensitiveChangeService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sensitive-change:query")
    @GetMapping("/{id}")
    public R<FePartnerSensitiveChange> detail(@PathVariable String id) {
        return R.ok(sensitiveChangeService.detail(PartnerIds.parse(id)));
    }

    /** 提交变更申请：成功文案契约固定「变更申请已提交，等待双人复核」，data 仍回 id 供前端回填 */
    @SaCheckPermission("partner:sensitive-change:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerSensitiveChangeCmd cmd) {
        return R.ok("变更申请已提交，等待双人复核", String.valueOf(sensitiveChangeService.create(cmd)));
    }

    @SaCheckPermission("partner:sensitive-change:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerSensitiveChangeCmd cmd) {
        sensitiveChangeService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sensitive-change:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        sensitiveChangeService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 审批通过（契约 01 卷 §1.3）：{ id, approver }，成功文案含冷静期小时数由服务返回 */
    @SaCheckPermission("partner:sensitive-change:approve")
    @PostMapping("/approve")
    public R<Void> approve(@RequestBody PartnerSensitiveReviewCmd cmd) {
        return R.okMsg(sensitiveChangeService.approve(cmd));
    }

    /** 审批驳回（契约 01 卷 §1.3）：{ id, approver, reason }，成功文案「已驳回：{reason}」由服务返回 */
    @SaCheckPermission("partner:sensitive-change:reject")
    @PostMapping("/reject")
    public R<Void> reject(@RequestBody PartnerSensitiveReviewCmd cmd) {
        return R.okMsg(sensitiveChangeService.reject(cmd));
    }
}