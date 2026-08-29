package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CompanyConfigService;
import org.flowengine.admin.application.business.service.OrderSettingService;
import org.flowengine.admin.application.business.service.PaymentConfigService;
import org.flowengine.admin.application.business.service.WeiboConfigService;
import org.flowengine.admin.application.vo.AppVersionVO;
import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;
import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;
import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;
import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 个人设置 - 配置统一入口控制器
 * 路径：/system/config/*、/system/appVersion/*
 * 参照oa-jees… SystemConfigController、RegisterSettingsController、
 * OaProductOrderSettingController、DatabaseUpdatesVersionController实现
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RestController("fePersonalSettingConfigController")
@RequiredArgsConstructor
@Tag(name = "个人设置-系统配置", description = "系统配置相关接口")
public class PersonalSettingConfigController {

    private final PaymentConfigService paymentConfigService;
    private final CompanyConfigService companyConfigService;
    private final OrderSettingService orderSettingService;
    private final WeiboConfigService weiboConfigService;

    // ==================== 系统基础配置 ====================

    /**
     * 获取系统基础配置（首页Logo/水印/系统配置等）
     * 参照旧：/admin/sys/systemConfig/index + /admin/sys/systemConfig/save
     */
    @SaCheckLogin
    @GetMapping("/system/config/getSystemConfig")
    @Operation(summary = "获取系统基础配置")
    public R<Map<String, Object>> getSystemConfig() {
        log.info("获取系统基础配置");
        // TODO: 实现获取系统基础配置逻辑，返回首页Logo、水印配置等
        return R.ok(new HashMap<>());
    }

    /**
     * 保存系统基础配置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveBasicsConfig")
    @Operation(summary = "保存系统基础配置")
    public R<Void> saveBasicsConfig(@RequestBody Map<String, Object> data) {
        log.info("保存系统基础配置: {}", data.keySet());
        // TODO: 实现保存逻辑
        return R.ok();
    }

    // ==================== 应用Logo配置 ====================

    /**
     * 获取应用Logo
     */
    @SaCheckLogin
    @GetMapping("/system/config/getAppLogo")
    @Operation(summary = "获取应用Logo")
    public R<String> getAppLogo() {
        log.info("获取应用Logo");
        // TODO: 实现获取应用Logo逻辑
        return new R<>(R.SUCCESS, "success", "");
    }

    /**
     * 保存应用Logo
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveAppLogo")
    @Operation(summary = "保存应用Logo")
    public R<Void> saveAppLogo(@RequestBody Map<String, String> data) {
        log.info("保存应用Logo: {}", data);
        // TODO: 实现保存逻辑
        return R.ok();
    }

    // ==================== 登录注册配置 ====================

    /**
     * 获取登录注册配置
     * 参照旧：RegisterSettingsController - /admin/registerSettings
     */
    @SaCheckLogin
    @GetMapping("/system/config/getRegisterSettings")
    @Operation(summary = "获取登录注册配置")
    public R<Map<String, Object>> getRegisterSettings() {
        log.info("获取登录注册配置");
        // TODO: 实现获取登录注册配置逻辑
        // oa-jees…系统字段：isLoginPageShowRegister, displayBoundPhone, displayUnbindPhone,
        // wxAppId, wxAppSecret, wxCallBack, defaultRegistrationMethod, defaultSelectedRole等
        return R.ok(new HashMap<>());
    }

    /**
     * 保存登录注册配置
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/config/saveRegisterSettings")
    @Operation(summary = "保存登录注册配置")
    public R<Void> saveRegisterSettings(@RequestBody Map<String, Object> data) {
        log.info("保存登录注册配置: {}", data.keySet());
        // TODO: 实现保存逻辑
        return R.ok();
    }

    // ==================== APP版本配置 ====================

    /**
     * 获取APP版本配置
     * 参照旧：DatabaseUpdatesVersionController - /admin/sys/databaseUpdatesVersion/getAll
     */
    @SaCheckLogin
    @GetMapping("/system/appVersion/getAllVersion")
    @Operation(summary = "获取APP版本配置")
    public R<AppVersionVO> getAllVersion() {
        log.info("获取APP版本配置");
        // TODO: 实现获取APP版本逻辑
        // oa-jees…系统字段：pcVersion, pcFileAddress, pcUpdateContent,
        // appVersion, appFileAddress, appUpdateContent等
        return R.ok(new AppVersionVO());
    }

    /**
     * 保存APP版本配置（新增或更新）
     * 参照旧：DatabaseUpdatesVersionController - /admin/sys/databaseUpdatesVersion/add
     */
    @SaCheckPermission("system:config:edit")
    @PostMapping("/system/appVersion/addVersion")
    @Operation(summary = "保存APP版本配置")
    public R<Void> addVersion(@RequestBody AppVersionVO vo) {
        log.info("保存APP版本配置: {}", vo);
        // TODO: 实现保存逻辑
        return R.ok();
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
