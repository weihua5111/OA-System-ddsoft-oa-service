package org.flowengine.asset.api.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.service.AssetDashboardAppService;
import org.flowengine.asset.application.vo.AssetDashboardVO;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 资产工作台接口。20261220-chenweihua：工作台是模块入口，只要求登录；
 * 金额字段由应用层按敏感权限裁剪，不靠权限码把入口挡在门外。
 */
@SaCheckLogin
@RestController("assetDashboardController")
@RequestMapping("/asset/dashboard")
@RequiredArgsConstructor
public class AssetDashboardController {

    private final AssetDashboardAppService dashboardAppService;

    @GetMapping("/summary")
    public R<AssetDashboardVO> summary() {
        return R.ok(dashboardAppService.summary(AssetContextFactory.current()));
    }
}
