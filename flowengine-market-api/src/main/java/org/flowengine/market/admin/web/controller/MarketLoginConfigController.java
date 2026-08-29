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
import org.flowengine.market.admin.domain.bo.MarketLoginConfigBo;
import org.flowengine.market.admin.domain.entity.MarketLoginConfig;
import org.flowengine.market.admin.service.IMarketLoginConfigService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 登录配置 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "登录配置管理", description = "登录配置管理")
@RestController
@RequestMapping("/market/special/login-config")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketLoginConfigController extends BaseController {

    private final IMarketLoginConfigService service;

    /**
     * 分页查询登录配置列表
     */
    @SaCheckPermission("market:loginConfig:list")
    @Operation(summary = "获取登录配置列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketLoginConfig>> list(MarketLoginConfigBo bo, PageQuery pageQuery) {
        IPage<MarketLoginConfig> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 查询登录配置列表(不分页)
     */
    @Operation(summary = "获取登录配置列表(不分页)")
    @GetMapping("/simpleList")
    public R<List<MarketLoginConfig>> simpleList(MarketLoginConfigBo bo) {
        return R.ok(service.queryList(bo));
    }

    /**
     * 获取登录配置详情
     */
    @SaCheckPermission("market:loginConfig:list")
    @Operation(summary = "获取登录配置详情")
    @GetMapping("/{id}")
    public R<MarketLoginConfig> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增登录配置
     */
    @SaCheckPermission("market:loginConfig:add")
    @Operation(summary = "新增登录配置")
    @Log(title = "登录配置", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketLoginConfigBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改登录配置
     */
    @SaCheckPermission("market:loginConfig:edit")
    @Operation(summary = "修改登录配置")
    @Log(title = "登录配置", businessType = BusinessType.UPDATE)
    @PutMapping("/{id}")
    public R<Void> edit(@PathVariable String id, @Validated @RequestBody MarketLoginConfigBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除登录配置
     */
    @SaCheckPermission("market:loginConfig:remove")
    @Operation(summary = "删除登录配置")
    @Log(title = "登录配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 批量删除登录配置
     */
    @SaCheckPermission("market:loginConfig:remove")
    @Operation(summary = "批量删除登录配置")
    @Log(title = "登录配置", businessType = BusinessType.DELETE)
    @DeleteMapping("/batch/{ids}")
    public R<Void> removeBatch(@PathVariable List<String> ids) {
        return toAjax(service.deleteByIds(ids));
    }

    /**
     * 选择登录配置
     */
    @SaCheckPermission("market:loginConfig:edit")
    @Operation(summary = "选择登录配置")
    @Log(title = "登录配置", businessType = BusinessType.UPDATE)
    @PostMapping("/choose")
    public R<Void> chooseConfigs(@RequestParam String systemId, @RequestBody List<String> configIds) {
        return toAjax(service.chooseConfigs(systemId, configIds));
    }
}
