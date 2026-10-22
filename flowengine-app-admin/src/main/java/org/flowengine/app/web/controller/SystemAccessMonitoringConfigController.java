package org.flowengine.app.web.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemAccessMonitoringConfigBo;
import org.flowengine.app.web.domain.vo.SystemAccessMonitoringConfigVo;
import org.flowengine.app.web.service.ISystemAccessMonitoringConfigService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 访问监控配置管理
 */
@Slf4j
@Tag(name = "访问监控配置管理", description = "访问监控配置CRUD接口")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/system/access-monitoring-config")
public class SystemAccessMonitoringConfigController {

    private final ISystemAccessMonitoringConfigService accessMonitoringConfigService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建访问监控配置")
    public R<Long> create(@Validated @RequestBody SystemAccessMonitoringConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限创建全局配置");
        }
        return R.ok("创建成功", accessMonitoringConfigService.create(bo));
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新访问监控配置")
    public R<Void> update(@Validated @RequestBody SystemAccessMonitoringConfigBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限更新全局配置");
        }
        return accessMonitoringConfigService.update(bo) ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除访问监控配置")
    public R<Void> delete(@RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限删除全局配置");
        }
        return accessMonitoringConfigService.delete(id) ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取访问监控配置详情")
    public R<SystemAccessMonitoringConfigVo> get(@RequestParam Long id) {
        SystemAccessMonitoringConfigVo vo = accessMonitoringConfigService.get(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询访问监控配置")
    public R<PageResult<SystemAccessMonitoringConfigVo>> page(SystemAccessMonitoringConfigBo bo) {
        if (bo.getPageNum() == null) bo.setPageNum(1);
        if (bo.getPageSize() == null) bo.setPageSize(20);
        List<SystemAccessMonitoringConfigVo> list = accessMonitoringConfigService.queryPage(bo);
        PageResult<SystemAccessMonitoringConfigVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        pageResult.setPageNo(bo.getPageNum());
        pageResult.setPageSize(bo.getPageSize());
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配的访问监控配置")
    public R<SystemAccessMonitoringConfigVo> getMatched(
            @RequestParam(required = false) String currentUser,
            @RequestParam(required = false) String currentDepartment,
            @RequestParam(required = false) String currentRole) {
        return R.ok(accessMonitoringConfigService.getMatched(currentUser, currentDepartment, currentRole));
    }

    /**
     * 保存或更新当前用户的访问监控配置（个人覆盖）。
     *
     * 20261020-chenweihua-补齐本端点：service 层早有 saveOrUpdateForCurrentUser/getCurrent，
     * 但 Controller 从未暴露，桌面端客户端因此没有「按用户写个人覆盖」的入口，
     * 用户改访问监控只落在本机 localStorage，换电脑即失效。
     * 这里不加管理员门禁——写的是自己的那一行，归属由服务端按登录用户强制。
     */
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存或更新当前用户的访问监控配置")
    public R<Void> saveOrUpdate(@RequestBody SystemAccessMonitoringConfigBo bo) {
        return accessMonitoringConfigService.saveOrUpdateForCurrentUser(bo) ? R.ok() : R.fail("保存失败");
    }

    /**
     * 获取当前用户的访问监控配置（个人覆盖）。
     *
     * 20261020-chenweihua-与 save-or-update 同口径选行（effective_user=登录用户 + enabled=1），
     * 保证读写命中同一行，否则「保存到 A 行、读取 B 行」跨设备不同步。
     */
    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取当前用户的访问监控配置")
    public R<SystemAccessMonitoringConfigVo> getCurrent() {
        return R.ok(accessMonitoringConfigService.getCurrent());
    }
}
