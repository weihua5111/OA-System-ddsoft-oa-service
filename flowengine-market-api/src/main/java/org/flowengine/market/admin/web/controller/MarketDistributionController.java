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
import org.flowengine.market.admin.domain.bo.MarketDistributionBo;
import org.flowengine.market.admin.domain.entity.MarketDistribution;
import org.flowengine.market.admin.service.IMarketDistributionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 市场分配 Controller
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Validated
@Tag(name = "市场分配管理", description = "市场分配管理")
@RestController
@RequestMapping("/market/distribution")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.market", name = "enabled", havingValue = "true", matchIfMissing = false)
public class MarketDistributionController extends BaseController {

    private final IMarketDistributionService service;

    /**
     * 分页查询分配列表
     */
    @SaCheckPermission("market:distribution:list")
    @Operation(summary = "获取分配列表")
    @GetMapping("/list")
    public R<TableDataInfo<MarketDistribution>> list(MarketDistributionBo bo, PageQuery pageQuery) {
        IPage<MarketDistribution> page = service.queryPageList(bo);
        return R.ok(TableDataInfo.build(page));
    }

    /**
     * 获取分配详情
     */
    @SaCheckPermission("market:distribution:list")
    @Operation(summary = "获取分配详情")
    @GetMapping("/{id}")
    public R<MarketDistribution> detail(@PathVariable String id) {
        return R.ok(service.getById(id));
    }

    /**
     * 新增分配
     */
    @SaCheckPermission("market:distribution:add")
    @Operation(summary = "新增分配")
    @Log(title = "市场分配", businessType = BusinessType.INSERT)
    @PostMapping
    public R<Void> add(@Validated @RequestBody MarketDistributionBo bo) {
        return toAjax(service.insert(bo));
    }

    /**
     * 删除分配
     */
    @SaCheckPermission("market:distribution:remove")
    @Operation(summary = "删除分配")
    @Log(title = "市场分配", businessType = BusinessType.DELETE)
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        return toAjax(service.deleteById(id));
    }

    /**
     * 批量分配
     */
    @SaCheckPermission("market:distribution:add")
    @Operation(summary = "批量分配")
    @Log(title = "市场分配", businessType = BusinessType.INSERT)
    @PostMapping("/batch")
    public R<Void> batchAdd(@Validated @RequestBody MarketDistributionBo bo) {
        return toAjax(service.batchInsert(bo));
    }
}
