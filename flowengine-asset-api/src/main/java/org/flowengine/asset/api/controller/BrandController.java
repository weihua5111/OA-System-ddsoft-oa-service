package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.BrandSaveDTO;
import org.flowengine.asset.application.service.BrandAppService;
import org.flowengine.asset.application.vo.BrandVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 品牌接口（2 端点）。
 */
@SaCheckLogin
@RestController("assetBrandController")
@RequestMapping("/asset/brand")
@RequiredArgsConstructor
public class BrandController {

    private final BrandAppService brandAppService;

    @SaCheckPermission("asset:brand:list")
    @GetMapping("/list")
    public R<List<BrandVO>> list(@RequestParam(required = false) String keyword) {
        return R.ok(brandAppService.list(AssetContextFactory.current(), keyword));
    }

    @SaCheckPermission("asset:brand:add")
    @PostMapping
    public R<BrandVO> add(@RequestBody BrandSaveDTO dto) {
        return R.ok(brandAppService.add(AssetContextFactory.current(), dto));
    }
}
