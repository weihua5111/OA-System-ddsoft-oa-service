package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.vo.SystemUserConfigVo;
import org.flowengine.app.web.service.SettingsActionPort;
import org.flowengine.common.core.xss.HtmlEscapeUtils;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户配置管理（/svc/basic 设置页：基础/通知/IM/悬浮/右键菜单/工作台设置）
 * <p>每用户每种配置类型一条记录，configContent 存储完整 JSON。</p>
 *
 */
@Slf4j
@Tag(name = "用户配置管理", description = "/svc/basic 设置页配置的 CRUD 接口")
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/user-config")
public class SystemUserConfigController {

    /** 传统 REST 与 Action Gateway（settings.config.*）共用同一领域端口，保证双轨同源。 */
    private final SettingsActionPort settingsActionPort;

    @SaCheckLogin
    @SaCheckPermission("system:user-config:query")
    @GetMapping("/{configType}")
    @Operation(summary = "获取当前用户指定类型的配置")
    public R<SystemUserConfigVo> get(@PathVariable String configType) {
        SystemUserConfigVo vo = settingsActionPort.getCurrentUserConfig(configType);
        return vo != null ? R.ok(vo) : R.ok(new SystemUserConfigVo());
    }

    @SaCheckLogin
    @SaCheckPermission("system:user-config:save")
    @PutMapping("/{configType}")
    @Operation(summary = "保存或更新当前用户指定类型的配置")
    public R<Void> save(@PathVariable String configType, @RequestBody Map<String, String> body) {
        String configContent = body == null ? null : body.get("configContent");
        if (configContent == null) {
            return R.fail("configContent 不能为空");
        }
        // XSS 过滤器会将引号等字符转义为 HTML 实体（如 &#34;），此处还原
        // 这样既保留了 XSS 防护，又能正确存储 JSON 字符串
        settingsActionPort.saveCurrentUserConfig(configType, HtmlEscapeUtils.unescapeHtml(configContent), null);
        return R.ok("success");
    }
}