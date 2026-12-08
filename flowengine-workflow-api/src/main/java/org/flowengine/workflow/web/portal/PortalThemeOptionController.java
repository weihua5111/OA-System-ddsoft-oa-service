package org.flowengine.workflow.web.portal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.application.portal.dto.PortalThemeOptionDTO;
import org.flowengine.workflow.application.portal.service.PortalThemeOptionApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 门户主题配置控制器
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/portal/theme")
@Tag(name = "门户主题配置", description = "门户主题的查询和切换管理")
@SaCheckLogin
public class PortalThemeOptionController {

    private final PortalThemeOptionApplicationService themeService;

    /**
     * 获取所有可用主题
     */
    @GetMapping("/list")
    @Operation(summary = "获取主题列表", description = "获取所有可用的门户主题配置")
    public R<List<PortalThemeOptionDTO>> getAllThemes() {
        return R.ok(themeService.getAllThemes());
    }

    /**
     * 根据Key获取主题
     */
    @GetMapping("/{themeKey}")
    @Operation(summary = "获取主题详情", description = "根据主题Key获取主题详细信息")
    public R<PortalThemeOptionDTO> getThemeByKey(
            @Parameter(description = "主题Key") @PathVariable String themeKey) {
        return R.ok(themeService.getThemeByKey(themeKey));
    }

    /**
     * 获取默认主题
     */
    @GetMapping("/default")
    @Operation(summary = "获取默认主题", description = "获取当前默认的门户主题")
    public R<PortalThemeOptionDTO> getDefaultTheme() {
        return R.ok(themeService.getDefaultTheme());
    }

    /**
     * 获取亮色主题
     */
    @GetMapping("/light")
    @Operation(summary = "获取亮色主题", description = "获取所有亮色主题")
    public R<List<PortalThemeOptionDTO>> getLightThemes() {
        return R.ok(themeService.getLightThemes());
    }

    /**
     * 获取暗色主题
     */
    @GetMapping("/dark")
    @Operation(summary = "获取暗色主题", description = "获取所有暗色主题")
    public R<List<PortalThemeOptionDTO>> getDarkThemes() {
        return R.ok(themeService.getDarkThemes());
    }
}
