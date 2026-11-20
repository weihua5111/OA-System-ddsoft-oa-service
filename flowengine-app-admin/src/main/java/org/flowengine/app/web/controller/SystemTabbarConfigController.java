package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemTabbarConfigBo;
import org.flowengine.app.web.domain.vo.SystemTabbarConfigVo;
import org.flowengine.app.web.service.ISystemTabbarConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 标签栏配置管理
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "标签栏配置管理", description = "标签栏配置CRUD接口")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/tabbar-config")
public class SystemTabbarConfigController {

    private final ISystemTabbarConfigService tabbarConfigService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建标签栏配置")
    public R<Long> create(@Validated @RequestBody SystemTabbarConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限创建全局配置");
        }
        return R.ok("创建成功", tabbarConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新标签栏配置")
    public R<Void> update(@Validated @RequestBody SystemTabbarConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限更新全局配置");
        }
        return tabbarConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除标签栏配置")
    public R<Void> delete(@RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除全局配置");
        }
        return tabbarConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取标签栏配置详情")
    public R<SystemTabbarConfigVo> get(@RequestParam Long id) {
        SystemTabbarConfigVo vo = tabbarConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询标签栏配置")
    public R<PageResult<SystemTabbarConfigVo>> page(SystemTabbarConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemTabbarConfigVo> list = tabbarConfigService.queryPage(bo);
        PageResult<SystemTabbarConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的标签栏配置")
    public R<SystemTabbarConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(tabbarConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }

    // 20261120-chenweihua：save-or-update / get-current 语义变更为「全局默认配置」的写/读
    //（设置页「当前默认标签栏设置」表单），不再按登录用户读写个人行；
    // 个人差异由管理员建表格配置（is_default=0）按用户/部门/角色生效，客户端合并时表格优先。
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存全局默认标签栏配置")
    public R<Void> saveOrUpdate(@RequestBody SystemTabbarConfigBo bo) {
        // 20261120-chenweihua：全局默认对所有人共享，只允许管理员修改（普通用户表单只读），
        // 与 create/update/delete 同一门禁口径
        if (!isAdminOperator()) {
            return R.fail("无权限保存全局默认配置");
        }
        return tabbarConfigService.saveOrUpdateForCurrentUser(bo) ? R.ok() : R.fail("保存失败");
    }

    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取全局默认标签栏配置")
    public R<SystemTabbarConfigVo> getCurrent() {
        return R.ok(tabbarConfigService.getCurrent());
    }
}
