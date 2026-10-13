package org.flowengine.system.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.constant.CacheNames;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.redis.utils.CacheUtils;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysConfig;
import org.flowengine.system.domain.bo.LoginSettingsBo;
import org.flowengine.system.domain.bo.LoginTemplateConfigBo;
import org.flowengine.system.domain.vo.LoginSettingsVo;
import org.flowengine.system.domain.vo.LoginTemplateConfigVo;
import org.flowengine.system.mapper.SysConfigMapper;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.system.service.ISysLoginSettingsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录页面设置 Service 实现
 * <p>复用 sys_config 表，configKey = 'sys.login.settings'，configValue 存 JSON 字符串。</p>
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@RequiredArgsConstructor
@Service
public class SysLoginSettingsServiceImpl implements ISysLoginSettingsService {

    /** sys_config 的 configKey */
    private static final String CONFIG_KEY = "sys.login.settings";

    /** configValue 空值（恢复默认时使用） */
    private static final String EMPTY_JSON = "";

    private final SysConfigMapper configMapper;
    private final ISysConfigService configService;

    // ── 8 个模板的 ID 列表 ──
    // 20261013-chenweihua：新增 custom「全自定义」，详见 LoginSettingsBo#activeTemplate。
    private static final List<String> TEMPLATE_IDS = List.of(
        "system", "default", "feishu", "modern", "darktech", "minimal", "gradient", "custom"
    );

    // ═══════════════════════════════════════════════
    //  public 方法
    // ═══════════════════════════════════════════════

    /**
     * 获取登录页设置
     * <p>使用 TenantHelper.ignore 包裹，确保未登录状态（登录页渲染时）也能正常读取，
     * 同时保证缓存 key 不带租户前缀，读写一致。</p>
     */
    @Override
    public LoginSettingsVo getLoginSettings() {
        return TenantHelper.ignore(() -> {
            String json = configService.selectConfigByKey(CONFIG_KEY);
            if (StrUtil.isBlank(json)) {
                return buildDefaultSettings();
            }
            try {
                LoginSettingsVo vo = JsonUtils.parseObject(json, new TypeReference<>() {
                });
                if (vo == null) {
                    return buildDefaultSettings();
                }
                return mergeWithDefault(vo);
            } catch (Exception e) {
                return buildDefaultSettings();
            }
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveLoginSettings(LoginSettingsBo bo) {
        String json = JsonUtils.toJsonString(bo);
        upsertConfig(json);
    }

    @Override
    public LoginTemplateConfigVo getTemplateConfig(String templateId) {
        if (!TEMPLATE_IDS.contains(templateId)) {
            return null;
        }
        LoginSettingsVo settings = getLoginSettings();
        return settings.getTemplates() != null ? settings.getTemplates().get(templateId) : null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveTemplateConfig(String templateId, LoginTemplateConfigBo bo) {
        if (!TEMPLATE_IDS.contains(templateId)) {
            throw new IllegalArgumentException("非法的模板 ID: " + templateId);
        }
        bo.setTemplateId(templateId);

        String existingJson = configService.selectConfigByKey(CONFIG_KEY);
        LoginSettingsBo current;
        if (StrUtil.isBlank(existingJson)) {
            current = buildDefaultSettingsBo();
        } else {
            try {
                current = JsonUtils.parseObject(existingJson, new TypeReference<>() {
                });
            } catch (Exception e) {
                current = buildDefaultSettingsBo();
            }
            if (current == null) {
                current = buildDefaultSettingsBo();
            }
        }

        if (current.getTemplates() == null) {
            current.setTemplates(new LinkedHashMap<>());
        }
        current.getTemplates().put(templateId, bo);
        saveLoginSettings(current);
    }

    /**
     * 重置为默认设置
     * <p>将 sys_config 中对应的 configValue 清空，使 getSettings() 因空值返回默认值</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetToDefault() {
        upsertConfig(EMPTY_JSON);
    }

    // ═══════════════════════════════════════════════
    //  私有工具方法
    // ═══════════════════════════════════════════════

    /**
     * 按 configKey 原子 upsert（存在则更新，不存在则插入）。
     * <p>使用 TenantHelper.ignore 包裹，确保：
     * 1. SQL 不加 tenant_id 过滤（登录设置为全局配置）
     * 2. 缓存 key 不带租户前缀，与 getLoginSettings 读取一致
     * 3. CacheUtils.evict 也会走无租户前缀的路径
     * </p>
     */
    private void upsertConfig(String jsonValue) {
        TenantHelper.ignore(() -> {
            SysConfig existing = configMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, CONFIG_KEY));

            SysConfig config = new SysConfig();
            config.setConfigKey(CONFIG_KEY);
            config.setConfigValue(jsonValue);

            if (existing != null) {
                config.setConfigId(existing.getConfigId());
                config.setConfigName(existing.getConfigName());
                config.setConfigType(existing.getConfigType());
                config.setRemark(existing.getRemark());
                configMapper.updateById(config);
            } else {
                config.setConfigName("登录页面设置");
                config.setConfigType("Y");
                config.setRemark("登录页面的所有模板配置，JSON格式");
                configMapper.insert(config);
            }

            CacheUtils.evict(CacheNames.SYS_CONFIG, CONFIG_KEY);
        });
    }

    /**
     * 构建完整的默认设置 VO
     */
    private LoginSettingsVo buildDefaultSettings() {
        LoginSettingsVo vo = new LoginSettingsVo();
        vo.setActiveTemplate("system");
        vo.setTemplates(buildDefaultTemplatesVo());
        return vo;
    }

    /**
     * 构建完整的默认设置 BO
     */
    private LoginSettingsBo buildDefaultSettingsBo() {
        LoginSettingsBo bo = new LoginSettingsBo();
        bo.setActiveTemplate("system");
        bo.setTemplates(buildDefaultTemplatesBo());
        return bo;
    }

    /**
     * 用默认配置补全传入 VO 中缺失的字段/模板，保证前向兼容。
     */
    private LoginSettingsVo mergeWithDefault(LoginSettingsVo vo) {
        LoginSettingsVo defaults = buildDefaultSettings();

        // 补全 activeTemplate
        if (StrUtil.isBlank(vo.getActiveTemplate())) {
            vo.setActiveTemplate(defaults.getActiveTemplate());
        }

        // 补全缺失的模板
        Map<String, LoginTemplateConfigVo> defaultTemplates = defaults.getTemplates();
        Map<String, LoginTemplateConfigVo> voTemplates = vo.getTemplates();
        if (voTemplates == null) {
            vo.setTemplates(defaultTemplates);
            return vo;
        }

        for (String id : TEMPLATE_IDS) {
            if (!voTemplates.containsKey(id)) {
                voTemplates.put(id, defaultTemplates.get(id));
            } else {
                // 补全该模板中缺失的字段
                voTemplates.put(id, mergeTemplateVo(voTemplates.get(id), defaultTemplates.get(id)));
            }
        }
        vo.setTemplates(voTemplates);
        return vo;
    }

    private LoginTemplateConfigVo mergeTemplateVo(LoginTemplateConfigVo stored, LoginTemplateConfigVo defaults) {
        if (stored == null) {
            return defaults;
        }
        if (defaults == null) {
            return stored;
        }

        LoginTemplateConfigVo merged = new LoginTemplateConfigVo();
        merged.setTemplateId(StrUtil.blankToDefault(stored.getTemplateId(), defaults.getTemplateId()));
        merged.setLogoUrl(StrUtil.blankToDefault(stored.getLogoUrl(), defaults.getLogoUrl()));
        merged.setLogoLink(StrUtil.blankToDefault(stored.getLogoLink(), defaults.getLogoLink()));
        merged.setSystemName(StrUtil.blankToDefault(stored.getSystemName(), defaults.getSystemName()));
        merged.setSystemNameLink(StrUtil.blankToDefault(stored.getSystemNameLink(), defaults.getSystemNameLink()));
        merged.setBackgroundImageUrl(StrUtil.blankToDefault(stored.getBackgroundImageUrl(), defaults.getBackgroundImageUrl()));
        merged.setIllustrationUrl(StrUtil.blankToDefault(stored.getIllustrationUrl(), defaults.getIllustrationUrl()));
        merged.setWelcomeText(StrUtil.blankToDefault(stored.getWelcomeText(), defaults.getWelcomeText()));
        merged.setUsernamePlaceholder(StrUtil.blankToDefault(stored.getUsernamePlaceholder(), defaults.getUsernamePlaceholder()));
        merged.setPasswordPlaceholder(StrUtil.blankToDefault(stored.getPasswordPlaceholder(), defaults.getPasswordPlaceholder()));
        merged.setLoginButtonText(StrUtil.blankToDefault(stored.getLoginButtonText(), defaults.getLoginButtonText()));
        merged.setRememberMeText(StrUtil.blankToDefault(stored.getRememberMeText(), defaults.getRememberMeText()));
        merged.setForgetPasswordText(StrUtil.blankToDefault(stored.getForgetPasswordText(), defaults.getForgetPasswordText()));
        merged.setForgetPasswordLink(StrUtil.blankToDefault(stored.getForgetPasswordLink(), defaults.getForgetPasswordLink()));
        merged.setRegisterText(StrUtil.blankToDefault(stored.getRegisterText(), defaults.getRegisterText()));
        merged.setRegisterLink(StrUtil.blankToDefault(stored.getRegisterLink(), defaults.getRegisterLink()));
        merged.setThirdPartyTitle(StrUtil.blankToDefault(stored.getThirdPartyTitle(), defaults.getThirdPartyTitle()));
        merged.setWechatEnabled(stored.getWechatEnabled() != null ? stored.getWechatEnabled() : defaults.getWechatEnabled());
        merged.setWechatIcon(StrUtil.blankToDefault(stored.getWechatIcon(), defaults.getWechatIcon()));
        merged.setWechatLink(StrUtil.blankToDefault(stored.getWechatLink(), defaults.getWechatLink()));
        merged.setQqEnabled(stored.getQqEnabled() != null ? stored.getQqEnabled() : defaults.getQqEnabled());
        merged.setQqIcon(StrUtil.blankToDefault(stored.getQqIcon(), defaults.getQqIcon()));
        merged.setQqLink(StrUtil.blankToDefault(stored.getQqLink(), defaults.getQqLink()));
        merged.setWeiboEnabled(stored.getWeiboEnabled() != null ? stored.getWeiboEnabled() : defaults.getWeiboEnabled());
        merged.setWeiboIcon(StrUtil.blankToDefault(stored.getWeiboIcon(), defaults.getWeiboIcon()));
        merged.setWeiboLink(StrUtil.blankToDefault(stored.getWeiboLink(), defaults.getWeiboLink()));
        merged.setFooterText(StrUtil.blankToDefault(stored.getFooterText(), defaults.getFooterText()));
        merged.setFooterLinks(stored.getFooterLinks() != null && !stored.getFooterLinks().isEmpty()
            ? stored.getFooterLinks() : defaults.getFooterLinks());
        merged.setPrimaryColor(StrUtil.blankToDefault(stored.getPrimaryColor(), defaults.getPrimaryColor()));
        // 20261013-chenweihua：customRoute 刻意**不**做 blankToDefault 兜底。
        // 其余字段留空意味着「用默认值」，而自定义路由留空意味着「回退内置登录页」，
        // 语义不同：若把空值补成默认值，管理员清空路由想恢复内置登录页就会失效。
        merged.setCustomRoute(StrUtil.trimToEmpty(stored.getCustomRoute()));
        return merged;
    }

    // ═══════════════════════════════════════════════
    //  默认模板配置（与前端保持完全一致）
    // ═══════════════════════════════════════════════

    private Map<String, LoginTemplateConfigVo> buildDefaultTemplatesVo() {
        Map<String, LoginTemplateConfigVo> templates = new LinkedHashMap<>();
        for (String id : TEMPLATE_IDS) {
            templates.put(id, buildTemplateVo(id));
        }
        return templates;
    }

    private Map<String, LoginTemplateConfigBo> buildDefaultTemplatesBo() {
        Map<String, LoginTemplateConfigBo> templates = new LinkedHashMap<>();
        for (String id : TEMPLATE_IDS) {
            templates.put(id, buildTemplateBo(id));
        }
        return templates;
    }

    private LoginTemplateConfigVo buildTemplateVo(String templateId) {
        LoginTemplateConfigVo t = new LoginTemplateConfigVo();
        t.setTemplateId(templateId);

        // ── 通用默认文案 ──
        t.setLogoUrl("");
        t.setLogoLink("/");
        t.setSystemName("思软OA办公系统");
        t.setSystemNameLink("/");
        t.setBackgroundImageUrl("");
        t.setIllustrationUrl("");
        t.setUsernamePlaceholder("请输入用户名");
        t.setPasswordPlaceholder("请输入密码");
        t.setRememberMeText("记住我");
        t.setForgetPasswordText("忘记密码？");
        t.setForgetPasswordLink("/reset-pwd");
        t.setRegisterText("注册账号");
        t.setRegisterLink("/register");
        t.setThirdPartyTitle("其他登录方式");
        t.setWechatEnabled(true);
        t.setWechatIcon("");
        t.setWechatLink("#");
        t.setQqEnabled(true);
        t.setQqIcon("");
        t.setQqLink("#");
        t.setWeiboEnabled(false);
        t.setWeiboIcon("");
        t.setWeiboLink("#");
        t.setFooterText("© 2026 思软科技");
        t.setFooterLinks(buildDefaultFooterLinksVo());
        t.setPrimaryColor(getDefaultPrimaryColor(templateId));

        // ── 各模板差异化默认值 ──
        setTemplateDiff(t, templateId);
        return t;
    }

    private LoginTemplateConfigBo buildTemplateBo(String templateId) {
        LoginTemplateConfigBo t = new LoginTemplateConfigBo();
        t.setTemplateId(templateId);

        t.setLogoUrl("");
        t.setLogoLink("/");
        t.setSystemName("思软OA办公系统");
        t.setSystemNameLink("/");
        t.setBackgroundImageUrl("");
        t.setIllustrationUrl("");
        t.setUsernamePlaceholder("请输入用户名");
        t.setPasswordPlaceholder("请输入密码");
        t.setRememberMeText("记住我");
        t.setForgetPasswordText("忘记密码？");
        t.setForgetPasswordLink("/reset-pwd");
        t.setRegisterText("注册账号");
        t.setRegisterLink("/register");
        t.setThirdPartyTitle("其他登录方式");
        t.setWechatEnabled(true);
        t.setWechatIcon("");
        t.setWechatLink("#");
        t.setQqEnabled(true);
        t.setQqIcon("");
        t.setQqLink("#");
        t.setWeiboEnabled(false);
        t.setWeiboIcon("");
        t.setWeiboLink("#");
        t.setFooterText("© 2026 思软科技");
        t.setFooterLinks(buildDefaultFooterLinksBo());
        t.setPrimaryColor(getDefaultPrimaryColor(templateId));

        setTemplateDiff(t, templateId);
        return t;
    }

    /** VO 模板差异化设置 */
    private void setTemplateDiff(LoginTemplateConfigVo t, String templateId) {
        switch (templateId) {
            case "system"   -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("登 录"); }
            case "default"   -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
            case "feishu"    -> { t.setWelcomeText("登录思软账号"); t.setLoginButtonText("登 录"); }
            case "modern"    -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("立即登录"); }
            case "darktech"  -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("安全登录"); }
            case "minimal"   -> { t.setWelcomeText("登录"); t.setLoginButtonText("继续登录"); }
            case "gradient"  -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("立即登录"); }
            case "custom"    -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
            default          -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
        }
    }

    /** BO 模板差异化设置 */
    private void setTemplateDiff(LoginTemplateConfigBo t, String templateId) {
        switch (templateId) {
            case "system"   -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("登 录"); }
            case "default"   -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
            case "feishu"    -> { t.setWelcomeText("登录思软账号"); t.setLoginButtonText("登 录"); }
            case "modern"    -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("立即登录"); }
            case "darktech"  -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("安全登录"); }
            case "minimal"   -> { t.setWelcomeText("登录"); t.setLoginButtonText("继续登录"); }
            case "gradient"  -> { t.setWelcomeText("欢迎回来"); t.setLoginButtonText("立即登录"); }
            case "custom"    -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
            default          -> { t.setWelcomeText("欢迎登录"); t.setLoginButtonText("登 录"); }
        }
    }

    private List<org.flowengine.system.domain.vo.FooterLinkItemVo> buildDefaultFooterLinksVo() {
        List<org.flowengine.system.domain.vo.FooterLinkItemVo> links = new ArrayList<>();
        org.flowengine.system.domain.vo.FooterLinkItemVo about = new org.flowengine.system.domain.vo.FooterLinkItemVo();
        about.setText("关于我们");
        about.setLink("/about");
        org.flowengine.system.domain.vo.FooterLinkItemVo contact = new org.flowengine.system.domain.vo.FooterLinkItemVo();
        contact.setText("联系我们");
        contact.setLink("/contact");
        org.flowengine.system.domain.vo.FooterLinkItemVo help = new org.flowengine.system.domain.vo.FooterLinkItemVo();
        help.setText("帮助中心");
        help.setLink("/help");
        links.add(about);
        links.add(contact);
        links.add(help);
        return links;
    }

    private List<org.flowengine.system.domain.bo.FooterLinkItem> buildDefaultFooterLinksBo() {
        List<org.flowengine.system.domain.bo.FooterLinkItem> links = new ArrayList<>();
        org.flowengine.system.domain.bo.FooterLinkItem about = new org.flowengine.system.domain.bo.FooterLinkItem();
        about.setText("关于我们");
        about.setLink("/about");
        org.flowengine.system.domain.bo.FooterLinkItem contact = new org.flowengine.system.domain.bo.FooterLinkItem();
        contact.setText("联系我们");
        contact.setLink("/contact");
        org.flowengine.system.domain.bo.FooterLinkItem help = new org.flowengine.system.domain.bo.FooterLinkItem();
        help.setText("帮助中心");
        help.setLink("/help");
        links.add(about);
        links.add(contact);
        links.add(help);
        return links;
    }

    /** 各模板的默认 primaryColor（空字符串表示使用模板内置默认色，前端会自行处理） */
    private String getDefaultPrimaryColor(String templateId) {
        return switch (templateId) {
            case "darktech" -> "#e1251b";   // 京东红，有明确默认值
            case "gradient" -> "#7c3aed";   // 紫色，有明确默认值
            default -> "";                  // 其他模板默认空，前端使用各模板内置色
        };
    }
}
