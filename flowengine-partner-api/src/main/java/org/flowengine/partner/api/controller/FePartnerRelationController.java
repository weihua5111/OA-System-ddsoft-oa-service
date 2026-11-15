package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerRelationCmd;
import org.flowengine.partner.application.service.FePartnerRelationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerRelation;
import org.flowengine.partner.domain.query.FePartnerRelationQuery;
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
 * 伙伴间关系接口（契约 01 卷资源 relation，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 */
@Slf4j
@RestController("partnerRelationController")
@RequestMapping("/partner/relation")
@RequiredArgsConstructor
public class FePartnerRelationController {

    private final FePartnerRelationService relationService;

    @SaCheckPermission("partner:relation:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerRelation> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerRelationQuery query) {
        PageResult<FePartnerRelation> result = relationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:relation:query")
    @GetMapping("/{id}")
    public R<FePartnerRelation> detail(@PathVariable String id) {
        return R.ok(relationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:relation:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRelationCmd cmd) {
        return R.ok("操作成功", String.valueOf(relationService.create(cmd)));
    }

    @SaCheckPermission("partner:relation:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRelationCmd cmd) {
        relationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:relation:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        relationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}