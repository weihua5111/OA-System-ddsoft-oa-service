package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CompanyConfigService;
import org.flowengine.admin.application.business.service.OrderSettingService;
import org.flowengine.admin.application.business.service.PaymentConfigService;
import org.flowengine.admin.application.business.service.PersonalConfigService;
import org.flowengine.admin.application.business.service.WeiboConfigService;
import org.flowengine.admin.application.vo.AppVersionVO;
import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;
import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;
import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;
import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人设置 - 配置统一入口控制器
 * 路径：/system/config/*、/system/appVersion/*、/system/device-license/*
 * 参照oa-jees… SystemConfigController、RegisterSettingsController、
 * OaProductOrderSettingController、DatabaseUpdatesVersionController实现
 * <p>
 * 20261002-整改：原 8 个配置接口为 TODO 空实现（保存返回成功但实际不落库，
 * 造成前端"假成功"）。现统一改为 KV 存储 sys_personal_config 真实落库：
 * 保存成功才返回 success，落库失败返回 fail，读取真实回源。
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("fePersonalSettingConfigController")
@RequiredArgsConstructor
@Tag(name = "个人设置-系统配置", description = "系统配置相关接口")
public class PersonalSettingConfigController {

    /** KV 配置键：系统基础配置（getSystemConfig/saveBasicsConfig） */
    private static final String KEY_SYSTEM_CONFIG = "system_config";
    /** KV 配置键：应用 Logo（getAppLogo/saveAppLogo） */
    private static final String KEY_APP_LOGO = "app_logo";
    /** KV 配置键：登录注册配置（getRegisterSettings/saveRegisterSettings） */
    private static final String KEY_REGISTER_SETTINGS = "register_settings";
    /** KV 配置键：APP 版本配置（getAllVersion/addVersion） */
    private static final String KEY_APP_VERSION = "app_version";
    /** KV 配置键：设备许可配置（/system/device-license/get|save） */
    private static final String KEY_DEVICE_LICENSE = "device_license";

    private final PaymentConfigService paymentConfigService;
    private final CompanyConfigService companyConfigService;
    private final OrderSettingService orderSettingService;
    private final WeiboConfigService weiboConfigService;
    private final PersonalConfigService personalConfigService;
    private final ObjectMapper objectMapper;

    // ==================== 系统基础配置 ====================

    /**
     * 获取系统基础配置（首页Logo/水印/系统配置等）
     * 参照旧：/admin/sys/systemConfig/index + /admin/sys/systemConfig/save
     * 20261002-整改：从 sys_personal_config(system_config) 真实回源
     */
    @SaCheckLogin
    @GetMapping("/system/config/getSystemConfig")
    @Operation(summary = "获取系统基础配置")
    public R<Map<String, Object>> getSystemConfig() {
        log.info("获取系统基础配置");
        String json = personalConfigService.getValue(KEY_SYSTEM_CONFIG);
        if (!StringUtils.hasText(json)) {
            return R.ok(new HashMap<>());
        }
        try {
            return R.ok(objectMapper.readValue(json, Map.class));
        } catch (Exception e) {
            log.error("解析系统基础配置失败: {}", e.getMessage(), e);
            return R.fail("读取系统基础配置失败");
        }
    }

    /**
     * 保存系统基础配置
     * 20261002-整改：整包 JSON 落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveBasicsConfig")
    @Operation(summary = "保存系统基础配置")
    public R<Void> saveBasicsConfig(@RequestBody Map<String, Object> data) {
        log.info("保存系统基础配置: {}", data.keySet());
        try {
            String json = objectMapper.writeValueAsString(data == null ? new HashMap<>() : data);
            boolean ok = personalConfigService.saveValue(KEY_SYSTEM_CONFIG, json, "系统基础配置");
            return ok ? R.ok() : R.fail("系统基础配置保存失败");
        } catch (Exception e) {
            log.error("保存系统基础配置失败: {}", e.getMessage(), e);
            return R.fail("系统基础配置保存失败");
        }
    }

    // ==================== 应用Logo配置 ====================

    /**
     * 获取应用Logo
     * 20261002-整改：从 sys_personal_config(app_logo) 真实回源
     */
    @SaCheckLogin
    @GetMapping("/system/config/getAppLogo")
    @Operation(summary = "获取应用Logo")
    public R<String> getAppLogo() {
        log.info("获取应用Logo");
        String value = personalConfigService.getValue(KEY_APP_LOGO);
        if (!StringUtils.hasText(value)) {
            return new R<>(R.SUCCESS, "success", "");
        }
        try {
            return R.ok(objectMapper.readValue(value, String.class));
        } catch (Exception e) {
            log.error("解析应用Logo失败: {}", e.getMessage(), e);
            return R.fail("读取应用Logo失败");
        }
    }

    /**
     * 保存应用Logo
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveAppLogo")
    @Operation(summary = "保存应用Logo")
    public R<Void> saveAppLogo(@RequestBody Map<String, String> data) {
        log.info("保存应用Logo: {}", data);
        try {
            String loginIcon = data == null ? "" : data.getOrDefault("loginIcon", "");
            String json = objectMapper.writeValueAsString(loginIcon);
            boolean ok = personalConfigService.saveValue(KEY_APP_LOGO, json, "应用Logo");
            return ok ? R.ok() : R.fail("应用Logo保存失败");
        } catch (Exception e) {
            log.error("保存应用Logo失败: {}", e.getMessage(), e);
            return R.fail("应用Logo保存失败");
        }
    }

    // ==================== 登录注册配置 ====================

    /**
     * 获取登录注册配置
     * 参照旧：RegisterSettingsController - /admin/registerSettings
     * 20261002-整改：从 sys_personal_config(register_settings) 真实回源
     */
    @SaCheckLogin
    @GetMapping("/system/config/getRegisterSettings")
    @Operation(summary = "获取登录注册配置")
    public R<Map<String, Object>> getRegisterSettings() {
        log.info("获取登录注册配置");
        String json = personalConfigService.getValue(KEY_REGISTER_SETTINGS);
        if (!StringUtils.hasText(json)) {
            return R.ok(new HashMap<>());
        }
        try {
            return R.ok(objectMapper.readValue(json, Map.class));
        } catch (Exception e) {
            log.error("解析登录注册配置失败: {}", e.getMessage(), e);
            return R.fail("读取登录注册配置失败");
        }
    }

    /**
     * 保存登录注册配置
     * 20261002-整改：整包 JSON 落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveRegisterSettings")
    @Operation(summary = "保存登录注册配置")
    public R<Void> saveRegisterSettings(@RequestBody Map<String, Object> data) {
        log.info("保存登录注册配置: {}", data.keySet());
        try {
            String json = objectMapper.writeValueAsString(data == null ? new HashMap<>() : data);
            boolean ok = personalConfigService.saveValue(KEY_REGISTER_SETTINGS, json, "登录注册配置");
            return ok ? R.ok() : R.fail("登录注册配置保存失败");
        } catch (Exception e) {
            log.error("保存登录注册配置失败: {}", e.getMessage(), e);
            return R.fail("登录注册配置保存失败");
        }
    }

    // ==================== APP版本配置 ====================

    /**
     * 获取APP版本配置
     * 参照旧：DatabaseUpdatesVersionController - /admin/sys/databaseUpdatesVersion/getAll
     * 20261002-整改：从 sys_personal_config(app_version) 真实回源
     */
    @SaCheckLogin
    @GetMapping("/system/appVersion/getAllVersion")
    @Operation(summary = "获取APP版本配置")
    public R<AppVersionVO> getAllVersion() {
        log.info("获取APP版本配置");
        String json = personalConfigService.getValue(KEY_APP_VERSION);
        if (!StringUtils.hasText(json)) {
            return R.ok(new AppVersionVO());
        }
        try {
            return R.ok(objectMapper.readValue(json, AppVersionVO.class));
        } catch (Exception e) {
            log.error("解析APP版本配置失败: {}", e.getMessage(), e);
            return R.fail("读取APP版本配置失败");
        }
    }

    /**
     * 保存APP版本配置（新增或更新）
     * 参照旧：DatabaseUpdatesVersionController - /admin/sys/databaseUpdatesVersion/add
     * 20261002-整改：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/appVersion/addVersion")
    @Operation(summary = "保存APP版本配置")
    public R<Void> addVersion(@RequestBody AppVersionVO vo) {
        log.info("保存APP版本配置: {}", vo);
        try {
            String json = objectMapper.writeValueAsString(vo == null ? new AppVersionVO() : vo);
            boolean ok = personalConfigService.saveValue(KEY_APP_VERSION, json, "APP版本配置");
            return ok ? R.ok() : R.fail("APP版本配置保存失败");
        } catch (Exception e) {
            log.error("保存APP版本配置失败: {}", e.getMessage(), e);
            return R.fail("APP版本配置保存失败");
        }
    }

    // ==================== 设备许可配置（20261002-新增真实落库 KV 接口） ====================

    /**
     * 获取设备许可配置（PC/桌面端/移动端使用限制）
     * 20261002-新增：前端 device-license-setting.vue 已切换至此接口。
     * 原 /config/updateInfo 固定 id=1 更新 sys_configuration，
     * 但该表无 pc_user_role/zm_user_role/iphone_user_role 列，会静默丢弃造成假成功。
     */
    @SaCheckLogin
    @GetMapping("/system/device-license/get")
    @Operation(summary = "获取设备许可配置")
    public R<Map<String, String>> getDeviceLicense() {
        log.info("获取设备许可配置");
        String json = personalConfigService.getValue(KEY_DEVICE_LICENSE);
        if (!StringUtils.hasText(json)) {
            return R.ok(new HashMap<>());
        }
        try {
            return R.ok(objectMapper.readValue(json, Map.class));
        } catch (Exception e) {
            log.error("解析设备许可配置失败: {}", e.getMessage(), e);
            return R.fail("读取设备许可配置失败");
        }
    }

    /**
     * 保存设备许可配置（PC/桌面端/移动端设置项，合并写库，不覆盖未提交项）
     * 20261002-新增：真实落库，写库失败返回 fail（杜绝假成功）
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/device-license/save")
    @Operation(summary = "保存设备许可配置")
    public R<Void> saveDeviceLicense(@RequestBody Map<String, Object> data) {
        log.info("保存设备许可配置: {}", data.keySet());
        try {
            String existing = personalConfigService.getValue(KEY_DEVICE_LICENSE);
            Map<String, Object> merged = new HashMap<>();
            if (StringUtils.hasText(existing)) {
                @SuppressWarnings("unchecked")
                Map<String, Object> old = objectMapper.readValue(existing, Map.class);
                if (old != null) {
                    merged.putAll(old);
                }
            }
            if (data != null) {
                merged.putAll(data);
            }
            String json = objectMapper.writeValueAsString(merged);
            boolean ok = personalConfigService.saveValue(KEY_DEVICE_LICENSE, json, "设备许可配置");
            return ok ? R.ok() : R.fail("设备许可配置保存失败");
        } catch (Exception e) {
            log.error("保存设备许可配置失败: {}", e.getMessage(), e);
            return R.fail("设备许可配置保存失败");
        }
    }

    // ==================== 支付配置 ====================

    /**
     * 获取支付配置
     * 参照旧：SystemConfigController 支付配置部分
     */
    @SaCheckLogin
    @GetMapping("/system/config/getPaymentConfig")
    @Operation(summary = "获取支付配置")
    public R<PaymentConfigEntity> getPaymentConfig() {
        log.info("获取支付配置");
        List<PaymentConfigEntity> list = paymentConfigService.list();
        if (list != null && !list.isEmpty()) {
            return R.ok(list.get(0));
        }
        return R.ok(new PaymentConfigEntity());
    }

    /**
     * 保存支付配置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/savePaymentConfig")
    @Operation(summary = "保存支付配置")
    public R<Void> savePaymentConfig(@RequestBody PaymentConfigEntity entity) {
        log.info("保存支付配置: id={}", entity.getId());
        boolean result = paymentConfigService.save(entity);
        return result ? R.ok() : R.fail("保存失败");
    }

    // ==================== 公司配置 ====================

    /**
     * 获取公司配置列表
     * 参照旧：SystemConfigController 公司配置部分
     */
    @SaCheckLogin
    @GetMapping("/system/config/getCompanyConfig")
    @Operation(summary = "获取公司配置列表")
    public R<List<CompanyConfigEntity>> getCompanyConfig() {
        log.info("获取公司配置列表");
        return R.ok(companyConfigService.list());
    }

    /**
     * 保存公司配置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveCompanyConfig")
    @Operation(summary = "保存公司配置")
    public R<Void> saveCompanyConfig(@RequestBody CompanyConfigEntity entity) {
        log.info("保存公司配置: id={}", entity.getId());
        boolean result = companyConfigService.save(entity);
        return result ? R.ok() : R.fail("保存失败");
    }

    /**
     * 删除公司配置
     */
    @SaCheckPermission("system:config:remove")
    @DeleteMapping("/system/config/deleteCompanyConfig")
    @Operation(summary = "删除公司配置")
    public R<Void> deleteCompanyConfig(@Parameter(description = "配置ID") @RequestParam Long id) {
        log.info("删除公司配置: id={}", id);
        boolean result = companyConfigService.deleteById(id);
        return result ? R.ok() : R.fail("删除失败");
    }

    // ==================== 订单设置 ====================

    /**
     * 获取订单设置
     * 参照旧：OaProductOrderSettingController - /admin/oaProductOrderSetting/getData
     */
    @SaCheckLogin
    @GetMapping("/system/config/getOrderSetting")
    @Operation(summary = "获取订单设置")
    public R<OrderSettingEntity> getOrderSetting() {
        log.info("获取订单设置");
        List<OrderSettingEntity> list = orderSettingService.list();
        if (list != null && !list.isEmpty()) {
            return R.ok(list.get(0));
        }
        return R.ok(new OrderSettingEntity());
    }

    /**
     * 保存订单设置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveOrderSetting")
    @Operation(summary = "保存订单设置")
    public R<Void> saveOrderSetting(@RequestBody OrderSettingEntity entity) {
        log.info("保存订单设置: id={}", entity.getId());
        boolean result = orderSettingService.save(entity);
        return result ? R.ok() : R.fail("保存失败");
    }

    // ==================== 微博配置 ====================

    /**
     * 获取微博默认关注配置
     * 参照旧：SystemConfigController 微博配置部分
     */
    @SaCheckLogin
    @GetMapping("/system/config/getWeiboConfig")
    @Operation(summary = "获取微博默认关注配置")
    public R<List<WeiboConfigEntity>> getWeiboConfig() {
        log.info("获取微博默认关注配置");
        return R.ok(weiboConfigService.list());
    }

    /**
     * 保存微博默认关注配置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveWeiboConfig")
    @Operation(summary = "保存微博默认关注配置")
    public R<Void> saveWeiboConfig(@RequestBody WeiboConfigEntity entity) {
        log.info("保存微博默认关注配置: id={}", entity.getId());
        boolean result = weiboConfigService.save(entity);
        return result ? R.ok() : R.fail("保存失败");
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}