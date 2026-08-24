package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CheckInConfigService;
import org.flowengine.admin.domain.model.business.entity.CheckInConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 考勤配置控制器
 * 参照oa-jees…考勤设置功能
 */
@Slf4j
@Validated
@RestController("feCheckInConfigController")
@RequestMapping("/fe/business/checkin")
@RequiredArgsConstructor
public class CheckInConfigController {

    private final CheckInConfigService checkInConfigService;

    /**
     * 获取考勤配置列表
     */
    @SaCheckPermission("system:checkin:list")
    @GetMapping("/list")
    public R<List<CheckInConfig>> list() {
        return R.ok(checkInConfigService.list());
    }

    /**
     * 根据类型获取考勤配置
     */
    @SaCheckPermission("system:checkin:list")
    @GetMapping("/type/{configType}")
    public R<List<CheckInConfig>> listByType(@PathVariable String configType) {
        return R.ok(checkInConfigService.listByType(configType));
    }

    /**
     * 获取已启用的考勤配置
     */
    @SaCheckPermission("system:checkin:list")
    @GetMapping("/enabled")
    public R<List<CheckInConfig>> listEnabled() {
        return R.ok(checkInConfigService.listEnabled());
    }

    /**
     * 获取考勤配置详情
     */
    @SaCheckPermission("system:checkin:query")
    @GetMapping("/{id}")
    public R<CheckInConfig> getById(@PathVariable Long id) {
        return R.ok(checkInConfigService.getById(id));
    }

    /**
     * 保存考勤配置
     */
    @SaCheckPermission("system:checkin:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody CheckInConfig entity) {
        return toAjax(checkInConfigService.save(entity));
    }

    /**
     * 更新考勤配置
     */
    @SaCheckPermission("system:checkin:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody CheckInConfig entity) {
        return toAjax(checkInConfigService.save(entity));
    }

    /**
     * 删除考勤配置
     */
    @SaCheckPermission("system:checkin:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(checkInConfigService.deleteById(id));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
