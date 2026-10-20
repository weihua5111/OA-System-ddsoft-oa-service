package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabPageSettingsBo;
import org.flowengine.app.web.domain.vo.NewtabPageSettingsVo;
import org.flowengine.app.web.service.INewtabPageSettingsService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.result.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新标签页页面设置配置管理
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "页面设置配置管理", description = "页面设置：创建、更新、删除、查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/page-settings")
public class NewtabPageSettingsController {

    private final INewtabPageSettingsService pageSettingsService;

    /**
     * 全局配置写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建配置", description = "创建新的页面设置配置")
    public R<Long> create(@Validated @RequestBody NewtabPageSettingsBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护页面设置配置");
        }
        Long id = pageSettingsService.create(bo);
        return R.ok("创建成功", id);
    }

    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新配置", description = "更新页面设置配置")
    public R<Void> update(@Validated @RequestBody NewtabPageSettingsBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护页面设置配置");
        }
        boolean result = pageSettingsService.update(bo);
        return result ? R.ok() : R.fail("更新失败");
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除配置", description = "删除指定配置")
    public R<Void> delete(@Parameter(description = "配置ID") @RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护页面设置配置");
        }
        boolean result = pageSettingsService.delete(id);
        return result ? R.ok() : R.fail("删除失败");
    }

    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "获取配置详情", description = "根据ID获取配置详情")
    public R<NewtabPageSettingsVo> get(@Parameter(description = "配置ID") @RequestParam Long id) {
        NewtabPageSettingsVo vo = pageSettingsService.getById(id);
        return vo != null ? R.ok(vo) : R.fail("配置不存在");
    }

    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询配置", description = "分页查询配置列表")
    public R<PageResult<NewtabPageSettingsVo>> page(NewtabPageSettingsBo bo) {
        List<NewtabPageSettingsVo> list = pageSettingsService.queryPage(bo);
        PageResult<NewtabPageSettingsVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal((long) list.size());
        int pageNum = bo.getPageNum() != null ? bo.getPageNum() : 1;
        int pageSize = bo.getPageSize() != null ? bo.getPageSize() : 20;
        pageResult.setPageNo(pageNum);
        pageResult.setPageSize(pageSize);
        return R.ok(pageResult);
    }

    @SaCheckLogin
    @GetMapping("/get-matched")
    @Operation(summary = "获取匹配配置", description = "根据用户/部门/角色获取匹配的配置")
    public R<NewtabPageSettingsVo> getMatched() {
        NewtabPageSettingsVo vo = pageSettingsService.getMatched();
        return R.ok(vo);
    }

    /**
     * 保存或更新当前用户的个人页面设置。
     *
     * 20261020-chenweihua-补齐本端点：此前页面设置只有「管理员维护的全局配置」一条路
     * （create/update 带 isAdminOperator 门禁），get-matched 取的是 is_default 最大的一行。
     * 普通用户在桌面端改页面设置只能改本机 localStorage，换台电脑就恢复成默认。
     * 这里开一条按用户键控（config_key='user:'+userId）的个人覆盖通道。
     * 不加管理员门禁——写的是自己的那一行，归属与行键都由服务端按登录用户强制。
     */
    @SaCheckLogin
    @PostMapping("/save-or-update")
    @Operation(summary = "保存或更新当前用户的个人页面设置", description = "按当前登录用户 upsert 个人页面设置")
    public R<Void> saveOrUpdate(@RequestBody NewtabPageSettingsBo bo) {
        return pageSettingsService.saveOrUpdateForCurrentUser(bo) ? R.ok() : R.fail("保存失败");
    }

    /**
     * 获取当前用户的个人页面设置；没有保存过返回 null（客户端回退到全局默认）。
     *
     * 20261020-chenweihua-与 save-or-update 完全同口径选行，保证读写命中同一行。
     */
    @SaCheckLogin
    @GetMapping("/get-current")
    @Operation(summary = "获取当前用户的个人页面设置", description = "按当前登录用户读取个人页面设置")
    public R<NewtabPageSettingsVo> getCurrent() {
        return R.ok(pageSettingsService.getCurrent());
    }
}
