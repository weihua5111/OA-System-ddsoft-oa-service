package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.StyleConfigService;
import org.flowengine.admin.domain.model.business.entity.StyleConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人设置 - 样式配置控制器（用户统一的肤/新建流程样式/工作应用样式/菜单折叠样式）
 */
@Slf4j
@Validated
@RestController("feStyleConfigController")
@RequestMapping("/fe/business/style")
@RequiredArgsConstructor
public class StyleConfigController {

    private final StyleConfigService styleConfigService;

    @SaCheckPermission("system:style:list")
    @GetMapping("/list")
    public R<List<StyleConfig>> list(@RequestParam(required = false) String configType) {
        return R.ok(styleConfigService.listByConfigType(configType));
    }

    @SaCheckPermission("system:style:list")
    @GetMapping("/enabled")
    public R<List<StyleConfig>> listEnabled() {
        return R.ok(styleConfigService.listEnabled());
    }

    @SaCheckPermission("system:style:list")
    @GetMapping("/user/{userId}")
    public R<List<StyleConfig>> getByUserId(@PathVariable Long userId) {
        return R.ok(styleConfigService.listByUserId(userId));
    }

    @SaCheckPermission("system:style:query")
    @GetMapping("/{id}")
    public R<StyleConfig> getById(@PathVariable Long id) {
        return R.ok(styleConfigService.getById(id));
    }

    @SaCheckPermission("system:style:query")
    @GetMapping("/skin")
    public R<StyleConfig> getSkinConfig() {
        return R.ok(styleConfigService.getSkinConfig());
    }

    @SaCheckPermission("system:style:query")
    @GetMapping("/flow")
    public R<StyleConfig> getFlowStyleConfig() {
        return R.ok(styleConfigService.getFlowStyleConfig());
    }

    @SaCheckPermission("system:style:edit")
    @PostMapping("/")
    public R<Boolean> saveConfig(@RequestBody StyleConfig config) {
        return R.ok(styleConfigService.saveConfig(config));
    }

    @SaCheckPermission("system:style:edit")
    @DeleteMapping("/{id}")
    public R<Boolean> deleteByConfigId(@PathVariable Long id) {
        return R.ok(styleConfigService.deleteByConfigId(id));
    }

    @SaCheckPermission("system:style:edit")
    @PutMapping("/{id}/enable")
    public R<Boolean> enable(@PathVariable Long id) {
        StyleConfig config = new StyleConfig();
        config.setId(id);
        config.setEnabled(StyleConfig.ENABLED);
        return R.ok(styleConfigService.updateById(config));
    }

    @SaCheckPermission("system:style:edit")
    @PutMapping("/{id}/disable")
    public R<Boolean> disable(@PathVariable Long id) {
        StyleConfig config = new StyleConfig();
        config.setId(id);
        config.setEnabled(StyleConfig.DISABLED);
        return R.ok(styleConfigService.updateById(config));
    }
}
