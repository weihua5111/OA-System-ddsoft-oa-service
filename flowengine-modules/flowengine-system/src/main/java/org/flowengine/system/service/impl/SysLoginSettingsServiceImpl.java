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
 */
@RequiredArgsConstructor
@Service
public class SysLoginSettingsServiceImpl implements ISysLoginSettingsService {

    /** sys_config 的 configKey */
    private static final String CONFIG_KEY = "sys.login.settings";

    /** configValue 空值（恢复默认时使用） */
    private static final String EMPTY_JSON = "";

    /**
     * 【许可强制标识 · LICENSE 第 2 条】「技术支持」入口的固定文案与链接。
     *
     * <p>该入口是《思软开放许可协议 1.0》唯一的许可条件，不是可配置项：
     * 存储层即使残留旧值，也必须在这里被覆盖，任何读取路径拿到的都只能是下面的常量。
     * 删除、注释、跳过本常量的使用，均属未按协议授权使用；确需移除须事先取得书面授权
     * （LICENSE 第 2.6 条）。
     */
    private static final String TECH_SUPPORT_TEXT = "技术支持";

    /** 同 {@link #TECH_SUPPORT_TEXT}，入口链接固定为官方仓库。 */
    private static final String TECH_SUPPORT_LINK = "https://gitcode.com/chen-weihua/oa-web";

    private final SysConfigMapper configMapper;
    private final ISysConfigService configService;

    // ── 8 个模板的 ID 列表 ──
    // 新增 custom「全自定义」，详见 LoginSettingsBo#activeTemplate。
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

    /**
     * 文案字段合并：仅当「键不存在」（反序列化为 null）时补默认值。
     * <p>：登录页整改为「全内容可配置」后，空字符串不再是「没填」，
     * 而是「刻意留空 = 该处不渲染」。若沿用 StrUtil.blankToDefault，
     * 管理员清空【欢迎语】后读回来又会被补回「欢迎回来」，清空操作永远不生效。
     * 区分办法：旧数据没有该键 → null；新数据保存的空串 → ""。</p>
     */
    private String mergeText(String stored, String defaults) {
        return stored != null ? stored : StrUtil.trimToEmpty(defaults);
    }

    private LoginTemplateConfigVo mergeTemplateVo(LoginTemplateConfigVo stored, LoginTemplateConfigVo defaults) {
        if (stored == null) {
            return defaults;
        }
        if (defaults == null) {
            return stored;
        }

        LoginTemplateConfigVo merged = new LoginTemplateConfigVo();
        merged.setTemplateId(mergeText(stored.getTemplateId(), defaults.getTemplateId()));
        merged.setLogoUrl(mergeText(stored.getLogoUrl(), defaults.getLogoUrl()));
        merged.setLogoLink(mergeText(stored.getLogoLink(), defaults.getLogoLink()));
        merged.setSystemName(mergeText(stored.getSystemName(), defaults.getSystemName()));
        merged.setSystemNameLink(mergeText(stored.getSystemNameLink(), defaults.getSystemNameLink()));
        merged.setLogoText(mergeText(stored.getLogoText(), defaults.getLogoText()));
        merged.setBackgroundImageUrl(mergeText(stored.getBackgroundImageUrl(), defaults.getBackgroundImageUrl()));
        merged.setIllustrationUrl(mergeText(stored.getIllustrationUrl(), defaults.getIllustrationUrl()));
        merged.setWelcomeText(mergeText(stored.getWelcomeText(), defaults.getWelcomeText()));
        merged.setUsernamePlaceholder(mergeText(stored.getUsernamePlaceholder(), defaults.getUsernamePlaceholder()));
        merged.setPasswordPlaceholder(mergeText(stored.getPasswordPlaceholder(), defaults.getPasswordPlaceholder()));
        merged.setLoginButtonText(mergeText(stored.getLoginButtonText(), defaults.getLoginButtonText()));
        merged.setRememberMeText(mergeText(stored.getRememberMeText(), defaults.getRememberMeText()));
        merged.setForgetPasswordText(mergeText(stored.getForgetPasswordText(), defaults.getForgetPasswordText()));
        merged.setForgetPasswordLink(mergeText(stored.getForgetPasswordLink(), defaults.getForgetPasswordLink()));
        merged.setRegisterText(mergeText(stored.getRegisterText(), defaults.getRegisterText()));
        merged.setRegisterLink(mergeText(stored.getRegisterLink(), defaults.getRegisterLink()));
        merged.setFormTitle(mergeText(stored.getFormTitle(), defaults.getFormTitle()));
        merged.setFormSubtitle(mergeText(stored.getFormSubtitle(), defaults.getFormSubtitle()));
        merged.setBrandTagline(mergeText(stored.getBrandTagline(), defaults.getBrandTagline()));
        merged.setHeroDesc(mergeText(stored.getHeroDesc(), defaults.getHeroDesc()));
        // 空列表同样是「刻意清空」——管理员删光特性列表后不应被默认值长回来
        merged.setFeatureItems(stored.getFeatureItems() != null ? stored.getFeatureItems() : defaults.getFeatureItems());
        merged.setUsernameLabel(mergeText(stored.getUsernameLabel(), defaults.getUsernameLabel()));
        merged.setPasswordLabel(mergeText(stored.getPasswordLabel(), defaults.getPasswordLabel()));
        merged.setRegisterPrefix(mergeText(stored.getRegisterPrefix(), defaults.getRegisterPrefix()));
        merged.setThirdPartyTitle(mergeText(stored.getThirdPartyTitle(), defaults.getThirdPartyTitle()));
        merged.setWechatEnabled(stored.getWechatEnabled() != null ? stored.getWechatEnabled() : defaults.getWechatEnabled());
        merged.setWechatIcon(mergeText(stored.getWechatIcon(), defaults.getWechatIcon()));
        merged.setWechatLink(mergeText(stored.getWechatLink(), defaults.getWechatLink()));
        merged.setWechatText(mergeText(stored.getWechatText(), defaults.getWechatText()));
        merged.setQqEnabled(stored.getQqEnabled() != null ? stored.getQqEnabled() : defaults.getQqEnabled());
        merged.setQqIcon(mergeText(stored.getQqIcon(), defaults.getQqIcon()));
        merged.setQqLink(mergeText(stored.getQqLink(), defaults.getQqLink()));
        merged.setQqText(mergeText(stored.getQqText(), defaults.getQqText()));
        merged.setWeiboEnabled(stored.getWeiboEnabled() != null ? stored.getWeiboEnabled() : defaults.getWeiboEnabled());
        merged.setWeiboIcon(mergeText(stored.getWeiboIcon(), defaults.getWeiboIcon()));
        merged.setWeiboLink(mergeText(stored.getWeiboLink(), defaults.getWeiboLink()));
        merged.setWeiboText(mergeText(stored.getWeiboText(), defaults.getWeiboText()));
        merged.setFooterText(mergeText(stored.getFooterText(), defaults.getFooterText()));
        merged.setFooterLinks(stored.getFooterLinks() != null ? stored.getFooterLinks() : defaults.getFooterLinks());
        // 【许可强制标识 · LICENSE 第 2 条】不吃存储值，恒为固定常量：
        // 存储层即使被写成空串、别名（如「联系我们」）或外链，返回值也不会随之变化。
        merged.setTechSupportText(TECH_SUPPORT_TEXT);
        merged.setTechSupportLink(TECH_SUPPORT_LINK);
        merged.setPrimaryColor(mergeText(stored.getPrimaryColor(), defaults.getPrimaryColor()));
        merged.setHelpText(mergeText(stored.getHelpText(), defaults.getHelpText()));
        merged.setTabPasswordText(mergeText(stored.getTabPasswordText(), defaults.getTabPasswordText()));
        merged.setTabSmsText(mergeText(stored.getTabSmsText(), defaults.getTabSmsText()));
        merged.setQrTitle(mergeText(stored.getQrTitle(), defaults.getQrTitle()));
        merged.setQrDesc(mergeText(stored.getQrDesc(), defaults.getQrDesc()));
        merged.setQrTip(mergeText(stored.getQrTip(), defaults.getQrTip()));
        merged.setQrImageUrl(mergeText(stored.getQrImageUrl(), defaults.getQrImageUrl()));
        // customRoute 刻意不做默认值兜底。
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
        // 登录页整改为全内容可配置，这批原先写死在模板里的文案统一进配置
        t.setLogoText("SOFT");
        t.setFormTitle("登录到您的账户");
        t.setFormSubtitle("，请输入您的账户信息");
        t.setBrandTagline("高效协同 · 智能办公");
        t.setHeroDesc("");
        t.setFeatureItems(List.of());
        t.setUsernameLabel("用户名");
        t.setPasswordLabel("密码");
        t.setRegisterPrefix("还没有账号？");
        t.setWechatText("微信登录");
        t.setQqText("QQ登录");
        t.setWeiboText("微博登录");
        // 【许可强制标识 · LICENSE 第 2 条】固定常量，不随模板或配置变化
        t.setTechSupportText(TECH_SUPPORT_TEXT);
        t.setTechSupportLink(TECH_SUPPORT_LINK);
        // 京东风格版专属字段：其余模板留空（没有对应展示位）
        t.setHelpText("");
        t.setTabPasswordText("");
        t.setTabSmsText("");
        t.setQrTitle("");
        t.setQrDesc("");
        t.setQrTip("");
        t.setQrImageUrl("");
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
        t.setLogoText("SOFT");
        t.setFormTitle("登录到您的账户");
        t.setFormSubtitle("，请输入您的账户信息");
        t.setBrandTagline("高效协同 · 智能办公");
        t.setHeroDesc("");
        t.setFeatureItems(List.of());
        t.setUsernameLabel("用户名");
        t.setPasswordLabel("密码");
        t.setRegisterPrefix("还没有账号？");
        t.setWechatText("微信登录");
        t.setQqText("QQ登录");
        t.setWeiboText("微博登录");
        // 【许可强制标识 · LICENSE 第 2 条】固定常量，不随模板或配置变化
        t.setTechSupportText(TECH_SUPPORT_TEXT);
        t.setTechSupportLink(TECH_SUPPORT_LINK);
        t.setHelpText("");
        t.setTabPasswordText("");
        t.setTabSmsText("");
        t.setQrTitle("");
        t.setQrDesc("");
        t.setQrTip("");
        t.setQrImageUrl("");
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
            case "modern"    -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("立即登录");
                // 该模板的表单副标题拼在系统名之后，品牌区有描述与特性列表
                t.setLogoText("S");
                t.setFormSubtitle(" · 登录");
                t.setUsernameLabel("账号");
                t.setHeroDesc("高效协同 · 智能办公 · 安全可靠\n一站式企业数字化解决方案");
                t.setFeatureItems(List.of("智能流程引擎", "多端协同办公", "企业级安全防护"));
            }
            case "darktech"  -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("安全登录");
                t.setLogoText("S");
                t.setHelpText("登录页，快速建议");
                t.setTabPasswordText("密码登录");
                t.setTabSmsText("短信登录");
                // {systemName} 渲染时替换为系统名称，改系统名时扫码文案自动跟随
                t.setQrTitle("{systemName}APP扫码登录");
                t.setQrDesc("打开{systemName}APP，点击右上角扫一扫");
                t.setQrTip("请使用APP扫码登录");
            }
            case "minimal"   -> {
                t.setWelcomeText("登录");
                t.setLoginButtonText("继续登录");
                t.setLogoText("S");
                t.setFormSubtitle("请输入您的账户信息继续");
                t.setRegisterPrefix("还没有账户？");
            }
            case "gradient"  -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("立即登录");
                t.setLogoText("S");
                t.setFormTitle("欢迎登录");
                t.setFormSubtitle("请输入您的账号信息");
                t.setUsernameLabel("账号");
                t.setHeroDesc("高效协同 · 智能办公 · 安全可靠\n一站式企业数字化解决方案");
                t.setFeatureItems(List.of("智能流程引擎", "多端协同办公", "企业级安全防护"));
            }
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
            case "modern"    -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("立即登录");
                t.setLogoText("S");
                t.setFormSubtitle(" · 登录");
                t.setUsernameLabel("账号");
                t.setHeroDesc("高效协同 · 智能办公 · 安全可靠\n一站式企业数字化解决方案");
                t.setFeatureItems(List.of("智能流程引擎", "多端协同办公", "企业级安全防护"));
            }
            case "darktech"  -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("安全登录");
                t.setLogoText("S");
                t.setHelpText("登录页，快速建议");
                t.setTabPasswordText("密码登录");
                t.setTabSmsText("短信登录");
                t.setQrTitle("{systemName}APP扫码登录");
                t.setQrDesc("打开{systemName}APP，点击右上角扫一扫");
                t.setQrTip("请使用APP扫码登录");
            }
            case "minimal"   -> {
                t.setWelcomeText("登录");
                t.setLoginButtonText("继续登录");
                t.setLogoText("S");
                t.setFormSubtitle("请输入您的账户信息继续");
                t.setRegisterPrefix("还没有账户？");
            }
            case "gradient"  -> {
                t.setWelcomeText("欢迎回来");
                t.setLoginButtonText("立即登录");
                t.setLogoText("S");
                t.setFormTitle("欢迎登录");
                t.setFormSubtitle("请输入您的账号信息");
                t.setUsernameLabel("账号");
                t.setHeroDesc("高效协同 · 智能办公 · 安全可靠\n一站式企业数字化解决方案");
                t.setFeatureItems(List.of("智能流程引擎", "多端协同办公", "企业级安全防护"));
            }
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
