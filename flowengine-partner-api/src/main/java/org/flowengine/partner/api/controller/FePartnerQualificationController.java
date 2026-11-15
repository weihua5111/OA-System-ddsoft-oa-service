package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerQualificationCmd;
import org.flowengine.partner.application.service.FePartnerQualificationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerQualification;
import org.flowengine.partner.domain.query.FePartnerQualificationQuery;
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
 * 伙伴资质证照接口（契约 01 卷资源 qualification，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 */
@Slf4j
@RestController("partnerQualificationController")
@RequestMapping("/partner/qualification")
@RequiredArgsConstructor
public class FePartnerQualificationController {

    private final FePartnerQualificationService qualificationService;

    @SaCheckPermission("partner:qualification:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerQualification> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerQualificationQuery query) {
        PageResult<FePartnerQualification> result = qualificationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:qualification:query")
    @GetMapping("/{id}")
    public R<FePartnerQualification> detail(@PathVariable String id) {
        return R.ok(qualificationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:qualification:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerQualificationCmd cmd) {
        return R.ok("操作成功", String.valueOf(qualificationService.create(cmd)));
    }

    @SaCheckPermission("partner:qualification:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerQualificationCmd cmd) {
        qualificationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:qualification:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        qualificationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
