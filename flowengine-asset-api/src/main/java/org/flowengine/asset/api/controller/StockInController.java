package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.StockInSaveDTO;
import org.flowengine.asset.application.service.StockInAppService;
import org.flowengine.asset.application.vo.StockInVO;
import org.flowengine.asset.domain.model.query.StockInQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 采购入库接口（4 端点）。
 */
@SaCheckLogin
@RestController("assetStockInController")
@RequestMapping("/asset/stock-in")
@RequiredArgsConstructor
public class StockInController {

    private final StockInAppService stockInAppService;

    @SaCheckPermission("asset:stockIn:list")
    @GetMapping("/page")
    public R<PageResult<StockInVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                         @RequestParam(defaultValue = "20") int pageSize,
                                         @RequestParam(required = false) String keyword,
                                         @RequestParam(required = false) String status,
                                         @RequestParam(required = false) String supplierId) {
        Long supplier = org.flowengine.asset.application.service.AssetIds.parseOptional(supplierId);
        return R.ok(stockInAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new StockInQuery(keyword, status, supplier)));
    }

    @SaCheckPermission("asset:stockIn:list")
    @GetMapping("/{id}")
    public R<StockInVO> detail(@PathVariable String id) {
        return R.ok(stockInAppService.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:stockIn:add")
    @PostMapping
    public R<StockInVO> add(@RequestBody StockInSaveDTO dto) {
        return R.ok(stockInAppService.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:stockIn:post")
    @PutMapping("/{id}/post")
    public R<StockInVO> post(@PathVariable String id) {
        return R.ok(stockInAppService.post(AssetContextFactory.current(), id));
    }
}
