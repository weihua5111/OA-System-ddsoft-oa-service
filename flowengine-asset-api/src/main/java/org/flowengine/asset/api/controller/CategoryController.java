package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.CategoryAttrSaveDTO;
import org.flowengine.asset.application.dto.CategorySaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.service.CategoryAppService;
import org.flowengine.asset.application.vo.CategoryAttrVO;
import org.flowengine.asset.application.vo.CategoryVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 分类树与属性模板接口（8 端点）。
 */
@SaCheckLogin
@RestController("assetCategoryController")
@RequestMapping("/asset/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryAppService categoryAppService;

    @SaCheckPermission("asset:category:list")
    @GetMapping("/tree")
    public R<List<CategoryVO>> tree() {
        return R.ok(categoryAppService.tree(AssetContextFactory.current()));
    }

    @SaCheckPermission("asset:category:add")
    @PostMapping
    public R<CategoryVO> add(@RequestBody CategorySaveDTO dto) {
        return R.ok(categoryAppService.add(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:category:edit")
    @PutMapping("/{id}")
    public R<CategoryVO> update(@PathVariable String id, @RequestBody CategorySaveDTO dto) {
        return R.ok(categoryAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:category:edit")
    @PutMapping("/{id}/status")
    public R<CategoryVO> status(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(categoryAppService.status(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:category:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        categoryAppService.remove(AssetContextFactory.current(), id);
        return R.ok();
    }

    @SaCheckPermission("asset:category:list")
    @GetMapping("/{id}/attrs")
    public R<List<CategoryAttrVO>> attrs(@PathVariable String id) {
        return R.ok(categoryAppService.attrs(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:category:add")
    @PostMapping("/{id}/attrs")
    public R<CategoryAttrVO> addAttr(@PathVariable String id, @RequestBody CategoryAttrSaveDTO dto) {
        return R.ok(categoryAppService.addAttr(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:category:edit")
    @PutMapping("/attr/{attrId}")
    public R<CategoryAttrVO> updateAttr(@PathVariable String attrId, @RequestBody CategoryAttrSaveDTO dto) {
        return R.ok(categoryAppService.updateAttr(AssetContextFactory.current(), attrId, dto));
    }
}
