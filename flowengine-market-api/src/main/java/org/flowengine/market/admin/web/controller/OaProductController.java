package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.OaProductBo;
import org.flowengine.market.admin.domain.entity.OaProduct;
import org.flowengine.market.admin.domain.vo.OaProductVo;
import org.flowengine.market.admin.domain.vo.ProductStatisticsVo;
import org.flowengine.market.admin.service.IOaProductService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 产品 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品管理", description = "产品管理")
@RestController
@RequestMapping("/market/product")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductController extends BaseController {

    private final IOaProductService service;

    /**
     * 分页查询产品列表
     */
    @SaCheckPermission("market:product:list")
    @Operation(summary = "获取产品列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProduct>> list(OaProductBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProduct> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取产品详情
     */
    @SaCheckPermission("market:product:list")
    @Operation(summary = "获取产品详情")
    @GetMapping("/{id}")
    public R<OaProduct> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 获取产品表单数据
     */
    @SaCheckPermission("market:product:list")
    @Operation(summary = "获取产品表单数据")
    @GetMapping("/form/{id}")
    public R<OaProductVo> formData(@PathVariable String id) {
        return R.ok(service.getFormData(id));
    }

    /**
     * 新增产品
     */
    @SaCheckPermission("market:product:add")
    @Operation(summary = "新增产品")
    @Log(title = "产品管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改产品
     */
    @SaCheckPermission("market:product:edit")
    @Operation(summary = "修改产品")
    @Log(title = "产品管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除产品
     */
    @SaCheckPermission("market:product:remove")
    @Operation(summary = "删除产品")
    @Log(title = "产品管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 复制产品
     */
    @SaCheckPermission("market:product:add")
    @Operation(summary = "复制产品")
    @Log(title = "产品管理", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/copy")
    public R<Void> copy(@PathVariable String id) {
        return toAjax(service.copyById(id));
    }

    /**
     * 获取版本列表
     */
    @SaCheckPermission("market:product:list")
    @Operation(summary = "获取版本列表")
    @GetMapping("/{id}/version")
    public R<List<OaProduct>> versionList(@PathVariable String id) {
        return R.ok(service.queryVersionList(id));
    }

    /**
     * 获取产品统计信息
     * 对应前端: /community/oa/product/statistics
     */
    @SaCheckPermission("market:product:list")
    @Operation(summary = "获取产品统计信息")
    @GetMapping("/statistics")
    public R<ProductStatisticsVo> statistics() {
        Map<String, Object> stats = service.getStatistics();
        ProductStatisticsVo vo = new ProductStatisticsVo();
        vo.setTotal(((Number) stats.getOrDefault("total", 0)).longValue());
        vo.setOnShelf(((Number) stats.getOrDefault("onShelf", 0)).longValue());
        vo.setOffShelf(((Number) stats.getOrDefault("offShelf", 0)).longValue());
        vo.setRecentlyAdded(0L);
        return R.ok(vo);
    }
}
