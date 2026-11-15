package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAdmissionCmd;
import org.flowengine.partner.application.cmd.PartnerAdmissionReviewCmd;
import org.flowengine.partner.application.service.FePartnerAdmissionService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAdmission;
import org.flowengine.partner.domain.query.FePartnerAdmissionQuery;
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
 * 伙伴准入申请接口（契约 01 卷资源 admission，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 * 审核动作 POST /review 用专用权限 partner:admission:review（迁移 11 menu 12023）。
 */
@Slf4j
@RestController("partnerAdmissionController")
@RequestMapping("/partner/admission")
@RequiredArgsConstructor
public class FePartnerAdmissionController {

    private final FePartnerAdmissionService admissionService;

    @SaCheckPermission("partner:admission:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerAdmission> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerAdmissionQuery query) {
        PageResult<FePartnerAdmission> result = admissionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:admission:query")
    @GetMapping("/{id}")
    public R<FePartnerAdmission> detail(@PathVariable String id) {
        return R.ok(admissionService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:admission:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerAdmissionCmd cmd) {
        return R.ok("操作成功", String.valueOf(admissionService.create(cmd)));
    }

    @SaCheckPermission("partner:admission:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerAdmissionCmd cmd) {
        admissionService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:admission:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        admissionService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 准入审核（契约 01 卷 §1.3）：{ id, approved, opinion } */
    @SaCheckPermission("partner:admission:review")
    @PostMapping("/review")
    public R<Void> review(@RequestBody PartnerAdmissionReviewCmd cmd) {
        admissionService.review(cmd);
        return R.ok();
    }
}