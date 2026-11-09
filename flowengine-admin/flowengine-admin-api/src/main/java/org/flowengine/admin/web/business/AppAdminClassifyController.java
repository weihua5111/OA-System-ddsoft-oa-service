package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.AppAdminClassifyService;
import org.flowengine.admin.application.dto.AppAdminClassifySaveDTO;
import org.flowengine.admin.application.vo.AppAdminClassifyTreeVO;
import org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * /app-admin 独立应用分类控制器。
 *
 * <p>端点与 /sys/appClassify/* 完全隔离，读写 sys_app_admin_classify。
 * 写操作沿用 sys:appClassify:add / :remove 权限点，避免为同一页面再配一套菜单权限。
 */
@Slf4j
@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "应用管理-应用分类", description = "/app-admin 独立应用分类增删改查")
@RequestMapping("/sys/appAdminClassify")
public class AppAdminClassifyController {

    private final AppAdminClassifyService service;

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "分类平铺列表")
    public R<List<AppAdminClassifyEntity>> list() {
        return R.ok(service.list());
    }

    @SaCheckLogin
    @PostMapping("/getTree")
    @Operation(summary = "分类树形列表")
    public R<List<AppAdminClassifyTreeVO>> getTree() {
        return R.ok(service.getTree());
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "分类详情")
    public R<AppAdminClassifyEntity> get(@RequestParam Long id) {
        return R.ok(service.getById(id));
    }

    @SaCheckLogin
    @GetMapping("/getListByIds")
    @Operation(summary = "按ID列表查询分类")
    public R<List<AppAdminClassifyEntity>> getListByIds(@RequestParam List<Long> ids) {
        return R.ok(service.listByIds(ids));
    }

    @SaCheckPermission("sys:appClassify:add")
    @PostMapping("/save")
    @Operation(summary = "新增或保存分类")
    public R<Void> save(@Validated @RequestBody AppAdminClassifySaveDTO dto) {
        service.save(dto);
        return R.ok();
    }

    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/del")
    @Operation(summary = "删除分类")
    public R<Void> delete(@RequestParam Long id) {
        return service.delete(id) ? R.ok() : R.fail("分类不存在或无法删除");
    }

    @SaCheckPermission("sys:appClassify:remove")
    @PostMapping("/delBatch")
    @Operation(summary = "批量删除分类")
    public R<Void> deleteBatch(@RequestBody List<Long> ids) {
        return service.deleteBatch(ids) ? R.ok() : R.fail("分类不存在或无法删除");
    }
}
