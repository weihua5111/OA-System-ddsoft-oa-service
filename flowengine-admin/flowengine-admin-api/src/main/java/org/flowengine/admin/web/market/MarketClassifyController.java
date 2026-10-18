package org.flowengine.admin.web.market;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.service.IMarketAppClassifyService;
import org.flowengine.admin.application.market.vo.MarketAppClassifyTreeVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 应用市场-应用分类管理REST API
 * 对接前端 /market/classify/* 接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feMarketClassifyController")
@RequiredArgsConstructor
@RequestMapping("/fe/market/classify")
@Tag(name = "应用市场-应用分类管理", description = "应用市场分类管理相关接口")
public class MarketClassifyController {

    private final IMarketAppClassifyService classifyService;

    @GetMapping("/list")
    @Operation(summary = "获取分类列表", description = "获取所有应用分类列表")
    public R<List<MarketAppClassifyTreeVO>> list() {
        List<MarketAppClassifyTreeVO> list = classifyService.getList();
        return R.ok(list);
    }

    @GetMapping("/show")
    @Operation(summary = "获取显示的分类列表", description = "获取启用的应用分类列表")
    public R<List<MarketAppClassifyTreeVO>> show() {
        List<MarketAppClassifyTreeVO> list = classifyService.getShowList();
        return R.ok(list);
    }

    @GetMapping("/tree")
    @Operation(summary = "获取分类树", description = "获取应用分类的树形结构")
    public R<List<MarketAppClassifyTreeVO>> tree() {
        List<MarketAppClassifyTreeVO> tree = classifyService.getTree();
        return R.ok(tree);
    }

    @GetMapping("/{id}")
    @Operation(summary = "获取分类详情", description = "根据ID获取分类详细信息")
    public R<MarketAppClassifyTreeVO> detail(
            @Parameter(description = "分类ID") @PathVariable Long id) {
        MarketAppClassifyTreeVO detail = classifyService.getById(id);
        return R.ok(detail);
    }

    @PostMapping
    @Operation(summary = "创建分类", description = "创建新的应用分类")
    @SaCheckPermission("market:classify:edit")
    public R<Long> create(@Validated @RequestBody MarketAppClassifyCreateDTO dto) {
        Long id = classifyService.create(dto);
        return R.ok(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新分类", description = "更新分类信息")
    @SaCheckPermission("market:classify:edit")
    public R<Boolean> update(
            @Parameter(description = "分类ID") @PathVariable Long id,
            @Validated @RequestBody MarketAppClassifyUpdateDTO dto) {
        dto.setId(id);
        boolean result = classifyService.update(dto);
        return R.ok(result);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除分类", description = "删除指定分类")
    @SaCheckPermission("market:classify:edit")
    public R<Boolean> delete(
            @Parameter(description = "分类ID") @PathVariable Long id) {
        boolean result = classifyService.delete(id);
        return R.ok(result);
    }
}
