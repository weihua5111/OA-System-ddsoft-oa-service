package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemBasicConfigBo;
import org.flowengine.app.web.domain.vo.SystemBasicConfigVo;
import org.flowengine.app.web.service.ISystemBasicConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 基础配置管理
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "基础配置管理", description = "基础配置CRUD接口")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/basic-config")
public class SystemBasicConfigController {

    private final ISystemBasicConfigService basicConfigService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建基础配置")
    public R<Long> create(@Validated @RequestBody SystemBasicConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限创建全局配置");
        }
        return R.ok("创建成功", basicConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新基础配置")
    public R<Void> update(@Validated @RequestBody SystemBasicConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限更新全局配置");
        }
        return basicConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除基础配置")
    public R<Void> delete(@RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除全局配置");
        }
        return basicConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取基础配置详情")
    public R<SystemBasicConfigVo> get(@RequestParam Long id) {
        SystemBasicConfigVo vo = basicConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询基础配置")
    public R<PageResult<SystemBasicConfigVo>> page(SystemBasicConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemBasicConfigVo> list = basicConfigService.queryPage(bo);
        PageResult<SystemBasicConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的基础配置")
    public R<SystemBasicConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(basicConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }

    // 20261120-chenweihua：save-or-update / get-current 语义变更为「全局默认配置」的写/读
    //（设置页「当前默认基础设置」表单），不再按登录用户读写个人行；
    // 个人差异由管理员建表格配置（is_default=0）按用户/部门/角色生效，客户端合并时表格优先。
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存全局默认基础配置")
    public R<Void> saveOrUpdate(@RequestBody SystemBasicConfigBo bo) {
        // 20261120-chenweihua：全局默认对所有人共享，只允许管理员修改（普通用户表单只读），
        // 与 create/update/delete 同一门禁口径
        if (!isAdminOperator()) {
            return R.fail("无权限保存全局默认配置");
        }
        return basicConfigService.saveOrUpdateForCurrentUser(bo) ? R.ok() : R.fail("保存失败");
    }

    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取全局默认基础配置")
    public R<SystemBasicConfigVo> getCurrent() {
        return R.ok(basicConfigService.getCurrent());
    }
}
