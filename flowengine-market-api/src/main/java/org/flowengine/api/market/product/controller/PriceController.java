package org.flowengine.api.market.product.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.api.market.product.dto.*;
import org.flowengine.api.market.product.service.IPriceAppService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 价格管理接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/market/product/price")
@Tag(name = "价格管理", description = "价格管理接口")
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class PriceController {

    private final IPriceAppService priceAppService;

    /**
     * 获取价格列表
     */
    @GetMapping("/list")
    @Operation(summary = "获取价格列表")
    public R<PriceListResp> list(@Valid PriceQueryDTO query) {
        PriceListResp resp = priceAppService.listPrices(query);
        return R.ok(resp);
    }

    /**
     * 获取价格详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取价格详情")
    public R<PriceDTO> detail(
            @Parameter(description = "价格ID") @PathVariable String id) {
        PriceDTO detail = priceAppService.getPriceDetail(id);
        return R.ok(detail);
    }

    /**
     * 创建价格
     */
    @SaCheckPermission("market:product:price:add")
    @PostMapping
    @Operation(summary = "创建价格")
    public R<String> create(@Valid @RequestBody PriceCreateDTO dto) {
        String id = priceAppService.createPrice(dto);
        return R.ok(id, "价格创建成功");
    }

    /**
     * 更新价格
     */
    @SaCheckPermission("market:product:price:edit")
    @PutMapping
    @Operation(summary = "更新价格")
    public R<Void> update(@Valid @RequestBody PriceUpdateDTO dto) {
        priceAppService.updatePrice(dto);
        return R.ok();
    }

    /**
     * 删除价格
     */
    @SaCheckPermission("market:product:price:remove")
    @DeleteMapping("/{id}")
    @Operation(summary = "删除价格")
    public R<Void> delete(
            @Parameter(description = "价格ID") @PathVariable String id) {
        priceAppService.deletePrice(id);
        return R.ok();
    }

    /**
     * 批量删除价格
     */
    @SaCheckPermission("market:product:price:remove")
    @DeleteMapping("/batch/{ids}")
    @Operation(summary = "批量删除价格")
    public R<Void> batchDelete(
            @Parameter(description = "价格ID列表") @PathVariable String ids) {
        priceAppService.batchDeletePrices(ids.split(","));
        return R.ok();
    }

    /**
     * 复制价格
     */
    @SaCheckPermission("market:product:price:edit")
    @PostMapping("/{id}/copy")
    @Operation(summary = "复制价格")
    public R<String> copy(
            @Parameter(description = "价格ID") @PathVariable String id) {
        String newId = priceAppService.copyPrice(id);
        return R.ok(newId, "价格复制成功");
    }

    /**
     * 修改价格状态（上/下线）
     */
    @SaCheckPermission("market:product:price:edit")
    @PostMapping("/{id}/status")
    @Operation(summary = "修改价格状态")
    public R<Void> changeStatus(
            @Parameter(description = "价格ID") @PathVariable String id,
            @Parameter(description = "状态") @RequestParam Integer status) {
        priceAppService.changePriceStatus(id, status);
        return R.ok();
    }

    /**
     * 获取价格变更日志
     */
    @GetMapping("/log/{priceId}")
    @Operation(summary = "获取价格变更日志")
    public R<List<PriceLogDTO>> priceLog(
            @Parameter(description = "价格ID") @PathVariable String priceId) {
        List<PriceLogDTO> logs = priceAppService.getPriceChangeLog(priceId);
        return R.ok(logs);
    }

    // ==================== 字典接口 ====================

    /**
     * 获取价格类型下拉列表
     */
    @GetMapping("/dict/type")
    @Operation(summary = "获取价格类型下拉列表")
    public R<List<DictDTO>> typeDict() {
        List<DictDTO> dict = priceAppService.getTypeDict();
        return R.ok(dict);
    }

    /**
     * 获取价格状态下拉列表
     */
    @GetMapping("/dict/status")
    @Operation(summary = "获取价格状态下拉列表")
    public R<List<DictDTO>> statusDict() {
        List<DictDTO> dict = priceAppService.getStatusDict();
        return R.ok(dict);
    }
}
