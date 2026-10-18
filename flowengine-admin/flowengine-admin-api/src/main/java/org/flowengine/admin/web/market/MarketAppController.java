package org.flowengine.admin.web.market;

import com.baomidou.mybatisplus.core.metadata.IPage;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.service.IMarketAppService;
import org.flowengine.admin.application.market.vo.MarketAppDetailVO;
import org.flowengine.admin.application.market.vo.MarketAppSimpleVO;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 应用市场-应用管理REST API
 * 对接前端 /market/major/* 接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feMarketAppController")
@RequiredArgsConstructor
@RequestMapping("/fe/market/major")
@Tag(name = "应用市场-应用管理", description = "应用市场应用管理相关接口")
public class MarketAppController {

    private final IMarketAppService appService;

    @GetMapping("/list")
    @Operation(summary = "获取应用列表", description = "分页查询应用列表，支持按分类、精品、推荐等条件筛选")
    public R<PageResult<MarketAppDetailVO>> list(MarketAppPageDTO dto) {
        PageResult<MarketAppDetailVO> result = appService.page(dto);
        return R.ok(result);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取应用详情", description = "根据ID获取应用详细信息")
    public R<MarketAppDetailVO> detail(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        MarketAppDetailVO detail = appService.getById(id);
        return R.ok(detail);
    }

    @PostMapping
    @Operation(summary = "创建应用", description = "创建新的应用")
    @SaCheckPermission("market:app:add")
    public R<Long> create(@Validated @RequestBody MarketAppCreateDTO dto) {
        Long id = appService.create(dto);
        return R.ok(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新应用", description = "更新应用信息")
    @SaCheckPermission("market:app:edit")
    public R<Boolean> update(
            @Parameter(description = "应用ID") @PathVariable Long id,
            @Validated @RequestBody MarketAppUpdateDTO dto) {
        dto.setId(id);
        boolean result = appService.update(dto);
        return R.ok(result);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除应用", description = "删除指定应用")
    @SaCheckPermission("market:app:remove")
    public R<Boolean> delete(
            @Parameter(description = "应用ID") @PathVariable Long id) {
        boolean result = appService.delete(id);
        return R.ok(result);
    }

    @GetMapping("/boutique")
    @Operation(summary = "获取精品应用", description = "获取精品应用列表")
    public R<List<MarketAppSimpleVO>> boutiqueApps(
            @Parameter(description = "每页数量") @RequestParam(required = false) Integer limit) {
        List<MarketAppSimpleVO> list = appService.getBoutiqueApps(limit);
        return R.ok(list);
    }

    @GetMapping("/recommend")
    @Operation(summary = "获取推荐应用", description = "获取推荐应用列表")
    public R<List<MarketAppSimpleVO>> recommendApps(
            @Parameter(description = "每页数量") @RequestParam(required = false) Integer limit) {
        List<MarketAppSimpleVO> list = appService.getRecommendApps(limit);
        return R.ok(list);
    }

    @GetMapping("/search")
    @Operation(summary = "搜索应用", description = "根据关键词搜索应用")
    public R<List<MarketAppSimpleVO>> search(
            @Parameter(description = "关键词") @RequestParam String keyword,
            @Parameter(description = "每页数量") @RequestParam(required = false) Integer limit) {
        List<MarketAppSimpleVO> list = appService.search(keyword, limit);
        return R.ok(list);
    }

    @GetMapping("/installed")
    @Operation(summary = "获取已安装应用", description = "获取当前租户已安装的应用列表")
    public R<List<MarketAppSimpleVO>> installedApps() {
        List<MarketAppSimpleVO> list = appService.getInstalledApps();
        return R.ok(list);
    }
}
