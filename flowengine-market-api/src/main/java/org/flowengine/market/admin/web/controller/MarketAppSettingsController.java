package org.flowengine.market.admin.web.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.PageQuery;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.market.admin.domain.bo.MarketAppSettingsBo;
import org.flowengine.market.admin.domain.entity.MarketAppSettings;
import org.flowengine.market.admin.service.IMarketAppSettingsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 应用市场设置 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "应用市场设置管理", description = "应用市场设置管理")
@RestController
@RequestMapping("/market/app")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketAppSettingsController extends BaseController {

    private final IMarketAppSettingsService service;

    /**
     * 分页查询应用市场列表
     */
    @SaCheckPermission("market:app:list")
    @Operation(summary = "获取应用市场列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketAppSettings>> list(MarketAppSettingsBo bo, PageQuery pageQuery) {
        IPage<MarketAppSettings> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取应用市场详情
     */
    @SaCheckPermission("market:app:list")
    @Operation(summary = "获取应用市场详情")
    @GetMapping("/{id}")
    public R<MarketAppSettings> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增应用市场
     */
    @SaCheckPermission("market:app:add")
    @Operation(summary = "新增应用市场")
    @Log(title = "应用市场设置", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketAppSettingsBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改应用市场
     */
    @SaCheckPermission("market:app:edit")
    @Operation(summary = "修改应用市场")
    @Log(title = "应用市场设置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody MarketAppSettingsBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除应用市场
     */
    @SaCheckPermission("market:app:remove")
    @Operation(summary = "删除应用市场")
    @Log(title = "应用市场设置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 获取生效的配置
     */
    @Operation(summary = "获取生效的应用市场配置")
    @GetMapping("/config")
    public R<MarketAppSettings> config(@Parameter(description = "市场类型") @RequestParam String marketType) {
        return R.ok(service.getActiveConfig(marketType));
    }

    /**
     * 发布应用市场
     */
    @SaCheckPermission("market:app:publish")
    @Operation(summary = "发布应用市场")
    @Log(title = "应用市场设置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}/publish")
    public R<Void> publish(@PathVariable String id) {
        return toAjax(service.publish(id));
    }
}
