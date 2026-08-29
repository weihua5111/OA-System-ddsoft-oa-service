package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.IpWhitelistService;
import org.flowengine.admin.domain.model.business.entity.IpWhitelist;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IP白名单/黑名单控制器
 */
@Slf4j
@Validated
@RestController("feIpWhitelistController")
@RequestMapping("/fe/business/ip-whitelist")
@RequiredArgsConstructor
public class IpWhitelistController {

    private final IpWhitelistService ipWhitelistService;

    /**
     * 获取IP规则列表
     */
    @SaCheckPermission("system:ip:list")
    @GetMapping("/list")
    public R<List<IpWhitelist>> list() {
        return R.ok(ipWhitelistService.list());
    }

    /**
     * 根据规则类型获取
     */
    @SaCheckPermission("system:ip:list")
    @GetMapping("/type/{ruleType}")
    public R<List<IpWhitelist>> listByRuleType(@PathVariable String ruleType) {
        return R.ok(ipWhitelistService.listByRuleType(ruleType));
    }

    /**
     * 查询所有白名单
     */
    @SaCheckPermission("system:ip:list")
    @GetMapping("/whitelist")
    public R<List<IpWhitelist>> listWhitelist() {
        return R.ok(ipWhitelistService.listWhitelist());
    }

    /**
     * 查询所有黑名单
     */
    @SaCheckPermission("system:ip:list")
    @GetMapping("/blacklist")
    public R<List<IpWhitelist>> listBlacklist() {
        return R.ok(ipWhitelistService.listBlacklist());
    }

    /**
     * 查询已启用的规则
     */
    @SaCheckPermission("system:ip:list")
    @GetMapping("/enabled")
    public R<List<IpWhitelist>> listEnabled() {
        return R.ok(ipWhitelistService.listEnabled());
    }

    /**
     * 获取IP规则详情
     */
    @SaCheckPermission("system:ip:query")
    @GetMapping("/{id}")
    public R<IpWhitelist> getById(@PathVariable Long id) {
        return R.ok(ipWhitelistService.getById(id));
    }

    /**
     * 保存IP规则
     */
    @SaCheckPermission("system:ip:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody IpWhitelist entity) {
        return toAjax(ipWhitelistService.save(entity));
    }

    /**
     * 更新IP规则
     */
    @SaCheckPermission("system:ip:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody IpWhitelist entity) {
        return toAjax(ipWhitelistService.save(entity));
    }

    /**
     * 删除IP规则
     */
    @SaCheckPermission("system:ip:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(ipWhitelistService.deleteById(id));
    }

    /**
     * 启用IP规则
     */
    @SaCheckPermission("system:ip:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(ipWhitelistService.enable(id));
    }

    /**
     * 禁用IP规则
     */
    @SaCheckPermission("system:ip:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(ipWhitelistService.disable(id));
    }

    /**
     * 检查IP是否允许访问
     */
    @SaCheckPermission("system:ip:query")
    @GetMapping("/check")
    public R<Boolean> checkIpAllowed(@RequestParam String ip) {
        return R.ok(ipWhitelistService.isIpAllowed(ip));
    }

    /**
     * 增加失败次数
     */
    @SaCheckPermission("system:ip:edit")
    @PutMapping("/fail/{id}")
    public R<Void> incrementFailCount(@PathVariable Long id) {
        return toAjax(ipWhitelistService.incrementFailCount(id));
    }

    /**
     * 重置失败次数
     */
    @SaCheckPermission("system:ip:edit")
    @PutMapping("/reset/{id}")
    public R<Void> resetFailCount(@PathVariable Long id) {
        return toAjax(ipWhitelistService.resetFailCount(id));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
