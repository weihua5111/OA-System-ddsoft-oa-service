package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.F0OperationDTOs.AcceptDTO;
import org.flowengine.asset.application.dto.F0OperationDTOs.PurchaseOrderDTO;
import org.flowengine.asset.application.service.PurchaseAppService;
import org.flowengine.asset.application.vo.AcceptanceVO;
import org.flowengine.asset.application.vo.PurchaseOrderVO;
import org.flowengine.asset.domain.model.query.PurchaseOrderQuery;
import org.flowengine.common.core.domain.R;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** F0-6 购置验收接口。 */
@SaCheckLogin
@RestController("assetPurchaseController")
@RequestMapping("/asset/purchase")
@RequiredArgsConstructor
public class PurchaseController {

    private final PurchaseAppService service;

    @SaCheckPermission("asset:purchase:list")
    @GetMapping("/page")
    public R<PageResult<PurchaseOrderVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "20") int pageSize,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String supplierId) {
        return R.ok(service.page(AssetContextFactory.current(), pageNum, pageSize,
                new PurchaseOrderQuery(keyword, status,
                        org.flowengine.asset.application.service.AssetIds.parseOptional(supplierId))));
    }

    @SaCheckPermission("asset:purchase:add")
    @PostMapping
    public R<PurchaseOrderVO> create(@RequestBody PurchaseOrderDTO dto) {
        return R.ok(service.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:purchase:list")
    @GetMapping("/{id}")
    public R<PurchaseOrderVO> detail(@PathVariable String id) {
        return R.ok(service.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:purchase:accept")
    @PostMapping("/{id}/accept")
    public R<AcceptanceVO> accept(@PathVariable String id, @RequestBody AcceptDTO dto) {
        return R.ok(service.accept(AssetContextFactory.current(), id, dto));
    }
}
