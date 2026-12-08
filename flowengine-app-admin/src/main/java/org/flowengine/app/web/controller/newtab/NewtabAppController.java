package org.flowengine.app.web.controller.newtab;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabAppBo;
import org.flowengine.app.web.domain.vo.NewtabAppVo;
import org.flowengine.app.web.service.INewtabAppService;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.core.validate.AddGroup;
import org.flowengine.common.core.validate.EditGroup;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新标签页应用管理
 *
 */
@Slf4j
@Tag(name = "新标签页应用管理", description = "应用管理：创建、更新、删除、查询")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/newtab/app")
public class NewtabAppController {

    private final INewtabAppService appService;

    /**
     * 全局目录写/删为管理操作：模块内无已注册的权限点，沿用 LoginHelper 管理员判定口径。
     */
    private boolean isAdminOperator() {
        return LoginHelper.isAdmin() || LoginHelper.isTenantAdmin();
    }

    /**
     * 创建应用
     */
    @SaCheckLogin
    @PostMapping("/create")
    @Operation(summary = "创建应用", description = "创建新的应用")
    public R<Long> create(@Validated(AddGroup.class) @RequestBody NewtabAppBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用目录");
        }
        Long id = appService.createApp(bo);
        return R.ok(id);
    }

    /**
     * 更新应用
     */
    @SaCheckLogin
    @PutMapping("/update")
    @Operation(summary = "更新应用", description = "更新应用信息")
    public R<Void> update(@Validated(EditGroup.class) @RequestBody NewtabAppBo bo) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用目录");
        }
        boolean result = appService.updateApp(bo);
        return result ? R.ok("success") : R.fail("更新失败");
    }

    /**
     * 删除应用
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除应用", description = "删除指定应用")
    public R<Void> delete(
            @Parameter(description = "应用ID") @RequestParam Long id) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用目录");
        }
        boolean result = appService.deleteApp(id);
        return result ? R.ok("success") : R.fail("删除失败");
    }

    /**
     * 获取应用详情
     */
    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "获取应用详情", description = "根据ID获取应用详情")
    public R<NewtabAppVo> get(
            @Parameter(description = "应用ID") @RequestParam Long id) {
        NewtabAppVo vo = appService.getAppById(id);
        return vo != null ? R.ok(vo) : R.fail("应用不存在");
    }

    /**
     * 分页查询应用
     */
    @SaCheckLogin
    @GetMapping("/page")
    @Operation(summary = "分页查询应用", description = "分页查询应用列表")
    public R<PageResult<NewtabAppVo>> page(NewtabAppBo bo) {
        List<NewtabAppVo> list = appService.queryPage(bo);
        long total = list.size();
        PageResult<NewtabAppVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal(total);
        int pageNum = bo.getPageNum() != null ? bo.getPageNum() : 1;
        int pageSize = bo.getPageSize() != null ? bo.getPageSize() : 20;
        pageResult.setPageNo(pageNum);
        pageResult.setPageSize(pageSize);
        return R.ok(pageResult);
    }

    /**
     * 管理端分页查询（支持更多筛选条件）
     */
    @SaCheckLogin
    @GetMapping("/manage/page")
    @Operation(summary = "管理端分页查询", description = "管理端分页查询应用列表")
    public R<PageResult<NewtabAppVo>> managePage(NewtabAppBo bo) {
        // 确保分页参数有默认值
        if (bo.getPageNum() == null) {
            bo.setPageNum(1);
        }
        if (bo.getPageSize() == null) {
            bo.setPageSize(20);
        }
        List<NewtabAppVo> list = appService.queryPage(bo);
        long total = list.size();
        PageResult<NewtabAppVo> pageResult = new PageResult<>();
        pageResult.setList(list);
        pageResult.setTotal(total);
        int pageNum = bo.getPageNum() != null ? bo.getPageNum() : 1;
        int pageSize = bo.getPageSize() != null ? bo.getPageSize() : 20;
        pageResult.setPageNo(pageNum);
        pageResult.setPageSize(pageSize);
        return R.ok(pageResult);
    }

    /**
     * 获取所有应用列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取应用列表", description = "获取所有应用列表")
    public R<List<NewtabAppVo>> list(
            @Parameter(description = "关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "状态") @RequestParam(required = false) Integer status) {
        List<NewtabAppVo> list = appService.queryList(keyword, status);
        return R.ok(list);
    }

    /**
     * 切换应用状态
     */
    @SaCheckLogin
    @PutMapping("/toggle-status")
    @Operation(summary = "切换应用状态", description = "启用或停用应用")
    public R<Void> toggleStatus(
            @Parameter(description = "应用ID") @RequestParam Long id,
            @Parameter(description = "状态") @RequestParam Integer status) {
        if (!isAdminOperator()) {
            return R.fail("无权限维护应用目录");
        }
        boolean result = appService.toggleStatus(id, status);
        return result ? R.ok("success") : R.fail("操作失败");
    }
}
