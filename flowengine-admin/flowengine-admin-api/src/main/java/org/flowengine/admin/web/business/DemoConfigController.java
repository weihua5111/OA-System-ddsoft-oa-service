package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.DemoConfigService;
import org.flowengine.admin.domain.model.business.entity.DemoConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 演示模式配置控制器
 * 参照oa-jees…演示模式设置功能
 */
@Slf4j
@Validated
@RestController("feDemoConfigController")
@RequestMapping("/fe/business/demo")
@RequiredArgsConstructor
public class DemoConfigController {

    private final DemoConfigService demoConfigService;

    /**
     * 获取演示模式配置
     */
    @SaCheckPermission("system:demo:list")
    @GetMapping("/config")
    public R<DemoConfig> getConfig() {
        return R.ok(demoConfigService.getConfig());
    }

    /**
     * 获取演示模式配置列表
     */
    @SaCheckPermission("system:demo:list")
    @GetMapping("/list")
    public R<List<DemoConfig>> list() {
        return R.ok(demoConfigService.list());
    }

    /**
     * 获取演示模式配置详情
     */
    @SaCheckPermission("system:demo:query")
    @GetMapping("/{id}")
    public R<DemoConfig> getById(@PathVariable Long id) {
        return R.ok(demoConfigService.getById(id));
    }

    /**
     * 保存演示模式配置
     */
    @SaCheckPermission("system:demo:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody DemoConfig entity) {
        return toAjax(demoConfigService.save(entity));
    }

    /**
     * 更新演示模式配置
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody DemoConfig entity) {
        return toAjax(demoConfigService.save(entity));
    }

    /**
     * 删除演示模式配置
     */
    @SaCheckPermission("system:demo:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(demoConfigService.deleteById(id));
    }

    /**
     * 启用演示模式
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping("/enable/{id}")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(demoConfigService.enable(id));
    }

    /**
     * 禁用演示模式
     */
    @SaCheckPermission("system:demo:edit")
    @PutMapping("/disable/{id}")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(demoConfigService.disable(id));
    }

    /**
     * 检查是否启用演示模式
     */
    @GetMapping("/isEnabled")
    public R<Boolean> isEnabled() {
        return R.ok(demoConfigService.isEnabled());
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
