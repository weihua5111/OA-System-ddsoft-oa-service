package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.LocationSaveDTO;
import org.flowengine.asset.application.dto.StatusDTO;
import org.flowengine.asset.application.service.LocationAppService;
import org.flowengine.asset.application.vo.LocationVO;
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
 * 位置树接口（5 端点）。
 */
@SaCheckLogin
@RestController("assetLocationController")
@RequestMapping("/asset/location")
@RequiredArgsConstructor
public class LocationController {

    private final LocationAppService locationAppService;

    @SaCheckPermission("asset:location:list")
    @GetMapping("/tree")
    public R<List<LocationVO>> tree() {
        return R.ok(locationAppService.tree(AssetContextFactory.current()));
    }

    @SaCheckPermission("asset:location:add")
    @PostMapping
    public R<LocationVO> add(@RequestBody LocationSaveDTO dto) {
        return R.ok(locationAppService.add(AssetContextFactory.current(), dto));
    }

    @SaCheckPermission("asset:location:edit")
    @PutMapping("/{id}")
    public R<LocationVO> update(@PathVariable String id, @RequestBody LocationSaveDTO dto) {
        return R.ok(locationAppService.update(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:location:edit")
    @PutMapping("/{id}/status")
    public R<LocationVO> status(@PathVariable String id, @RequestBody StatusDTO dto) {
        return R.ok(locationAppService.status(AssetContextFactory.current(), id, dto));
    }

    @SaCheckPermission("asset:location:remove")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable String id) {
        locationAppService.remove(AssetContextFactory.current(), id);
        return R.ok();
    }
}
