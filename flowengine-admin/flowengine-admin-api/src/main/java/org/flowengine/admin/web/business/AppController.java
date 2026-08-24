package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppService;
import org.flowengine.admin.application.dto.AppPageDTO;
import org.flowengine.admin.application.dto.AppSaveDTO;
import org.flowengine.admin.application.vo.AppTreeVO;
import org.flowengine.admin.application.vo.AppVersionVO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.AppEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 应用系统管理控制器
 *
 * @author ChenWeihua
 */
@Slf4j
@Validated
@RestController("flowengineBusinessAppController")
@RequiredArgsConstructor
@Tag(name = "应用系统管理", description = "应用系统管理相关接口")
@RequestMapping("/sys/app")
public class AppController {

    private final AppService appService;

    @Operation(summary = "应用分页列表")
    @SaCheckLogin
    @PostMapping("/list")
    public R<PageVO<AppEntity>> list(@RequestBody AppPageDTO dto) {
        return R.ok((PageVO<AppEntity>) appService.page(dto));
    }

    @Operation(summary = "获取应用详情")
    @SaCheckLogin
    @GetMapping("/{id}")
    public R<AppEntity> getById(@PathVariable Long id) {
        return R.ok(appService.getById(id));
    }

    @Operation(summary = "获取应用树形结构")
    @SaCheckLogin
    @GetMapping("/tree")
    public R<List<AppTreeVO>> getTree() {
        return R.ok(appService.getTree());
    }

    @Operation(summary = "获取已启用的应用列表")
    @SaCheckLogin
    @GetMapping("/enabled")
    public R<List<AppEntity>> listEnabled() {
        return R.ok(appService.listEnabled());
    }

    @Operation(summary = "获取已安装的应用列表")
    @SaCheckLogin
    @GetMapping("/installed")
    public R<List<AppEntity>> listInstalled() {
        return R.ok(appService.listInstalled());
    }

    @Operation(summary = "根据分类ID获取应用列表")
    @SaCheckLogin
    @GetMapping("/classify/{classifyId}")
    public R<List<AppEntity>> listByClassifyId(@PathVariable Long classifyId) {
        return R.ok(appService.listByClassifyId(classifyId));
    }

    @Operation(summary = "根据ID列表获取应用")
    @SaCheckLogin
    @PostMapping("/byIds")
    public R<List<AppEntity>> listByIds(@RequestBody List<Long> ids) {
        return R.ok(appService.listByIds(ids));
    }

    @Operation(summary = "获取已订阅应用列表")
    @SaCheckLogin
    @GetMapping("/findSubscriptAppList")
    public R<List<AppEntity>> findSubscriptAppList(
            @RequestParam(required = false) Long id,
            @RequestParam(required = false) String appName,
            @RequestParam(required = false) String appGroup,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) String order) {
        return R.ok(appService.listEnabled());
    }

    @Operation(summary = "获取应用详情")
    @SaCheckLogin
    @GetMapping("/get")
    public R<AppEntity> getByParam(@RequestParam(required = false) Long id) {
        if (id == null) {
            return R.ok();
        }
        return R.ok(appService.getById(id));
    }

    @Operation(summary = "保存应用")
    @SaCheckPermission("sys:app:add")
    @PostMapping("/save")
    public R<Void> save(@Validated @RequestBody AppSaveDTO dto) {
        AppEntity entity = dto.toEntity();
        if (!appService.checkCodeUnique(entity)) {
            return R.fail("应用编码已存在");
        }
        if (!appService.checkNameUnique(entity)) {
            return R.fail("应用名称已存在");
        }
        appService.saveApp(dto);
        return R.ok();
    }

    @Operation(summary = "删除应用")
    @SaCheckPermission("sys:app:remove")
    @PostMapping("/del")
    public R<Void> del(@RequestBody Map<String, Object> params) {
        Object id = params.get("id");
        if (id != null) {
            appService.deleteApp(Long.valueOf(id.toString()));
        }
        return R.ok();
    }

    @Operation(summary = "初始化应用访问记录")
    @SaCheckLogin
    @PostMapping("/initApp")
    public R<Void> initApp(@RequestBody Map<String, Object> params) {
        log.info("initApp: appId={}, source={}", params.get("appId"), params.get("source"));
        return R.ok();
    }

    @Operation(summary = "获取最近使用的应用")
    @SaCheckLogin
    @PostMapping("/recentlyUsed")
    public R<List<AppEntity>> recentlyUsed(@RequestBody Map<String, Object> params) {
        log.info("recentlyUsed: source={}", params.get("source"));
        return R.ok(List.of());
    }

    @Operation(summary = "创建应用")
    @SaCheckPermission("sys:app:add")
    @PostMapping
    public R<Void> create(@Validated @RequestBody AppSaveDTO dto) {
        AppEntity entity = dto.toEntity();
        if (!appService.checkCodeUnique(entity)) {
            return R.fail("应用编码已存在");
        }
        if (!appService.checkNameUnique(entity)) {
            return R.fail("应用名称已存在");
        }
        appService.saveApp(dto);
        return R.ok();
    }

    @Operation(summary = "更新应用")
    @SaCheckPermission("sys:app:edit")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Validated @RequestBody AppSaveDTO dto) {
        dto.setId(id);
        AppEntity entity = dto.toEntity();
        if (!appService.checkCodeUnique(entity)) {
            return R.fail("应用编码已存在");
        }
        if (!appService.checkNameUnique(entity)) {
            return R.fail("应用名称已存在");
        }
        appService.saveApp(dto);
        return R.ok();
    }

    @Operation(summary = "删除应用")
    @SaCheckPermission("sys:app:remove")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        return toAjax(appService.deleteApp(id));
    }

    @Operation(summary = "批量删除应用")
    @SaCheckPermission("sys:app:remove")
    @DeleteMapping("/batch")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        return toAjax(appService.deleteBatch(ids));
    }

    @Operation(summary = "启用应用")
    @SaCheckPermission("sys:app:edit")
    @PostMapping("/{id}/enable")
    public R<Void> enable(@PathVariable Long id) {
        return toAjax(appService.enable(id));
    }

    @Operation(summary = "禁用应用")
    @SaCheckPermission("sys:app:edit")
    @PostMapping("/{id}/disable")
    public R<Void> disable(@PathVariable Long id) {
        return toAjax(appService.disable(id));
    }

    @Operation(summary = "安装应用")
    @SaCheckPermission("sys:app:edit")
    @PostMapping("/{id}/install")
    public R<Void> install(@PathVariable Long id) {
        return toAjax(appService.install(id));
    }

    @Operation(summary = "卸载应用")
    @SaCheckPermission("sys:app:edit")
    @PostMapping("/{id}/uninstall")
    public R<Void> uninstall(@PathVariable Long id) {
        return toAjax(appService.uninstall(id));
    }

    @Operation(summary = "获取应用版本列表")
    @SaCheckLogin
    @GetMapping("/{id}/versions")
    public R<List<AppVersionVO>> getVersions(@PathVariable Long id) {
        return R.ok(appService.getVersions(id));
    }

    @Operation(summary = "导出应用")
    @SaCheckLogin
    @GetMapping("/export/{id}")
    public R<AppEntity> export(@PathVariable Long id) {
        return R.ok(appService.export(id));
    }

    @Operation(summary = "导出应用列表")
    @SaCheckLogin
    @GetMapping("/export")
    public R<List<AppEntity>> exportAll() {
        return R.ok(appService.list());
    }

    @Operation(summary = "导入应用")
    @SaCheckPermission("sys:app:import")
    @PostMapping("/import")
    public R<Void> importData(@RequestBody AppEntity app) {
        AppEntity result = appService.importApp(app);
        if (result != null) {
            return R.ok();
        }
        return R.fail("导入失败");
    }

    private R<Void> toAjax(boolean result) {
        return result ? R.ok() : R.fail();
    }
}
