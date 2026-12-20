package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.ActionDTO;
import org.flowengine.asset.application.dto.BillSaveDTO;
import org.flowengine.asset.application.service.BillAppService;
import org.flowengine.asset.application.vo.BillVO;
import org.flowengine.asset.domain.model.query.BillQuery;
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
 * 资产单据接口（8 端点）。
 */
@SaCheckLogin
@RestController("assetBillController")
@RequestMapping("/asset/bill")
@RequiredArgsConstructor
public class BillController {

    private final BillAppService billAppService;

    @SaCheckPermission("asset:bill:list")
    @GetMapping("/page")
    public R<PageResult<BillVO>> page(@RequestParam(defaultValue = "1") int pageNum,
                                      @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) String billType,
                                      @RequestParam(required = false) String approveStatus,
                                      @RequestParam(required = false) String keyword) {
        return R.ok(billAppService.page(AssetContextFactory.current(), pageNum, pageSize,
                new BillQuery(billType, approveStatus, keyword)));
    }

    @SaCheckPermission("asset:bill:list")
    @GetMapping("/{id}")
    public R<BillVO> detail(@PathVariable String id) {
        return R.ok(billAppService.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:bill:add")
    @PostMapping
    public R<BillVO> add(@RequestBody BillSaveDTO dto) {
        return R.ok(billAppService.create(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:bill:edit")
    @PutMapping("/{id}/submit")
    public R<BillVO> submit(@PathVariable String id, @RequestBody(required = false) ActionDTO dto) {
        return R.ok(billAppService.submit(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:bill:approve")
    @PutMapping("/{id}/approve")
    public R<BillVO> approve(@PathVariable String id, @RequestBody(required = false) ActionDTO dto) {
        return R.ok(billAppService.approve(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:bill:effect")
    @PutMapping("/{id}/effect")
    public R<BillVO> effect(@PathVariable String id, @RequestBody(required = false) ActionDTO dto) {
        return R.ok(billAppService.effect(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:bill:reverse")
    @PutMapping("/{id}/reverse")
    public R<BillVO> reverse(@PathVariable String id, @RequestBody(required = false) ActionDTO dto) {
        return R.ok(billAppService.reverse(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:bill:edit")
    @PutMapping("/{id}/cancel")
    public R<BillVO> cancel(@PathVariable String id, @RequestBody(required = false) ActionDTO dto) {
        return R.ok(billAppService.cancel(AssetContextFactory.current(), id, dto));
    }
}
