package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemWatermarkConfigBo;
import org.flowengine.app.web.domain.vo.SystemWatermarkConfigVo;
import org.flowengine.app.web.service.ISystemWatermarkConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 水印配置管理
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "水印配置管理", description = "水印配置CRUD接口")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/watermark-config")
public class SystemWatermarkConfigController {

    private final ISystemWatermarkConfigService watermarkConfigService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 创建水印配置
     */
    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建水印配置", description = "创建新的水印配置")
    public R<Long> create(@Valid @RequestBody SystemWatermarkConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限创建全局配置");
        }
        Long id = watermarkConfigService.create(bo);
        return R.ok("创建成功", id);
    }

    /**
     * 更新水印配置
     */
    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新水印配置", description = "更新水印配置信息")
    public R<Void> update(@Valid @RequestBody SystemWatermarkConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限更新全局配置");
        }
        boolean result = watermarkConfigService.update(bo);
        return result ? R.ok() : R.fail("更新失败");
    }

    /**
     * 删除水印配置
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除水印配置", description = "删除指定水印配置")
    public R<Void> delete(@Parameter(description = "配置ID") @RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除全局配置");
        }
        boolean result = watermarkConfigService.delete(id);
        return result ? R.ok() : R.fail("删除失败");
    }

    /**
     * 获取水印配置详情
     */
    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取水印配置详情", description = "根据ID获取水印配置详情")
    public R<SystemWatermarkConfigVo> get(@Parameter(description = "配置ID") @RequestParam Long id) {
        SystemWatermarkConfigVo vo = watermarkConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    /**
     * 分页查询水印配置
     */
    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询水印配置", description = "分页查询水印配置列表")
    public R<PageResult<SystemWatermarkConfigVo>> page(SystemWatermarkConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemWatermarkConfigVo> list = watermarkConfigService.queryPage(bo);
        PageResult<SystemWatermarkConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    /**
     * 获取匹配的水印配置
     */
    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的水印配置", description = "根据当前用户信息获取匹配的水印配置")
    public R<SystemWatermarkConfigVo> getMatched(
            @Parameter(description = "当前用户") @RequestParam(required = false) String currentUser,
            @Parameter(description = "当前部门") @RequestParam(required = false) String currentDepartment,
            @Parameter(description = "当前角色") @RequestParam(required = false) String currentRole) {
        SystemWatermarkConfigVo vo = watermarkConfigService.getMatched(currentUser, currentDepartment, currentRole);
        return R.ok(vo);
    }

    // 20261120-chenweihua：save-or-update / get-current 语义变更为「全局默认配置」的写/读
    //（设置页「当前默认水印设置」表单），不再按登录用户读写个人行；
    // 个人差异由管理员建表格配置（is_default=0）按用户/部门/角色生效，客户端合并时表格优先。
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存全局默认水印配置", description = "保存全局默认水印配置（is_default=1，每模块至多一行）")
    public R<Void> saveOrUpdate(@Valid @RequestBody SystemWatermarkConfigBo bo) {
        // 20261120-chenweihua：全局默认对所有人共享，只允许管理员修改（普通用户表单只读），
        // 与 create/update/delete 同一门禁口径
        if (!isAdminOperator()) {
            return R.fail("无权限保存全局默认配置");
        }
        boolean result = watermarkConfigService.saveOrUpdateForCurrentUser(bo);
        return result ? R.ok() : R.fail("保存失败");
    }

    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取全局默认水印配置", description = "获取全局默认水印配置（is_default=1 的行）")
    public R<SystemWatermarkConfigVo> getCurrent() {
        SystemWatermarkConfigVo vo = watermarkConfigService.getCurrent();
        return R.ok(vo);
    }
}
