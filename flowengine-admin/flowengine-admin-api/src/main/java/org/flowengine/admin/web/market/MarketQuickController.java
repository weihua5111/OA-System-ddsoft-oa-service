package org.flowengine.admin.web.market;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.service.IMarketAppService;
import org.flowengine.admin.application.market.vo.MarketAppDetailVO;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 应用市场-快速操作REST API
 * 对接前端 /market/quick/* 接口
 *
 * @author 陈伟华
 */
@Slf4j
@RestController("feMarketQuickController")
@RequiredArgsConstructor
@RequestMapping("/fe/market/quick")
@Tag(name = "应用市场-快速操作", description = "应用安装/卸载等快速操作接口")
public class MarketQuickController {

    private final IMarketAppService appService;

    @PostMapping
    @Operation(summary = "安装应用", description = "快速安装指定应用到当前租户")
    @SaCheckPermission("market:quick:edit")
    public R<Boolean> install(@Validated @RequestBody MarketAppInstallDTO dto) {
        log.info("安装应用请求: appId={}", dto.getAppId());
        boolean result = appService.install(dto.getAppId());
        return R.ok(result);
    }

    @DeleteMapping
    @Operation(summary = "卸载应用", description = "从当前租户卸载指定应用")
    @SaCheckPermission("market:quick:edit")
    public R<Boolean> uninstall(
            @Parameter(description = "应用ID") @RequestParam Long appId) {
        log.info("卸载应用请求: appId={}", appId);
        boolean result = appService.uninstall(appId);
        return R.ok(result);
    }
}
