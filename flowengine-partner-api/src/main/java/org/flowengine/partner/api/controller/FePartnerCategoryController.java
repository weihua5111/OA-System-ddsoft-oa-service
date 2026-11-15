package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCategoryCmd;
import org.flowengine.partner.application.service.FePartnerCategoryService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;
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
 * 伙伴分类接口（契约 01 卷资源 category，company 档）。
 * 20261115-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径参数按 String 接收，PartnerIds 统一转 Long。显式 bean 名避免撞名。
 */
@Slf4j
@RestController("partnerCategoryController")
@RequestMapping("/partner/category")
@RequiredArgsConstructor
public class FePartnerCategoryController {

    private final FePartnerCategoryService categoryService;

    @SaCheckPermission("partner:category:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerCategory> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerCategoryQuery query) {
        PageResult<FePartnerCategory> result = categoryService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:category:query")
    @GetMapping("/{id}")
    public R<FePartnerCategory> detail(@PathVariable String id) {
        return R.ok(categoryService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:category:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerCategoryCmd cmd) {
        return R.ok("操作成功", String.valueOf(categoryService.create(cmd)));
    }

    @SaCheckPermission("partner:category:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerCategoryCmd cmd) {
        categoryService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:category:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        categoryService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}