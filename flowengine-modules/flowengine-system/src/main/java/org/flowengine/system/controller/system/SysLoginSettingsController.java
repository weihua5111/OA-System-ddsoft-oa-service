package org.flowengine.system.controller.system;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.bo.LoginSettingsBo;
import org.flowengine.system.domain.bo.LoginTemplateConfigBo;
import org.flowengine.system.domain.vo.LoginSettingsVo;
import org.flowengine.system.domain.vo.LoginTemplateConfigVo;
import org.flowengine.system.service.ISysLoginSettingsService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 登录页面设置 Controller
 * <p>
 * 前端 8 套登录风格的个性化配置（Logo、背景图、文案、第三方登录、主题色、页脚链接等），
 * 以及「全自定义」风格的自定义登录页路由。
 * 数据存储在 {@code sys_config} 表，configKey = 'sys.login.settings'。
 * </p>
 *
 * <p>接口分两类：</p>
 * <ul>
 *   <li><b>无需鉴权</b>：GET 获取当前设置 / GET 获取单模板配置 —— 登录页渲染时需未登录即可读取</li>
 *   <li><b>需鉴权</b>：POST/PUT 保存设置 —— 仅管理员可操作</li>
 * </ul>
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/loginSettings")
public class SysLoginSettingsController extends BaseController {

    private final ISysLoginSettingsService loginSettingsService;

    /**
     * 获取当前登录页完整设置
     * <p>无需鉴权，登录页渲染时调用</p>
     * <p>20261018-安全加固：原实现靠 application.yml 的 {@code security.excludes} 放行
     * {@code /system/loginSettings}，而排除规则按路径前缀匹配、不区分 HTTP 方法，
     * 连带把同前缀下的 PUT（{@link #saveSettings}）与 DELETE（{@link #resetToDefault}）
     * 一起放行，使那两处的 {@code @SaCheckPermission} 成为死代码。
     * 现改为在方法级精确放行：只有读取匿名，写入仍需 {@code system:loginSettings:edit} 权限。</p>
     */
    @SaIgnore
    @GetMapping
    public R<LoginSettingsVo> getSettings() {
        return R.ok(loginSettingsService.getLoginSettings());
    }

    /**
     * 获取单个模板配置
     * <p>无需鉴权，登录页渲染指定模板时调用</p>
     *
     * @param templateId 模板 ID：system / default / feishu / modern / darktech / minimal / gradient / custom
     */
    @SaIgnore
    @GetMapping("/template/{templateId}")
    public R<LoginTemplateConfigVo> getTemplate(@PathVariable String templateId) {
        LoginTemplateConfigVo config = loginSettingsService.getTemplateConfig(templateId);
        if (config == null) {
            return R.fail("非法的模板 ID: " + templateId);
        }
        return R.ok(config);
    }

    /**
     * 保存登录页完整设置
     * <p>需鉴权，管理员在设置页保存时调用</p>
     */
    @SaCheckPermission("system:loginSettings:edit")
    @Log(title = "登录页设置", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Void> saveSettings(@Valid @RequestBody LoginSettingsBo bo) {
        loginSettingsService.saveLoginSettings(bo);
        return R.ok();
    }

    /**
     * 保存单个模板配置
     * <p>需鉴权，编辑器单独保存某个模板时调用</p>
     *
     * @param templateId 模板 ID
     */
    @SaCheckPermission("system:loginSettings:edit")
    @Log(title = "登录页设置", businessType = BusinessType.UPDATE)
    @PutMapping("/template/{templateId}")
    public R<Void> saveTemplate(@PathVariable String templateId,
                               @Valid @RequestBody LoginTemplateConfigBo bo) {
        loginSettingsService.saveTemplateConfig(templateId, bo);
        return R.ok();
    }

    /**
     * 重置为默认设置
     * <p>需鉴权，管理员点击「恢复默认」时调用。
     * 本质是将 sys_config 中对应记录的 configValue 清空，让 getSettings() 返回默认值。</p>
     */
    @SaCheckPermission("system:loginSettings:edit")
    @Log(title = "登录页设置", businessType = BusinessType.UPDATE)
    @DeleteMapping("/reset")
    public R<Void> resetToDefault() {
        loginSettingsService.resetToDefault();
        return R.ok();
    }
}
