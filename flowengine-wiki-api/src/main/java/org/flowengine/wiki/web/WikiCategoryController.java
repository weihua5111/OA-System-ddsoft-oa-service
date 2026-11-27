package org.flowengine.wiki.web;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.wiki.application.dto.CategoryCmd;
import org.flowengine.wiki.application.dto.CategoryNodeVO;
import org.flowengine.wiki.application.service.CategoryApplicationService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 百科目录接口。
 * 20261127-chenweihua：树查询全员可用；增删改挂 wiki:category:edit。
 */
@RestController("wikiCategoryController")
@RequestMapping("/wiki/category")
@RequiredArgsConstructor
public class WikiCategoryController {

    private final CategoryApplicationService categoryApplicationService;

    /** 空间目录树（含直属已发布文档数） */
    @GetMapping("/tree")
    public R<List<CategoryNodeVO>> tree(@RequestParam String spaceId) {
        return R.ok(categoryApplicationService.tree(WikiIds.require(spaceId, "空间ID")));
    }

    @SaCheckPermission("wiki:category:edit")
    @PostMapping
    public R<String> create(@RequestBody CategoryCmd cmd) {
        Long id = categoryApplicationService.create(cmd, LoginHelper.getUserId());
        return R.ok("操作成功", String.valueOf(id));
    }

    @SaCheckPermission("wiki:category:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable String id, @RequestBody CategoryCmd cmd) {
        categoryApplicationService.update(WikiIds.require(id, "目录ID"), cmd, LoginHelper.getUserId());
        return R.ok();
    }

    @SaCheckPermission("wiki:category:edit")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        categoryApplicationService.delete(WikiIds.require(id, "目录ID"));
        return R.ok();
    }
}
