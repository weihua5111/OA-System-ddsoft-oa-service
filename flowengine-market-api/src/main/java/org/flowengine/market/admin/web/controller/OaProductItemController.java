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
import org.flowengine.market.admin.domain.bo.OaProductItemBo;
import org.flowengine.market.admin.domain.entity.OaProductItem;
import org.flowengine.market.admin.domain.vo.OaProductItemVo;
import org.flowengine.market.admin.service.IOaProductItemService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 产品项管理 Controller
 * 对应前端: /market/product/price/list
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "产品项管理", description = "产品项管理")
@RestController
@RequestMapping("/market/product/item")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OaProductItemController extends BaseController {

    private final IOaProductItemService itemService;

    /**
     * 分页查询产品项列表
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取产品项列表")
    @GetMapping("/list")
    public R<TableDataInfo<OaProductItem>> list(OaProductItemBo bo, PageQuery pageQuery) {
        bo.setPageNum(pageQuery.getPageNum());
        bo.setPageSize(pageQuery.getPageSize());
        IPage<OaProductItem> page = itemService.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取产品项详情
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取产品项详情")
    @GetMapping("/{id}")
    public R<OaProductItem> detail(@PathVariable String id) {
        return R.ok(itemService.getById(id));
    }

    /**
     * 获取产品项表单数据
     */
    @SaCheckPermission("market:product:price:list")
    @Operation(summary = "获取产品项表单数据")
    @GetMapping("/form/{id}")
    public R<OaProductItemVo> formData(@PathVariable String id) {
        return R.ok(itemService.getFormData(id));
    }

    /**
     * 新增产品项
     */
    @SaCheckPermission("market:product:price:add")
    @Operation(summary = "新增产品项")
    @Log(title = "产品项管理", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody OaProductItemBo bo) {
        return toAjax(itemService.insert(bo));
    }

    /**
     * 修改产品项
     */
    @SaCheckPermission("market:product:price:edit")
    @Operation(summary = "修改产品项")
    @Log(title = "产品项管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody OaProductItemBo bo) {
        bo.setId(id);
        return toAjax(itemService.update(bo));
    }

    /**
     * 删除产品项
     */
    @SaCheckPermission("market:product:price:remove")
    @Operation(summary = "删除产品项")
    @Log(title = "产品项管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(itemService.deleteById(id));
    }

    /**
     * 修改产品项状态
     */
    @SaCheckPermission("market:product:price:edit")
    @Operation(summary = "修改产品项状态")
    @Log(title = "产品项管理", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/status")
    public R<Void> updateStatus(@PathVariable String id, @RequestParam Integer status) {
        return toAjax(itemService.updateStatus(id, status));
    }
}
