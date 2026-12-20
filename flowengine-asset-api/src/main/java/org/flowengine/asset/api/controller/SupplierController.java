package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.dto.SupplierSaveDTO;
import org.flowengine.asset.application.service.SupplierAppService;
import org.flowengine.asset.application.vo.SupplierVO;
import org.flowengine.asset.domain.model.query.SupplierQuery;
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
 * 供应商接口（4 端点）。
 */
@SaCheckLogin
@RestController("assetSupplierController")
@RequestMapping("/asset/supplier")
@RequiredArgsConstructor
public class SupplierController {

    private final SupplierAppService supplierAppService;

    @SaCheckPermission("asset:supplier:list")
    @GetMapping("/page")
    public R<PageResult<SupplierVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                          @RequestParam(defaultValue = "20") int pageSize,
                                          @RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String status,
                                          @RequestParam(required = false) String supplierType) {
        return R.ok(supplierAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new SupplierQuery(keyword, status, supplierType)));
    }

    @SaCheckPermission("asset:supplier:add")
    @PostMapping
    public R<SupplierVO> add(@RequestBody SupplierSaveDTO dto) {
        return R.ok(supplierAppService.add(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:supplier:edit")
    @PutMapping("/{id}")
    public R<SupplierVO> update(@PathVariable String id, @RequestBody SupplierSaveDTO dto) {
        return R.ok(supplierAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:supplier:edit")
    @PutMapping("/{id}/status")
    public R<SupplierVO> status(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(supplierAppService.status(AssetContextFactory.current(), id, dto));
    }
}
