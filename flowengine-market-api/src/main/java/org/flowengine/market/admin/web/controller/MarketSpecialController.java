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
import org.flowengine.market.admin.domain.bo.MarketSpecialBo;
import org.flowengine.market.admin.domain.entity.MarketSpecial;
import org.flowengine.market.admin.service.IMarketSpecialService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 专题管理 Controller
 * 支持服务专题、事项专题、系统专题
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "专题管理", description = "专题管理")
@RestController
@RequestMapping("/market/special")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketSpecialController extends BaseController {

    private final IMarketSpecialService service;

    /**
     * 分页查询服务专题列表
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取服务专题列表")
    @GetMapping("/service/list")
    public R<TableDataInfo<MarketSpecial>> serviceList(MarketSpecialBo bo, PageQuery pageQuery) {
        IPage<MarketSpecial> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 查询服务专题列表(不分页)
     */
    @Operation(summary = "获取服务专题列表(不分页)")
    @GetMapping("/service/simpleList")
    public R<List<MarketSpecial>> serviceSimpleList(MarketSpecialBo bo) {
        return R.ok(service.queryList(bo));
    }

    /**
     * 获取服务专题详情
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取服务专题详情")
    @GetMapping("/service/{id}")
    public R<MarketSpecial> serviceDetail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增服务专题
     */
    @SaCheckPermission("market:special:add")
    @Operation(summary = "新增服务专题")
    @Log(title = "服务专题", businessType = BusinessType.INSERT)
    @PostMapping("/service")
    public R<Void> serviceAdd(@Validated @RequestBody MarketSpecialBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改服务专题
     */
    @SaCheckPermission("market:special:edit")
    @Operation(summary = "修改服务专题")
    @Log(title = "服务专题", businessType = BusinessType.UPDATE)
    @PutMapping("/service/{id}")
    public R<Void> serviceEdit(@PathVariable String id, @Validated @RequestBody MarketSpecialBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除服务专题
     */
    @SaCheckPermission("market:special:remove")
    @Operation(summary = "删除服务专题")
    @Log(title = "服务专题", businessType = BusinessType.DELETE)
    @DeleteMapping("/service/{id}")
    public R<Void> serviceRemove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 分页查询事项专题列表
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取事项专题列表")
    @GetMapping("/work/list")
    public R<TableDataInfo<MarketSpecial>> workList(MarketSpecialBo bo, PageQuery pageQuery) {
        IPage<MarketSpecial> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 查询事项专题列表(不分页)
     */
    @Operation(summary = "获取事项专题列表(不分页)")
    @GetMapping("/work/simpleList")
    public R<List<MarketSpecial>> workSimpleList(MarketSpecialBo bo) {
        return R.ok(service.queryList(bo));
    }

    /**
     * 获取事项专题详情
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取事项专题详情")
    @GetMapping("/work/{id}")
    public R<MarketSpecial> workDetail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增事项专题
     */
    @SaCheckPermission("market:special:add")
    @Operation(summary = "新增事项专题")
    @Log(title = "事项专题", businessType = BusinessType.INSERT)
    @PostMapping("/work")
    public R<Void> workAdd(@Validated @RequestBody MarketSpecialBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改事项专题
     */
    @SaCheckPermission("market:special:edit")
    @Operation(summary = "修改事项专题")
    @Log(title = "事项专题", businessType = BusinessType.UPDATE)
    @PutMapping("/work/{id}")
    public R<Void> workEdit(@PathVariable String id, @Validated @RequestBody MarketSpecialBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除事项专题
     */
    @SaCheckPermission("market:special:remove")
    @Operation(summary = "删除事项专题")
    @Log(title = "事项专题", businessType = BusinessType.DELETE)
    @DeleteMapping("/work/{id}")
    public R<Void> workRemove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 分页查询系统专题列表
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取系统专题列表")
    @GetMapping("/app/list")
    public R<TableDataInfo<MarketSpecial>> appList(MarketSpecialBo bo, PageQuery pageQuery) {
        IPage<MarketSpecial> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 查询系统专题列表(不分页)
     */
    @Operation(summary = "获取系统专题列表(不分页)")
    @GetMapping("/app/simpleList")
    public R<List<MarketSpecial>> appSimpleList(MarketSpecialBo bo) {
        return R.ok(service.queryList(bo));
    }

    /**
     * 获取系统专题详情
     */
    @SaCheckPermission("market:special:list")
    @Operation(summary = "获取系统专题详情")
    @GetMapping("/app/{id}")
    public R<MarketSpecial> appDetail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增系统专题
     */
    @SaCheckPermission("market:special:add")
    @Operation(summary = "新增系统专题")
    @Log(title = "系统专题", businessType = BusinessType.INSERT)
    @PostMapping("/app")
    public R<Void> appAdd(@Validated @RequestBody MarketSpecialBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 修改系统专题
     */
    @SaCheckPermission("market:special:edit")
    @Operation(summary = "修改系统专题")
    @Log(title = "系统专题", businessType = BusinessType.UPDATE)
    @PutMapping("/app/{id}")
    public R<Void> appEdit(@PathVariable String id, @Validated @RequestBody MarketSpecialBo bo) {
        bo.setId(id);
        return toAjax(service.update(bo));
    }

    /**
     * 删除系统专题
     */
    @SaCheckPermission("market:special:remove")
    @Operation(summary = "删除系统专题")
    @Log(title = "系统专题", businessType = BusinessType.DELETE)
    @DeleteMapping("/app/{id}")
    public R<Void> appRemove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 浏览专题
     */
    @Operation(summary = "浏览专题")
    @GetMapping("/{id}/view")
    public R<Void> view(@PathVariable String id) {
        return toAjax(service.view(id));
    }

    /**
     * 点赞专题
     */
    @Operation(summary = "点赞专题")
    @PostMapping("/{id}/like")
    public R<Void> like(@PathVariable String id) {
        return toAjax(service.like(id));
    }
}
