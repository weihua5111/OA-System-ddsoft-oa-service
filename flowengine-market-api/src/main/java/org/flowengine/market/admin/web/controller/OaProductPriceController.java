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
import org.flowengine.market.admin.domain.bo.OaProductPriceBo;
import org.flowengine.market.admin.domain.entity.OaProductPrice;
import org.flowengine.market.admin.domain.vo.OaProductPriceVo;
import org.flowengine.market.admin.service.IOaProductPriceService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 产品价格 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品价格管理", description = "产品价格管理")
@RestController
@RequestMapping("/market/admin/product/price")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductPriceController extends BaseController {

    private final IOaProductPriceService service;

    /**
     * 分页查询价格方案列表
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取价格方案列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductPrice>> list(OaProductPriceBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductPrice> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取价格方案详情
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取价格方案详情")
    @GetMapping("/{id}")
    public R<OaProductPrice> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 获取价格方案表单数据
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取价格方案表单数据")
    @GetMapping("/form/{id}")
    public R<OaProductPriceVo> formData(@PathVariable String id) {
        return R.ok(service.getFormData(id));
    }

    /**
     * 计算价格
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "计算价格")
    @GetMapping("/count")
    public R<Map<String, Object>> countPrice(
            @RequestParam String priceId,
            @RequestParam String selectIds,
            @RequestParam Integer number) {
        Map<String, Object> result = service.getPriceCount(priceId, selectIds, number);
        return R.ok(result);
    }

    /**
     * 新增价格方案
     */
    @SaCheckPermission("market:product:price:add")
    @Operation(summary = "新增价格方案")
    @Log(title = "产品价格管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductPriceBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改价格方案
     */
    @SaCheckPermission("market:product:price:edit")
    @Operation(summary = "修改价格方案")
    @Log(title = "产品价格管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductPriceBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除价格方案
     */
    @SaCheckPermission("market:product:price:remove")
    @Operation(summary = "删除价格方案")
    @Log(title = "产品价格管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 复制价格方案
     */
    @SaCheckPermission("market:product:price:add")
    @Operation(summary = "复制价格方案")
    @Log(title = "产品价格管理", businessType = BusinessType.INSERT)
    @PostMapping("/{id}/copy")
    public R<Void> copy(@PathVariable String id) {
        return toAjax(service.copyById(id));
    }

    /**
     * 修改状态
     */
    @SaCheckPermission("market:product:price:edit")
    @Operation(summary = "修改价格方案状态")
    @Log(title = "产品价格管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable String id, @RequestParam Integer status) {
        return toAjax(service.updateStatus(id, status));
    }

    /**
     * 获取绑定版本列表
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取绑定版本列表")
    @GetMapping("/{id}/version")
    public R<List<OaProductPrice>> versionList(@PathVariable String id) {
        return R.ok(service.queryBindingVersionList(id));
    }
}
