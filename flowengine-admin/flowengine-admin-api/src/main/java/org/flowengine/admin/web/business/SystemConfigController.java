package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CompanyConfigService;
import org.flowengine.admin.application.business.service.OrderSettingService;
import org.flowengine.admin.application.business.service.PaymentConfigService;
import org.flowengine.admin.application.business.service.WeiboConfigService;
import org.flowengine.admin.domain.model.business.entity.CompanyConfigEntity;
import org.flowengine.admin.domain.model.business.entity.OrderSettingEntity;
import org.flowengine.admin.domain.model.business.entity.PaymentConfigEntity;
import org.flowengine.admin.domain.model.business.entity.WeiboConfigEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 系统配置控制器
 * 参照oa-jees… ConfigurationInfoController实现
 * 整合支付、公司、订单广告、微博配置等
 */
@Slf4j
@Validated
@RestController("feSystemConfigController")
@RequestMapping("/fe/business/config")
@RequiredArgsConstructor
public class SystemConfigController {

    private final PaymentConfigService paymentConfigService;
    private final CompanyConfigService companyConfigService;
    private final OrderSettingService orderSettingService;
    private final WeiboConfigService weiboConfigService;

    // ==================== 支付配置 ====================

    @SaCheckPermission("system:config:list")
    @GetMapping("/payment/list")
    public R<List<PaymentConfigEntity>> getPaymentList() {
        return R.ok(paymentConfigService.list());
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/payment/enabled")
    public R<List<PaymentConfigEntity>> getPaymentEnabled() {
        List<PaymentConfigEntity> all = paymentConfigService.list();
        List<PaymentConfigEntity> enabled = all.stream()
            .filter(p -> p.getEnabled() != null && p.getEnabled().toString().equals("1"))
            .toList();
        return R.ok(enabled);
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/payment/type/{configType}")
    public R<List<PaymentConfigEntity>> getPaymentByType(@PathVariable String configType) {
        List<PaymentConfigEntity> all = paymentConfigService.list();
        List<PaymentConfigEntity> filtered = all.stream()
            .filter(p -> configType.equals(p.getConfigType()))
            .toList();
        return R.ok(filtered);
    }

    @SaCheckPermission("system:config:query")
    @GetMapping("/payment/{id}")
    public R<PaymentConfigEntity> getPayment(@PathVariable Long id) {
        return R.ok(paymentConfigService.getById(id));
    }

    @SaCheckPermission("system:config:add")
    @PostMapping("/payment")
    public R<Void> savePayment(@Validated @RequestBody PaymentConfigEntity entity) {
        return toAjax(paymentConfigService.save(entity));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/payment")
    public R<Void> updatePayment(@Validated @RequestBody PaymentConfigEntity entity) {
        return toAjax(paymentConfigService.save(entity));
    }

    @SaCheckPermission("system:config:remove")
    @DeleteMapping("/payment/{id}")
    public R<Void> deletePayment(@PathVariable Long id) {
        return toAjax(paymentConfigService.deleteById(id));
    }

    // ==================== 公司配置 ====================

    @SaCheckPermission("system:config:list")
    @GetMapping("/company/list")
    public R<List<CompanyConfigEntity>> getCompanyList() {
        return R.ok(companyConfigService.list());
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/company/enabled")
    public R<List<CompanyConfigEntity>> getCompanyEnabled() {
        List<CompanyConfigEntity> all = companyConfigService.list();
        List<CompanyConfigEntity> enabled = all.stream()
            .filter(c -> "1".equals(c.getStatus()) || "1".equals(String.valueOf(c.getStatus())))
            .toList();
        return R.ok(enabled);
    }

    @SaCheckPermission("system:config:query")
    @GetMapping("/company/{id}")
    public R<CompanyConfigEntity> getCompany(@PathVariable Long id) {
        return R.ok(companyConfigService.getById(id));
    }

    @SaCheckPermission("system:config:add")
    @PostMapping("/company")
    public R<Void> saveCompany(@Validated @RequestBody CompanyConfigEntity entity) {
        return toAjax(companyConfigService.save(entity));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/company")
    public R<Void> updateCompany(@Validated @RequestBody CompanyConfigEntity entity) {
        return toAjax(companyConfigService.save(entity));
    }

    @SaCheckPermission("system:config:remove")
    @DeleteMapping("/company/{id}")
    public R<Void> deleteCompany(@PathVariable Long id) {
        return toAjax(companyConfigService.deleteById(id));
    }

    // ==================== 订单设置 ====================

    @SaCheckPermission("system:config:list")
    @GetMapping("/order/list")
    public R<List<OrderSettingEntity>> getOrderList() {
        return R.ok(orderSettingService.list());
    }

    @SaCheckPermission("system:config:query")
    @GetMapping("/order/{id}")
    public R<OrderSettingEntity> getOrder(@PathVariable Long id) {
        return R.ok(orderSettingService.getById(id));
    }

    @SaCheckPermission("system:config:add")
    @PostMapping("/order")
    public R<Void> saveOrder(@Validated @RequestBody OrderSettingEntity entity) {
        return toAjax(orderSettingService.save(entity));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/order")
    public R<Void> updateOrder(@Validated @RequestBody OrderSettingEntity entity) {
        return toAjax(orderSettingService.save(entity));
    }

    @SaCheckPermission("system:config:remove")
    @DeleteMapping("/order/{id}")
    public R<Void> deleteOrder(@PathVariable Long id) {
        return toAjax(orderSettingService.deleteById(id));
    }

    // ==================== 微博配置 ====================

    @SaCheckPermission("system:config:list")
    @GetMapping("/weibo/list")
    public R<List<WeiboConfigEntity>> getWeiboList() {
        return R.ok(weiboConfigService.list());
    }

    @SaCheckPermission("system:config:list")
    @GetMapping("/weibo/enabled")
    public R<List<WeiboConfigEntity>> getWeiboEnabled() {
        List<WeiboConfigEntity> all = weiboConfigService.list();
        List<WeiboConfigEntity> enabled = all.stream()
            .filter(w -> w.getStatus() != null && w.getStatus().toString().equals("1"))
            .toList();
        return R.ok(enabled);
    }

    @SaCheckPermission("system:config:query")
    @GetMapping("/weibo/{id}")
    public R<WeiboConfigEntity> getWeibo(@PathVariable Long id) {
        return R.ok(weiboConfigService.getById(id));
    }

    @SaCheckPermission("system:config:add")
    @PostMapping("/weibo")
    public R<Void> saveWeibo(@Validated @RequestBody WeiboConfigEntity entity) {
        return toAjax(weiboConfigService.save(entity));
    }

    @SaCheckPermission("system:config:edit")
    @PutMapping("/weibo")
    public R<Void> updateWeibo(@Validated @RequestBody WeiboConfigEntity entity) {
        return toAjax(weiboConfigService.save(entity));
    }

    @SaCheckPermission("system:config:remove")
    @DeleteMapping("/weibo/{id}")
    public R<Void> deleteWeibo(@PathVariable Long id) {
        return toAjax(weiboConfigService.deleteById(id));
    }

    // ==================== 辅助方法 ====================

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
