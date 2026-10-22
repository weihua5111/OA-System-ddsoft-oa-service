package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemBlacklistWhitelistConfigBo;
import org.flowengine.app.web.domain.vo.SystemBlacklistWhitelistConfigVo;
import org.flowengine.app.web.service.ISystemBlacklistWhitelistConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 黑白名单配置管理
 */
@Slf4j
@Tag(name = "黑白名单配置管理", description = "黑白名单配置CRUD接口")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/blacklist-whitelist-config")
public class SystemBlacklistWhitelistConfigController {

    private final ISystemBlacklistWhitelistConfigService blacklistWhitelistConfigService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建黑白名单配置")
    public R<Long> create(@Validated @RequestBody SystemBlacklistWhitelistConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限创建全局配置");
        }
        return R.ok("创建成功", blacklistWhitelistConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新黑白名单配置")
    public R<Void> update(@Validated @RequestBody SystemBlacklistWhitelistConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限更新全局配置");
        }
        return blacklistWhitelistConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除黑白名单配置")
    public R<Void> delete(@RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除全局配置");
        }
        return blacklistWhitelistConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取黑白名单配置详情")
    public R<SystemBlacklistWhitelistConfigVo> get(@RequestParam Long id) {
        SystemBlacklistWhitelistConfigVo vo = blacklistWhitelistConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询黑白名单配置")
    public R<PageResult<SystemBlacklistWhitelistConfigVo>> page(SystemBlacklistWhitelistConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemBlacklistWhitelistConfigVo> list = blacklistWhitelistConfigService.queryPage(bo);
        PageResult<SystemBlacklistWhitelistConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的黑白名单配置")
    public R<SystemBlacklistWhitelistConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(blacklistWhitelistConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }

    /**
     * 保存或更新当前用户的黑白名单配置（个人覆盖）。
     *
     * 20261020-chenweihua-补齐本端点：service 层早有 saveOrUpdateForCurrentUser/getCurrent，
     * 但 Controller 从未暴露，桌面端客户端因此没有「按用户写个人覆盖」的入口，
     * 用户改黑白名单只落在本机 localStorage，换电脑即失效。
     * 这里不加管理员门禁——写的是自己的那一行，归属由服务端按登录用户强制。
     */
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存或更新当前用户的黑白名单配置")
    public R<Void> saveOrUpdate(@RequestBody SystemBlacklistWhitelistConfigBo bo) {
        return blacklistWhitelistConfigService.saveOrUpdateForCurrentUser(bo) ? R.ok() : R.fail("保存失败");
    }

    /**
     * 获取当前用户的黑白名单配置（个人覆盖）。
     *
     * 20261020-chenweihua-与 save-or-update 同口径选行（effective_user=登录用户 + enabled=1），
     * 保证读写命中同一行，否则「保存到 A 行、读取 B 行」跨设备不同步。
     */
    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取当前用户的黑白名单配置")
    public R<SystemBlacklistWhitelistConfigVo> getCurrent() {
        return R.ok(blacklistWhitelistConfigService.getCurrent());
    }
}
