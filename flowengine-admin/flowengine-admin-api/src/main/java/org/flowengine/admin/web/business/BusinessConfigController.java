package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.BusinessConfigService;
import org.flowengine.admin.domain.model.business.entity.BusinessConfig;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 业务配置控制器（工资/合同/人事/实习）
 */
@Slf4j
@Validated
@RestController("feBusinessConfigController")
@RequestMapping("/fe/business/business")
@RequiredArgsConstructor
public class BusinessConfigController {

    private final BusinessConfigService businessConfigService;

    /**
     * 获取业务配置列表
     */
    @SaCheckPermission("system:business:list")
    @GetMapping("/list")
    public R<List<BusinessConfig>> list() {
        return R.ok(businessConfigService.list());
    }

    /**
     * 根据配置类型获取
     */
    @SaCheckPermission("system:business:list")
    @GetMapping("/type/{configType}")
    public R<List<BusinessConfig>> listByType(@PathVariable String configType) {
        return R.ok(businessConfigService.listByType(configType));
    }

    /**
     * 根据年月查询工资配置
     */
    @SaCheckPermission("system:business:list")
    @GetMapping("/wage")
    public R<List<BusinessConfig>> listByYearMonth(
            @RequestParam(required = false) String configType,
            @RequestParam(required = false) String year,
            @RequestParam(required = false) String month) {
        if (configType != null && year != null && month != null) {
            return R.ok(businessConfigService.listByYearMonth(configType, year, month));
        }
        return R.ok(businessConfigService.listByType(BusinessConfig.CONFIG_TYPE_WAGE));
    }

    /**
     * 查询已发布的数据
     */
    @SaCheckPermission("system:business:list")
    @GetMapping("/published")
    public R<List<BusinessConfig>> listPublished() {
        return R.ok(businessConfigService.listPublished());
    }

    /**
     * 根据人员名称查询
     */
    @SaCheckPermission("system:business:list")
    @GetMapping("/person/{personnelName}")
    public R<List<BusinessConfig>> listByPersonnelName(@PathVariable String personnelName) {
        return R.ok(businessConfigService.listByPersonnelName(personnelName));
    }

    /**
     * 获取业务配置详情
     */
    @SaCheckPermission("system:business:query")
    @GetMapping("/{id}")
    public R<BusinessConfig> getById(@PathVariable Long id) {
        return R.ok(businessConfigService.getById(id));
    }

    /**
     * 保存业务配置
     */
    @SaCheckPermission("system:business:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody BusinessConfig entity) {
        return toAjax(businessConfigService.save(entity));
    }

    /**
     * 批量保存业务配置
     */
    @SaCheckPermission("system:business:add")
    @PostMapping("/batch")
    public R<Void> saveBatch(@Validated @RequestBody List<BusinessConfig> entities) {
        return toAjax(businessConfigService.saveBatch(entities));
    }

    /**
     * 更新业务配置
     */
    @SaCheckPermission("system:business:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody BusinessConfig entity) {
        return toAjax(businessConfigService.save(entity));
    }

    /**
     * 删除业务配置
     */
    @SaCheckPermission("system:business:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(businessConfigService.deleteById(id));
    }

    /**
     * 批量删除业务配置
     */
    @SaCheckPermission("system:business:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        return toAjax(businessConfigService.deleteByIds(ids));
    }

    /**
     * 发布业务配置
     */
    @SaCheckPermission("system:business:edit")
    @PutMapping("/publish/{id}")
    public R<Void> publish(@PathVariable Long id) {
        return toAjax(businessConfigService.publish(id));
    }

    /**
     * 批量发布业务配置
     */
    @SaCheckPermission("system:business:edit")
    @PutMapping("/publish/batch")
    public R<Void> publishBatch(@RequestBody List<Long> ids) {
        return toAjax(businessConfigService.publishBatch(ids));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
