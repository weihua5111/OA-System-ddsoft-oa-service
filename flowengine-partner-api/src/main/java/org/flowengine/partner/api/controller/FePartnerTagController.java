package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerTagCmd;
import org.flowengine.partner.application.service.FePartnerTagService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerTag;
import org.flowengine.partner.domain.query.FePartnerTagQuery;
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
 * 伙伴标签接口（契约 01 卷资源 tag，company 档）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 */
@Slf4j
@RestController("partnerTagController")
@RequestMapping("/partner/tag")
@RequiredArgsConstructor
public class FePartnerTagController {

    private final FePartnerTagService tagService;

    @SaCheckPermission("partner:tag:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerTag> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            FePartnerTagQuery query) {
        PageResult<FePartnerTag> result = tagService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:tag:query")
    @GetMapping("/{id}")
    public R<FePartnerTag> detail(@PathVariable String id) {
        return R.ok(tagService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:tag:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerTagCmd cmd) {
        return R.ok("操作成功", String.valueOf(tagService.create(cmd)));
    }

    @SaCheckPermission("partner:tag:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerTagCmd cmd) {
        tagService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:tag:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        tagService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}