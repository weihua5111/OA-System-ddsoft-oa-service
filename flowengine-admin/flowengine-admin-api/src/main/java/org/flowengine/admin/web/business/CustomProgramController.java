package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.admin.application.business.service.CustomProgramService;
import org.flowengine.admin.domain.model.business.entity.CustomProgram;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 自定义应用控制器
 * 参照oa-jees… CustomProgram功能
 */
@Slf4j
@Validated
@RestController("feCustomProgramController")
@RequestMapping("/fe/business/custom")
@RequiredArgsConstructor
public class CustomProgramController {

    private final CustomProgramService customProgramService;

    /**
     * 获取自定义应用列表
     */
    @SaCheckPermission("system:custom:list")
    @GetMapping("/list")
    public R<List<CustomProgram>> list() {
        return R.ok(customProgramService.list());
    }

    /**
     * 获取可见的自定义应用列表
     */
    @GetMapping("/visible")
    public R<List<CustomProgram>> listVisible() {
        return R.ok(customProgramService.listVisible());
    }

    /**
     * 根据类型获取自定义应用
     */
    @SaCheckPermission("system:custom:list")
    @GetMapping("/type/{appType}")
    public R<List<CustomProgram>> listByType(@PathVariable String appType) {
        return R.ok(customProgramService.listByType(appType));
    }

    /**
     * 根据分组获取自定义应用
     */
    @SaCheckPermission("system:custom:list")
    @GetMapping("/group/{groupName}")
    public R<List<CustomProgram>> listByGroup(@PathVariable String groupName) {
        return R.ok(customProgramService.listByGroup(groupName));
    }

    /**
     * 获取自定义应用详情
     */
    @SaCheckPermission("system:custom:query")
    @GetMapping("/{id}")
    public R<CustomProgram> getById(@PathVariable Long id) {
        return R.ok(customProgramService.getById(id));
    }

    /**
     * 根据编码获取自定义应用
     */
    @SaCheckPermission("system:custom:query")
    @GetMapping("/code/{code}")
    public R<CustomProgram> getByCode(@PathVariable String code) {
        return R.ok(customProgramService.getByCode(code));
    }

    /**
     * 保存自定义应用
     */
    @SaCheckPermission("system:custom:add")
    @PostMapping
    public R<Void> save(@Validated @RequestBody CustomProgram entity) {
        return toAjax(customProgramService.save(entity));
    }

    /**
     * 更新自定义应用
     */
    @SaCheckPermission("system:custom:edit")
    @PutMapping
    public R<Void> update(@Validated @RequestBody CustomProgram entity) {
        return toAjax(customProgramService.save(entity));
    }

    /**
     * 删除自定义应用
     */
    @SaCheckPermission("system:custom:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(customProgramService.deleteById(id));
    }

    /**
     * 统一响应转换
     */
    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
