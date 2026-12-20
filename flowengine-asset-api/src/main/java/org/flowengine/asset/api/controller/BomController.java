package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.BomSaveDTO;
import org.flowengine.asset.application.service.BomAppService;
import org.flowengine.asset.application.vo.BomVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 资产组件清单接口（6 端点）。
 */
@SaCheckLogin
@RestController("assetBomController")
@RequestMapping
@RequiredArgsConstructor
public class BomController {

    private final BomAppService bomAppService;

    @SaCheckPermission("asset:bom:list")
    @GetMapping("/asset/info/{assetId}/bom")
    public R<List<BomVO>> listByAsset(@PathVariable String assetId) {
        return R.ok(bomAppService.listByAsset(AssetContextFactory.current(), assetId));
    }

    @SaCheckPermission("asset:bom:add")
    @PostMapping("/asset/info/{assetId}/bom")
    public R<BomVO> add(@PathVariable String assetId, @RequestBody BomSaveDTO dto) {
        return R.ok(bomAppService.create(AssetContextFactory.current(), assetId, dto));
    }

    @SaCheckPermission("asset:bom:list")
    @GetMapping("/asset/bom/{id}")
    public R<BomVO> detail(@PathVariable String id) {
        return R.ok(bomAppService.detail(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:bom:publish")
    @PostMapping("/asset/bom/{id}/publish")
    public R<BomVO> publish(@PathVariable String id) {
        return R.ok(bomAppService.publish(AssetContextFactory.current(), id));
    }

    @SaCheckPermission("asset:bom:edit")
    @PutMapping("/asset/bom/{id}")
    public R<BomVO> update(@PathVariable String id, @RequestBody BomSaveDTO dto) {
        return R.ok(bomAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:bom:remove")
    @DeleteMapping("/asset/bom/{id}")
    public R<Void> remove(@PathVariable String id) {
        bomAppService.remove(AssetContextFactory.current(), id);
        return R.ok();
    }
}
