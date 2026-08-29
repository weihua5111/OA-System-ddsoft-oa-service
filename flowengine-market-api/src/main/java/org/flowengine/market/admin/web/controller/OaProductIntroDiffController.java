package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.OaProductIntroDiffBo;
import org.flowengine.market.admin.domain.entity.OaProductIntroDiff;
import org.flowengine.market.admin.service.IOaProductIntroDiffService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 产品自定义配置 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品自定义配置管理", description = "产品自定义配置管理")
@RestController
@RequestMapping("/market/product/intro/diff")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductIntroDiffController extends BaseController {

    private final IOaProductIntroDiffService service;

    /**
     * 分页查询配置列表
     */
    @SaCheckPermission("market:product:intro:list")
    @Operation(summary = "获取配置列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductIntroDiff>> list(OaProductIntroDiffBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductIntroDiff> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取配置详情
     */
    @SaCheckPermission("market:product:intro:list")
    @Operation(summary = "获取配置详情")
    @GetMapping("/{id}")
    public R<OaProductIntroDiff> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增配置
     */
    @SaCheckPermission("market:product:intro:add")
    @Operation(summary = "新增配置")
    @Log(title = "产品自定义配置管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductIntroDiffBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改配置
     */
    @SaCheckPermission("market:product:intro:edit")
    @Operation(summary = "修改配置")
    @Log(title = "产品自定义配置管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductIntroDiffBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除配置
     */
    @SaCheckPermission("market:product:intro:remove")
    @Operation(summary = "删除配置")
    @Log(title = "产品自定义配置管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 根据产品ID获取配置列表
     */
    @SaCheckPermission("market:product:intro:list")
    @Operation(summary = "获取产品配置列表")
    @GetMapping("/product/{productId}")
    public R<List<OaProductIntroDiff>> productList(@PathVariable String productId) {
        return R.ok(service.queryByProductId(productId));
    }
}
